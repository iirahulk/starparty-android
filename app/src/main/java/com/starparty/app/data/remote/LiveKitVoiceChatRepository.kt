package com.starparty.app.data.remote

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.starparty.app.BuildConfig
import com.starparty.app.domain.repository.VoiceChatRepository
import io.livekit.android.AudioOptions
import io.livekit.android.AudioType
import io.livekit.android.LiveKit
import io.livekit.android.LiveKitOverrides
import io.livekit.android.RoomOptions
import io.livekit.android.audio.NoAudioHandler
import io.livekit.android.events.RoomEvent
import io.livekit.android.events.collect
import io.livekit.android.room.Room
import io.livekit.android.room.track.LocalAudioTrackOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Local voice connection preferences stored in MODE_PRIVATE SharedPreferences (excluded from backup).
 * Allows 100% free LiveKit voice without upgrading GCP or ever putting LIVEKIT_API_SECRET in the APK:
 *   1. Token Server URL (e.g. free Render/Koyeb URL hosting `server/index.js`), OR
 *   2. Direct LiveKit Cloud WSS URL + short-lived room JWT generated at cloud.livekit.io.
 */
object LiveKitVoiceConfig {
    private const val PREFS_NAME = "starparty_voice_cfg"
    private const val KEY_TOKEN_ENDPOINT = "token_endpoint"
    private const val KEY_DIRECT_URL = "direct_wss_url"
    private const val KEY_DIRECT_TOKEN = "direct_room_token"

    fun getTokenEndpoint(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TOKEN_ENDPOINT, null)
            ?.trim()
            .orEmpty()
            .ifBlank { BuildConfig.LIVEKIT_TOKEN_ENDPOINT.trim() }

    fun getDirectWssUrl(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_DIRECT_URL, null)
            ?.trim()
            .orEmpty()

    fun getDirectRoomToken(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_DIRECT_TOKEN, null)
            ?.trim()
            .orEmpty()

    fun save(
        context: Context,
        tokenEndpoint: String,
        directWssUrl: String,
        directRoomToken: String,
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_TOKEN_ENDPOINT, tokenEndpoint.trim())
            .putString(KEY_DIRECT_URL, directWssUrl.trim())
            .putString(KEY_DIRECT_TOKEN, directRoomToken.trim())
            .apply()
    }
}

/**
 * LiveKit Android SDK adapter for simultaneous real-time voice chat while watching Hotstar.
 *
 * Audio coexistence design (critical for WebView + Hotstar Watch Parties):
 *   - Uses `AudioType.MediaAudioType()` (`USAGE_MEDIA` / `STREAM_MUSIC`) so remote friends'
 *     voices mix cleanly with Hotstar `<video>` playback in the same Android media mixer
 *     and keep Bluetooth headphones in stereo A2DP.
 *   - Uses `NoAudioHandler()` + `disableCommunicationModeWorkaround = true` so LiveKit never
 *     flips `AudioManager` into `MODE_IN_COMMUNICATION` or loses audio focus when Hotstar
 *     starts playing video inside WebView.
 *   - Keeps echo cancellation, noise suppression, and auto-gain enabled on mic capture.
 *
 * Security: Never embeds LIVEKIT_API_SECRET in the APK. Connects via either:
 *   1. A free external token server (`server/index.js` on Render/Koyeb) authenticated with Firebase ID token, OR
 *   2. A temporary room JWT pasted directly from LiveKit Cloud dashboard (`cloud.livekit.io`).
 */
class LiveKitVoiceChatRepository(
    private val context: Context,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
) : VoiceChatRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeRoom: Room? = null
    private var activeRoomId: String? = null
    private var eventJob: Job? = null
    @Volatile private var desiredMuted: Boolean = true

    private val _activeSpeakerIds = MutableStateFlow<Set<String>>(emptySet())
    override val activeSpeakerIds = _activeSpeakerIds.asStateFlow()

    private val _voiceStatusMessage = MutableStateFlow<String?>(null)
    override val voiceStatusMessage = _voiceStatusMessage.asStateFlow()

    override suspend fun joinVoiceChannel(roomId: String, userId: String) {
        val directUrl = LiveKitVoiceConfig.getDirectWssUrl(context)
        val directToken = LiveKitVoiceConfig.getDirectRoomToken(context)
        val endpoint = LiveKitVoiceConfig.getTokenEndpoint(context)

        val tokenPayload: Pair<String, String> = when {
            directUrl.startsWith("wss://") && directToken.isNotBlank() -> {
                directUrl to directToken
            }
            endpoint.startsWith("https://") || endpoint.startsWith("http://") -> {
                fetchToken(endpoint, roomId).getOrElse { err ->
                    _voiceStatusMessage.value = "Voice unavailable: ${err.message}"
                    return
                }
            }
            else -> {
                _voiceStatusMessage.value =
                    "Tap Profile → Voice Setup to link free LiveKit voice (chat & Hotstar sync are live!)"
                return
            }
        }

        if (activeRoomId == roomId && activeRoom != null) return
        leaveVoiceChannel(roomId, userId)
        desiredMuted = true

        withContext(Dispatchers.Main) {
            runCatching {
                val roomOptions = RoomOptions(
                    audioTrackCaptureDefaults = LocalAudioTrackOptions(
                        noiseSuppression = true,
                        echoCancellation = true,
                        autoGainControl = true,
                        highPassFilter = true,
                    ),
                )
                val overrides = LiveKitOverrides(
                    audioOptions = AudioOptions(
                        audioOutputType = AudioType.MediaAudioType(),
                        audioHandler = NoAudioHandler(),
                        disableCommunicationModeWorkaround = true,
                    ),
                )
                val room = LiveKit.create(
                    appContext = context.applicationContext,
                    options = roomOptions,
                    overrides = overrides,
                )
                activeRoom = room
                activeRoomId = roomId
                eventJob = scope.launch {
                    room.events.collect { event ->
                        when (event) {
                            is RoomEvent.ActiveSpeakersChanged -> {
                                _activeSpeakerIds.value = event.speakers
                                    .mapNotNull { it.identity?.value }
                                    .toSet()
                            }
                            is RoomEvent.Reconnected -> {
                                _voiceStatusMessage.value = "LiveKit voice connected"
                                withContext(Dispatchers.Main) {
                                    runCatching {
                                        room.localParticipant.setMicrophoneEnabled(!desiredMuted)
                                    }
                                }
                            }
                            is RoomEvent.Disconnected -> {
                                _activeSpeakerIds.value = emptySet()
                                _voiceStatusMessage.value = "Voice disconnected"
                            }
                            else -> Unit
                        }
                    }
                }
                room.connect(url = tokenPayload.first, token = tokenPayload.second)
                room.localParticipant.setMicrophoneEnabled(!desiredMuted)
                _voiceStatusMessage.value = "LiveKit voice connected"
            }.onFailure { err ->
                _voiceStatusMessage.value = "LiveKit connect failed: ${err.message}"
                activeRoom = null
                activeRoomId = null
            }
        }
    }

    override suspend fun setMuted(roomId: String, userId: String, muted: Boolean) {
        desiredMuted = muted
        val room = activeRoom ?: return
        if (activeRoomId != roomId) return
        withContext(Dispatchers.Main) {
            runCatching {
                room.localParticipant.setMicrophoneEnabled(!muted)
            }.onFailure { err ->
                _voiceStatusMessage.value = "Mic toggle failed: ${err.message}"
            }
        }
    }

    override suspend fun leaveVoiceChannel(roomId: String, userId: String) {
        desiredMuted = true
        eventJob?.cancel()
        eventJob = null
        val room = activeRoom
        activeRoom = null
        activeRoomId = null
        _activeSpeakerIds.value = emptySet()
        if (room != null) {
            withContext(Dispatchers.Main) {
                runCatching {
                    room.disconnect()
                    room.release()
                }
            }
        }
    }

    private suspend fun fetchToken(endpoint: String, roomId: String): Result<Pair<String, String>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val idToken = auth.currentUser?.getIdToken(false)?.await()?.token
                    ?: error("Sign in required for LiveKit voice.")
                val url = URL("${endpoint.trimEnd('/')}/api/livekit-token")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 25_000
                    readTimeout = 35_000
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Authorization", "Bearer $idToken")
                }
                val body = JSONObject().put("roomId", roomId).toString()
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    val errMsg = runCatching { JSONObject(text).optString("error") }.getOrNull()
                    error(errMsg?.ifBlank { "HTTP $code" } ?: "HTTP $code")
                }
                val json = JSONObject(text)
                val wsUrl = json.getString("url")
                val jwt = json.getString("token")
                wsUrl to jwt
            }
        }
}

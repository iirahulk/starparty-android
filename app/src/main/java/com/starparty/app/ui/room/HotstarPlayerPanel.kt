package com.starparty.app.ui.room

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.starparty.app.core.common.HotstarUrlParser
import com.starparty.app.core.ui.ElectricBlue
import com.starparty.app.core.ui.ElectricCyan
import com.starparty.app.core.ui.LiveRed
import com.starparty.app.core.ui.MicGreen
import com.starparty.app.core.ui.NavyAbyss
import com.starparty.app.core.ui.NavyDeep
import com.starparty.app.core.ui.SkySoft
import com.starparty.app.domain.model.WatchRoom
import com.starparty.app.service.WatchPartyMediaService
import com.starparty.app.service.WatchPartySession
import kotlinx.coroutines.delay

/**
 * Desktop Chrome User-Agent so JioHotstar serves its full web streaming player
 * instead of gating Android mobile browsers with "Download the JioHotstar Mobile App".
 */
private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

private const val DESKTOP_VIEWPORT_JS = """
(function() {
  try {
    var m = document.querySelector('meta[name="viewport"]');
    if (!m) {
      m = document.createElement('meta');
      m.name = 'viewport';
      document.head.appendChild(m);
    }
    m.content = 'width=1280, initial-scale=0.32, minimum-scale=0.25, maximum-scale=3.0, user-scalable=yes';
  } catch (e) {}
})();
"""

private const val DETECT_APP_WALL_JS = """
(function() {
  try {
    var txt = (document.body && document.body.innerText) ? document.body.innerText : '';
    var hasWall = txt.indexOf('Download the JioHotstar Mobile App') !== -1 ||
                  txt.indexOf('Download the Hotstar App') !== -1 ||
                  (txt.indexOf('Download the App') !== -1 && txt.indexOf('Manage Account') !== -1);
    return hasWall ? 'APP_WALL' : 'OK';
  } catch (e) {
    return 'OK';
  }
})();
"""

/**
 * WebView subclass that keeps reporting View.VISIBLE to Chromium while a watch party
 * is actively playing so minimizing the app does not abruptly pause audio playback.
 */
private class BackgroundAwareWebView(context: Context) : WebView(context) {
    @Volatile
    var keepPlayingInBackground: Boolean = true

    override fun onWindowVisibilityChanged(visibility: Int) {
        if (keepPlayingInBackground && (visibility == View.GONE || visibility == View.INVISIBLE)) {
            super.onWindowVisibilityChanged(View.VISIBLE)
            return
        }
        super.onWindowVisibilityChanged(visibility)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun isAllowedInWebView(host: String): Boolean {
    if (HotstarUrlParser.isAllowedHotstarHost(host)) return true
    val lower = host.lowercase()
    return lower.endsWith("google.com") ||
        lower.endsWith("googleapis.com") ||
        lower.endsWith("gstatic.com") ||
        lower.endsWith("hotstar-cdn.net") ||
        lower.endsWith("akamaized.net") ||
        lower.endsWith("jio.com")
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HotstarPlayerPanel(
    room: WatchRoom,
    isInPipMode: Boolean,
    onTogglePlayback: (isPlaying: Boolean, positionSeconds: Int) -> Unit,
    onSyncRequested: (positionSeconds: Int) -> Unit,
    onFullscreenChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    var isCollapsed by remember { mutableStateOf(false) }
    var isTallBrowseMode by remember { mutableStateOf(false) }
    var isLoadingPage by remember { mutableStateOf(true) }
    var isFullscreen by remember { mutableStateOf(false) }
    var desktopMode by remember { mutableStateOf(true) }
    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var currentTimerSec by remember(room.id) { mutableIntStateOf(room.playbackPositionSeconds) }
    var localPlaying by remember(room.id, room.isPlaying) { mutableStateOf(room.isPlaying) }
    var lastLoadedUrl by remember(room.id) { mutableStateOf("") }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var autoRedirectedFromAppWall by remember(room.id) { mutableStateOf(false) }

    val webViewHolder = remember { mutableStateOf<BackgroundAwareWebView?>(null) }

    val setFullscreenState: (Boolean) -> Unit = { fs ->
        isFullscreen = fs
        WatchPartySession.isFullscreen = fs
        onFullscreenChanged(fs)
    }

    val exitFullscreen: () -> Unit = {
        activity?.let { act ->
            val decor = act.window.decorView as? FrameLayout
            customFullscreenView?.let { v -> decor?.removeView(v) }
            customViewCallback?.onCustomViewHidden()
            customFullscreenView = null
            customViewCallback = null
            val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
            controller.show(WindowInsetsCompat.Type.systemBars())
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        setFullscreenState(false)
    }

    val toggleLandscape: () -> Unit = {
        activity?.let { act ->
            val targetLandscape = !isFullscreen
            val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
            if (targetLandscape) {
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            setFullscreenState(targetLandscape)
        }
    }

    val loadWithDesktopHeaders: (WebView, String) -> Unit = { wv, url ->
        val headers = if (desktopMode) {
            mapOf(
                "Sec-CH-UA-Mobile" to "?0",
                "Sec-CH-UA-Platform" to "\"Linux\"",
            )
        } else {
            emptyMap()
        }
        wv.loadUrl(url, headers)
    }

    BackHandler(enabled = isFullscreen) { exitFullscreen() }

    // Keep synced timer ticking smoothly in UI
    LaunchedEffect(room.id, localPlaying, room.playbackUpdatedAtMs) {
        currentTimerSec = HotstarUrlParser.estimateSyncedPosition(
            room.playbackPositionSeconds,
            room.playbackUpdatedAtMs,
            localPlaying,
            System.currentTimeMillis(),
        )
        while (localPlaying) {
            delay(1000L)
            currentTimerSec += 1
        }
    }

    // Update WatchPartySession & foreground media service
    LaunchedEffect(room.id, room.showTitle, room.name, localPlaying) {
        WatchPartySession.isActive = true
        WatchPartySession.isPlaying = localPlaying
        WatchPartySession.title = room.showTitle
        webViewHolder.value?.keepPlayingInBackground = localPlaying
        WatchPartyMediaService.start(context, room.showTitle, room.name)
    }

    DisposableEffect(room.id) {
        onDispose {
            if (isFullscreen) exitFullscreen()
            WatchPartySession.isActive = false
            WatchPartySession.isPlaying = false
            WatchPartySession.isFullscreen = false
            onFullscreenChanged(false)
            WatchPartyMediaService.stop(context)
            webViewHolder.value?.apply {
                stopLoading()
                destroy()
            }
            webViewHolder.value = null
        }
    }

    // Load new URL only when room.hotstarUrl genuinely changes (never reload on play/pause!)
    LaunchedEffect(room.hotstarUrl) {
        val target = HotstarUrlParser.normalizeUrl(room.hotstarUrl)
        val wv = webViewHolder.value
        if (wv != null && target != lastLoadedUrl) {
            lastLoadedUrl = target
            autoRedirectedFromAppWall = false
            loadWithDesktopHeaders(wv, target)
        }
    }

    // Auto-clear status toast pill
    LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            delay(3200L)
            statusBanner = null
        }
    }

    val runJsPlayPause = { play: Boolean ->
        val js = if (play) {
            "(function(){var v=document.querySelector('video');if(v){v.play().catch(function(){});return 'OK';}return 'NO_VIDEO';})();"
        } else {
            "(function(){var v=document.querySelector('video');if(v){v.pause();return 'OK';}return 'NO_VIDEO';})();"
        }
        webViewHolder.value?.evaluateJavascript(js) { res ->
            if (res?.contains("NO_VIDEO") == true) {
                statusBanner = "Open a video inside Hotstar to control sync"
            }
        }
    }

    val runJsSyncTo = { targetSec: Int ->
        val js = "(function(){var v=document.querySelector('video');if(v){v.currentTime=$targetSec;return 'SYNCED';}return 'NO_VIDEO';})();"
        webViewHolder.value?.evaluateJavascript(js) { res ->
            statusBanner = if (res?.contains("SYNCED") == true) {
                "Synced video to ${HotstarUrlParser.formatDuration(targetSec)}"
            } else {
                "Sign in & start a video inside Hotstar first"
            }
        }
    }

    val showCompact = isCollapsed && !isInPipMode && !isFullscreen

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (isFullscreen || isInPipMode) Modifier.fillMaxSize() else Modifier)
            .background(NavyAbyss),
    ) {
        // Player container — ALWAYS mounted in tree! Shrinks to 0.dp when collapsed so audio keeps playing!
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    when {
                        showCompact -> Modifier.height(0.dp)
                        isInPipMode -> Modifier.fillMaxSize()
                        isFullscreen -> Modifier.weight(1f)
                        isTallBrowseMode -> Modifier.height(380.dp)
                        else -> Modifier.aspectRatio(16f / 9f)
                    }
                )
                .background(Color.Black),
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    BackgroundAwareWebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            mediaPlaybackRequiresUserGesture = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            setSupportZoom(true)
                            builtInZoomControls = true
                            displayZoomControls = false
                            setSupportMultipleWindows(false)
                            textZoom = 100
                            userAgentString = DESKTOP_USER_AGENT
                        }

                        // Persistent cookies so every user stays logged into their own Hotstar account
                        val cm = CookieManager.getInstance()
                        cm.setAcceptCookie(true)
                        cm.setAcceptThirdPartyCookies(this, true)

                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                isLoadingPage = true
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                isLoadingPage = false
                                CookieManager.getInstance().flush()
                                val currentUrl = url.orEmpty()
                                val host = runCatching { Uri.parse(currentUrl).host.orEmpty() }.getOrDefault("")
                                if (desktopMode && HotstarUrlParser.isAllowedHotstarHost(host)) {
                                    view?.evaluateJavascript(DESKTOP_VIEWPORT_JS, null)
                                    view?.evaluateJavascript(DETECT_APP_WALL_JS) { result ->
                                        if (result?.contains("APP_WALL") == true) {
                                            if (!autoRedirectedFromAppWall) {
                                                autoRedirectedFromAppWall = true
                                                statusBanner = "Switching to JioHotstar Desktop Home..."
                                                view.post {
                                                    loadWithDesktopHeaders(view, HotstarUrlParser.DEFAULT_HOTSTAR_HOME)
                                                }
                                            } else {
                                                statusBanner = "Desktop mode active • Tap Home to browse shows"
                                            }
                                        }
                                    }
                                }
                            }

                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                val uri = request?.url ?: return false
                                val urlStr = uri.toString()
                                val host = uri.host.orEmpty()

                                // Block automatic redirects to Play Store / "Download the App" deep links
                                if (HotstarUrlParser.isMobileAppRedirect(urlStr)) {
                                    statusBanner = "Stayed in web player (tap Open icon for Hotstar app)"
                                    return true
                                }

                                if (uri.scheme == "http" || uri.scheme == "https") {
                                    return if (isAllowedInWebView(host)) {
                                        false
                                    } else {
                                        runCatching {
                                            ctx.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                        }
                                        true
                                    }
                                }
                                return true
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            // Grant Protected Media ID (Widevine EME) so legitimate paid Hotstar DRM streams work inside WebView
                            override fun onPermissionRequest(request: PermissionRequest?) {
                                if (request == null) return
                                val originHost = request.origin?.host.orEmpty()
                                val wantsDrm = request.resources.contains(PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID)
                                if (wantsDrm && (originHost.isEmpty() || isAllowedInWebView(originHost))) {
                                    request.grant(arrayOf(PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID))
                                } else {
                                    request.deny()
                                }
                            }

                            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                if (view == null) return
                                val act = ctx.findActivity() ?: return
                                if (customFullscreenView != null) {
                                    callback?.onCustomViewHidden()
                                    return
                                }
                                val decor = act.window.decorView as? FrameLayout ?: return
                                decor.addView(
                                    view,
                                    FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                    ),
                                )
                                customFullscreenView = view
                                customViewCallback = callback
                                setFullscreenState(true)
                                val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
                                controller.systemBarsBehavior =
                                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                                controller.hide(WindowInsetsCompat.Type.systemBars())
                                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            }

                            override fun onHideCustomView() {
                                exitFullscreen()
                            }
                        }

                        val initial = HotstarUrlParser.normalizeUrl(room.hotstarUrl)
                        lastLoadedUrl = initial
                        loadWithDesktopHeaders(this, initial)
                        webViewHolder.value = this
                    }
                },
            )

            if (isLoadingPage && !showCompact && !isInPipMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(NavyAbyss.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = ElectricCyan, strokeWidth = 2.5.dp, modifier = Modifier.size(30.dp))
                        Spacer(Modifier.height(6.dp))
                        Text("Loading Hotstar Desktop...", style = MaterialTheme.typography.labelSmall, color = SkySoft)
                    }
                }
            }

            if (statusBanner != null && !showCompact && !isInPipMode) {
                Surface(
                    color = NavyDeep.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                        .border(1.dp, ElectricCyan.copy(alpha = 0.55f), RoundedCornerShape(50)),
                ) {
                    Text(
                        text = statusBanner.orEmpty(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = SkySoft,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            }
        }

        // Hide all control bars when in system PiP mode
        if (!isInPipMode) {
            if (showCompact) {
                // Mini-bar while collapsed — audio stays live!
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(NavyDeep, Color(0xFF102A54))))
                        .clickable { isCollapsed = false }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (localPlaying) MicGreen else Color.Gray),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${room.showTitle} • ${HotstarUrlParser.formatDuration(currentTimerSec)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            val next = !localPlaying
                            localPlaying = next
                            runJsPlayPause(next)
                            onTogglePlayback(next, currentTimerSec)
                        },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = if (localPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = ElectricCyan,
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.ExpandMore,
                        contentDescription = "Expand player",
                        tint = SkySoft,
                    )
                }
            } else {
                // Full Sync Control Strip
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(Color(0xFF071329), Color(0xFF0F264C))))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        // Live / Paused Pill + Timer
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (localPlaying) LiveRed.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.1f))
                                .padding(horizontal = 7.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (localPlaying) LiveRed else Color.LightGray),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = HotstarUrlParser.formatDuration(currentTimerSec),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                            )
                        }

                        // Play / Pause
                        IconButton(
                            onClick = {
                                val next = !localPlaying
                                localPlaying = next
                                runJsPlayPause(next)
                                onTogglePlayback(next, currentTimerSec)
                            },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = if (localPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (localPlaying) "Pause" else "Play",
                                tint = ElectricCyan,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        // Sync Button
                        Button(
                            onClick = {
                                val target = HotstarUrlParser.estimateSyncedPosition(
                                    room.playbackPositionSeconds,
                                    room.playbackUpdatedAtMs,
                                    room.isPlaying,
                                    System.currentTimeMillis(),
                                )
                                currentTimerSec = target
                                runJsSyncTo(target)
                                onSyncRequested(target)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 0.dp),
                            modifier = Modifier.height(26.dp),
                        ) {
                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Sync", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                        }

                        Spacer(Modifier.width(8.dp))

                        // Home shortcut (skips mobile account page straight to Hotstar Home catalog)
                        IconButton(
                            onClick = {
                                autoRedirectedFromAppWall = true
                                webViewHolder.value?.let { loadWithDesktopHeaders(it, HotstarUrlParser.DEFAULT_HOTSTAR_HOME) }
                                statusBanner = "Opening Hotstar Desktop Home"
                            },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Home,
                                contentDescription = "Hotstar Home",
                                tint = SkySoft,
                                modifier = Modifier.size(17.dp),
                            )
                        }

                        // Desktop Mode toggle
                        IconButton(
                            onClick = {
                                val next = !desktopMode
                                desktopMode = next
                                webViewHolder.value?.let { wv ->
                                    wv.settings.userAgentString = if (next) DESKTOP_USER_AGENT else WebSettings.getDefaultUserAgent(context)
                                    val url = wv.url ?: HotstarUrlParser.DEFAULT_HOTSTAR_HOME
                                    loadWithDesktopHeaders(wv, url)
                                }
                                statusBanner = if (next) "Desktop mode ON (no app-download gate)" else "Mobile web mode ON"
                            },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DesktopWindows,
                                contentDescription = "Toggle Desktop mode",
                                tint = if (desktopMode) MicGreen else SkySoft,
                                modifier = Modifier.size(16.dp),
                            )
                        }

                        // Hotstar Login shortcut
                        IconButton(
                            onClick = {
                                webViewHolder.value?.let { loadWithDesktopHeaders(it, HotstarUrlParser.DEFAULT_HOTSTAR_LOGIN) }
                                statusBanner = "Sign into your own Hotstar account"
                            },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccountCircle,
                                contentDescription = "Hotstar Login",
                                tint = SkySoft,
                                modifier = Modifier.size(17.dp),
                            )
                        }

                        // Reload page
                        IconButton(
                            onClick = {
                                webViewHolder.value?.reload()
                                statusBanner = "Reloading Hotstar..."
                            },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Reload",
                                tint = SkySoft,
                                modifier = Modifier.size(17.dp),
                            )
                        }

                        // Tall browse mode toggle (makes picking shows easier on phone)
                        if (!isFullscreen) {
                            IconButton(
                                onClick = { isTallBrowseMode = !isTallBrowseMode },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.UnfoldMore,
                                    contentDescription = "Expand player height",
                                    tint = if (isTallBrowseMode) ElectricCyan else SkySoft,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        }

                        // External fallback (only when user taps it explicitly)
                        IconButton(
                            onClick = {
                                val target = webViewHolder.value?.url ?: HotstarUrlParser.normalizeUrl(room.hotstarUrl)
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
                                }
                            },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Open in Hotstar app",
                                tint = SkySoft,
                                modifier = Modifier.size(16.dp),
                            )
                        }

                        // Fullscreen / Landscape Toggle
                        IconButton(
                            onClick = toggleLandscape,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                contentDescription = "Fullscreen",
                                tint = SkySoft,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        // Collapse keeping audio live
                        if (!isFullscreen) {
                            IconButton(
                                onClick = { isCollapsed = true },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ExpandLess,
                                    contentDescription = "Collapse player",
                                    tint = SkySoft,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    Text(
                        text = "Desktop mode ON • Tap Home to browse & play • Pinch-zoom supported",
                        style = MaterialTheme.typography.labelSmall,
                        color = SkySoft.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

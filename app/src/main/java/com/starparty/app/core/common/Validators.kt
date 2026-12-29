package com.starparty.app.core.common

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

/**
 * Enforces unique `@handle` formatting and the 15-day handle-change cooldown.
 */
object HandleRules {
    const val COOLDOWN_DAYS = 15L
    const val COOLDOWN_MS = COOLDOWN_DAYS * 24L * 60L * 60L * 1000L

    private val HANDLE_REGEX = Regex("^[a-z0-9_]{3,20}$")

    fun normalize(raw: String): String =
        raw.trim().removePrefix("@").lowercase(Locale.ROOT)

    fun isValidFormat(raw: String): Boolean =
        HANDLE_REGEX.matches(normalize(raw))

    fun validationError(raw: String): String? {
        val cleaned = normalize(raw)
        return when {
            cleaned.length < 3 -> "Handle must be at least 3 characters."
            cleaned.length > 20 -> "Handle must be 20 characters or fewer."
            !HANDLE_REGEX.matches(cleaned) -> "Use only lowercase letters, numbers, and underscores (_)."
            else -> null
        }
    }

    /** Returns remaining cooldown milliseconds (0 if handle can be changed now). */
    fun remainingCooldownMs(lastChangedAtMs: Long?, nowMs: Long): Long {
        if (lastChangedAtMs == null || lastChangedAtMs <= 0L) return 0L
        val unlockAt = lastChangedAtMs + COOLDOWN_MS
        return (unlockAt - nowMs).coerceAtLeast(0L)
    }

    fun canChangeHandle(lastChangedAtMs: Long?, nowMs: Long): Boolean =
        remainingCooldownMs(lastChangedAtMs, nowMs) == 0L

    fun remainingCooldownDays(lastChangedAtMs: Long?, nowMs: Long): Int {
        val rem = remainingCooldownMs(lastChangedAtMs, nowMs)
        if (rem <= 0L) return 0
        return ceil(rem.toDouble() / TimeUnit.DAYS.toMillis(1).toDouble()).toInt()
    }
}

/**
 * Validates and normalizes JioHotstar / Disney+ Hotstar URLs so each user logs into
 * their own official Hotstar account directly inside the watch party player.
 */
object HotstarUrlParser {
    const val DEFAULT_HOTSTAR_HOME = "https://www.hotstar.com/in/home"
    const val DEFAULT_HOTSTAR_LOGIN = "https://www.hotstar.com/in/mypage"

    private val ALLOWED_HOSTS = listOf(
        "hotstar.com",
        "jiohotstar.com",
        "jiocinema.com",
        "disneyplus.com",
    )

    fun isAllowedHotstarHost(host: String): Boolean {
        val lower = host.lowercase(Locale.ROOT)
        return ALLOWED_HOSTS.any { lower == it || lower.endsWith(".$it") }
    }

    fun isMobileAppRedirect(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.ROOT)
        if (lower.startsWith("intent:") ||
            lower.startsWith("market:") ||
            lower.startsWith("hotstar:") ||
            lower.startsWith("jiohotstar:") ||
            lower.startsWith("jiocinema:") ||
            lower.startsWith("disneyplus:")
        ) {
            return true
        }
        return lower.contains("play.google.com/store") ||
            lower.contains("app.link") ||
            lower.contains("onelink.me") ||
            lower.contains("/download")
    }

    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return DEFAULT_HOTSTAR_HOME
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        return runCatching {
            val uri = java.net.URI(withScheme)
            val host = uri.host.orEmpty()
            if (isAllowedHotstarHost(host)) withScheme else DEFAULT_HOTSTAR_HOME
        }.getOrDefault(DEFAULT_HOTSTAR_HOME)
    }

    fun isValidHotstarUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return true
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        return runCatching {
            val uri = java.net.URI(withScheme)
            isAllowedHotstarHost(uri.host.orEmpty())
        }.getOrDefault(false)
    }

    fun formatDuration(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val hours = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return if (hours > 0) "%d:%02d:%02d".format(hours, mins, secs)
        else "%02d:%02d".format(mins, secs)
    }

    fun estimateSyncedPosition(
        lastPositionSeconds: Int,
        lastUpdatedAtMs: Long,
        isPlaying: Boolean,
        nowMs: Long,
    ): Int {
        if (!isPlaying || lastUpdatedAtMs <= 0L) return lastPositionSeconds.coerceAtLeast(0)
        val elapsedSec = ((nowMs - lastUpdatedAtMs) / 1000L).toInt().coerceAtLeast(0)
        return (lastPositionSeconds + elapsedSec).coerceAtLeast(0)
    }
}

object EmailValidator {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    fun isValid(raw: String): Boolean = EMAIL_REGEX.matches(raw.trim())
}

object TimeFormatter {
    fun formatChatTime(timestampMs: Long): String =
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestampMs))
}

/**
 * Room auto-close (4 minutes after the last active user leaves) and dynamic host transfer /
 * reclaim rules applied identically to every user.
 */
object RoomLifecycleRules {
    const val EMPTY_CLOSE_DELAY_MS = 4L * 60L * 1000L // 4 minutes

    fun autoCloseAtMs(emptySinceMs: Long?): Long? =
        emptySinceMs?.takeIf { it > 0L }?.let { it + EMPTY_CLOSE_DELAY_MS }

    fun remainingMsUntilClose(emptySinceMs: Long?, nowMs: Long): Long? {
        val deadline = autoCloseAtMs(emptySinceMs) ?: return null
        return (deadline - nowMs).coerceAtLeast(0L)
    }

    fun shouldAutoClose(emptySinceMs: Long?, nowMs: Long): Boolean {
        val rem = remainingMsUntilClose(emptySinceMs, nowMs) ?: return false
        return rem == 0L
    }

    /**
     * Elects the active host from users currently inside the room:
     * - Original creator (`originalHostId`) always has highest priority if present.
     * - Otherwise the currently active member with the earliest `firstJoinedAtMs` becomes host
     *   (and regains host whenever they rejoin before the room closes).
     * - Tie-broken deterministically by `userId`.
     */
    fun <T> electActiveHost(
        activeMembers: List<T>,
        userIdOf: (T) -> String,
        firstJoinedAtOf: (T) -> Long,
        originalHostId: String,
    ): T? {
        if (activeMembers.isEmpty()) return null
        return activeMembers.minWithOrNull(
            compareBy<T>(
                { if (userIdOf(it) == originalHostId) 0 else 1 },
                { firstJoinedAtOf(it) },
                { userIdOf(it) },
            )
        )
    }

    fun formatCountdown(remainingMs: Long): String {
        val totalSec = ((remainingMs + 999L) / 1000L).coerceAtLeast(0L)
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return "%02d:%02d".format(mins, secs)
    }
}


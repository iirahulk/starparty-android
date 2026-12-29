# Changelog

All notable changes to **StarParty** (`com.starparty.app`) are documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), grounded in the actual codebase, Room schema versions, and local release history.

---

## [1.0.2] — 2026-12-28 (`versionCode = 3`)

### Added
- **Room Database v2 & Explicit Migration (`MIGRATION_1_2`)**:
  - `watch_rooms`: Added `originalHostId` (backfilled from `hostId`), `emptySinceMs` (nullable), and `isClosed`.
  - `room_members`: Added `isActive` and `firstJoinedAtMs` (backfilled from `joinedAtMs`) to preserve original join priority across leave/rejoin cycles.
  - Exported Room schema snapshot [`2.json`](app/schemas/com.starparty.app.data.local.StarPartyDatabase/2.json).
- **4-Minute Empty-Room Auto-Close (`RoomLifecycleRules`)**:
  - Starts a 4-minute (`240_000 ms`) countdown when the last active member leaves a room and clears the active host (`"Waiting for Host"`).
  - Live 1-second ticker in `MainViewModel` displays gold **`Closes in MM:SS`** countdown badges on lobby cards and automatically calls `closeExpiredEmptyRooms()`.
  - Joining, rejoining, or sending a chat message immediately cancels the timer.
  - Auto-closing sets `isClosed = 1`, hides the room from the lobby, and marks pending room invites as `EXPIRED`.
- **Uniform Dynamic Host Transfer & Reclaim**:
  - Original creator (`originalHostId`) always has highest host priority if present; otherwise the active member with the earliest `firstJoinedAtMs` becomes Host (tie-broken by `userId`).
  - Rejoining before a room closes automatically reclaims Host ahead of later joiners, announced in room chat.
- **Host-Only Manual Close Room**:
  - Added red power button and confirmation dialog in `WatchRoomScreen` visible only to the current active Host (`room.hostId == currentUser.id`).
  - Enforced inside `LocalStarPartyRepository.closeRoom()`, expiring pending invites and marking all members inactive.
- **Unit Tests**: Added `RoomLifecycleRulesTest` (2 tests) covering 4-minute auto-close boundaries and uniform host transfer/reclaim (total: **10 / 10** passing).

### Changed
- `LocalStarPartyRepository` join/leave/message flows now reconcile active host state and auto-close timers instead of hard-deleting `room_members` rows.
- `MainViewModel` emits toast notifications when leaving an empty room or when empty rooms auto-close.
- Updated `LobbyScreen` filter visibility so `originalHostId` retains access to their hosted private rooms.

---

## [1.0.1] — 2026-12-28 (`versionCode = 2`)

### Added
- **Desktop Mode by Default (`HotstarPlayerPanel`)**:
  - Uses Linux Desktop Chrome 131 User-Agent, `Sec-CH-UA-Mobile: ?0` and `Sec-CH-UA-Platform: "Linux"` client-hint headers, and injected `DESKTOP_VIEWPORT_JS` scaling (`width=1280, initial-scale=0.32`).
- **App-Download Wall Detection & Redirect Suppression**:
  - Added `DETECT_APP_WALL_JS` to auto-switch once per room to Hotstar Desktop Home when mobile app gates appear.
  - Added `HotstarUrlParser.isMobileAppRedirect()` to block `intent:`, `market:`, `hotstar:`, `jiohotstar:`, `jiocinema:`, `disneyplus:`, Play Store, `app.link`, `onelink.me`, and `/download` redirects.
- **Widevine EME Support**:
  - Granted `PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID` in `WebChromeClient.onPermissionRequest` for legitimate own-account Hotstar DRM playback while denying other WebView permission requests.
- **Expanded Player Toolbar**:
  - Added Home, Desktop Mode toggle, Hotstar Login shortcut, Reload, and Tall Browse Mode (`380.dp`) controls alongside Play/Pause, Sync, Open in Hotstar, Fullscreen, and Collapse.
  - Added pinch-to-zoom support and transient status banner pill.
- **Unit Tests**: Added `blocksMobileAppRedirectUrls` to `HotstarUrlParserTest`.

---

## [1.0.0] — 2026-12-28 (`versionCode = 1`)

### Added
- Initial release of **StarParty** (`com.starparty.app`) with Kotlin + Jetpack Compose + Material 3 + Room v1 (`1.json`).
- **Auth & Identity**: Email OTP verification (`AuthScreen`, demo OTP `123456`), native Google `AccountManager` picker with demo fallback, `OnboardingHandleScreen`, `ProfileScreen`, non-unique editable nickname, unique `@handle` (`index_users_handle`) with 15-day cooldown (`HandleRules`), and `UserIdentityLabel` displaying `@handle` under nickname globally.
- **Lobby & Rooms**: Glossy Deep Navy & Electric Blue theme (Dark default + Light toggle), search, `All Watch Parties` / `My Rooms` filters, pending invite accept/decline cards, top-right `+` Create Room sheet (Public/Private), and `InviteByHandleSheet`.
- **Watch Room & Media**: Always-mounted `BackgroundAwareWebView` (`0.dp` collapse keeping audio alive), `WatchPartyMediaService` foreground service, automatic 16:9 PiP, landscape fullscreen, simultaneous text chat, and LEFT-side mic button with `RECORD_AUDIO` permission and `LiveMicLevelMonitor` amplitude pulsing.
- **Core Tests**: `EmailValidatorTest`, `HandleRulesTest`, and `HotstarUrlParserTest`.
- **Backup & Security**: `allowBackup="false"`, `fullBackupContent="false"`, `data_extraction_rules.xml`, `usesCleartextTraffic="false"`, and Room/model ProGuard rules.
- **Git Snapshot**: Recorded in repository commit `f944aab` (`chore: backup StarParty v1.0.2 snapshot before v2.0`).

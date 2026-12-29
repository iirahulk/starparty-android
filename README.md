# StarParty — Watch Hotstar Together

**StarParty** (`com.starparty.app`) is a Rave-style Android Watch Party app built with **Kotlin + Jetpack Compose + Room** in a glossy **Hotstar Deep Navy & Electric Blue** cinema HD theme (Dark default + Light toggle).

> **Current Release:** `v1.0.2` (`versionCode = 3`) • Offline-first local Room build ready for v2.0 cloud backend wiring (Firebase Auth + Cloud Firestore + LiveKit/Agora voice).

---

## Key Features (v1.0.0 → v1.0.2)

### v1.0.0 — Core Watch Party Foundation
- **Email OTP & Google Sign-In**: Sign in with any email address using a 6-digit verification code (local demo OTP: `123456`) or Android's native Google account picker (`AccountManager`), with a quick demo fallback when no Google account chooser is available.
- **Nickname + Unique `@handle` Identity**:
  - **Nickname**: Non-unique, editable anytime without cooldown.
  - **Unique `@handle`**: Unique SQLite index on `users.handle`, format `^[a-z0-9_]{3,20}$`, rendered directly underneath the nickname across the lobby, invites, profile, and chat via `UserIdentityLabel`, with a **15-day cooldown** between changes.
- **Lobby & Create Room (`+`)**: Search rooms, shows, or `@host`, filter by **All Watch Parties** or **My Rooms**, accept/decline pending room invites, and create **Public** or **Private** Hotstar / JioHotstar rooms via the top-right **`+`** button.
- **Invite by `@handle`**: Live handle/nickname search sheet (`InviteByHandleSheet`) inside any room to send room invites.
- **Simultaneous Text Chat & Live Mic**:
  - Mic toggle sits on the **LEFT** of the chat composer bar.
  - Requests runtime `RECORD_AUDIO` permission and monitors real local microphone peak amplitude (`LiveMicLevelMonitor` via `AudioRecord`) to pulse the mic button and speaking ring while watching.
- **Background Playback & PiP**: Always-mounted `BackgroundAwareWebView`, `WatchPartyMediaService` (`mediaPlayback` foreground service), automatic **16:9 Picture-in-Picture** on leave, and `onShowCustomView` landscape fullscreen.

### v1.0.1 — Hotstar Desktop Mode & Widevine EME Fix
- **Desktop Mode Enabled by Default**: Uses a Linux Desktop Chrome 131 User-Agent, `Sec-CH-UA-Mobile: ?0` / `Sec-CH-UA-Platform: "Linux"` client-hint headers, and viewport scaling (`width=1280, initial-scale=0.32`) so JioHotstar serves its full web player instead of the mobile app-download wall.
- **App-Wall Auto-Detection & Redirect Suppression**: Detects "Download the JioHotstar Mobile App" / "Download the Hotstar App" gates and auto-navigates once to Desktop Home; blocks `intent:`, `market:`, `hotstar:`, `jiohotstar:`, `jiocinema:`, `disneyplus:`, Play Store, `app.link`, `onelink.me`, and `/download` redirects.
- **Protected Media ID (Widevine EME) Grant**: Grants `PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID` in `WebChromeClient.onPermissionRequest` for legitimate own-account playback inside allowed domains.
- **Expanded Player Toolbar**: Adds Home, Desktop Mode toggle, Hotstar Login shortcut, Reload, Tall Browse Mode (`380.dp`), Open in Hotstar App fallback, Fullscreen Landscape, and Collapse-to-Mini-Bar (`0.dp` height keeping audio live).

### v1.0.2 — 4-Minute Empty-Room Auto-Close & Uniform Host Transfer/Reclaim
- **Room Database v2 Migration**: Explicit `MIGRATION_1_2` adds `originalHostId`, `emptySinceMs`, and `isClosed` to `watch_rooms`, and `isActive` / `firstJoinedAtMs` to `room_members`.
- **Uniform Host Election & Reclaim**: Applied identically to every user — the original creator (`originalHostId`) always has highest priority when present; otherwise the active member with the earliest `firstJoinedAtMs` becomes Host (tie-broken by `userId`). Rejoining before a room closes automatically reclaims Host over later joiners.
- **4-Minute Empty-Room Auto-Close**: When the last active member leaves, the room clears its active host and starts a 4-minute (`240_000 ms`) countdown shown as a gold pill in the lobby. Joining, rejoining, or sending a message cancels the timer immediately. If still empty after 4 minutes, `closeExpiredEmptyRooms()` closes the room and expires pending invites.
- **Host-Only Manual Close Room**: Only the current active Host sees the red power button (`Close Room?` dialog) to immediately close the room, mark all members inactive, and expire pending invites.

---

## Tech Stack

| Layer | Technology |
| --- | --- |
| Language & Runtime | Kotlin `1.9.24`, Java 17 target, Coroutines `1.8.1` |
| UI | Jetpack Compose (BOM `2024.09.00`), Material 3, Material Icons Extended, Navigation Compose `2.8.0` |
| Architecture | MVVM + Clean Repository Interfaces (`domain/repository` → `data/repository`) |
| Persistence | Room `2.6.1` with KSP `1.9.24-1.0.20` (`exportSchema = true`, `MIGRATION_1_2`) |
| Media & Web | Android `WebView` (`BackgroundAwareWebView`), `CookieManager`, `AudioRecord`, Foreground Service, PiP |
| Build & Test | AGP `8.5.2`, Gradle `8.8`, `compileSdk = 35`, `targetSdk = 35`, `minSdk = 24`, JUnit `4.13.2` |

---

## Quick Start, Build & Test

```bash
# Run unit tests (4 classes / 10 tests) and assemble debug APK offline
gradle testDebugUnitTest assembleDebug --no-daemon --offline
```

Output debug APK: `app/build/outputs/apk/debug/app-debug.apk`

Verified unit test suites (`app/src/test/java/com/starparty/app/`):
- `EmailValidatorTest` (1 test)
- `HandleRulesTest` (3 tests)
- `HotstarUrlParserTest` (4 tests)
- `RoomLifecycleRulesTest` (2 tests)

See [docs/SETUP_AND_RELEASE.md](docs/SETUP_AND_RELEASE.md) for JDK/SDK prerequisites, SHA-256 verification, release signing, and v2.0 Firebase setup.

---

## Roadmap to v2.0 (Cloud & Multi-Device)

The repository interfaces in [`Repositories.kt`](app/src/main/java/com/starparty/app/domain/repository/Repositories.kt) are already decoupled for drop-in backend replacement:

1. **Firebase Auth** — Replace `LocalAuthRepository` with real Email Link / OTP verification and Google Sign-In OAuth (`google-services.json` + SHA-1 registration).
2. **Cloud Firestore (Real-Time Multi-Device Sync)** — Replace `LocalStarPartyRepository` Room-only streams with Firestore listeners for rooms, playback timestamps, chat messages, invites, unique `@handle` reservation transactions, and Cloud Functions / scheduled TTL enforcement for the 4-minute auto-close rule.
3. **LiveKit / WebRTC / Agora Voice** — Replace `LocalVoiceChatRepository` with real multi-device room voice transport while keeping `LiveMicLevelMonitor` or SDK audio level callbacks for the speaking indicator.
4. **Remote Config / Play Compliance** — Add server-side moderation, report/block controls, real avatar upload (using `coil-compose`, already declared in Gradle), and release keystore signing.

---

## Documentation Index

| Guide | Contents |
| --- | --- |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Layered architecture, directory map, navigation graph, WebView/PiP lifecycle, Mermaid diagrams |
| [docs/DATABASE_AND_SECURITY.md](docs/DATABASE_AND_SECURITY.md) | Room v2 schema, indices, `MIGRATION_1_2`, backup/ProGuard rules, Hotstar/DRM compliance, v2.0 Firestore rules |
| [docs/FEATURES_AND_FLOWS.md](docs/FEATURES_AND_FLOWS.md) | Screen-by-screen user journeys, player toolbar controls, mic-left composer, 4-min auto-close & host transfer rules |
| [docs/SETUP_AND_RELEASE.md](docs/SETUP_AND_RELEASE.md) | Prerequisites, build/test commands, APK SHA-256 history, Drive backup note, v2.0 Firebase/Agora checklist |
| [CHANGELOG.md](CHANGELOG.md) | Version history across `v1.0.0`, `v1.0.1`, and `v1.0.2` |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Branching, code style, Room migration discipline, doc hygiene, test checklist |

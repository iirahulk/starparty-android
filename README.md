# StarParty — Watch Hotstar Together

**StarParty** (`com.starparty.app`) is a Rave-style Android Watch Party app built with **Kotlin + Jetpack Compose + Room** in a glossy **Hotstar Deep Navy & Electric Blue** cinema HD theme (Dark default + Light toggle).

## Features
- **Email OTP & Google Sign-In**: Create an account or sign in using any email address with a 6-digit verification code (demo OTP: `123456`) or native Google account picker (`AccountManager`).
- **Nickname + Unique `@handle` Identity**:
  - **Nickname**: Non-unique, editable anytime without cooldown.
  - **Unique `@handle`**: Unique index enforced in Room (`users.handle`), displayed directly underneath the nickname across the lobby, invites, profile, and chat messages, with a **15-day cooldown** between changes.
- **Lobby & Create Room (`+`)**:
  - Browse public Hotstar watch parties, filter by **All Watch Parties / My Rooms**, search by room/show/`@host`, and accept/decline pending room invites.
  - Top-right **`+`** button creates a **Public** or **Private** Hotstar / JioHotstar room.
- **Invite Friends by `@handle`**:
  - Inside any room, tap the top-right **PersonAdd** icon to search users live by `@handle` and send room invites.
- **Hotstar Watch Party Player & Sync**:
  - Every viewer signs into **their own legitimate Hotstar / JioHotstar account** directly inside the player (persistent cookies via `CookieManager`). No DRM bypass or credential scraping.
  - Always-mounted `BackgroundAwareWebView` (collapses to `0.dp` height so audio keeps playing while chatting), `WatchPartyMediaService` foreground service, automatic **16:9 PiP** on minimize, and full `onShowCustomView` landscape fullscreen.
  - **Sync Controls**: Play/Pause & Sync via JS bridge (`evaluateJavascript`) without reloading the WebView, plus an **Open in Hotstar** external fallback button.
- **Simultaneous Text Chat & Live Mic**:
  - **Mic toggle icon sits on the LEFT of the chat input line**.
  - Requests runtime `RECORD_AUDIO` permission and monitors real local microphone amplitude (`LiveMicLevelMonitor`) to animate the speaking ring while watching Hotstar.

## Architecture
- `core/ui/` — Glossy Navy & Electric Blue theme, `GlossyHeaderBar`, `GlossyCard`, `GlossyButton`, `UserIdentityLabel` (`@handle` under nickname), `GlossyAvatar`, `PrivacyPill`.
- `core/common/Validators.kt` — `HandleRules` (15-day cooldown), `HotstarUrlParser` (official host allowlist & sync estimation), `EmailValidator`, `TimeFormatter`.
- `data/local/` — Room v1 (`StarPartyDatabase`, `Entities`, `Daos`, `SeedData`).
- `domain/repository/` & `data/repository/` — Clean interfaces (`AuthRepository`, `VoiceChatRepository`, `StarPartyRepository`) ready to swap local demo adapters for Firebase Auth, Firestore real-time sync, and LiveKit/WebRTC/Agora audio.
- `service/WatchPartyServices.kt` — `WatchPartyMediaService`, `WatchPartySession`, `LiveMicLevelMonitor`.
- `ui/` — `AuthScreen`, `OnboardingHandleScreen`, `LobbyScreen`, `CreateRoomSheet`, `ProfileScreen`, `WatchRoomScreen`, `HotstarPlayerPanel`, `InviteByHandleSheet`, `StarPartyNavGraph`.

## Production & Platform Notes
1. **Hotstar DRM**: Users sign into their own official Hotstar/JioHotstar account. On devices where Widevine DRM or specific live streams block playback inside Android `WebView`, use the **Open in Hotstar** icon in the sync strip.
2. **Real Multi-Device Sync & Voice**: This build runs locally with Room persistence and real local mic amplitude monitoring. To connect multiple devices over the internet:
   - Replace `LocalAuthRepository` with **Firebase Auth** (Google Sign-In + Email Link/OTP).
   - Replace `LocalStarPartyRepository` room/message/invite streams with **Cloud Firestore / Realtime Database**.
   - Replace `LocalVoiceChatRepository` with **LiveKit / WebRTC / Agora** using `RECORD_AUDIO`.

## Build & Test
```bash
gradle testDebugUnitTest assembleDebug --no-daemon --offline
```
Output APK: `app/build/outputs/apk/debug/app-debug.apk`

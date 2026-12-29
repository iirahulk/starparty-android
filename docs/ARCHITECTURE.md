# StarParty Architecture

This document describes the architecture, module layout, navigation graph, and media/WebView lifecycle of **StarParty** (`com.starparty.app`, `v1.0.2`, `versionCode = 3`).

---

## 1. Layered Architecture

StarParty uses a single-module Android app structured in clean, backend-swappable layers following **MVVM + Repository Pattern**:

- **UI Layer (`ui/`)**: Stateless/reactive Jetpack Compose screens collecting `StateFlow` / `Flow` from `MainViewModel`.
- **ViewModel Layer (`ui/MainViewModel.kt`)**: Holds UI state (`AuthUiState`, `themeMode`, `isReady`, `nowMs`), exposes Room-backed reactive streams, runs a 1-second ticker loop to refresh countdown UI and invoke `closeExpiredEmptyRooms(now)`, and coordinates toast events.
- **Domain Layer (`domain/`)**: Pure Kotlin models (`AppUser`, `WatchRoom`, `RoomInvite`, `RoomMessage`, `VoiceParticipant`, `AppThemeMode`) and repository contracts (`AuthRepository`, `VoiceChatRepository`, `StarPartyRepository`).
- **Data Layer (`data/`)**: Local offline-first implementations (`LocalAuthRepository`, `LocalVoiceChatRepository`, `LocalStarPartyRepository`), Room v2 database (`StarPartyDatabase`), entities, DAOs, and initial demo seed data (`SeedData`).
- **Core Layer (`core/`)**:
  - `core/common/Validators.kt`: Pure business rules (`HandleRules`, `HotstarUrlParser`, `EmailValidator`, `TimeFormatter`, `RoomLifecycleRules`).
  - `core/ui/`: Glossy Hotstar Deep Navy & Electric Blue design tokens, theme (`StarPartyTheme`), typography, and shared components (`GlossyHeaderBar`, `GlossyCard`, `GlossyButton`, `UserIdentityLabel`, `GlossyAvatar`, `PrivacyPill`).
- **Service & Platform Layer (`service/`, `MainActivity.kt`)**: `WatchPartySession` in-memory state, `WatchPartyMediaService` (`mediaPlayback` foreground service), `LiveMicLevelMonitor` (`AudioRecord`), and automatic 16:9 Picture-in-Picture transition in `MainActivity.onUserLeaveHint()`.

```mermaid
flowchart TD
    subgraph UI["UI Layer (Jetpack Compose)"]
        Auth["AuthScreen & OnboardingHandleScreen"]
        Lobby["LobbyScreen & CreateRoomSheet"]
        Room["WatchRoomScreen & InviteByHandleSheet"]
        Player["HotstarPlayerPanel (BackgroundAwareWebView)"]
        Profile["ProfileScreen"]
    end

    VM["MainViewModel (StateFlow + 1s Auto-Close Ticker)"]

    subgraph Domain["Domain Layer"]
        Models["Models (AppUser, WatchRoom, RoomInvite, RoomMessage, VoiceParticipant)"]
        Repos["Interfaces (StarPartyRepository, AuthRepository, VoiceChatRepository)"]
    end

    subgraph Data["Data Layer (Local v1.0.2)"]
        LocalRepo["LocalStarPartyRepository"]
        LocalAuth["LocalAuthRepository (Demo OTP)"]
        LocalVoice["LocalVoiceChatRepository (No-op stub)"]
        RoomDB["StarPartyDatabase (Room v2 + MIGRATION_1_2)"]
    end

    subgraph Services["Android Platform & Services"]
        MediaSvc["WatchPartyMediaService (mediaPlayback)"]
        MicMon["LiveMicLevelMonitor (AudioRecord 16kHz)"]
        PiP["MainActivity (16:9 PiP & Edge-to-Edge)"]
    end

    subgraph Future["Planned v2.0 Cloud Adapters"]
        FBAuth["Firebase Auth"]
        FS["Cloud Firestore"]
        RTC["LiveKit / WebRTC / Agora"]
    end

    UI --> VM
    Player --> MediaSvc
    Room --> MicMon
    PiP --> UI
    VM --> Repos
    Repos -. "implemented by" .-> LocalRepo
    Repos -. "implemented by" .-> LocalAuth
    Repos -. "implemented by" .-> LocalVoice
    LocalRepo --> RoomDB
    LocalRepo -. "v2.0 swap" .-> FS
    LocalAuth -. "v2.0 swap" .-> FBAuth
    LocalVoice -. "v2.0 swap" .-> RTC
```

Dependency injection is performed manually in [`StarPartyApp.kt`](../app/src/main/java/com/starparty/app/StarPartyApp.kt), which initializes `StarPartyDatabase.getInstance(this)` and exposes `repository`, `authRepository`, and `voiceRepository` to `MainViewModel.Factory`.

---

## 2. Directory Map

```text
StarParty/
├── app/
│   ├── build.gradle.kts                     # SDK 24..35, v1.0.2 (versionCode 3), Compose, Room + KSP
│   ├── proguard-rules.pro                   # Keep Room DB, @Entity classes, domain models
│   ├── schemas/com.starparty.app.data.local.StarPartyDatabase/
│   │   ├── 1.json                           # Initial Room v1 schema
│   │   └── 2.json                           # Room v2 schema (host transfer + auto-close fields)
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml          # Permissions, PiP, cleartext=false, allowBackup=false
│       │   ├── res/
│       │   │   ├── values/strings.xml
│       │   │   ├── values/themes.xml
│       │   │   └── xml/data_extraction_rules.xml
│       │   └── java/com/starparty/app/
│       │       ├── StarPartyApp.kt          # Application container & repository wiring
│       │       ├── MainActivity.kt          # Edge-to-edge host, theme, 16:9 PiP handler
│       │       ├── core/
│       │       │   ├── common/Validators.kt # HandleRules, HotstarUrlParser, EmailValidator, RoomLifecycleRules
│       │       │   └── ui/                  # Color, Theme, Type, GlossyComponents
│       │       ├── domain/
│       │       │   ├── model/Models.kt      # Domain data classes & AppThemeMode
│       │       │   └── repository/Repositories.kt
│       │       ├── data/
│       │       │   ├── local/               # Entities, Daos, StarPartyDatabase, SeedData
│       │       │   └── repository/LocalRepositories.kt
│       │       ├── service/WatchPartyServices.kt # WatchPartySession, MediaService, LiveMicLevelMonitor
│       │       └── ui/
│       │           ├── MainViewModel.kt
│       │           ├── StarPartyNavGraph.kt
│       │           ├── auth/                # AuthScreen, OnboardingHandleScreen
│       │           ├── lobby/               # LobbyScreen, CreateRoomSheet
│       │           ├── profile/ProfileScreen.kt
│       │           └── room/                # WatchRoomScreen, HotstarPlayerPanel, InviteByHandleSheet
│       └── test/java/com/starparty/app/
│           ├── EmailValidatorTest.kt        # 1 unit test
│           ├── HandleRulesTest.kt           # 3 unit tests
│           ├── HotstarUrlParserTest.kt      # 4 unit tests
│           └── RoomLifecycleRulesTest.kt    # 2 unit tests
├── build.gradle.kts                         # AGP 8.5.2, Kotlin 1.9.24, KSP 1.9.24-1.0.20
├── gradle.properties                        # JVM args, AndroidX, nonTransitiveRClass
└── settings.gradle.kts                      # Google + Maven Central, rootProject.name = StarParty
```

---

## 3. Navigation Graph

Defined in [`StarPartyNavGraph.kt`](../app/src/main/java/com/starparty/app/ui/StarPartyNavGraph.kt). Before rendering the `NavHost`, the app shows a centered `CircularProgressIndicator` until `viewModel.isReady` becomes `true` (after `repository.ensureSeeded()` finishes).

Start destination logic:
1. `currentUser == null` → `auth`
2. `currentUser.handle.startsWith("pending_")` or `currentUser.nickname.isBlank()` → `onboarding`
3. Otherwise → `lobby`

```mermaid
flowchart LR
    Boot["App Launch (ensureSeeded)"] --> CheckUser{"currentUser?"}
    CheckUser -- "null" --> Auth["auth (AuthScreen)"]
    CheckUser -- "pending handle / blank nickname" --> Onboard["onboarding (OnboardingHandleScreen)"]
    CheckUser -- "complete profile" --> Lobby["lobby (LobbyScreen)"]

    Auth -- "onAuthenticated (incomplete)" --> Onboard
    Auth -- "onAuthenticated (complete)" --> Lobby
    Onboard -- "onCompleted (popUpTo inclusive)" --> Lobby

    Lobby -- "Profile icon" --> Profile["profile (ProfileScreen)"]
    Profile -- "Back" --> Lobby
    Profile -- "Sign Out (popUpTo 0)" --> Auth

    Lobby -- "Join / Resume / Create / Accept Invite" --> Room["room/{roomId} (WatchRoomScreen)"]
    Room -- "Back (leaveRoom) or Host Close" --> Lobby
```

---

## 4. WebView Desktop Mode, Sync & PiP Lifecycle

[`HotstarPlayerPanel.kt`](../app/src/main/java/com/starparty/app/ui/room/HotstarPlayerPanel.kt) owns an always-mounted `BackgroundAwareWebView` so audio continues seamlessly across collapse, chat typing, and Picture-in-Picture transitions.

### Key Architectural Decisions
- **Always-Mounted Tree**: Collapsing the player sets the container height to `0.dp` instead of disposing the `AndroidView`, preventing WebView teardown and audio interruption.
- **Visibility Spoofing for Playback Continuity**: `BackgroundAwareWebView.onWindowVisibilityChanged()` reports `View.VISIBLE` while `keepPlayingInBackground` is `true` so minimizing into PiP or background does not immediately halt Chromium media playback.
- **No Unnecessary Reloads**: `LaunchedEffect(room.hotstarUrl)` tracks `lastLoadedUrl` so Play/Pause or Sync updates never reload the page.
- **Non-Invasive JS Sync**: Play/Pause and Sync buttons inject small JavaScript snippets targeting `document.querySelector('video')` via `evaluateJavascript` to control playback and set `currentTime` without altering DRM streams.
- **Fullscreen Handling**: `onShowCustomView` attaches Hotstar's custom view directly to the Activity's `decorView`, hides system bars via `WindowInsetsControllerCompat`, and locks orientation to `SCREEN_ORIENTATION_SENSOR_LANDSCAPE`. The toolbar fullscreen button provides the same orientation/chrome toggle.
- **Automatic PiP**: When `MainActivity.onUserLeaveHint()` fires on API 26+ while `WatchPartySession.isActive && WatchPartySession.isPlaying`, the activity enters 16:9 PiP mode; `WatchRoomScreen` and `HotstarPlayerPanel` hide all chrome and control bars when `isInPipMode` is `true`.

```mermaid
sequenceDiagram
    actor User
    participant Panel as "HotstarPlayerPanel"
    participant WV as "BackgroundAwareWebView"
    participant Svc as "WatchPartyMediaService"
    participant Act as "MainActivity"

    User->>Panel: "Open WatchRoomScreen"
    Panel->>Svc: "start(showTitle, roomName)"
    Panel->>WV: "Configure Desktop UA + Cookies + Client Hints"
    WV->>WV: "loadUrl(url, Sec-CH-UA-Mobile: ?0)"
    WV-->>Panel: "onPageFinished -> inject DESKTOP_VIEWPORT_JS & DETECT_APP_WALL_JS"
    alt "App-download wall detected (first time)"
        Panel->>WV: "Auto-switch to DEFAULT_HOTSTAR_HOME"
    end
    WV->>Panel: "onPermissionRequest(RESOURCE_PROTECTED_MEDIA_ID)"
    Panel-->>WV: "grant (allowed host)"
    User->>Panel: "Tap Sync"
    Panel->>WV: "evaluateJavascript(video.currentTime = targetSec)"
    User->>Act: "Press Home (while playing)"
    Act->>Act: "onUserLeaveHint -> enterPictureInPictureMode(16:9)"
    Act-->>Panel: "isInPipMode = true (hide chrome & controls)"
    User->>Panel: "Leave Room (onDispose)"
    Panel->>Svc: "stop()"
    Panel->>WV: "stopLoading() & destroy()"
```

---

## 5. Room Lifecycle & Host Election State Machine

Implemented purely in [`RoomLifecycleRules`](../app/src/main/java/com/starparty/app/core/common/Validators.kt) and orchestrated by [`LocalStarPartyRepository`](../app/src/main/java/com/starparty/app/data/repository/LocalRepositories.kt) and the 1-second loop inside [`MainViewModel`](../app/src/main/java/com/starparty/app/ui/MainViewModel.kt).

```mermaid
stateDiagram-v2
    [*] --> Active: "createRoom() -> creator is Host (firstJoinedAtMs = now)"
    Active --> Active: "Member joins/leaves/sends message (re-elect Host if needed)"
    Active --> EmptyCountdown: "Last active member leaves (hostId = '', emptySinceMs = now)"
    EmptyCountdown --> Active: "Any user joins/rejoins/messages before 4m (timer canceled, elect Host)"
    EmptyCountdown --> Closed: "4 minutes elapsed (closeExpiredEmptyRooms)"
    Active --> Closed: "Current Host calls closeRoom()"
    Closed --> [*]: "isClosed = 1, members inactive, pending invites EXPIRED"
```

---

## 6. Local-to-Cloud Seam (v2.0 Readiness)

| Interface | v1.0.2 Local Implementation | v2.0 Planned Implementation |
| --- | --- | --- |
| `AuthRepository` | `LocalAuthRepository` (demo OTP `123456`) | Firebase Auth (Email Link/OTP + Google OAuth) |
| `StarPartyRepository` | `LocalStarPartyRepository` (Room v2 + `SeedData`) | Cloud Firestore real-time snapshots + transactions |
| `VoiceChatRepository` | `LocalVoiceChatRepository` (no-op stub) | LiveKit / WebRTC / Agora SDK |

For database schema details, security posture, and planned Firestore rules, see [DATABASE_AND_SECURITY.md](DATABASE_AND_SECURITY.md).

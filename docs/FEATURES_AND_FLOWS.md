# Features & Screen-by-Screen User Flows

Every screen, control, validation rule, and edge case below is verified directly against the StarParty `v1.0.2` source code.

---

## 1. Authentication (`AuthScreen`)

Source: [`AuthScreen.kt`](../app/src/main/java/com/starparty/app/ui/auth/AuthScreen.kt)

- **Visuals**: Deep Navy gradient screen with glossy StarParty play emblem, feature pills (`Synced Playback`, `Live Mic`, `@Handles`), and a glass card animating between email entry and OTP verification.
- **Email OTP Flow**:
  1. User enters an email address validated by `EmailValidator.isValid()` (`^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$`).
  2. Tapping **Send Verification Code** invokes `LocalAuthRepository.sendEmailVerificationCode()`. In v1.0.2 local mode, the demo 6-digit OTP is `123456` and shown in a hint banner.
  3. The code field accepts digits only, capped at 6 characters. **Verify & Continue** enables only when `codeInput.length == 6`.
  4. Users can tap **Change email** (resets step) or **Resend code**.
- **Google Sign-In Flow**:
  1. Tapping **Sign in with Google** launches `AccountManager.newChooseAccountIntent` filtered to `com.google`.
  2. Selected account email is parsed into a capitalized display name and saved via `signInWithGoogle()`.
  3. If no Google account chooser is available or launching fails, StarParty signs in with demo fallback `viewer.demo@gmail.com` (`Alex Streamer`).
  4. A **Quick Demo Google Sign-In** text button is also provided (`guest.demo@gmail.com` / `Demo Host`) for fast testing.
- **Routing After Sign-In**: Users with a blank nickname or `pending_*` handle route to `OnboardingHandleScreen`; returning users with completed profiles route directly to `LobbyScreen`.

---

## 2. Onboarding & Identity (`OnboardingHandleScreen` & `ProfileScreen`)

Sources: [`OnboardingHandleScreen.kt`](../app/src/main/java/com/starparty/app/ui/auth/OnboardingHandleScreen.kt), [`ProfileScreen.kt`](../app/src/main/java/com/starparty/app/ui/profile/ProfileScreen.kt)

### Identity Display Rule
Across the entire app — lobby host rows, invite cards, invite search sheet, chat bubbles, onboarding preview, and profile header — `UserIdentityLabel` renders the user's **Nickname** with their **unique `@handle` directly underneath it**.

### Validation & Cooldown Rules (`HandleRules`)
- **Nickname**: Required `>= 2` characters (trimmed), max 30 chars in UI input. **Not unique** and editable anytime with **no cooldown**.
- **Unique `@handle`**:
  - Normalized by trimming, stripping leading `@`, and lowercasing.
  - Format regex: `^[a-z0-9_]{3,20}$` (3–20 lowercase letters, digits, underscores).
  - Uniqueness checked via case-insensitive query (`UserDao.getUserByHandle`) plus SQLite unique index `index_users_handle`.
  - **15-day cooldown**: Saving a handle sets `handleLastChangedAtMs = now`. `HandleRules.COOLDOWN_DAYS = 15` (`1_296_000_000 ms`). `remainingCooldownDays()` rounds partial days **up** (`ceil`), e.g. 14d 12h elapsed shows `1 day(s) left`.

### `OnboardingHandleScreen`
- Live identity preview card updates as the user types nickname and `@handle`.
- Shows green check icon when handle format is valid and inline error otherwise.
- Explains the 15-day cooldown before saving.

### `ProfileScreen`
- Displays identity header card with avatar, `UserIdentityLabel`, verified email, and provider (`Google` or `Verified Email`).
- Separate **Nickname** card (`Save Nickname`, always unlocked) and **Unique `@handle`** card with status pill (`Ready to change` in green or `<N> day(s) left` in gold; input and button disabled during cooldown).
- **Cinema Dark Theme** switch toggling between Glossy Deep Navy (default) and Light Cinema theme.
- **Sign Out** button marks `isCurrentUser = false, isOnline = false`, clears `AuthUiState`, and resets back stack to `auth`.

---

## 3. Lobby & Create Room (`LobbyScreen` & `CreateRoomSheet`)

Sources: [`LobbyScreen.kt`](../app/src/main/java/com/starparty/app/ui/lobby/LobbyScreen.kt), [`CreateRoomSheet.kt`](../app/src/main/java/com/starparty/app/ui/lobby/CreateRoomSheet.kt)

### Header Controls
- App emblem + title + current user summary (`nickname • @handle`).
- Theme toggle icon (Dark/Light).
- Profile icon → `ProfileScreen`.
- Glossy circular **`+`** button (top-right) → opens `CreateRoomSheet`.

### Search, Filters & Invites
- **Search bar**: Case-insensitive match across `room.name`, `room.showTitle`, `room.hostNickname`, and `room.hostHandle`.
- **Filter Chips**:
  - `All Watch Parties`: Shows public rooms plus private rooms where the user is joined, current host, or original host.
  - `My Rooms`: Shows only rooms where the user is joined, current host, or original host.
- **Pending Room Invites**: Cards with **Decline** and **Join Room** buttons appear above the room list whenever pending invites exist. If an invited room has already closed, accepting displays `"That room has already been closed."`.
- **Seeded Demo Data** (`SeedData.kt`, inserted once when no other users exist):
  - 3 public rooms: *Friday Cricket Watch Night* (with 1 pending invite from `@arjun_cricket`), *Midnight Thriller Club* (pre-joined), and *Weekend Family Classics*.
  - 5 searchable users: `@arjun_cricket`, `@kavya_cinema`, `@kabir_nights`, `@ananya_binges`, `@rohit_sports`.

### Lobby Room Cards
- Displays `PrivacyPill` (`PUBLIC` cyan / `PRIVATE` purple).
- Displays either:
  - Gold countdown pill **`Closes in MM:SS`** (and gold card border) when `emptySinceMs != null`, ticking down live every second.
  - Red **`LIVE`** badge when occupied and `isPlaying == true`.
- Shows active viewer count and active mic count (green mic icon if `> 0`).
- Shows host identity with `@handle` beneath nickname and **Join** / **Resume** button.

### `CreateRoomSheet`
- **Privacy Selector**: Two toggle cards — **Public Room** (visible in lobby to all) and **Private Room** (invite by `@handle` only).
- **Room Name**: Required (`>= 2` chars, max 40).
- **Show / Movie Title**: Optional (max 50, defaults to `"Hotstar Watch Party"` / `"JioHotstar Watch Party"`).
- **Hotstar / JioHotstar Link**: Optional (blank defaults to `https://www.hotstar.com/in/home`). Validates against `hotstar.com`, `jiohotstar.com`, `jiocinema.com`, `disneyplus.com`.

---

## 4. Invite by `@handle` (`InviteByHandleSheet`)

Source: [`InviteByHandleSheet.kt`](../app/src/main/java/com/starparty/app/ui/room/InviteByHandleSheet.kt)

- Opened from the top-right glossy **PersonAdd** icon inside `WatchRoomScreen`.
- Search field prefixed with `@`, stripping spaces and querying `UserDao.searchUsersByHandle` live across both `handle` and `nickname` (excluding current user).
- Each result row displays online dot avatar, `UserIdentityLabel`, and **Invite** button (switches to disabled **Invited** state after sending).
- If no results match a valid handle format, shows a fallback **Try inviting `@<handle>`** button that reports `"No user found with @<handle>."` if unregistered.
- Sending an invite inserts a `PENDING` `room_invites` record and posts a chat announcement (`"📩 Invited <nickname> (@<handle>) to this Watch Party!"`). Closed rooms reject invites.

---

## 5. Watch Room, Hotstar Player & Live Mic (`WatchRoomScreen` & `HotstarPlayerPanel`)

Sources: [`WatchRoomScreen.kt`](../app/src/main/java/com/starparty/app/ui/room/WatchRoomScreen.kt), [`HotstarPlayerPanel.kt`](../app/src/main/java/com/starparty/app/ui/room/HotstarPlayerPanel.kt), [`WatchPartyServices.kt`](../app/src/main/java/com/starparty/app/service/WatchPartyServices.kt)

### Room Header Bar (hidden in Fullscreen & PiP)
- **Back arrow** (`leaveAndExit`): Calls `leaveRoom(roomId)` and pops back to Lobby. System back press triggers the same behavior (unless player is fullscreen, in which case back exits fullscreen first).
- **Room title + `PrivacyPill`**.
- **Subtitle**: `<memberCount> watching • <activeMicCount> mic • <hostText>` where `hostText` is `"You are Host"`, `"Host: @<handle>"`, or `"Waiting for Host"`.
- **Host-only Close Room (red power icon)**: Visible **only** when `room.hostId == currentUser?.id`. Opens a confirmation dialog explaining immediate closure vs stepping out with Back.
- **Link icon**: Opens `ChangeHotstarUrlDialog` to update room show title & Hotstar URL for the room.
- **PersonAdd icon** (top-right): Opens `InviteByHandleSheet`.

### Hotstar Player Controls (`HotstarPlayerPanel`)
The control strip is horizontally scrollable and hidden when in system PiP mode:

| Control | Icon / Label | Behavior |
| --- | --- | --- |
| Live Timer Pill | Red/gray dot + `MM:SS` | Shows extrapolated synced position (`estimateSyncedPosition`) |
| Play / Pause | `PlayArrow` / `Pause` | Runs JS `video.play()` / `video.pause()` without reloading WebView and updates room state |
| Sync | `Sync` button | Computes target synced position and runs JS `video.currentTime = <targetSec>` |
| Home | `Home` | Loads `https://www.hotstar.com/in/home` with Desktop headers |
| Desktop Mode | `DesktopWindows` | Toggles Desktop Chrome 131 UA + `Sec-CH-UA-Mobile: ?0` headers (green when ON; ON by default) |
| Hotstar Login | `AccountCircle` | Loads `https://www.hotstar.com/in/mypage` so users sign into their own account |
| Reload | `Refresh` | Calls `webView.reload()` |
| Tall Browse Mode | `UnfoldMore` | Toggles player height between `16:9` aspect ratio and `380.dp` (hidden in fullscreen) |
| Open in Hotstar | `OpenInNew` | Explicitly launches external `Intent.ACTION_VIEW` for DRM fallback |
| Fullscreen | `Fullscreen` / `FullscreenExit` | Switches to `SENSOR_LANDSCAPE` and hides system bars |
| Collapse | `ExpandLess` | Shrinks player box to `0.dp` (audio stays live!) and shows mini-bar with Play/Pause & Expand |

- **Collapsed Mini-Bar**: Shows active dot (green if playing), show title + timer, Play/Pause icon, and Expand icon.
- **App-Wall Protection**: When `desktopMode` is ON, `onPageFinished` injects `DESKTOP_VIEWPORT_JS` and runs `DETECT_APP_WALL_JS`. On the first detection per room, it auto-switches to Desktop Home and displays a status pill.
- **Pinch-to-Zoom**: Enabled (`setSupportZoom(true)`, `builtInZoomControls = true`, `displayZoomControls = false`).
- **PiP & Foreground Service**: `WatchPartyMediaService` runs as a low-priority ongoing silent notification (`starparty_playback`, ID `3101`) so audio stays alive when minimized. Pressing Home while playing enters **16:9 PiP**.

### Live Voice Strip & Chat Composer (Mic Button on the LEFT)
- **Voice Participants Strip**: Horizontal scrollable pills above chat showing active room members (`@handle`), pulsing green ring when speaking (`localLevel > 0.08f` for current user).
- **Chat Stream**: `LazyColumn` auto-scrolling to the newest message. Every bubble displays the sender's avatar (for others), `UserIdentityLabel` (`nickname` + `@handle` underneath), optional gold `HOST` badge, message text, and formatted timestamp (`h:mm a`).
- **Composer Bar**:
  - When unmuted, displays a green status strip: `"Mic LIVE — speaking while watching Hotstar (multi-device audio needs WebRTC/LiveKit backend)"`.
  - **Mic button on the LEFT**: Requests `RECORD_AUDIO` runtime permission on first tap; when unmuted, runs `LiveMicLevelMonitor` (`16 kHz` mono PCM peak amplitude sampled every `90 ms`) and smoothly scales the button (`1.0x` to `1.22x`).
  - **Message Input**: Rounded text field (`"Chat while speaking..."` when mic live, else `"Message the watch party..."`).
  - **Send Button** (right): Sends message via `sendRoomMessage()`, which also ensures the sender is active and cancels any empty-room countdown.

---

## 6. v1.0.2 Room Lifecycle Rules (4-Min Auto-Close & Host Transfer/Reclaim)

Implemented in [`RoomLifecycleRules`](../app/src/main/java/com/starparty/app/core/common/Validators.kt) and [`LocalStarPartyRepository`](../app/src/main/java/com/starparty/app/data/repository/LocalRepositories.kt):

1. **Uniform Host Priority (Same Rule for Every User)**:
   - `originalHostId` (room creator) has rank `0` whenever active in the room.
   - All other active members have rank `1`, ordered by earliest `firstJoinedAtMs` ascending (deterministic tie-break by `userId`).
   - Leaving a room sets `isActive = false` and `isMicOn = false` while **preserving `firstJoinedAtMs`**.
2. **Dynamic Transfer & Reclaim Example**:
   - Users join in order: `A` (creator, `t=1s`), `B` (`t=2s`), `C` (`t=3s`), `D` (`t=4s`).
   - `A` leaves → `B` automatically becomes Host (`"👑 Host left — ... is now Host."`).
   - `B` leaves → `C` becomes Host.
   - `B` rejoins before `A` → `B` **reclaims Host** ahead of `C` and `D` (`"👑 ... rejoined and regained Host!"`).
   - `A` rejoins → `A` **reclaims Host** ahead of everyone.
   - Everyone leaves (`activeMembers` empty) → `hostId` clears to `''` (`"Waiting for Host"`), and `D` joining first becomes Host; if `C` rejoins afterwards, `C` reclaims Host ahead of `D`.
3. **4-Minute Empty-Room Auto-Close**:
   - When the last active member leaves, `emptySinceMs` is set to `nowMs` and a chat notice announces: `"Everyone left. This room will auto-close in 4 minutes unless someone joins."`
   - Deadline = `emptySinceMs + 240_000 ms` (4 full minutes). At `3m 59s`, `shouldAutoClose()` is still `false` (`00:01` remaining). At `>= 4m 00s`, `shouldAutoClose()` returns `true` (`00:00`).
   - Lobby cards display the live gold countdown badge **`Closes in MM:SS`**.
   - Joining, rejoining, or sending a message clears `emptySinceMs` immediately and cancels the timer.
   - `MainViewModel` ticks every 1 second and calls `closeExpiredEmptyRooms(now)`; expired empty rooms are marked `isClosed = 1`, hidden from the lobby, and all their `PENDING` invites are marked `EXPIRED`.
4. **Host-Only Manual Close**:
   - Only the **current active Host** (`room.hostId == currentUser.id`) can manually close a room. Non-hosts receive no Close Room icon, and repository calls fail with `"Only the current host can close this room."`.
   - Closing writes `"Room was closed by the host."`, marks all members inactive, expires pending invites, and sets `isClosed = 1`.

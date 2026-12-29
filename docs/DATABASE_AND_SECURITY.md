# Database Schema & Security

This guide documents StarParty's **Room v2** database schema, explicit migration strategy, Android platform security posture, Hotstar/DRM compliance model, and planned **v2.0 Cloud Firestore Security Rules**.

---

## 1. Room Database v2 (`starparty.db`)

- **Database Class**: [`StarPartyDatabase`](../app/src/main/java/com/starparty/app/data/local/StarPartyDatabase.kt)
- **Version**: `2` (`exportSchema = true`)
- **Identity Hash (v1)**: `3e02c10f84b5e4421b99dccf84b5daab` ([`1.json`](../app/schemas/com.starparty.app.data.local.StarPartyDatabase/1.json))
- **Identity Hash (v2)**: `48b204766d4421ed596b624fd5e953ab` ([`2.json`](../app/schemas/com.starparty.app.data.local.StarPartyDatabase/2.json))
- **Destructive Fallback**: **Disabled** — upgrades use explicit `MIGRATION_1_2` only.

### Entity Relationship Overview

```mermaid
erDiagram
    users ||--o{ room_members : "participates"
    watch_rooms ||--o{ room_members : "has"
    watch_rooms ||--o{ room_messages : "contains"
    watch_rooms ||--o{ room_invites : "targets"
    users ||--o{ room_invites : "inviteeUserId"
```

> Note: Logical relationships are enforced by DAO queries and repository transactions in Room v2; SQLite foreign-key constraints are not declared in `@Entity(foreignKeys = ...)` so local seeding and soft-closing rooms never cascade-delete chat history.

### Table Definitions

#### `users`
- **Primary Key**: `id` (`TEXT`)
- **Indices**:
  - `index_users_handle` — **UNIQUE** on `(handle)`

| Column | Type | Nullable | Notes |
| --- | --- | --- | --- |
| `id` | `TEXT` | No | `"me"` for local current user; seeded demo IDs (`u_arjun`, `u_kavya`, `u_kabir`, `u_ananya`, `u_rohit`) |
| `email` | `TEXT` | No | Lowercased trimmed email address |
| `authProvider` | `TEXT` | No | `"EMAIL"` or `"GOOGLE"` |
| `isEmailVerified` | `INTEGER` | No | Boolean (`0`/`1`) |
| `nickname` | `TEXT` | No | Non-unique display name (editable anytime) |
| `handle` | `TEXT` | No | Unique lowercase handle without `@` (`pending_*` before onboarding completes) |
| `handleLastChangedAtMs` | `INTEGER` | Yes | Epoch ms used to enforce the 15-day cooldown (`HandleRules.COOLDOWN_DAYS = 15`) |
| `accentHex` | `INTEGER` | No | ARGB avatar gradient accent color |
| `isOnline` | `INTEGER` | No | Boolean (`0`/`1`) |
| `isCurrentUser` | `INTEGER` | No | Boolean (`0`/`1`) marking the active local session |

#### `watch_rooms`
- **Primary Key**: `id` (`TEXT`)
- **Indices**:
  - `index_watch_rooms_isPrivate` on `(isPrivate)`
  - `index_watch_rooms_createdAtMs` on `(createdAtMs)`

| Column | Type | Nullable | Added in | Notes |
| --- | --- | --- | --- | --- |
| `id` | `TEXT` | No | v1 | e.g. `r_<8-hex>` or seeded ID |
| `name` | `TEXT` | No | v1 | Room display name |
| `hotstarUrl` | `TEXT` | No | v1 | Normalized URL restricted to allowed Hotstar domains |
| `showTitle` | `TEXT` | No | v1 | Show or movie label |
| `isPrivate` | `INTEGER` | No | v1 | `1` = invite-only private room, `0` = public |
| `hostId` | `TEXT` | No | v1 | Current active Host ID (`''` when empty or closed) |
| `hostNickname` | `TEXT` | No | v1 | Cached display name (`"Waiting for Host"` / `"Closed"` states) |
| `hostHandle` | `TEXT` | No | v1 | Cached handle (`"open"` / `"closed"` states) |
| `isPlaying` | `INTEGER` | No | v1 | Shared play/pause state |
| `playbackPositionSeconds` | `INTEGER` | No | v1 | Last synced playback position |
| `playbackUpdatedAtMs` | `INTEGER` | No | v1 | Timestamp used to extrapolate live position |
| `createdAtMs` | `INTEGER` | No | v1 | Room creation epoch ms |
| `isJoined` | `INTEGER` | No | v1 | Whether the local user is currently joined |
| `originalHostId` | `TEXT` | No | **v2** | Creator ID — always highest host election priority if present |
| `emptySinceMs` | `INTEGER` | Yes | **v2** | Epoch ms when last active user left (`NULL` while occupied or closed) |
| `isClosed` | `INTEGER` | No | **v2** | `1` once manually closed by host or auto-closed after 4 minutes |

#### `room_members`
- **Primary Key**: Composite `(roomId, userId)`
- **Indices**:
  - `index_room_members_roomId` on `(roomId)`
  - `index_room_members_userId` on `(userId)`

| Column | Type | Nullable | Added in | Notes |
| --- | --- | --- | --- | --- |
| `roomId` | `TEXT` | No | v1 | Parent room ID |
| `userId` | `TEXT` | No | v1 | Member user ID |
| `isMicOn` | `INTEGER` | No | v1 | Mic state (`0` when inactive/left) |
| `joinedAtMs` | `INTEGER` | No | v1 | Most recent join/activity timestamp |
| `isActive` | `INTEGER` | No | **v2** | `1` while inside room, `0` after leaving (row preserved for host reclaim) |
| `firstJoinedAtMs` | `INTEGER` | No | **v2** | Original join timestamp preserved across leave/rejoin for host priority |

#### `room_invites`
- **Primary Key**: `id` (`TEXT`)
- **Indices**:
  - `index_room_invites_inviteeUserId` on `(inviteeUserId)`
  - `index_room_invites_roomId` on `(roomId)`

| Column | Type | Nullable | Notes |
| --- | --- | --- | --- |
| `id` | `TEXT` | No | e.g. `inv_<8-hex>` |
| `roomId` | `TEXT` | No | Target room ID |
| `roomName` | `TEXT` | No | Cached room name |
| `inviterNickname` | `TEXT` | No | Inviter display name |
| `inviterHandle` | `TEXT` | No | Inviter unique handle |
| `inviteeUserId` | `TEXT` | No | Recipient user ID |
| `status` | `TEXT` | No | `"PENDING"`, `"ACCEPTED"`, `"DECLINED"`, or `"EXPIRED"` (when room closes) |
| `createdAtMs` | `INTEGER` | No | Invite timestamp |

#### `room_messages`
- **Primary Key**: `id` (`TEXT`)
- **Indices**:
  - `index_room_messages_roomId` on `(roomId)`
  - `index_room_messages_timestampMs` on `(timestampMs)`

| Column | Type | Nullable | Notes |
| --- | --- | --- | --- |
| `id` | `TEXT` | No | e.g. `sm_<uuid>` |
| `roomId` | `TEXT` | No | Parent room ID |
| `senderId` | `TEXT` | No | Sender user ID |
| `senderNickname` | `TEXT` | No | Snapshot of sender nickname at send time |
| `senderHandle` | `TEXT` | No | Snapshot of sender `@handle` at send time |
| `senderAccentHex` | `INTEGER` | No | Avatar accent color |
| `isHost` | `INTEGER` | No | Whether sender was active Host when message was posted |
| `text` | `TEXT` | No | Message content (also used for system host/auto-close announcements) |
| `timestampMs` | `INTEGER` | No | Message epoch ms |

---

## 2. Explicit Migrations (`MIGRATION_1_2`)

Defined in [`StarPartyDatabase.kt`](../app/src/main/java/com/starparty/app/data/local/StarPartyDatabase.kt):

```sql
ALTER TABLE watch_rooms ADD COLUMN originalHostId TEXT NOT NULL DEFAULT '';
UPDATE watch_rooms SET originalHostId = hostId WHERE originalHostId = '';
ALTER TABLE watch_rooms ADD COLUMN emptySinceMs INTEGER;
ALTER TABLE watch_rooms ADD COLUMN isClosed INTEGER NOT NULL DEFAULT 0;

ALTER TABLE room_members ADD COLUMN isActive INTEGER NOT NULL DEFAULT 1;
ALTER TABLE room_members ADD COLUMN firstJoinedAtMs INTEGER NOT NULL DEFAULT 0;
UPDATE room_members SET firstJoinedAtMs = joinedAtMs WHERE firstJoinedAtMs = 0;
```

Backfilling `originalHostId` from `hostId` and `firstJoinedAtMs` from `joinedAtMs` guarantees existing v1 rooms and memberships upgrade seamlessly into v1.0.2 host-transfer and reclaim semantics with zero data loss.

---

## 3. Android Security & Backup Posture

### Manifest Hardening ([`AndroidManifest.xml`](../app/src/main/AndroidManifest.xml))
- `android:allowBackup="false"` and `android:fullBackupContent="false"` prevent unencrypted ADB or legacy cloud backup extraction of the local database and WebView cookies.
- `android:dataExtractionRules="@xml/data_extraction_rules"` explicitly excludes `database` and `sharedpref` domains from cloud backup on Android 12+ ([`data_extraction_rules.xml`](../app/src/main/res/xml/data_extraction_rules.xml)).
- `android:usesCleartextTraffic="false"` blocks plain HTTP traffic app-wide.
- `WatchPartyMediaService` is declared `android:exported="false"` with `foregroundServiceType="mediaPlayback"`.

### Declared Permissions
| Permission | Purpose |
| --- | --- |
| `INTERNET` | Hotstar WebView streaming & (future) cloud sync |
| `RECORD_AUDIO` | Runtime-requested only when user taps Mic on the chat composer |
| `MODIFY_AUDIO_SETTINGS` | Audio focus / voice communication setup |
| `FOREGROUND_SERVICE` | Keep Watch Party playback alive when minimized |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Required foreground service type on API 34+ |
| `POST_NOTIFICATIONS` | Foreground media service notification on API 33+ |

### ProGuard / R8 ([`proguard-rules.pro`](../app/proguard-rules.pro))
Release builds enable `isMinifyEnabled = true` and `isShrinkResources = true` with keep rules preserving:
- `androidx.room.RoomDatabase` subclasses
- `@androidx.room.Entity` classes
- `com.starparty.app.domain.model.**`
- `-dontwarn androidx.room.paging.**`

### WebView & Hotstar / DRM Compliance
- **Own-Account Playback Only**: Every viewer signs into their own legitimate Hotstar / JioHotstar account inside the embedded WebView using standard `CookieManager` persistence (`setAcceptCookie(true)`, `setAcceptThirdPartyCookies(true)`). StarParty **does not** scrape credentials, proxy streams, share accounts, or bypass DRM.
- **No Mixed Content / No Multi-Window Popups**: `MIXED_CONTENT_NEVER_ALLOW` and `setSupportMultipleWindows(false)` are enforced.
- **Host Allowlist**:
  - Room URLs (`HotstarUrlParser.isAllowedHotstarHost`): `hotstar.com`, `jiohotstar.com`, `jiocinema.com`, `disneyplus.com` (and subdomains). Disallowed URLs fall back to `https://www.hotstar.com/in/home`.
  - WebView navigation allowlist (`isAllowedInWebView`): Hotstar allowlist plus `google.com`, `googleapis.com`, `gstatic.com`, `hotstar-cdn.net`, `akamaized.net`, and `jio.com` (for OAuth login and CDN assets). Other HTTP(S) links open in the external system browser.
- **App-Store & Deep-Link Redirect Suppression**: `HotstarUrlParser.isMobileAppRedirect()` blocks `intent:`, `market:`, `hotstar:`, `jiohotstar:`, `jiocinema:`, `disneyplus:` schemes and URLs containing `play.google.com/store`, `app.link`, `onelink.me`, or `/download` so users stay inside the watch party web player unless they explicitly tap **Open in Hotstar app**.
- **Desktop Mode Widevine EME (`RESOURCE_PROTECTED_MEDIA_ID`)**: In `WebChromeClient.onPermissionRequest`, StarParty grants *only* `PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID` (required by Widevine EME for legitimate paid Hotstar streams) when the request origin is allowed; all other WebView permission requests (camera, mic, geolocation, etc.) are explicitly denied.
  - *Hardening note for v2.0*: Currently `originHost.isEmpty() || isAllowedInWebView(originHost)` allows empty-host EME requests on WebView implementations that omit `request.origin.host`. Validate against real device WebView logs before tightening.

---

## 4. Planned v2.0 Security Rules & Privacy Requirements

Because v1.0.2 runs locally with Room and demo OTP (`123456`), moving to production multi-device sync requires:

1. **Firestore Collections**: `users/{uid}`, `handles/{handle}` (atomic uniqueness reservation), `rooms/{roomId}`, `rooms/{roomId}/members/{uid}`, `rooms/{roomId}/messages/{msgId}`, `invites/{inviteId}`.
2. **Minimum Firestore Security Rules**:
   - **Authenticated reads/writes only** (`request.auth != null`).
   - **Profile & `@handle` cooldown**: Users may write only their own `users/{uid}` document; changing `handle` must run in a transaction/Cloud Function claiming `handles/{newHandle}`, releasing `handles/{oldHandle}`, and verifying `request.time >= resource.data.handleLastChangedAt + duration.value(15, 'd')`.
   - **Room visibility**: Public rooms (`isPrivate == false`) readable by signed-in users; private rooms (`isPrivate == true`) readable only by active/invited members or `originalHostId`.
   - **Host-only close**: Closing a room (`isClosed == true`) allowed only when `request.auth.uid == resource.data.hostId` (or via trusted server-side scheduled/TTL function for the 4-minute empty-room rule).
   - **Messages & Invites**: Sender ID must match `request.auth.uid`; closed rooms (`isClosed == true`) reject new messages and invites; invite updates restricted to `inviteeUserId`.
3. **Auth & Secret Hygiene**:
   - Remove the hardcoded demo OTP (`123456`) and demo Google fallback in production builds.
   - Store `google-services.json`, release keystores (`*.jks`), `keystore.properties`, and Agora/LiveKit API tokens **outside Git** (all excluded in `.gitignore`).
   - Generate short-lived voice channel tokens from a backend function — never embed provider App Certificates in the Android client.
4. **Known Code Gaps to Fix in v2.0**:
   - Replace hardcoded `"me"` user ID calls in `MainViewModel` (`joinRoom`, `leaveRoom`, `closeRoom`, `setMicState`) and `LocalStarPartyRepository` with the authenticated user ID.
   - Exclude local-only `isCurrentUser` flag when mapping to Firestore user documents and mask/hide user email addresses from other users' room queries.
   - Add `device-transfer` rules in `data_extraction_rules.xml` alongside `cloud-backup` if device-to-device migration should also exclude `starparty.db`.

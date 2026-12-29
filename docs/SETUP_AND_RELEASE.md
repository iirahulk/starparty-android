# Setup, Build, Testing & Release Guide

This guide covers building and testing **StarParty** (`com.starparty.app`, `v1.0.2`, `versionCode = 3`), verifying APK integrity, managing private release builds, and preparing the project for **v2.0** cloud services.

---

## 1. Verified Prerequisites

| Tool | Verified Version / Setting |
| --- | --- |
| JDK | Java 17 bytecode target (`sourceCompatibility`/`targetCompatibility = VERSION_17`, verified building with OpenJDK `21.0.13.0.3`) |
| Gradle | `8.8` (system `gradle` CLI — no `gradlew` wrapper checked in) |
| Android Gradle Plugin | `8.5.2` |
| Kotlin / KSP | `1.9.24` / `1.9.24-1.0.20` |
| Android SDK | `compileSdk = 35`, `targetSdk = 35`, `minSdk = 24` |
| Compose BOM / Compiler | `2024.09.00` / `1.5.14` |
| Room | `2.6.1` (`exportSchema = true` → `app/schemas/`) |

### Local Properties
Create `local.properties` at the repository root (gitignored — **never commit**):
```properties
sdk.dir=/absolute/path/to/Android/Sdk
```

---

## 2. Build & Unit Test Commands

Run unit tests and assemble the debug APK offline (matching the verified build environment):

```bash
gradle testDebugUnitTest assembleDebug --no-daemon --offline
```

For a clean online build on a fresh machine (to fetch Maven dependencies):

```bash
gradle testDebugUnitTest assembleDebug --no-daemon
```

### Build Outputs
- **Debug APK**: `app/build/outputs/apk/debug/app-debug.apk`
- **Unit Test XML Reports**: `app/build/test-results/testDebugUnitTest/`

### Verified Unit Test Results (`v1.0.2`)
Last verified run (`2026-12-28T22:42:57`): **10 / 10 tests passing**, 0 skipped, 0 failures, 0 errors:

| Test Class | Tests | Covered Logic |
| --- | --- | --- |
| [`EmailValidatorTest`](../app/src/test/java/com/starparty/app/EmailValidatorTest.kt) | 1 | Email format acceptance & rejection |
| [`HandleRulesTest`](../app/src/test/java/com/starparty/app/HandleRulesTest.kt) | 3 | Normalization, regex bounds, 15-day cooldown math |
| [`HotstarUrlParserTest`](../app/src/test/java/com/starparty/app/HotstarUrlParserTest.kt) | 4 | Domain allowlist, normalization, duration/sync math, app-redirect blocking |
| [`RoomLifecycleRulesTest`](../app/src/test/java/com/starparty/app/RoomLifecycleRulesTest.kt) | 2 | 4-minute auto-close boundary, uniform host transfer & reclaim |

---

## 3. APK Integrity & Private Release Archive

**Never commit `*.apk`, `*.aab`, or `/releases/` to Git** (all excluded in `.gitignore`). Local APKs are archived privately (for example, in Google Drive) and verified with SHA-256:

```bash
sha256sum app/build/outputs/apk/debug/app-debug.apk
```

### Verified Local Debug APK History
| Version | `versionCode` | Filename (archived privately, not in Git) | Size | SHA-256 |
| --- | --- | --- | --- | --- |
| `v1.0.0` | `1` | `StarParty-v1.0.0-debug.apk` | 18M | `232452eaf16607b6d943ca72b45f9a7c3321315ff4da8346aa486c909965c3e3` |
| `v1.0.1` | `2` | `StarParty-v1.0.1-hotstar-desktop-fix.apk` | 18M | `070c7df10b70903d06b41a526fd22bf9c0d9033eaab2164ae7564644382b72f6` |
| `v1.0.2` | `3` | `StarParty-v1.0.2-host-transfer-autoclose.apk` | 18M | `abe527ede1d9a87d5971282ec7d4e9524324dc421bdb0a896a86f04bb1d2fb11` |

---

## 4. Release Build & Signing Notes

[`app/build.gradle.kts`](../app/build.gradle.kts) enables R8 shrinking for `release`:
- `isMinifyEnabled = true`
- `isShrinkResources = true`
- Uses `proguard-android-optimize.txt` + [`app/proguard-rules.pro`](../app/proguard-rules.pro)

No `signingConfigs` block is checked in yet. Before publishing a signed APK or Play Store AAB:
1. Generate an upload keystore outside the repository (`*.jks` / `*.keystore` are gitignored).
2. Store credentials in a gitignored `keystore.properties` file or CI environment variables:
   - `STORE_FILE`
   - `STORE_PASSWORD`
   - `KEY_ALIAS`
   - `KEY_PASSWORD`
3. Wire `signingConfigs.create("release")` in `app/build.gradle.kts` reading from `keystore.properties` or `System.getenv(...)`.
4. Build and test a release bundle: `gradle bundleRelease --no-daemon` (verify Room entities, serialization, and WebView JS bridge under R8).

---

## 5. v2.0 Firebase & LiveKit / Agora Setup Checklist

When upgrading StarParty from offline-first Room `v1.0.2` to real multi-device sync & voice (`v2.0`):

- [ ] **Firebase Project**: Create a Firebase project and register Android app package `com.starparty.app`.
- [ ] **Debug & Release SHA-1 / SHA-256**: Obtain fingerprints using `keytool -list -v -keystore <keystore>` (or `gradle signingReport`) and add them to Firebase Console for Google Sign-In OAuth.
- [ ] **`google-services.json`**: Place under `app/google-services.json` locally only (already ignored by `.gitignore`) or inject via CI secret.
- [ ] **Gradle Plugins & Dependencies**: Add Google Services plugin, Firebase BOM (Auth, Firestore, optional App Check / Crashlytics), and Credential Manager / Google Sign-In.
- [ ] **Firestore Indexes & Security Rules**: Deploy rules enforcing unique `@handle` reservation, 15-day cooldown, private room membership checks, host-only closing, and server-side 4-minute auto-close (see [DATABASE_AND_SECURITY.md](DATABASE_AND_SECURITY.md#4-planned-v20-security-rules--privacy-requirements)).
- [ ] **Voice SDK (LiveKit / WebRTC / Agora)**:
  - Add chosen SDK dependency and implement `VoiceChatRepository`.
  - Keep App Certificates / API secrets **strictly on a backend token server**. Pass short-lived room tokens to the Android client.
  - Ensure ProGuard keep rules are added for the chosen WebRTC/voice SDK.
- [ ] **Verify `.gitignore` Before Committing**: Confirm these stay ignored:
  - `local.properties`
  - `google-services.json`
  - `*.jks`, `*.keystore`, `keystore.properties`
  - `.env`, `.env.*`
  - `*.apk`, `*.aab`, `/releases/`
  - `/build`, `/app/build`, `.gradle`
- [ ] **Remove Local Demo Stubs**: Gate or remove demo OTP `123456`, demo Google fallback sign-in, and hardcoded `"me"` user IDs in production builds.

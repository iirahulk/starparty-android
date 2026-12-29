# Contributing to StarParty

Thanks for contributing to **StarParty** (`com.starparty.app`). Follow these guidelines to keep the codebase clean, safe, and ready for the v2.0 cloud migration.

---

## 1. Branching Workflow

- `main` holds verified, building snapshots (currently `v1.0.2`).
- Branch from `main` using conventional prefixes:
  - `feat/<short-name>` — new features or v2.0 cloud adapters
  - `fix/<short-name>` — bug fixes
  - `docs/<short-name>` — documentation-only updates
  - `refactor/<short-name>` — non-functional cleanup
- Use [Conventional Commits](https://www.conventionalcommits.org/) for commit messages (e.g., `feat: wire Firebase Auth email verification`, `docs: update Firestore rules guide`).
- Never force-push to `main`.

---

## 2. Coding Standards

- **Kotlin Style**: Official Kotlin code style (`kotlin.code.style=official` in `gradle.properties`).
- **Identity Rule**: Whenever displaying a user anywhere in the UI, always render the user's non-unique Nickname with their unique `@handle` directly underneath using `UserIdentityLabel`.
- **Architecture Boundaries**:
  - Keep pure validation and lifecycle math in `core/common/Validators.kt` so it remains unit-testable without Android framework dependencies.
  - Code UI/ViewModel interactions against `domain/repository` interfaces (`AuthRepository`, `StarPartyRepository`, `VoiceChatRepository`) so local Room stubs remain swappable with Firebase / LiveKit / Agora.
- **Hotstar & DRM Compliance**: Never add credential scraping, account sharing, proxy streaming, or DRM-bypass code. Always keep `HotstarUrlParser` domain allowlisting and `isMobileAppRedirect` protection intact.
- **Mic Placement**: Keep the microphone toggle positioned on the **LEFT** side of the chat composer row inside `WatchRoomScreen`.

---

## 3. Room Database & Explicit Migration Rule

`StarPartyDatabase` sets `exportSchema = true` and **never** uses `fallbackToDestructiveMigration()`.

Whenever modifying any `@Entity`:
1. Increment `version` in `@Database(...)` inside [`StarPartyDatabase.kt`](app/src/main/java/com/starparty/app/data/local/StarPartyDatabase.kt).
2. Add an explicit `Migration(old, new)` object (following the pattern of `MIGRATION_1_2`) and register it via `.addMigrations(...)`.
3. Rebuild to let KSP export the new schema JSON under `app/schemas/com.starparty.app.data.local.StarPartyDatabase/` and **commit the exported JSON file**.
4. Document the table/column change and migration SQL in [docs/DATABASE_AND_SECURITY.md](docs/DATABASE_AND_SECURITY.md).

---

## 4. Security & Git Hygiene

Never commit secrets or build artifacts. Confirm `.gitignore` excludes:
- `local.properties`
- `google-services.json`
- `*.jks`, `*.keystore`, `keystore.properties`
- `.env`, `.env.*`
- `*.apk`, `*.aab`, `/releases/`
- `/build`, `/app/build`, `.gradle`

---

## 5. Documentation & Test Checklist

Before opening a PR or pushing to `main`:

- [ ] Run unit tests and debug assembly:
  ```bash
  gradle testDebugUnitTest assembleDebug --no-daemon --offline
  ```
- [ ] Add or update JUnit tests under `app/src/test/java/com/starparty/app/` for any change to `Validators.kt`, `HandleRules`, `HotstarUrlParser`, or `RoomLifecycleRules`.
- [ ] Update affected docs (`README.md`, `docs/*.md`, `CHANGELOG.md`) when adding screens, changing Room schemas, or modifying release steps.
- [ ] Verify all relative Markdown links resolve to real files in the repository.
- [ ] Verify `git status` contains no binaries, secrets, or unrelated build files.

# AI Agent Development Guide

## Environment

- This is a single-module native Android app (Kotlin + Jetpack Compose,
  Gradle Kotlin DSL). There is no Node/Python/Ruby/Docker stack — don't
  reach for `bun`, `uv`, `bundle`, or `docker compose` here. The repo was
  generated from the 508.dev devkit, which is web-oriented; the stack packs
  were deleted (see `DECISIONS.md` → "Native Android, Not A Web/Service
  Stack").
- Building, testing, and running the app requires the Android SDK. Prefer
  `./gradlew <task>` over invoking tools directly. `./gradlew tasks` and
  `./gradlew testDebugUnitTest` don't need an emulator; `installDebug` and
  instrumented tests do.
- The Gradle daemon is pinned to Java 25 (`gradle/gradle-daemon-jvm.properties`).
  If the system JDK differs, use Android Studio's bundled JBR:
  `JAVA_HOME=/opt/android-studio/jbr ./gradlew <task>`.
- If `ANDROID_HOME`/`ANDROID_SDK_ROOT` isn't set and Android Studio isn't
  installed, say so rather than guessing at a build result — see
  `docs/development.md` for setup.
- Treat `keystore.properties` (gitignored, see `keystore.properties.example`)
  as a secret. Never print its contents or commit a real one. The same goes for
  any `SOUNDBOARD_KEYSTORE_*` or `FDROID_*` environment variable — those are how
  CI passes the same key in.

## Repository Shape

- `AGENTS.md`: this file — canonical agent operating instructions.
- `MANIFEST.md`: devkit file inventory this repo was generated from; useful
  if pulling in another devkit convention pack later (e.g. a backend).
- `DECISIONS.md`: this project's architecture decisions and why.
- `SPEC.md`: the MVP product spec. Delete it once the MVP ships — after that,
  work moves to tickets.
- `app/`: the single Gradle module. All app code lives here.
- `docs/`: contributor-facing documentation.
- `extras/github/`: optional GitHub hygiene (CODEOWNERS, gitleaks, dependency review).
- `scripts/`: Gradle wrappers, quality gates, release synchronization,
  regression tests and optional F-Droid publication tooling.
- `fastlane/metadata/android/`: canonical store listing metadata, release
  notes, graphics and screenshots. English (`en-US`) and German (`de-DE`)
  listings are maintained here.
- `fdroid/`: configuration and metadata for optional self-hosted F-Droid
  publication, plus f-droid.org submission metadata. Historical files
  inherited from the upstream project may require adaptation before use.
  See `docs/deployment.md` for the current distribution procedure.
- `version.txt`, `CHANGELOG.md`, `.release-please-manifest.json`:
  release metadata managed by Release Please.
- `release-please-config.json`: maintained Release Please configuration.
- `.context/`: gitignored workspace-local scratch for agents.

## Code Map

Four layers, each with one job:

- `data/` — `Sound`, `SoundLibrary` (pure, testable list operations),
  `SoundLibrarySerializer`, `SoundRepository` (DataStore + SAF permissions).
- `audio/` — `SoundboardEngine` (one ExoPlayer per sound, the mixer),
  `AudioFocusHolder` (one focus request for the whole app), `PlaybackService`
  (foreground lifetime + notification), `PlaybackStatus`,
  `PlaybackActivityState` (derived foreground-service requirements).
- `ui/` — `SoundboardViewModel`, `SoundboardScreen`, `components/SoundRow`,
  `components/ReorderableSoundList` (rearrange mode's drag-to-reorder list —
  a separate row from `SoundRow`, not a shared one; see `DECISIONS.md`),
  `components/VolumeDial`, `components/RenameDialog`, `components/AppScaffold` (drawer),
  `components/DrawerScaffold` (shared top bar), `navigation/`, `about/`,
  `theme/`.
- `SoundboardApp` — the composition root; owns the engine and repository.

## Audio Rules

These are the constraints most likely to be violated by a plausible-looking
change. Read `DECISIONS.md` before working in `audio/`.

- **`SoundboardEngine` is main-thread-only.** ExoPlayer instances may only be
  touched from the thread that built them. Don't move engine calls onto a
  background dispatcher.
- **Audio focus is held centrally by `AudioFocusHolder`**, and every player is
  built with `handleAudioFocus = false`. Don't let individual players manage
  focus — N players requesting focus fight each other.
- **The engine lives in `SoundboardApp`, not in `PlaybackService`.** The
  service observes `PlaybackActivityState`, manages its own foreground
  lifetime and notification, and requests engine cleanup on task removal
  or the notification's Stop All action. Don't move player ownership into
  it or add a binder.
- **Publish playback activity after complete synchronous transitions.**
  Use `withPlaybackTransition` for mutations affecting playing sounds,
  pending folder loads or automatic resumption after audio focus loss.
  Never hold a transition open across a suspension point.
- **Use `stopAllImmediately()` for reusable playback cleanup.** It cancels
  pending playback work, releases players and audio focus, and preserves
  persisted configuration. `releaseAll()` additionally cancels the engine's
  coroutine scope and permanently disables the Application-owned engine.
- **Do not stop playback on ordinary Activity backgrounding or recreation.**
  Explicit exit and task removal stop playback. Activity destruction with
  `isFinishing` provides supplementary best-effort cleanup.
- **The service manages its own termination.** Do not call `stopService()`
  from the UI. Pending foreground-service starts must be allowed to
  complete foreground promotion before regular state-driven termination.
  Use `stopSelfResult(latestStartId)` for regular termination.
- **Task removal is an explicit exception to start-ID-based termination.**
  In `onTaskRemoved()`, perform engine cleanup, remove the foreground
  notification and call `stopSelf()` without a start ID. Android may
  allocate an internal start ID without delivering it to
  `onStartCommand()`. Do not unify this path with regular state-driven
  termination; see `DECISIONS.md` for the rationale.
- **Don't reach for `MediaSessionService`.** A `MediaSession` is 1:1 with a
  single `Player`; this app mixes N.
- **Do not copy files into app storage when adding sounds normally.**
  The app references user files by persisted SAF URI on purpose.
  Explicit ZIP import and restore are exceptions: audio files may be
  extracted into internal app storage or a user-selected destination
  folder, according to the user's import choice.

## Storage and Backup Rules

- **Keep Android system backup disabled.** Soundboard NG uses explicit,
  user-controlled offline ZIP and JSON export and import instead.
- Keep `android:allowBackup="false"` in the application manifest and
  retain complete storage-domain exclusions in `backup_rules.xml`
  and `data_extraction_rules.xml` as defense in depth.
- Do not selectively re-enable Android cloud backup or device-to-device
  transfer for settings, audio files, recovery files or other app data.
- Preserve local application data across normal app updates.
  Disabling system backup must not introduce data deletion or migration.
- Keep explicit ZIP and JSON export and import, local configuration
  recovery and persisted SAF access independent of Android system backup.
- Treat installation-specific state, including future update
  acknowledgements, as local state that must not be restored through
  Android system backup.
- Do not add workarounds for proprietary manufacturer transfer tools.
  See `DECISIONS.md` for the backup policy and its limitations.

## Text Encoding and Line Endings

- Use UTF-8 without BOM and LF line endings for text files by default.
- Respect `.gitattributes` and `.editorconfig` as the repository-wide
  encoding and line-ending conventions.
- Preserve CRLF line endings in `gradlew.bat` and do not modify binary
  files through text-processing operations.
- When reading or writing files programmatically, use explicit UTF-8
  encoding. On Windows, also ensure correct UTF-8 decoding of native
  command output when using it as file content.
- Do not change local or global Git configuration to work around
  repository line-ending rules.
- Avoid repository-wide renormalization and unrelated formatting
  changes unless explicitly required and agreed upon.
- Use `git diff --check` and, when needed, `git ls-files --eol`
  to verify changes.

## Editing Rules

- Read target files, callers, and existing tests before editing.
- Keep edits surgical. Do not reformat unrelated files.
- Add or update tests (`app/src/test/`) when behavior changes.
- Update `docs/` when changing developer workflows or dependency pins.
- Update `gradle/libs.versions.toml` version comments/context when bumping a
  dependency deliberately; don't bump opportunistically outside of Renovate.
  Android lint's "newer version available" warnings are expected.
- Keep dependencies AndroidX/Kotlin-stdlib class — see `DECISIONS.md` →
  "GPL-3, Targeting F-Droid" before adding anything that isn't itself free
  software (no Google Play Services, no Firebase, no closed-source SDKs).
- No dependency injection framework is in use by design (see `DECISIONS.md`).
  Don't introduce Hilt/Koin without discussing it first.
- **Adding or removing a dependency means editing `DEPENDENCIES` in
  `ui/about/LicensesScreen.kt`.** That list is hand-maintained because the
  Play-services OSS-licences plugin isn't free software. A stale list is an
  F-Droid compliance problem, not a cosmetic one.
- About-page copy lives in `res/values/strings.xml` under `about_*`, not in
  `AboutScreen.kt`. Several values are still marked `TODO`.
- Prefer matching the sibling app `emotion-tracker` on shared conventions;
  where this repo diverges, `DECISIONS.md` says why.

## Release Rules

Release metadata, version synchronization and CI validation are automated.
Signing, physical device acceptance and distribution remain controlled
manual operations. See `docs/deployment.md` for the release procedure.

Observe the following release and store metadata rules:

- **Never hand-edit release version metadata during normal development.**
  Release Please updates `version.txt`, `CHANGELOG.md` and
  `.release-please-manifest.json`. The release synchronization workflow
  uses `scripts/sync-version.sh` to derive `versionCode`, `versionName`
  and English Fastlane release notes. CI fails on version drift.
- **Keep the version literals literal.** `versionCode = 1000` and
  `versionName = "0.1.0"` must stay plain values on their own lines in
  `app/build.gradle.kts`. F-Droid's update bot regex-parses them out of that
  file; an expression silently ends automatic F-Droid releases.
- **Store listing metadata belongs in `fastlane/metadata/android/`.**
  Maintain English (`en-US`) and German (`de-DE`) descriptions, graphics
  and screenshots there. Use UTF-8 without BOM and LF for text files.
  Reference store screenshots directly from the README; keep additional
  documentation images under `docs/screenshots/`.
- Transfer store listing updates manually to Play Console and synchronize
  any final approved changes back into the repository. Do not duplicate
  listing descriptions in the F-Droid metadata YAML.
- Release automation generates English release notes only. See
  `docs/deployment.md` for the metadata structure and publication rules.

Commit subjects are Conventional Commits and drive the version — see
`CONTRIBUTING.md`. Google Play production publication is established but
remains a controlled manual operation. Do not add publishing targets,
upload releases or promote releases between Play tracks without explicit
maintainer authorization.

## Validation

Before calling work complete, run the narrowest relevant checks:

```bash
./gradlew ktlintCheck
./gradlew testDebugUnitTest
```

For broader changes, or before opening a PR:

```bash
./gradlew check
```

`./gradlew check` runs lint, unit tests, and ktlint together. It does not
require an emulator. `./gradlew assembleDebug` additionally confirms the app
packages; `installDebug` and instrumented tests need a connected device or
emulator.

**A green build proves nothing about sound.** Unit tests cover pure logic
only — library mutations, persistence, and the dial's angle→percent maths.
Playback, looping, mixing, per-sound volume, audio focus, and the foreground
service are only verifiable on a device. When you change `audio/`, either run
the manual checks in `docs/development.md` → "Testing Audio Behavior" or say
plainly that you didn't.

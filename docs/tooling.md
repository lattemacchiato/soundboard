# Tooling

Single stack: Kotlin + Jetpack Compose + Gradle (Kotlin DSL), Android-only.
See `DECISIONS.md` for why (Compose over Views, Media3 over MediaPlayer,
DataStore over Room, no DI framework).

## Pinned Versions

Verified 2026-12-11 against `gradle/libs.versions.toml`,
`gradle/wrapper/gradle-wrapper.properties`,
`gradle/gradle-daemon-jvm.properties`, and `app/build.gradle.kts`.
The verification date is not a dependency upgrade date.

| Component             | Version    | Notes                                                         |
|-----------------------|------------|---------------------------------------------------------------|
| Android Gradle Plugin | 9.4.1      | Built-in Kotlin support; see below.                           |
| Gradle (wrapper)      | 9.6.0      | `gradle/wrapper/gradle-wrapper.properties`, SHA-256 verified. |
| Kotlin                | 2.3.20     | Version catalog pin for Compose and serialization plugins.    |
| Compose BOM           | 2026.08.00 | Aligns Compose artifact versions covered by the BOM.          |
| AndroidX Core KTX     | 1.19.0     |                                                               |
| AndroidX DocumentFile | 1.1.0      |                                                               |
| Activity Compose      | 1.13.0     |                                                               |
| Navigation Compose    | 2.9.8      | Classic (not Nav3).                                           |
| Media3 (ExoPlayer)    | 1.11.0     | One player per sound; see `DECISIONS.md`.                     |
| DataStore             | 1.2.1      | Stores the sound library as a single JSON document.           |
| Lifecycle             | 2.11.0     | Includes `lifecycle-runtime-compose`.                         |
| kotlinx.serialization | 1.11.0     | Codec for the persisted `SoundLibrary`.                       |
| kotlinx.coroutines    | 1.11.0     |                                                               |
| ktlint Gradle plugin  | 14.2.0     | `org.jlleitschuh.gradle.ktlint`.                              |
| JUnit                 | 4.13.2     | JVM unit tests.                                               |
| Gradle daemon JVM     | 25         | `gradle/gradle-daemon-jvm.properties`.                        |
| compileSdk            | 37         | Android 17.                                                   |
| targetSdk             | 36         | Review API 37 behavior changes before bumping.                |
| minSdk                | 26         | Android 8.0; notification channels and `AudioFocusRequest`.   |

No KSP and no Room here, unlike the sibling app — see `DECISIONS.md` →
"DataStore Over Room".

Bump versions deliberately: Renovate opens PRs against
`gradle/libs.versions.toml` on a 7-day cooldown (`renovate.json`), which is
the expected update path. Don't hand-edit versions opportunistically outside
of that unless fixing something broken. Android lint will report newer
AGP/Kotlin/Gradle releases as warnings; those warnings are expected and are
not a reason to bump outside the Renovate flow.

**AGP 9+ has built-in Kotlin support.** Do not apply
`org.jetbrains.kotlin.android` (`kotlin-android`) in `app/build.gradle.kts`
or the root `build.gradle.kts` — AGP 9.0+ compiles Kotlin itself and applying
that plugin alongside it is a hard build error, not a warning. The
`org.jetbrains.kotlin.plugin.compose` and
`org.jetbrains.kotlin.plugin.serialization` sub-plugins are still applied
separately as normal — built-in Kotlin only subsumes the base Kotlin-Android
plugin. JVM target now comes from `android.compileOptions.targetCompatibility`
directly; there's no separate `kotlin { compilerOptions { jvmTarget ... } }`
block to set. See <https://developer.android.com/build/migrate-to-built-in-kotlin>.

## Required Checks

```bash
./gradlew ktlintCheck
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
```

These are the Gradle checks. The complete local quality gate also runs
both release script regression suites and verifies derived version files:

```bash
bash scripts/check-all.sh
```

CI runs the corresponding checks and requires symbolic-link coverage.
Validate changed GitHub Actions workflows locally with `actionlint`.
For Windows commands and strict Linux tests, see
[development-workstations.md](development-workstations.md).

## Release Automation Tools

Release automation uses Bash, Git, GitHub CLI (`gh`), `jq`, and standard
Unix utilities including `iconv` and `dd`. On Windows use Git Bash.
`actionlint` is a local workflow validation tool, not a CI dependency.
Installation and verification instructions are maintained in
[development-workstations.md](development-workstations.md).

External GitHub Actions are pinned to full commit SHAs in the workflow
files. See [github-workflows.md](github-workflows.md) and
[supply-chain.md](supply-chain.md) for the workflow and security policies.

## IDE

Android Studio is the expected IDE — it bundles a matching JDK, the Android
SDK, platform-tools, and an emulator. Let it manage its own embedded JDK
(**Settings → Build Tools → Gradle**) rather than pointing it at a system
`java`. The Gradle daemon's JVM is pinned to Java 25 in
`gradle/gradle-daemon-jvm.properties`; Android Studio's bundled JBR matches,
so from the CLI the reliable invocation on a machine whose system JDK differs
is:

```bash
JAVA_HOME=/path/to/android-studio/jbr ./gradlew <task>
```

## Dependency Safety

- Renovate: `minimumReleaseAge: "7 days"` (`renovate.json`). Renovate
  natively understands Gradle version catalogs — no extra config needed for
  it to open PRs against `gradle/libs.versions.toml`.
- Gradle wrapper integrity is verified via `distributionSha256Sum` in
  `gradle/wrapper/gradle-wrapper.properties`. Update both together when
  bumping the wrapper version.
- CI builds against the committed wrapper only (no floating Gradle version).

## Free-Software Constraint (F-Droid)

Every dependency this app ships must itself be free software — F-Droid builds
from source and requires the whole app, transitively, to qualify. In practice:
stick to AndroidX and Kotlin-stdlib-class libraries. No Google Play Services,
no Firebase, no closed-source SDKs. `androidx.media3` is Apache-2.0 and
qualifies. Compose's dynamic color API (`dynamicLightColorScheme`/
`dynamicDarkColorScheme`, used in `ui/theme/Theme.kt`) is fine — it's a pure
AndroidX/Compose API with no Play Services dependency, despite the "Material
You" branding.

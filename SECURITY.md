# Security Policy

## Reporting Vulnerabilities

Do not open public issues for vulnerabilities or leaked secrets.

Report security concerns confidentially to the Soundboard NG maintainer
using GitHub Private Vulnerability Reporting:

https://github.com/lattemacchiato/soundboard/security/advisories/new

Include the affected application version, relevant Android version,
steps to reproduce, and potential impact where possible.
Do not include unnecessary personal information or sensitive audio files.

## Data Handling

Soundboard NG stores its soundboard configuration locally using DataStore
and JSON. This includes soundboards, sound names, audio URI references,
playback settings and application preferences.

Audio files selected through the Android file picker are referenced rather
than copied or modified.

Explicit ZIP backup and restore operations can copy audio data into a
user-selected backup file and restore audio into internal app storage or
a selected local storage folder. JSON configuration backups contain audio
references but not the audio data itself.

The app requests no `INTERNET` permission and makes no network calls.
It has no backend, sends no telemetry and does not transmit user data
over the network. User-initiated exports and Android system backup
are separate from the app's own network behaviour.

Read access to picked files comes from the Storage Access Framework: the app
holds persistable URI permissions for selected files and folders.
Permissions are retained while any soundboard still references the URI
and released when the last reference is removed.

The app does not request broad storage permissions
(`READ_EXTERNAL_STORAGE`/`READ_MEDIA_AUDIO`). Access is limited to the
files and folders explicitly selected by the user.

The board is excluded from Android cloud backup and device transfer, because
those URI grants are only valid on the install that took them.

## Secret Handling

- The only local secret is release-signing key material. Keep it in
  `keystore.properties` (gitignored; see `keystore.properties.example`) and
  a keystore file, never committed.
- Never commit a real `keystore.properties`, `.jks`/`.keystore` file, or
  signing passwords.

## Dependency Policy

- Renovate opens dependency PRs on a 7-day `minimumReleaseAge` cooldown (see
  `renovate.json`), covering Gradle dependencies via
  `gradle/libs.versions.toml`.
- CI builds and tests against the committed Gradle wrapper
  (`gradle/wrapper/gradle-wrapper.properties`), pinned with a `distributionSha256Sum`.
- Keep dependencies free-software (AndroidX/Kotlin-stdlib class) per
  `DECISIONS.md` → "GPL-3, Targeting F-Droid" — this is a licensing
  requirement for F-Droid distribution, not just a preference.

## GitHub Actions

Workflows use least-privilege permissions, pinned action SHAs, and
`persist-credentials: false` where practical. `extras/github/gitleaks.yml.example`
and `extras/github/dependency-review.yml.example` are opt-in if the project
wants CI secret scanning or dependency graph reporting.

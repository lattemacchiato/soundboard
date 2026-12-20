# Development

No host services, no Docker Compose infra, no ports to coordinate — this is
a single Android app with local storage. The whole "dev loop" is
Gradle/Android Studio.

## First-Time Setup

1. Install **Android Studio** (current stable channel). It bundles a
   matching JDK, the Android SDK, platform-tools, and an emulator. Run it
   once so its first-run wizard installs the SDK.
2. Open this repository's root directory in Android Studio — it finds
   `settings.gradle.kts` and syncs automatically.
3. If you'd rather not install Android Studio: install the Android
   command-line tools + SDK platform 37 + build-tools 36 yourself, set
   `ANDROID_HOME`, then `./gradlew` works standalone. This is the harder
   path for a first Android project; Android Studio is recommended instead.
4. To sign local release builds, copy `keystore.properties.example` to
   `keystore.properties` and configure the existing release keystore.
   Generate a new key only for a first publication, never for an update.
   Debug builds do not need release signing credentials. See
   [development-workstations.md](development-workstations.md) and
   [secrets.md](secrets.md).

The Gradle daemon runs on Java 25 (`gradle/gradle-daemon-jvm.properties`).
If your system JDK is a different major version, point `JAVA_HOME` at
Android Studio's bundled JBR for CLI builds:

```bash
export JAVA_HOME=/opt/android-studio/jbr   # path varies by install
```

## Commands

```bash
./gradlew tasks                 # sanity-check the build loads
./gradlew ktlintCheck           # lint/format check
./gradlew ktlintFormat          # apply formatting fixes
./gradlew testDebugUnitTest     # JVM unit tests, no emulator needed
./gradlew lintDebug             # Android lint
./gradlew assembleDebug         # build the debug APK
./gradlew installDebug          # build + install to a connected device/emulator
./gradlew check assembleDebug   # Gradle portion of the quality gate
```

`scripts/lint.sh` and `scripts/test.sh` provide focused checks.
Run the full quality gate before each commit, merge or release:

```bash
bash scripts/check-all.sh
```

On Windows, from PowerShell:

```powershell
$gitBash = 'C:\Program Files\Git\bin\bash.exe'
& $gitBash scripts/check-all.sh
if ($LASTEXITCODE -ne 0) { throw 'Quality gate failed.' }
```

The gate runs both release script regression suites, verifies derived
version files, runs Gradle `check`, and builds the debug APK.
Validate changed workflows separately with `actionlint`.
See [development-workstations.md](development-workstations.md) for tool
installation, Git synchronization and platform-specific test requirements.

### Release scripts

Run the following commands in Bash (Git Bash on Windows):

```bash
bash scripts/test-sync-version.sh
bash scripts/test-sync-release-pr.sh
bash scripts/sync-version.sh --check
bash scripts/sync-version.sh --print
```

The regression tests use temporary fixtures. On Ubuntu and in CI, run
`bash scripts/test-sync-version.sh --require-symlinks` to require all
symbolic-link tests. Windows may explicitly skip those tests if symbolic
links cannot be created.

`sync-version.sh` without arguments writes derived release files;
`--check` verifies them without writing. Use `--expect-version VERSION`
when an independently known release version must be checked.
`sync-release-pr.sh` validates release PR metadata for the automation;
it is not a routine local development command.
See [github-workflows.md](github-workflows.md) for the automated release
workflow and [deployment.md](deployment.md) for release operations.

## Running The App

From Android Studio: pick a device/emulator in the toolbar and hit Run. From
the CLI, with a device connected or emulator running:

```bash
./gradlew installDebug
adb shell am start -n de.lattemacchiato.soundboardng.debug/de.lattemacchiato.soundboardng.MainActivity
```

(Debug builds get a `.debug` application-id suffix — see `app/build.gradle.kts`
— so debug and a real release build can be installed side by side.)

## Testing Audio Behavior

The unit tests cover pure logic only. The parts that matter most to this app
need a real device or emulator with audio, and are checked by hand:

- **Fresh installation defaults** — with no restored application data,
  verify that looping and simultaneous playback are disabled.
- **Update compatibility** — verify that updating an existing installation
  preserves configured playback settings and existing sound tiles.
- **Simultaneous playback enabled** — enable simultaneous playback and
  looping for three sounds; all three should be audible and loop correctly.
- **Simultaneous playback disabled** — start a second sound while another
  sound is playing; the previously playing sound should stop.
- **Segment preview** — opening the segment dialog must not interrupt
  playback. Starting a preview stops currently playing sounds only when
  simultaneous playback is disabled.
- **Independent volume** — change one sound's percentage while others play;
  only that sound's level should move. Then change the device's media volume;
  all sounds should move together, keeping their relative balance.
- **Background playback** — start a sound, press Home, lock the screen. Audio
  continues and the notification shows the count. "Stop all" silences
  everything and the notification disappears.
- **Audio focus** — start a sound, then play something in another app. Ours
  should duck or pause, and recover when the other app stops.
- **Missing file** — add a sound from removable storage or a synced folder,
  then delete/move the file and press play. The row should show "File
  unavailable" rather than failing silently. Restoring the file and pressing
  play again should recover.

`adb logcat` is the tool of choice for the service lifecycle; filter with
`adb logcat | grep -i soundboard`.

### Playback Lifecycle Regression Tests

Run these tests after changes to playback cleanup, foreground service
lifetime, Activity lifecycle, audio focus or explicit app exit.

For release acceptance of lifecycle changes, use both the Android 8.1
test tablet (Samsung SM-T580, API 27) and a current Android device.

#### Test preparation

Prepare a dedicated test soundboard containing:

- A sufficiently long one-shot audio file.
- A looping audio file.
- A sound with non-zero fade-in and fade-out durations.
- A folder containing multiple audio files.
- A sufficiently large folder to exercise asynchronous loading.
- A file with a configured playback segment.
- Multiple sounds suitable for simultaneous playback.

Enable playback notifications where supported. Record the device,
Android version, application version and tested commit.

Use test data rather than modifying a production soundboard.

#### A. Android task removal

| ID    | Action                                                       | Expected result                                               |
|-------|--------------------------------------------------------------|---------------------------------------------------------------|
| LC-01 | Remove the app from Recents during one-shot playback.        | Playback stops immediately; notification disappears.          |
| LC-02 | Remove the app from Recents during looping playback.         | Looping stops immediately; notification disappears.           |
| LC-03 | Remove the app from Recents during folder playback.          | Playback stops; no subsequent folder item starts.             |
| LC-04 | Remove the app from Recents while a folder is loading.       | Loading is cancelled; no delayed playback starts.             |
| LC-05 | Remove the app from Recents with multiple sounds playing.    | All sounds stop immediately; notification disappears.         |
| LC-06 | Remove the app from Recents during fade-in or fade-out.      | Playback stops immediately without waiting for the fade.      |
| LC-07 | Manually pause all sounds, then remove the app from Recents. | No sound resumes automatically; verify state after reopening. |

Manually paused sounds alone do not retain the foreground service.
Cleanup in LC-07 therefore depends on best-effort Activity lifecycle
callbacks when the service has already stopped. Android does not
guarantee delivery of these callbacks in every task-removal scenario.

Record any retained paused state separately from unintended audible
playback.

#### B. Explicit exit

| ID    | Action                                                   | Expected result                                                  |
|-------|----------------------------------------------------------|------------------------------------------------------------------|
| LC-08 | Select Exit without active or paused playback.           | No confirmation; app task is removed from Recents.               |
| LC-09 | Select Exit while sounds are playing.                    | Confirmation dialog appears; playback continues for now.         |
| LC-10 | Cancel the exit confirmation.                            | App remains open; playback and settings remain unchanged.        |
| LC-11 | Confirm exit while sounds are playing.                   | All playback stops immediately; task and notification disappear. |
| LC-12 | Select Exit with paused sounds or a pending folder load. | Confirmation appears; confirmed exit clears pending playback.    |
| LC-13 | Use system Back from the soundboard.                     | Same confirmation and cleanup behaviour as explicit Exit.        |

#### C. Stop All

| ID    | Action                                                        | Expected result                                               |
|-------|---------------------------------------------------------------|---------------------------------------------------------------|
| LC-14 | Select Stop All on the soundboard with mixed playback states. | Playing and paused sounds stop; pending loads are cancelled.  |
| LC-15 | Select Stop All in the playback notification.                 | Same cleanup as soundboard Stop All; notification disappears. |

Verify that Stop All does not merely pause playback. Previously paused
sounds must not retain their playback positions after explicit cleanup.

#### D. Ordinary background playback

| ID    | Action                                                     | Expected result                                             |
|-------|------------------------------------------------------------|-------------------------------------------------------------|
| LC-16 | Start playback, press Home and switch to another app.      | Regular playback continues; notification remains available. |
| LC-17 | Turn off the screen during playback.                       | Regular playback continues.                                 |
| LC-18 | Recreate the Activity, for example by rotating the device. | Playback continues without interruption or duplicate audio. |

Use an app that does not request competing audio focus for LC-16.

#### E. Audio focus

| ID    | Action                                                   | Expected result                                                        |
|-------|----------------------------------------------------------|------------------------------------------------------------------------|
| LC-19 | Cause transient audio focus loss, then restore focus.    | Playback pauses and resumes as appropriate; service remains available. |
| LC-20 | Remove the app from Recents during transient focus loss. | No sound resumes when audio focus becomes available again.             |

Use an audio focus test application or another reproducible mechanism
that actually produces transient focus loss rather than permanent loss
or ducking.

Also verify that explicit exit and both Stop All actions prevent
automatic resumption after transient focus loss.

##### AudioFocusTest utility

AudioFocusTest is a small standalone Android application created
for reproducible manual audio focus regression tests.

| Parameter       | Value                              |
|-----------------|------------------------------------|
| Project         | AudioFocusTest                     |
| Windows path    | `C:\dev\AudioFocusTest`             |
| Package         | `de.lattemacchiato.audiofocustest`  |
| Minimum SDK     | 26                                 |
| Target SDK      | 37                                 |
| Implementation  | Kotlin, Android Views              |

The utility does not play audio. It uses `AudioManager` and
`AudioFocusRequest` with media audio attributes to request and
release audio focus explicitly.

It provides three actions:

- **Request transient audio focus**:
  requests `AUDIOFOCUS_GAIN_TRANSIENT`.
- **Release audio focus**:
  abandons the current audio focus request.
- **Request ducking focus**:
  requests `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`.

The application displays whether the focus request was granted.
It retains the request when backgrounded and releases it when
explicitly requested or when its Activity is destroyed.

###### Build and installation

Build the utility from its own project directory:

~~~powershell
Set-Location C:\dev\AudioFocusTest
.\gradlew.bat :app:assembleDebug
~~~

Install and launch it on the selected test device.
The following commands can also be run from the Soundboard NG
project directory:

~~~powershell
adb devices -l

# Set $device to the selected device serial number.
$apk = "C:\dev\AudioFocusTest\app\build\outputs\apk\debug\app-debug.apk"

adb -s $device install -r --user 0 $apk

adb -s $device shell am start --user 0 -n "de.lattemacchiato.audiofocustest/.MainActivity"
~~~

These commands assume that Android user 0 is the intended test user.
Check the active Android user before installing on another device.

###### Transient audio focus loss (LC-19)

1. Start a looping sound in Soundboard NG.
2. Switch to AudioFocusTest.
3. Select **Request transient audio focus**.
4. Verify that `Transient focus GRANTED` is displayed.
5. Verify that Soundboard NG pauses playback and retains its
   foreground service and notification.
6. Verify that the notification indicates temporarily paused playback.
7. Select **Release audio focus**.
8. Verify that playback resumes automatically, including when
   AudioFocusTest remains in the foreground.

###### Cleanup during transient focus loss (LC-20)

Repeat the transient focus request for each cleanup action:

- Remove Soundboard NG from Recents.
- Confirm explicit Exit.
- Select Stop All in Soundboard NG.
- Select Stop All in the playback notification.

After each action, release audio focus in AudioFocusTest.

Verify that the notification disappears, no playback resumes
automatically, and a subsequent manual playback start works.

###### Ducking regression test

1. Start a looping sound in Soundboard NG.
2. Switch to AudioFocusTest.
3. Select **Request ducking focus**.
4. Verify that `Ducking focus GRANTED` is displayed.
5. Verify that playback continues at reduced volume.
6. Select **Release audio focus**.
7. Verify that the original playback volume is restored.

Android may perform ducking automatically. Audible volume
reduction alone does not prove that the application received
a ducking callback.

###### Android platform considerations

On Android 15 (API 35) and later, applications targeting API 35
or later can request audio focus only when they are the top app
or are running an eligible foreground service.

Keep AudioFocusTest in the foreground when requesting focus
and always verify the displayed request result.

A failed focus request is not a valid simulation of transient
audio focus loss or ducking.

###### Maintenance and availability

AudioFocusTest is maintained separately from Soundboard NG.
It is not a Soundboard NG dependency, release artifact or
component of the production application.

The utility is currently available as a local Windows project.
It is not included in the Soundboard NG repository or its CI
pipeline.

The utility supports manual regression testing but does not
replace deterministic instrumented lifecycle tests.

#### F. Segment preview

| ID    | Action                                                      | Expected result                                  |
|-------|-------------------------------------------------------------|--------------------------------------------------|
| LC-21 | Start a segment preview, then background or remove the app. | Preview stops and does not resume automatically. |

Repeat using Home, screen locking and removal from Recents.
With simultaneous playback enabled, verify that ordinary soundboard
playback continues during Home and screen locking, but stops on task
removal.

#### G. Engine reuse and configuration

| ID    | Action                                                   | Expected result                                                         |
|-------|----------------------------------------------------------|-------------------------------------------------------------------------|
| LC-22 | Reopen the app after exit or task removal; start sounds. | File, folder, loop, segment and fade playback work normally.            |
| LC-23 | Compare configuration before and after playback cleanup. | Boards, audio references, sound settings and preferences are unchanged. |

Repeat LC-22 after both Stop All actions without closing the app.
Do not force-stop the process between cleanup and playback restart:
the test must also exercise reuse of the existing engine when the
process remains alive.

#### H. User interface and localization

| ID    | Action                                                               | Expected result                                              |
|-------|----------------------------------------------------------------------|--------------------------------------------------------------|
| LC-24 | Verify Exit and Stop All in English and German, including lock mode. | Correct labels and dialogs; drawer unavailable while locked. |

Verify that Exit remains reachable in portrait and landscape
orientations when performance lock mode is disabled.

Verify that the existing system Back behaviour in performance lock
mode is unchanged.

#### I. Rapid state transitions

| ID    | Action                                                        | Expected result                                                   |
|-------|---------------------------------------------------------------|-------------------------------------------------------------------|
| LC-25 | Rapidly alternate playback start, Stop All, restart and exit. | No crash, orphaned playback, delayed start or stale notification. |

Repeat with individual files, folders and non-zero fade durations.
Exercise immediate app reopening after exit and rapid playback
restart after Stop All.

#### Test acceptance and diagnostics

For tests involving playback shutdown, verify that no delayed sound
starts and that the foreground service and its notification terminate
when no playback activity remains.

Check notification text during active playback, pending folder loads
and transient audio focus loss where these states can be reproduced.

Record each test result per device as PASS, FAIL, BLOCKED or NOT RUN.
Do not mark an unobserved asynchronous transition or an unreproduced
audio focus event as PASS.

Investigate failures using Logcat and Android service diagnostics.
Record any accepted platform limitation or untested scenario explicitly.

Useful diagnostic commands:

~~~bash
adb shell dumpsys activity services de.lattemacchiato.soundboardng.debug
adb shell dumpsys audio
adb logcat -d
~~~

The application process may legitimately remain alive after task removal
or explicit exit. Process termination is not an acceptance criterion;
playback cleanup and foreground service termination are.

A successful build or JVM unit test run does not replace these tests.

## Storage

The board is a single JSON document written through DataStore to
`filesDir/datastore/sound_library.json`. There is no database and no schema
migration step; `SoundLibrarySerializer` tolerates unknown keys and degrades
a malformed file to an empty board. Inspect it on a debug build with:

```bash
adb shell run-as de.lattemacchiato.soundboardng.debug cat files/datastore/sound_library.json
```

### Persistent application data

The following paths are relative to the application's private data directory.

| Storage path                               | Content                                  |
|--------------------------------------------|------------------------------------------|
| `files/datastore/sound_library.json`       | Soundboards, sounds and global settings  |
| `shared_prefs/soundboard_settings.xml`     | Persistent editing lock                  |
| `shared_prefs/notification_permission.xml` | Notification permission explanation flag |
| `files/backup-audio/`                      | Internally imported audio files          |
| `files/soundboard-before-import.json`      | Configuration before the last import     |

Persisted SAF URI permissions are managed separately by Android.

### Android system backup policy

Automatic Android system backup is deliberately disabled for all
application data. The manifest sets `android:allowBackup="false"`,
and both backup rule files explicitly exclude all nine supported
storage domains.

- `res/xml/backup_rules.xml`: Android 11 and lower.
- `res/xml/data_extraction_rules.xml`: Android 12 and higher,
  covering cloud backup and device-to-device transfer.

Normal application updates and restarts preserve local data.
Explicit offline ZIP and JSON export and import remain supported.
Local configuration recovery is independent of system backup.

See `DECISIONS.md` → "Disable Android System Backup" for the
rationale and platform limitations.

### System backup regression tests

Run these tests when changing the manifest backup policy, backup
rules or persistent storage architecture.

Use the supported physical test devices covering Android 8.1
(API 27) and a current Android version.

#### Preparation

- Use the debug application, not the production installation.
- Record the device, Android version, application version and commit.
- Create a dedicated test configuration with multiple soundboards,
  externally referenced audio and internally imported audio.
- Configure non-default global settings and the editing lock.
- Create a complete ZIP backup and save it outside the app's private
  storage. Verify that the archive is accessible before proceeding.
- Preserve any existing valuable test data separately.

Do not uninstall the application or clear its data until the
required backups have been verified.

#### Test cases

| ID    | Action                                      | Expected result                                         |
|-------|---------------------------------------------|---------------------------------------------------------|
| SB-01 | Inspect merged debug and release manifests. | Backup disabled; both backup rule references retained.  |
| SB-02 | Inspect both backup rule files.             | All nine domains excluded in each applicable rule set.  |
| SB-03 | Update an existing installation.            | Boards, settings, lock and audio remain available.      |
| SB-04 | Inspect installed package flags.            | `ALLOW_BACKUP` is not present in the application flags. |
| SB-05 | Uninstall and reinstall the application.    | Default configuration; no previous private app data.    |
| SB-06 | Import the saved ZIP after reinstall.       | Selected boards and associated audio are restored.      |
| SB-07 | Exercise JSON export and import.            | Configuration transfer works as before.                 |
| SB-08 | Change settings and lock, then restart.     | Local settings and editing lock remain persistent.      |

For SB-05, also verify that:

- The editing lock is disabled.
- Looping and simultaneous playback use their fresh-install defaults.
- Previously imported internal audio and recovery files are absent.
- On Android 13 and higher, the notification permission explanation
  follows the current permission state and fresh-install logic.

For SB-06, verify playback of both individual files and folder sounds.

#### Diagnostics

Inspect the installed debug package:

~~~bash
adb shell dumpsys package de.lattemacchiato.soundboardng.debug
~~~

Inspect private application storage without modifying it:

~~~bash
adb shell run-as de.lattemacchiato.soundboardng.debug ls -la files
adb shell run-as de.lattemacchiato.soundboardng.debug ls -la shared_prefs
~~~

Use `adb -s SERIAL` when multiple devices are connected.

#### Acceptance and limitations

Record results per device as PASS, FAIL, BLOCKED or NOT RUN.

A successful reinstall without restored data verifies the observed
fresh-install behavior. It does not independently prove that a
cloud restore was prevented unless a suitable prior backup and
restore attempt were established.

Record whether an actual system backup or restore was attempted.
Do not claim successful cloud-backup or device-transfer testing
based solely on manifest inspection or a clean reinstall.

Proprietary manufacturer transfer tools are outside the test scope.
The policy change does not guarantee deletion of historical
system backups.

Normal update compatibility and explicit offline ZIP and JSON
export and import must remain functional.

## Workspace Scratch

Do not commit `.context/` — it's gitignored workspace-local scratch for
agents. Durable knowledge belongs in `docs/`, `README.md`, or `DECISIONS.md`.

## Agent Notes

- Run the full quality gate before committing and validate changed workflows
  with `actionlint`. Report failures and skips explicitly.
- Prefer `./gradlew <task>` over calling `kotlinc`/`aapt`/etc. directly.
- `testDebugUnitTest` and `ktlintCheck` don't need an emulator;
  `installDebug` and instrumented tests (`connectedDebugAndroidTest`, once
  `androidTest/` exists — see `DECISIONS.md` → "Deferred: Instrumented
  Coverage") do.
- If `ANDROID_HOME`/`ANDROID_SDK_ROOT` isn't set and Android Studio isn't
  installed, say so rather than guessing at a build result.
- You cannot verify audio by building. Don't claim playback, looping, mixing,
  or ducking works from a green `./gradlew check` — say what was and wasn't
  checked.

# Soundboard NG

A flexible offline Android soundboard for theatre, live performances, rehearsals and events.

Designed for reliable audio cue playback, with precise playback control and a simplified interface for use during live performances. Soundboard NG works entirely offline and requires no account or internet connection.

## Install

[![Get it on Google Play](https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png)](https://play.google.com/store/apps/details?id=de.lattemacchiato.soundboardng)

- **Google Play:** [Install Soundboard NG](https://play.google.com/store/apps/details?id=de.lattemacchiato.soundboardng).
- **GitHub:** Download the signed APK from [GitHub Releases](https://github.com/lattemacchiato/soundboard/releases).
- **F-Droid:** Submission to the official F-Droid catalog is pending review. Soundboard NG is not yet available through F-Droid.

## Features

### Playback and audio control

- Play, pause, resume, restart and per-sound configurable tap behaviour (Pause/Resume or Stop/Restart), with status indicators
- Independent sound volume and per-sound fade-in/fade-out
- Per-sound playback segments with precise start/end timestamps, preview and looping
- Configurable one-shot or looping playback and optional simultaneous playback (both looping and simultaneous playback are disabled by default on new installations)
- Use the same audio file on multiple sound tiles with independent playback settings
- Play individual audio files or entire folders
- Folder playback in alphabetical or shuffled order
- Shuffle without repetition until every file has played once
- Visual indication of active playback and fading
- Background playback with notification controls and immediate Stop All
- Explicit app exit and automatic playback shutdown when removing the app from Android Recents

### Organization and live operation

- Multiple soundboards with configurable sound button sizes and quick board switching
- Performance lock mode with immediate touch response
- Light, dark and system appearance
- English and German interface, following the Android system language
- Notification permission status and shortcut to Android settings (Android 13+)

### Backup and transfer

- Selective export and import of one, several or all soundboards
- Portable ZIP backups containing soundboard configuration and associated audio files
- Choose the storage destination for audio files when importing ZIP backups
- JSON configuration export and import without copying audio files
- Add imported boards to the existing configuration or replace the configuration

## Screenshots

### Tablet

The tablet interface is particularly well suited to live performances, with more screen space for audio cues and playback controls.

|                                                                                                       Theatre soundboard                                                                                                       |                                                                                                  Performance lock mode                                                                                                  |
|:------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------:|:-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------:|
| <a href="fastlane/metadata/android/en-US/images/tenInchScreenshots/01-theatre-sounds.jpg"><img src="fastlane/metadata/android/en-US/images/tenInchScreenshots/01-theatre-sounds.jpg" width="320" alt="Theatre soundboard"></a> | <a href="fastlane/metadata/android/en-US/images/tenInchScreenshots/02-lock-mode.jpg"><img src="fastlane/metadata/android/en-US/images/tenInchScreenshots/02-lock-mode.jpg" width="320" alt="Performance lock mode"></a> |

|                                                                                                       Sound settings                                                                                                       |                                                                                                         Playback segment                                                                                                         |
|:--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------:|:--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------:|
| <a href="fastlane/metadata/android/en-US/images/tenInchScreenshots/03-sound-settings.jpg"><img src="fastlane/metadata/android/en-US/images/tenInchScreenshots/03-sound-settings.jpg" width="320" alt="Sound settings"></a> | <a href="fastlane/metadata/android/en-US/images/tenInchScreenshots/04-playback-segment.jpg"><img src="fastlane/metadata/android/en-US/images/tenInchScreenshots/04-playback-segment.jpg" width="320" alt="Playback segment"></a> |

|                                                                                                        Folder settings                                                                                                        |                                                                                                     Board selection                                                                                                     |
|:-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------:|:-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------:|
| <a href="fastlane/metadata/android/en-US/images/tenInchScreenshots/05-folder-settings.jpg"><img src="fastlane/metadata/android/en-US/images/tenInchScreenshots/05-folder-settings.jpg" width="320" alt="Folder settings"></a> | <a href="fastlane/metadata/android/en-US/images/tenInchScreenshots/06-choose-board.jpg"><img src="fastlane/metadata/android/en-US/images/tenInchScreenshots/06-choose-board.jpg" width="320" alt="Board selection"></a> |

|                                                                                                        Global settings                                                                                                        |                                                                                                       Backup and restore                                                                                                       |
|:-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------:|:------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------:|
| <a href="fastlane/metadata/android/en-US/images/tenInchScreenshots/08-global-settings.jpg"><img src="fastlane/metadata/android/en-US/images/tenInchScreenshots/08-global-settings.jpg" width="320" alt="Global settings"></a> | <a href="fastlane/metadata/android/en-US/images/tenInchScreenshots/07-backup-restore.jpg"><img src="fastlane/metadata/android/en-US/images/tenInchScreenshots/07-backup-restore.jpg" width="320" alt="Backup and restore"></a> |

### Smartphone

The same playback and configuration features are available on smaller screens.

|                                                                Demo soundboard                                                                |                                                                                                Performance lock mode                                                                                                |
|:---------------------------------------------------------------------------------------------------------------------------------------------:|:-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------:|
| <a href="docs/screenshots/demo-board-phone-en.jpg"><img src="docs/screenshots/demo-board-phone-en.jpg" width="240" alt="Demo soundboard"></a> | <a href="fastlane/metadata/android/en-US/images/phoneScreenshots/02-lock-mode.jpg"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/02-lock-mode.jpg" width="240" alt="Performance lock mode"></a> |

|                                                                                                     Sound settings                                                                                                     |                                                                                                       Playback segment                                                                                                       |
|:----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------:|:----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------:|
| <a href="fastlane/metadata/android/en-US/images/phoneScreenshots/03-sound-settings.jpg"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/03-sound-settings.jpg" width="240" alt="Sound settings"></a> | <a href="fastlane/metadata/android/en-US/images/phoneScreenshots/04-playback-segment.jpg"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/04-playback-segment.jpg" width="240" alt="Playback segment"></a> |

Click any screenshot to view it at full resolution.

### Complete screenshot collections

| Device     | English                                                                     | Deutsch                                                                     |
|------------|-----------------------------------------------------------------------------|-----------------------------------------------------------------------------|
| Tablet     | [8 screenshots](fastlane/metadata/android/en-US/images/tenInchScreenshots/) | [8 Screenshots](fastlane/metadata/android/de-DE/images/tenInchScreenshots/) |
| Smartphone | [8 screenshots](fastlane/metadata/android/en-US/images/phoneScreenshots/)   | [8 Screenshots](fastlane/metadata/android/de-DE/images/phoneScreenshots/)   |

## Performance lock mode

Performance lock mode simplifies operation during live shows:

- The entire sound row becomes a playback control.
- Playback responds immediately when the screen is touched.
- Short taps and long presses each trigger exactly one playback action.
- Subsequent touches control playback according to the configured tap behaviour.
- Separate restart and play/pause buttons are hidden.
- Volume and playback status indicators remain visible.
- Editing and configuration controls are disabled.
- The navigation drawer and its Exit action are unavailable.

Configure sounds before the performance, then enable lock mode for straightforward operation during the show.

## Background playback and exit

Regular soundboard playback continues when you press Home, switch to another app or turn off the screen.

- **Playback notification:** Shows the number of playing sounds or indicates that playback is loading or temporarily paused.
- **Stop all:** Immediately stops all playing and paused sounds, cancels pending playback and prevents automatic resumption. Available on the soundboard and in the playback notification.
- **Exit:** Open the navigation drawer and select **Exit** to stop playback and close the app. Confirmation is required if sounds are playing, paused or still loading.
- **Android Recents:** Removing Soundboard NG from the recent apps overview stops playback instead of leaving sounds playing in the background.

Stopping all sounds or exiting the app does not change your saved soundboards, audio references or playback settings.

The Exit action in the navigation drawer is unavailable in performance lock mode.

## Folder playback

In addition to individual audio files, Soundboard NG supports playing entire folders.

- **Alphabetical:** Play files in filename order.
- **Shuffle:** Play every file once in random order before repeating.
- **Loop:** Optionally repeat folder playback cycles.

## Playback segments

Individual audio files can be configured to play only a selected portion instead of the entire recording.

- Open a sound's options and select **Playback segment**.
- Set the start and end positions using the sliders or precise timestamps in `mm.ss.SSS` format.
- Leave the end position empty to play until the end of the file.
- Use **Preview** to audition the selected segment before saving.
- Starting a preview stops currently playing sounds when simultaneous playback is disabled. When simultaneous playback is enabled, other sounds may continue playing.
- Unlike regular soundboard playback, segment previews stop when the app moves into the background and do not resume automatically.
- Use **Reset** to restore playback of the complete file.
- Looping repeats the selected segment rather than the complete recording.
- Fade-in and fade-out also apply to playback segments.

Segment settings are stored with the soundboard and preserved in backups. Existing soundboards continue to play complete files by default.

**Known issue:** On some devices, dragging a slider directly from its rightmost position may not respond immediately. Tap elsewhere on the slider first, or use the precise timestamp fields instead.

## Backup and restore

Soundboard NG disables automatic Android system backup of application data.
Normal app updates preserve existing local data. Explicit export and import
are the intended mechanisms for soundboard backup and transfer.

Soundboard NG provides two complementary ways to export and import soundboards:

- **Boards including audio files & folders:** Portable ZIP backups containing the selected soundboards and their associated audio data.
- **Configuration only:** JSON files containing soundboard configuration and audio references, without copying the audio files.

Both formats support selecting individual soundboards rather than always exporting or importing the complete configuration.

### ZIP – Boards including audio files & folders

Use ZIP backups to transfer soundboards together with their audio content or to restore a previous configuration.

**Export boards**

1. Open **Backup and restore** and select **Export boards**.
2. Choose one, several or all soundboards. All boards are selected by default.
3. Export the selected boards to a ZIP file.

The backup contains the selected soundboards and the associated audio files and folder content.

**Import boards**

1. Select **Import boards** and choose a ZIP backup.
2. Inspect the available soundboards and select which ones to import.
3. Choose an import mode:
  - **ADD:** Import the selected boards alongside existing boards.
  - **REPLACE:** Replace the existing soundboard configuration with the selected imported boards.
4. Confirm the import. REPLACE requires explicit confirmation.

ADD is the default mode. Existing boards remain available, and imported boards receive unique identifiers and adjusted names where necessary.

ZIP import can restore audio into the app's internal storage or a selected local storage folder. The internal app storage is the default destination. External storage destinations must be local and available offline.

### JSON – Configuration only

JSON export and import are useful for transferring board layouts and settings without duplicating audio files.

**Export configuration**

1. Select **Export configuration**.
2. Choose one, several or all soundboards. All boards are selected by default.
3. Save the JSON file.

The JSON file contains the selected boards, sound settings, playback segments and audio references.

**Audio files and folder contents are not included.**

**Import configuration**

1. Select **Import configuration** and choose a JSON file.
2. Review the soundboards contained in the file.
3. Select one, several or all boards to import.
4. Choose **ADD** or **REPLACE**.
5. Confirm the import. REPLACE requires explicit confirmation.

ADD preserves existing soundboards, the active board and existing global settings. Imported boards are added with unique identifiers and adjusted names if necessary.

REPLACE replaces the existing soundboards with the selected imported boards and adopts the imported global settings.

Because JSON files contain only references to audio files and folders, those resources must remain accessible on the device. A JSON file alone cannot restore missing audio data or grant access to files on another device.

Soundboard NG checks audio references during JSON import and warns about unavailable files or folders. The import can still proceed, preserving the affected sound tiles and their settings.

### Import safety

Before a JSON or ZIP import changes the stored configuration, Soundboard NG saves the previous configuration to an internal recovery file:

`soundboard-before-import.json`

This file is stored in the app's private storage and is not automatically exported or presented as a user-facing restore option.

The configuration update is performed as a single DataStore transaction.

The recovery file is replaced by a subsequent import, so it should not be considered a substitute for a separately saved ZIP backup.

**Recommendation:** Before using REPLACE or making substantial changes, export a complete ZIP backup and keep it in a safe location.

## Privacy and cost

**Free and open source. No advertising. No tracking. No subscriptions. No account.**

Soundboard NG works entirely offline and does not require network access. Your audio files and settings remain under your control. The app is licensed under GNU GPL-3.0.

## Requirements

Android 8.0 (API 26) or later.

## Development

```bash
git clone https://github.com/lattemacchiato/soundboard.git
cd soundboard
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

For further development and maintenance information, see:

| Document                                                        | Content                        |
|-----------------------------------------------------------------|--------------------------------|
| [development.md](docs/development.md)                           | Development and quality checks |
| [development-workstations.md](docs/development-workstations.md) | Workstation setup              |
| [tooling.md](docs/tooling.md)                                   | Toolchain and dependencies     |
| [github-workflows.md](docs/github-workflows.md)                 | CI and release automation      |
| [deployment.md](docs/deployment.md)                             | Release and deployment         |
| [supply-chain.md](docs/supply-chain.md)                         | Software supply-chain security |

## Credits and license

Soundboard NG is a modified fork of [Soundboard by 508.dev](https://github.com/508-dev/soundboard).

Original copyright and license notices remain applicable.

Licensed under **GNU GPL-3.0**; see [LICENSE](LICENSE).

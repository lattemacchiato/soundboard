# UF-08 – What's New Acceptance

## Scope

- Version-specific, localized What's New information.
- Display on fresh installations and updates with assigned content.
- Explicit acknowledgement and installation-local persistence.
- Automatic acknowledgement of versions without assigned content.
- Exact version-to-resource mapping without historical fallback.
- Sequential startup dialogs and notification permission handling.
- Compatibility with editing lock and existing playback behaviour.
- Independence from portable backup and restore.

The design decisions D1–D14 are documented in
[DECISIONS.md](../../DECISIONS.md).

The editorial integration with the automated Release Please workflow
is validated separately during the first actual release containing
UF-08.

## Test Environment

| Parameter       | Tablet               | Smartphone          |
|-----------------|----------------------|---------------------|
| Device          | Samsung Galaxy Tab A | Samsung Galaxy S24+ |
| Model           | SM-T580              | SM-S926B            |
| Android version | 8.1.0                | 17                  |
| API level       | 27                   | 37                  |
| Previous build  | 1.7.1-dev            | 1.7.1-dev           |
| Tested build    | 1.7.1-dev            | 1.7.1-dev           |
| Version code    | 1007001              | 1007001             |
| Target SDK      | 36                   | 36                  |
| Android user    | 0                    | 0                   |

- Acceptance status: physical-device tests and final local quality gate completed on 2026-12-21; final staging review passed; CI pending.
- Development branch: `feature/whats-new`.
- Base commit: `2b1bac9`.
- Package: `de.lattemacchiato.soundboardng.debug`.
- Both physical devices and the debug package were verified before testing.

The feature implementation does not change the application version.

## Test Preparation

### Preserve existing installations

Before installing the test build:

- Verify device identity, installed package and version.
- Confirm that the target is the debug application.
- Record existing boards, representative sounds and relevant settings.
- Create and externally preserve a Full ZIP Backup before destructive
  tests or any operation that could replace application data.
- Verify backup integrity before relying on it for recovery.

Do not uninstall or clear application data without explicit approval.
Do not modify the production application during feature acceptance.

### Temporary What's New content

The feature branch intentionally contains no actual release message.

For device acceptance only, temporarily add:

- An English test message in `values/strings.xml`.
- A German test message in `values-de/strings.xml`.
- An exact mapping for the current debug version code in
  `WhatsNewContent.kt`.

Use sufficiently long, distinguishable localized messages to verify
scrolling, language selection and version display.

Preserve the original source files before applying temporary changes.
Restore them exactly after testing.

Do not change release metadata, Gradle version literals, signing
configuration or release automation to introduce test content.

### Controlled acknowledgement state

The acknowledgement is stored in:

```text
shared_prefs/update_settings.xml
```

The SharedPreferences key is:

```text
last_acknowledged_version_code
```

Use controlled debug-only test preparation when a particular
acknowledgement state must be reproduced.

Stop the debug application before directly modifying its private
preferences. Verify the selected device and package before each
operation.

Reset or seed only the What's New acknowledgement where possible.
Preserve boards, audio references, editing lock and unrelated settings.

A simulated acknowledgement state is not equivalent to an actual
fresh installation or a package update with a higher version code.
Record the actual preparation method for each affected test.

## Result Definitions

| Result  | Meaning                                        |
|---------|------------------------------------------------|
| PASS    | Expected behavior observed                     |
| FAIL    | Expected behavior not observed                 |
| BLOCKED | Test attempted but required state not observed |
| NOT RUN | Test deliberately not performed or still open  |
| N/A     | Test not applicable to the device or scenario  |

## JVM Unit Tests

### Version and content decision policy

Test class: `WhatsNewPolicyTest`.

| Test ID | Scenario                             | Expected action  | Result |
|---------|--------------------------------------|------------------|--------|
| UT-01   | Fresh installation with content      | SHOW_DIALOG      | PASS   |
| UT-02   | Fresh installation without content   | ACKNOWLEDGE      | PASS   |
| UT-03   | Update with content                  | SHOW_DIALOG      | PASS   |
| UT-04   | Update without content               | ACKNOWLEDGE      | PASS   |
| UT-05   | Current version already acknowledged | NONE             | PASS   |
| UT-06   | Downgrade with content               | NONE             | PASS   |
| UT-07   | Multiple skipped versions            | SHOW_DIALOG      | PASS   |
| UT-08   | No content for current version       | ACKNOWLEDGE      | PASS   |
| UT-09   | Repeated evaluation until confirmed  | SHOW_DIALOG/NONE | PASS   |
| UT-10   | Acknowledged version without content | NONE             | PASS   |
| UT-11   | Downgrade without content            | NONE             | PASS   |

### Exact content mapping

Test class: `WhatsNewContentTest`.

| Test ID | Scenario                            | Expected result | Result |
|---------|-------------------------------------|-----------------|--------|
| CM-01   | Version before first mapped release | No content      | PASS   |
| CM-02   | Exact match for first release       | First message   | PASS   |
| CM-03   | Unmapped patch version              | No content      | PASS   |
| CM-04   | Version between mapped releases     | No content      | PASS   |
| CM-05   | Exact match for second release      | Second message  | PASS   |
| CM-06   | Version after last mapped release   | No content      | PASS   |
| CM-07   | Empty content mapping               | No content      | PASS   |

CM-01 through CM-07 are documentation identifiers for the seven
scenarios covered by the content mapping tests.

Four JUnit test methods cover 18 logical scenarios.

Executed successfully on 2026-12-20:

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "de.lattemacchiato.soundboardng.WhatsNewPolicyTest" --tests "de.lattemacchiato.soundboardng.WhatsNewContentTest"
```

The full JVM unit test suite also passed after startup dialog
integration:

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

These tests verify pure decision logic and resource ID selection.
They do not exercise Android SharedPreferences, actual resource
localization or Compose dialog behaviour.

## Device Acceptance

### A – Display and persistence

| Test ID | Scenario                              | SM-T580 | S24+ |
|---------|---------------------------------------|---------|------|
| WN-01   | Fresh installation with content       | PASS    | PASS |
| WN-02   | Update existing installation          | PASS    | PASS |
| WN-03   | Confirm and restart                   | PASS    | PASS |
| WN-04   | Process termination before confirming | PASS    | PASS |
| WN-05   | Back and outside-tap dismissal        | PASS    | PASS |
| WN-06   | Activity recreation through rotation  | PASS    | PASS |

Expected behaviour:

- WN-01: A fresh installation displays the assigned message and
  correct version without requiring previous application data.
- WN-02: Updating an existing installation displays the message
  when the current version has not been acknowledged.
- WN-03: OK closes the dialog and persists the current version code.
  Subsequent Activity creation and process restart do not display
  the acknowledged message again.
- WN-04: Terminating the application process without confirmation
  does not acknowledge the message. It appears on the next launch.
- WN-05: System Back and taps outside the dialog do not dismiss it
  or acknowledge the version.
- WN-06: Rotation while the dialog is open does not acknowledge or
  lose the message. Rotation after confirmation does not reopen it.

### B – UI, localization and startup coordination

| Test ID | Scenario                           | SM-T580 | S24+ |
|---------|------------------------------------|---------|------|
| WN-07   | Landscape and increased font size  | PASS    | PASS |
| WN-08   | German and English localization    | PASS    | PASS |
| WN-09   | Editing lock enabled               | PASS    | PASS |
| WN-10   | Version without assigned content   | PASS    | PASS |
| WN-11   | Notification permission sequencing | N/A     | PASS |

Expected behaviour:

- WN-07: Long content remains scrollable. The title, version
  information and confirmation action remain accessible in
  landscape orientation and with increased system font size.
- WN-08: German and English system languages select the correct
  title, version label and localized message. Unsupported languages
  use the default English resources.
- WN-09: The dialog appears even when editing is locked.
  Acknowledgement does not change the editing lock state.
- WN-10: A newer version without an assigned message starts
  normally and automatically persists its acknowledgement.
  No historical message is displayed.
- WN-11: When notification permission explanation is required,
  What's New appears first. The existing permission explanation
  appears only after successful acknowledgement. The Android
  permission request remains controlled by the existing workflow.

WN-11 is not applicable on API 27 because the runtime notification
permission is not required on that platform.

### C – Playback and data integrity

| Test ID | Scenario                           | SM-T580 | S24+    |
|---------|------------------------------------|---------|---------|
| WN-12A  | Representative playback regression | PASS    | PASS    |
| WN-12B  | Dialog during active playback      | BLOCKED | BLOCKED |
| WN-13   | Portable backup independence       | PASS    | PASS    |
| WN-14   | Existing boards and settings       | PASS    | PASS    |

Expected behaviour:

- WN-12A: Representative FILE and FOLDER playback, playback controls,
  Stop All and board switching remain functional after acknowledgement.
- WN-12B: Displaying and acknowledging What's New does not stop,
  pause or restart already active playback.
- WN-13: Portable ZIP backup and restore do not export, import,
  reset or overwrite the What's New acknowledgement.
  Verify the destination acknowledgement independently of the
  restored soundboard configuration.
- WN-14: Existing boards, sounds, audio references, global settings
  and editing lock remain intact after updating the application
  and acknowledging the message.

For WN-12B, establish active playback before reproducing the dialog.
Do not use process termination as evidence of playback continuity.
If the required state cannot be reproduced safely, record the
test as BLOCKED rather than assuming success.

For WN-13, inspect the backup contents and verify the actual
acknowledgement state before and after restore.

## Observations

Physical-device acceptance was performed on 2026-12-21 using the
verified debug package on both devices. The production packages were
not uninstalled or modified during the test procedure.

### Installation and startup

- WN-02 used an actual in-place update with the same version code,
  introducing the acknowledgement mechanism into existing installations.
- WN-01 used an explicitly approved uninstall and reinstall of the debug
  package after verified external backups. The fresh private directories
  contained no previous preferences or soundboard configuration.
- WN-03 through WN-06 verified explicit confirmation, restart persistence,
  unconfirmed restart, dismissal prevention and rotation. No acknowledgement
  file existed before explicit confirmation in the initial test sequence.
- WN-07 verified long scrollable content at maximum system font size in
  portrait and landscape on both devices.
- WN-08 verified English, German and English fallback with French selected.
- WN-09 used a targeted acknowledgement reset while editing was locked.
  The lock remained enabled after confirmation and was subsequently restored
  to its original unlocked state.
- WN-11 verified What's New, application permission explanation and Android
  permission request in that order on API 37. Permission was granted and
  the original permission state restored. API 27 started normally without
  a notification permission dialog after confirmation.
- WN-10 used the final APK with an empty content mapping and a targeted
  acknowledgement reset. Both devices started without a dialog and
  automatically persisted version code 1007001 without user confirmation.

### Tested APKs

Both APKs used version name `1.7.1-dev`, version code `1007001`.

| Artifact                     | Size (bytes) | SHA-256                                                            |
|------------------------------|--------------|--------------------------------------------------------------------|
| Temporary localized test APK | 23348021     | `FACBC3C82058D0614E39ACB3B9BEAAB5F845294353670A16CEBA83546263534B` |
| Final debug APK              | 23346149     | `DABEE905939629A04CC8173D41433F20CE06EE4DF9FCC78D3F4475942BD013BA` |

The final APK was installed in place on both devices at approximately
22:29 local time. First installation timestamps and existing acknowledgement
were preserved before the targeted WN-10 reset.

### Playback and portable backup

- WN-12A: FILE and FOLDER playback, pause/resume, restart, next title,
  Stop All and board switching passed on both devices.
- WN-12B: BLOCKED on both devices. No normal, safe way to reproduce the
  startup dialog during already active playback was established. Process
  termination was not used as evidence of playback continuity.
- WN-13: Full ZIP backups before testing and after acknowledgement were
  preserved externally and passed ZIP integrity checks. Inspection of the
  post-acknowledgement ZIP entry names and configuration JSON found no
  acknowledgement preference or What's New state.
- Following fresh installation and explicit acknowledgement, the original
  full backups were restored successfully. Version code 1007001 remained
  persisted before and after a subsequent complete process restart.
  No What's New dialog reappeared.
- WN-14: Five tablet boards and four smartphone boards, their sounds,
  representative FILE/FOLDER playback, board switching and Stop All were
  verified. Editing remained unlocked. This was functional verification,
  not a byte-for-byte comparison of the original and restored configuration;
  portable restore may generate new audio references.

### Backup evidence

All four ZIP archives were preserved on the Windows workstation in
`C:\dev\soundboard-backups\UF08-20261221-200709` and passed CRC checks.
Their hashes were verified again before uninstalling the debug packages.

| ZIP archive                  | Size (bytes) | SHA-256                                                            |
|------------------------------|--------------|--------------------------------------------------------------------|
| UF08-before-test-SM-T580.zip | 70338554     | `31E7446CBC8B4D444AC8C9E8248608DEB48B0C48795E720749C8FDB6C5C555A9` |
| UF08-before-test-S24plus.zip | 9966149      | `5F93D99AE7EC73A0604A25F8C7A0EFCDAA657B5E9EAF19E5CF9EA011D8391926` |
| UF08-after-ack-SM-T580.zip   | 70338554     | `0E8B8E8885C1FAEDF5549E3F979DFE894628DE7DE81E51ABF263C1E8B8329DB4` |
| UF08-after-ack-S24plus.zip   | 9966149      | `EA1ABAE8A073F33354B353484C23C5BC7293A470C38EE79BE06B41796E133B23` |

## Defects Found During Acceptance

No functional UF-08 defect was observed in the executed tests.

### External ZIP restore performance (separate backlog item)

The SM-T580 restored a roughly 70 MB ZIP containing 1058 audio files to
an initially empty, newly created external SD-card directory
`/storage/0000-0000/Soundboard/importDev`. Restore began at approximately
21:10 and was reported complete by approximately 22:22 local time.
The exact completion timestamp was not measured.

| Local time | External file count | Allocated size (KiB) |
|------------|---------------------|----------------------|
| 21:39:20   | 674                 | 142848               |
| 21:39:50   | 680                 | 143616               |
| 21:40:20   | 685                 | 144256               |

The measured progress of 11 files per minute ruled out a complete stall
at the time of measurement. The restore was allowed to finish without
forced termination. Functional checks and acknowledgement persistence
passed afterwards. The S24+ restore also completed successfully.

`FullBackup.kt` was unchanged relative to `develop`. Repeated SAF
directory listings and document metadata queries in `storeExternalAudio()`
suggest quadratic scaling within large directories. The precise bottleneck
and baseline reproduction on `develop` remain unverified.

The user agreed to defer this performance defect to a separate backlog
item. A per-directory index is a candidate optimization, preserving
collision handling, content comparison, filename and rollback semantics.
Comparative performance and regression tests on both API levels are
required. Exact backlog priority remains open. Determinate restore progress
is a separate UX proposal, not an approved implementation scope.

## Test Cleanup

After physical-device testing:

- Restore the original `WhatsNewContent.kt`.
- Restore both original string resource files.
- Verify that no temporary message resources or mappings remain.
- Verify that the production content mapping is empty.
- Restore temporary device language and font-size settings.
- Restore notification permission and editing lock settings
  where they were changed for testing.
- Preserve or recover the original soundboard configuration.
- Rebuild and install the final debug application without
  temporary test content.
- Verify normal startup and representative playback.
- Run the full local quality gate.
- Review tracked and untracked changes before staging.

Physical cleanup: PASS on 2026-12-21. Original source files were restored
byte-for-byte and verified against their saved SHA-256 hashes:

| Source file           | SHA-256                                                            |
|-----------------------|--------------------------------------------------------------------|
| WhatsNewContent.kt    | `36E97E7AEF433E95378E32B29936BE35ABD3E0BC52214295D577FAD3839ADE48` |
| values/strings.xml    | `8CFCF313CDD4EB335C02ADCA56AAA52B02F2A25C5F4EB4B0FE3AEF7E75421F4C` |
| values-de/strings.xml | `A6C2167A03A78C6B35C5442ECE906503100162B962428DC8E8F44B48A7D4254F` |

No temporary markers remained, the mapping was empty and `git diff --check`
passed. Both devices retained their restored boards and sounds, original
language and font settings, unlocked editing state and final debug APK.
No audio was playing at the final cleanup check. Backups and restored
audio files were deliberately retained.

Final local quality gate: PASS. Final staging review: PASS.

## Accepted Test Limitations and Residual Risks

### Storage write failures

The implementation keeps the dialog open when explicit
acknowledgement cannot be persisted and displays a localized
error message.

A real SharedPreferences disk write failure is not covered by
the JVM tests. Unless such a failure can be reproduced safely
during device acceptance, the actual failure and retry path
remains unverified.

Automatic acknowledgement failure does not block application
startup. Persistence is retried on subsequent Activity creation.

Do not introduce artificial production failure switches solely
to exercise these paths.

### Actual version transitions

The feature branch retains version code 1007001.

An update installation using the same version code can verify
package replacement, preservation of existing application data
and the introduction of the new acknowledgement mechanism.

It does not independently verify an actual package update from
a lower version code to a higher version code.

Pure version comparisons are covered by the JVM tests.
Actual release version transitions are verified during release
acceptance.

### Instrumented tests

No new instrumented Android test infrastructure is introduced
as part of UF-08.

Physical-device acceptance complements the pure JVM tests.
It does not provide deterministic coverage of every platform
failure or lifecycle race condition.

### Android system backup

Android system backup remains disabled as documented in
[system-backup-acceptance.md](system-backup-acceptance.md).

The existing system backup policy is not changed by UF-08.
Actual cloud restore, device-to-device transfer and proprietary
manufacturer transfer tools are outside this acceptance scope.

## Release Acceptance

The first actual release containing UF-08 must additionally verify:

- Editorial integration with the Release Please PR workflow.
- Correct assignment to the actual synchronized release version.
- Successful required checks after any editorial commit.
- Correct localized content in the signed release artifact.
- An actual update from a previously released application version.
- One-time display and persistent acknowledgement.
- Normal startup when no release content is assigned, where applicable.

The editorial workflow is documented in
[deployment.md](../deployment.md).

Release acceptance status: pending first actual release.

No artificial release is required for UF-08 feature acceptance.

## Acceptance Conclusion

JVM unit tests: PASS.

Physical-device acceptance: 27 PASS, 0 FAIL, 2 BLOCKED, 1 N/A
across 30 device/test combinations.

Physical cleanup: PASS.

Final local quality gate: PASS (2026-12-21).
Script tests: 32 PASS, 0 FAIL.
Gradle: BUILD SUCCESSFUL.
Exit code: 0.

Final diff and staging review: PASS.

Release integration: deferred until the first actual release
containing UF-08.

No functional UF-08 defect was observed. Integration remains pending
the PR and CI checks.

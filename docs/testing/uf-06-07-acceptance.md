# UF-06 / UF-07 – Device Acceptance

## Scope

- UF-06: Stop playback when the application task is removed.
- UF-07: Provide an explicit Exit action.
- Consistent immediate cleanup through both Stop All actions.
- Foreground service lifecycle and transient audio focus handling.
- Segment preview lifecycle.
- Navigation drawer accessibility on small displays.

## Test Environment

| Parameter       | Tablet               | Smartphone          |
|-----------------|----------------------|---------------------|
| Device          | Samsung Galaxy Tab A | Samsung Galaxy S24+ |
| Model           | SM-T580              | SM-S926B            |
| Android version | 8.1.0                | 17                  |
| API level       | 27                   | 37                  |
| Previous build  | 1.7.0-dev            | 1.7.0-dev           |
| Tested build    | 1.7.1-dev            | 1.7.1-dev           |
| Version code    | 1007001              | 1007001             |
| Target SDK      | 36                   | 36                  |
| Android user    | 0                    | 0                   |

- Acceptance completed: 2026-12-18.
- Development branch: `feature/playback-shutdown-and-exit`.
- Base commit: `df27efe`.
- Debug builds installed over existing installations.
- Playback notifications enabled on both devices.
- Existing application data and configuration preserved.
- Tests performed on physical devices.

The tested changes were not yet committed at the time of acceptance.
The final commit is established by the repository history.

## Result Definitions

| Result  | Meaning                                        |
|---------|------------------------------------------------|
| PASS    | Expected behavior observed                     |
| FAIL    | Expected behavior not observed                 |
| BLOCKED | Test attempted but required state not observed |
| NOT RUN | Test deliberately not performed                |
| N/A     | Test not applicable to the device or scenario  |

## Acceptance Results

### A – Task Removal

| Test ID | Scenario              | SM-T580 | S24+    |
|---------|-----------------------|---------|---------|
| LC-01   | One-shot playback     | PASS    | PASS    |
| LC-02   | Loop playback         | PASS    | PASS    |
| LC-03   | Folder playback       | PASS    | PASS    |
| LC-04   | Pending folder load   | BLOCKED | NOT RUN |
| LC-05   | Simultaneous playback | PASS    | PASS    |
| LC-06a  | Active fade-in        | PASS    | PASS    |
| LC-06b  | Active fade-out       | PASS    | PASS    |
| LC-07   | Manually paused sound | PASS    | PASS    |

### B – Explicit Exit

| Test ID | Scenario                          | SM-T580 | S24+    |
|---------|-----------------------------------|---------|---------|
| LC-08   | Exit without active playback      | PASS    | PASS    |
| LC-09   | Exit confirmation during playback | PASS    | PASS    |
| LC-10   | Cancel exit confirmation          | PASS    | PASS    |
| LC-11   | Confirm exit during playback      | PASS    | PASS    |
| LC-12a  | Exit with manually paused sound   | PASS    | PASS    |
| LC-12b  | Exit during pending folder load   | BLOCKED | NOT RUN |
| LC-13   | System Back behavior              | PASS    | PASS    |

### C – Stop All

| Test ID | Scenario                      | SM-T580 | S24+    |
|---------|-------------------------------|---------|---------|
| LC-14a  | Stop All from application UI  | PASS    | PASS    |
| LC-14b  | UI stop during folder load    | BLOCKED | NOT RUN |
| LC-15a  | Stop All from notification    | PASS    | PASS    |
| LC-15b  | Notification stop during load | BLOCKED | NOT RUN |

### D – Regular Background Playback

| Test ID | Scenario                        | SM-T580 | S24+ |
|---------|---------------------------------|---------|------|
| LC-16a  | Home action                     | PASS    | PASS |
| LC-16b  | Switch to non-competing app     | PASS    | PASS |
| LC-17   | Screen off                      | PASS    | PASS |
| LC-18   | Activity recreation on rotation | PASS    | PASS |

### E – Audio Focus

| Test ID | Scenario                        | SM-T580 | S24+ |
|---------|---------------------------------|---------|------|
| LC-19   | Transient focus loss and resume | PASS    | PASS |
| LC-20a  | Task removal during focus loss  | PASS    | PASS |
| LC-20b  | Exit during focus loss          | PASS    | PASS |
| LC-20c  | UI stop during focus loss       | PASS    | PASS |
| LC-20d  | Notification stop during loss   | PASS    | PASS |

A separate AudioFocusTest application was used to request and
release transient audio focus on both devices.

Additional exploratory tests on the SM-T580 confirmed ducking,
volume restoration, and behavior consistent with permanent
audio focus loss. The permanent focus loss classification was
inferred from observed behavior rather than verified through
audio system diagnostics.

### F – Segment Preview

| Test ID | Scenario                      | SM-T580 | S24+ |
|---------|-------------------------------|---------|------|
| LC-21a  | Preview and Home action       | PASS    | PASS |
| LC-21b  | Preview and screen off        | PASS    | PASS |
| LC-21c  | Preview and task removal      | PASS    | PASS |
| LC-21d  | Parallel playback and Home    | PASS    | PASS |
| LC-21e  | Parallel playback and removal | PASS    | PASS |

### G – Engine Reuse and Data Integrity

| Test ID | Scenario                      | SM-T580 | S24+ |
|---------|-------------------------------|---------|------|
| LC-22a  | Playback after explicit exit  | PASS    | PASS |
| LC-22b  | Playback after task removal   | PASS    | PASS |
| LC-22c  | Repeated Stop All and restart | PASS    | PASS |
| LC-23   | Persisted configuration       | PASS    | PASS |

### H – UI, Localization and Lock Mode

| Test ID | Scenario                         | SM-T580 | S24+ |
|---------|----------------------------------|---------|------|
| LC-24a  | German UI                        | PASS    | PASS |
| LC-24b  | English UI                       | PASS    | PASS |
| LC-24c  | Drawer in portrait orientation   | PASS    | PASS |
| LC-24d  | Drawer in landscape orientation  | PASS    | PASS |
| LC-24e  | Drawer inaccessible while locked | PASS    | PASS |
| LC-24f  | System Back while locked         | PASS    | PASS |
| LC-24g  | Drawer accessible after unlock   | PASS    | PASS |

### I – Rapid Interaction and Race Conditions

| Test ID | Scenario                         | SM-T580 | S24+ |
|---------|----------------------------------|---------|------|
| LC-25a  | Rapid start and Stop All         | PASS    | PASS |
| LC-25b  | Restart during fade-out          | PASS    | PASS |
| LC-25c  | Start followed by immediate exit | PASS    | PASS |
| LC-25d  | Start followed by task removal   | PASS    | PASS |
| LC-25e  | Immediate reopen after removal   | PASS    | PASS |
| LC-25f  | Rapid folder start and stop      | PASS    | PASS |

## Defects Found During Acceptance

### 1. Foreground Service Remained Active After Task Removal

- Device: SM-T580, API 27.
- Initial result: LC-01 failed.
- Playback stopped, but the foreground service and notification
  remained active.
- Diagnostic logging confirmed that Android allocated an additional
  service start ID for task removal without delivering it through
  `onStartCommand()`.
- Consequently, `stopSelfResult(latestStartId)` returned false.

Resolution:

- Explicitly remove the foreground notification and call `stopSelf()`
  from `onTaskRemoved()`.
- Retain the start ID guard for regular service inactivity.
- Remove temporary diagnostic logging.

Retest: PASS on both devices.

### 2. Navigation Drawer Not Scrollable

- Device: S24+, API 37.
- Initial result: LC-24d failed.
- Lower navigation items, including Exit, were inaccessible in
  landscape orientation.

Resolution:

- Apply `Modifier.verticalScroll(rememberScrollState())` to
  `ModalDrawerSheet`.
- Preserve existing navigation and lock behavior.
- Allow the entire drawer, including its header, to scroll.

Retest:

- Complete test group H passed on the S24+.
- Targeted regression tests LC-24c, LC-24d, LC-24e, LC-24g,
  LC-08, LC-11 and LC-22a passed on the SM-T580.
- Drawer Back navigation remained functional.
- Scrolling was not necessary on the tablet because all items fit.

## Accepted Test Limitations and Residual Risks

### Pending Folder Load

LC-04, LC-12b, LC-14b and LC-15b could not be verified
deterministically through manual interaction.

A folder containing approximately 1,000 MP3 files was used on
the SM-T580. Even after a cold application start, an actual
pending asynchronous folder load could not be reliably
distinguished from subsequent player preparation.

Further manual attempts on the faster S24+ were deliberately
omitted.

Rapid folder playback start and stop (LC-25f) passed on both
devices. This verifies observable behavior but does not prove
that cancellation occurred during an actual pending load.

Deterministic cancellation tests remain part of the deferred
instrumented playback lifecycle test work.

### Rapid Reopen After Task Removal

The unconditional service stop in `onTaskRemoved()` introduces
a potential race with an immediately following application
reopen and playback start.

Repeated manual tests (LC-25e) passed on both devices.
The residual timing risk is accepted, not considered eliminated.

### Manually Paused Playback

A manually paused sound does not require a foreground service.
Cleanup after task removal therefore also relies on best-effort
Activity lifecycle handling when no service is running.

Android does not guarantee delivery of `Activity.onDestroy()`
in every termination scenario.

LC-07 passed on both devices, including the observed reset of
paused playback. This does not constitute a platform-wide
guarantee of callback delivery.

## Acceptance Conclusion

**PASS with accepted test limitations.**

All executed acceptance scenarios passed after the identified
defects were corrected.

No acceptance-blocking defects remain.

The pending folder load scenarios are explicitly excluded from
the verified coverage and remain deferred instrumented tests.

The final automated quality gate is performed separately before
the feature commit.

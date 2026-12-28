# SAF Restore Performance Acceptance

Date: 2026-12-28

Branch: `fix/saf-restore-performance`, based on `59b8ca5`.

## Scope and cause

The external ZIP restore on SM-T580 (Android 8.1 / API 27) took
approximately 70-72 minutes during the earlier UF-08 acceptance.
The original backup contained 1,058 audio files (77.03 MiB uncompressed),
including a folder with 1,001 small number MP3s (20.6 MiB).

Source inspection confirmed that `FullBackup.storeExternalAudio()`
repeatedly called `DocumentFile.listFiles()` and inspected each existing
document's name. AndroidX DocumentFile 1.1.0 implements each name lookup
as a separate provider query. For 1,001 distinct files in one initially
empty folder, the collision search alone performs 500,500 name lookups.

The same 250-file input took approximately 270 seconds on both the
external SD card and internal shared storage via SAF. This does not
support SD-card write speed as the primary cause for this workload.
Individual operation durations were not instrumented.

The fix uses one batched directory query per used directory in the
normal restore path, a restore-local directory index and a validation
query per newly created document. The case-insensitive collision search
is local; IDs remain case-sensitive. Detectable query errors abort the
restore. Unexpected create results are not blindly written or deleted.

## Test data and method

- SM-T580: Android 8.1 / API 27, debug build, external SD and internal
  shared storage via SAF.
- S24+ (SM-S926B): API 37 reference device, debug build, internal shared
  storage via SAF.
- Three single-FOLDER-board test archives with 10, 100 and 250 short
  number MP3s, respectively, and the original UF-08 backup.
- Original backup: `UF08-before-test-SM-T580.zip`.
  Verified SHA-256:
  `31E7446CBC8B4D444AC8C9E8248608DEB48B0C48795E720749C8FDB6C5C555A9`.
- Baseline and comparison used ADD and separate initially empty SAF
  destinations. Manual elapsed time was measured from the final
  restore confirmation to the success message, excluding preview and
  destination selection.
- The full-size baseline is the earlier observed UF-08 restore,
  not a repeated 70-minute experiment.

## Performance acceptance: SM-T580

Times are approximate manual measurements, not controlled benchmarks.

| Test | Files | SAF destination | Baseline | Optimized | Target | Result |
| --- | ---: | --- | ---: | ---: | ---: | --- |
| P1 | 10 | SD card | 1-2 s | 1-2 s | <= 3 s | PASS |
| P2 | 100 | SD card | 55 s | 5 s | <= 15 s | PASS |
| P3 | 250 | SD card | 270 s | 11 s | <= 30 s | PASS |
| P4 | 250 | Internal shared storage | 270 s | 10 s | <= 30 s | PASS |
| P5 | 1,058 | SD card | 70-72 min | 61 s | <= 180 s | PASS |

All optimized file counts were confirmed: 10, 100, 250, 250 and 1,058.
The 10-file baseline duration was reported; a separate baseline file
count was not recorded. The 250-file SD restore was about 24.5 times
faster. The original backup was about 69.8 times faster using 71 minutes
as the midpoint of the historical baseline (98.6% elapsed-time reduction).

## Functional acceptance

| Test | Scenario and observation | Device | Result |
| --- | --- | --- | --- |
| R1 | Restored FILE and FOLDER playback; restart and playback; file counts verified | SM-T580 | PASS |
| R2 | Repeat ADD of 10-file backup into same directory; still 10 files; playback works | SM-T580 | PASS |
| R3 | Different-content collisions, numbered suffixes, case-insensitive identical-file reuse, directory collision and unrelated text file; byte comparisons passed | SM-T580 | PASS |
| R4a | File blocks requested target folder; understandable error, no crash, no new board, original file unchanged | SM-T580 | PASS |
| R4b | FAT-incompatible requested filename; provider returned renamed document; controlled error and original files byte-identical | SM-T580 | PASS |
| R5a | ADD to app-internal storage; restored board plays | SM-T580 | PASS |
| R5b | REPLACE with original backup in already populated SAF directory; playback and 1,058-file count confirmed | SM-T580 | PASS |
| R6 | Full ADD restore and repeat restore through SAF; 1,058 files both times and FILE/FOLDER playback functional | S24+ | PASS |

R3: Existing `0.mp3` and `0 (1).mp3` were preserved; the restored
audio used `0 (2).mp3`. Existing `1.MP3` was reused, the directory
`2.mp3` was preserved and the restored audio used `2 (1).mp3`.
`README.txt` was unchanged. All byte comparisons passed.

R4b: A copy of the 10-file archive requested `0:invalid.mp3`.
The provider created `0_invalid (1).mp3` because `0_invalid.mp3`
already existed. The restore rejected the unexpected name. All 11
pre-existing MP3s were byte-identical after the failure; the unexpected
file remained at zero bytes. This is the intended conservative handling
of an unverified create result.

R6: Approximately 60 seconds was reported during the S24+ test; no
per-run benchmark or historical comparison was recorded.

## Automated coverage and limitations

All JVM tests and ktlint passed. The ten new
`RestoreDirectoryIndexTest` cases passed with zero failures, errors
or skipped tests. They cover empty and populated indexes, all document
types, first-match collision semantics, case-sensitive document IDs,
invalid metadata, duplicate IDs, Unicode matching against the previous
search, 1,000 entries and independent directory indexes.

| Acceptance criterion | Evidence |
| --- | --- |
| SAF-01: Empty destination | P1-P5, R1 |
| SAF-02: Identical file reuse | R2, R5b, R6 |
| SAF-03: Different content and suffix | R3 |
| SAF-04: Case-insensitive collisions | R3, JVM tests |
| SAF-05: Directory/non-audio entries | R3, R4a |
| SAF-06: Multiple collisions/index consistency | R3, JVM tests |
| SAF-07: Directory query failure | Fail-closed implementation reviewed; invalid index metadata tested; actual provider query failure not injected |
| SAF-08: Unexpected create result | R4b |
| SAF-09: Write failure and rollback | Existing rollback policy tests passed; code reviewed; actual stream failure not injected |
| SAF-10: FILE and FOLDER playback | R1, R6 |
| SAF-11: ADD and REPLACE | R2, R5b, R6 |
| SAF-12: App-internal restore | R5a |

No new instrumented test framework was introduced. A real provider query
failure or mid-write failure was not intentionally triggered on the
physical devices. Removing the SD card or filling storage was considered
unnecessary for this focused acceptance. Existing
`ImportRollbackPolicyTest` coverage was retained; it does not exercise
actual provider-side write failure or cleanup. Concurrent modification
by another application is not fully supported or verified.

All agreed performance targets and executed physical-device functional
scenarios passed. The non-injected failure paths remain explicitly
documented limitations, not additional successful device tests.

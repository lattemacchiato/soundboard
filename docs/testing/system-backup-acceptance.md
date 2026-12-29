# Android System Backup – Acceptance Test

## Test Environment

- Date: 2026-12-20
- Branch: `feature/disable-system-backup`
- Base commit: `7349f37`
- Application: Soundboard NG 1.7.1-dev (1007001)
- Package: `de.lattemacchiato.soundboardng.debug`
- Devices:
  - Samsung Galaxy Tab A (SM-T580), Android 8.1, API 27
  - Samsung Galaxy S24+ (SM-S926B), Android 17, API 37

## Results

| ID    | Test case                        | API 27 | API 37       |
|-------|----------------------------------|--------|--------------|
| SB-01 | Merged debug and release manifest| PASS   | PASS         |
| SB-02 | Backup rules                     | PASS   | PASS         |
| SB-03 | Update existing installation     | PASS   | PASS (smoke) |
| SB-04 | Installed package flags          | PASS   | PASS         |
| SB-05 | Uninstall and reinstall          | PASS   | PASS         |
| SB-06 | ZIP backup and restore           | PASS   | PASS (smoke) |
| SB-07 | JSON export and import           | PASS   | NOT RUN      |
| SB-08 | Persistence across app restart   | PASS   | NOT RUN      |

SB-01 and SB-02 are shared static checks.

## Observations

- Both merged manifests disable Android system backup.
- Both backup rule files exclude all nine storage domains.
- Normal updates preserve boards, settings, editing lock and audio.
- On API 27, configuration file hashes remained unchanged after
  the update and the subsequent process restart tests.
- Neither device had the ALLOW_BACKUP flag after the update.
- Both fresh installations started without previous private app data.
- Both ZIP backups were copied to Windows and passed integrity checks.
- ZIP restore recovered six boards on API 27 and four on API 37,
  including global settings and functional audio references.
- On API 27, JSON roundtrip restored the configuration and preserved
  the count of 1,071 internal audio files.
- Local configuration recovery remained functional.
- On API 37, the notification permission and explanation flag
  survived the update. After reinstall, the explanation and
  Android permission request appeared again.

## Scope and Limitations

Full regression testing was performed on API 27. Testing on API 37
was deliberately reduced to platform-specific risks and representative
update and ZIP restore smoke tests.

SB-07 and SB-08 were not repeated on API 37 because the application
persistence and import/export implementations were unchanged.

No actual Android cloud backup, cloud restore or device-to-device
transfer was attempted. Proprietary manufacturer transfer tools
were outside the test scope.

Clean reinstall behavior does not independently prove that an
actual system backup restore was prevented.

## Conclusion

All executed tests passed. No defects or corrective changes
were required during device acceptance.

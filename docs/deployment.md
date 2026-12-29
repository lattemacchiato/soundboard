# Deployment — Soundboard NG

Release management and derived version synchronization are automated through GitHub Actions. Android signing, physical-device acceptance and binary publication remain local maintainer operations.

See [github-workflows.md](github-workflows.md) and [secrets.md](secrets.md).

## Rollout status

The automated release procedure was integrated into `develop` and `main`
on 2026-12-16. Local regression tests, GitHub CI validation, release PAT
provisioning and activation of the repository-wide Actions security
settings are complete.

The procedure documented below is now the standard release procedure.

Production end-to-end validation remains pending and must be completed
during the next legitimate release. Do not create artificial releases
solely to test the automation.

## Release policy

- Develop each change on a separate feature or fix branch.
- Run the full quality gate (`bash scripts/check-all.sh`) before commits, merges, and releases.
- Squash-merge feature PRs into `develop`; promote `develop` to `main` through a PR with a normal merge commit.
- Use **normal merge commits** for release PRs (do not squash or rebase them).
- A push to `main` starts Release Please. The release is created only after its release PR is merged.
- Do not publish an APK until a **signed release build** has been installed and smoke-tested on a physical device.
- Never commit keystores, passwords, or signing configuration containing secrets.

## 1. Finish a feature or fix

On the feature or fix branch, run:

```bash
bash scripts/check-all.sh
git diff --check
git status -sb
```

The quality gate includes release script regression tests, derived version consistency, `./gradlew check` and a debug APK build. See [development-workstations.md](development-workstations.md) for workstation-specific commands.

Commit and push the branch, open a PR targeting `develop` with a Conventional Commit title, and squash-merge after validation. Do not release directly from a feature branch.

## 2. Promote `develop` to `main`

```bash
git switch develop
git fetch origin
git pull --ff-only origin develop
bash scripts/check-all.sh
git status -sb
git log --oneline origin/main..origin/develop
git diff --stat origin/main...origin/develop
gh pr create --base main --head develop
```

Use a Conventional Commit PR title. Review the PR, resolve conflicts and repeat applicable checks. Merge using a normal merge commit, not squash or rebase. Do not push directly to `main`. The resulting push triggers Release Please.

## 3. Prepare the Release Please PR

Release Please creates or updates a PR titled `chore(main): release X.Y.Z`, updating `version.txt`, `.release-please-manifest.json` and `CHANGELOG.md`.

The Release Please workflow invokes the reusable synchronization workflow. It validates the PR, checks out its exact head commit and uses trusted scripts from `main` to synchronize `app/build.gradle.kts` and `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`. If necessary, it commits and pushes the derived files using the release PAT. No local synchronization commit is required.

### Verify automatic synchronization

```bash
gh run list --workflow release-please.yml --limit 5
gh pr list --base main --state open
```

Inspect the relevant run and release PR, replacing the example number with the actual PR number:

```bash
gh pr view 42 --json number,title,headRefName,headRefOid,statusCheckRollup
gh pr diff 42 --name-only
gh pr checks 42 --watch
```

Confirm that Release Please and synchronization succeeded, the version and Fastlane notes are correct, no unexpected files changed, and `build` and `conventional-commit` pass for the current PR head. Review the actual PR diff, including the generated changelog.

Initial CI may fail before synchronization finishes. The synchronization commit triggers new PR checks. Older failed or cancelled runs do not justify bypassing checks on the current head.

### Recover from failed synchronization

Inspect the failed job and correct its cause. See [secrets.md](secrets.md) for authentication recovery. Dispatch the same synchronization logic manually from `main`, replacing 42 with the actual PR number:

```bash
gh workflow run sync-release-version.yml --ref main -f pr_number=42
gh run list --workflow sync-release-version.yml --limit 5
```

If the PR changes during synchronization, inspect its current state before retrying. Do not force-push, bypass branch protection or manually dispatch CI as a substitute for normal PR checks. Local modifications to release PRs are restricted to exceptional recovery
operations and the deliberate editorial preparation of What's New content
described below.

### Prepare version-specific What's New content (UF-08)

What's New is an optional, offline, user-facing release notification.
It is independent of the generated changelog and Fastlane release notes.

#### Editorial preparation

Before promoting `develop` to `main`, review the intended release scope
and decide whether the release warrants a What's New message.

Prepare concise English and German texts when appropriate:

- Focus on changes relevant to application users.
- Explain practical improvements rather than implementation details.
- Use understandable language and short paragraphs or bullet points.
- Describe only functionality included in the release.
- Do not accumulate messages from previous releases.
- Do not simply copy the generated technical changelog.

A release without What's New content is a valid editorial decision.

#### Assign content to the actual release version

After automatic release metadata synchronization has completed, determine
the actual release version and version code. Use the synchronized release
PR checkout, not the current `develop` version or an assumed future version.

The following commands verify the version metadata:

```bash
bash scripts/sync-version.sh --print
bash scripts/sync-version.sh --check --expect-version X.Y.Z
```

Replace `X.Y.Z` with the actual release version.

Maintain the localized message in both resource files:

| Language | Resource file                           |
|----------|-----------------------------------------|
| English  | `app/src/main/res/values/strings.xml`    |
| German   | `app/src/main/res/values-de/strings.xml` |

Use the same resource name in both files. The naming convention is
`whats_new_v<major>_<minor>_<patch>`.

For example, the English resource could contain:

```xml
<string name="whats_new_v1_8_0">Improved playback handling.\n\nThe app can now be closed from the navigation menu.</string>
```

The corresponding German resource could contain:

```xml
<string name="whats_new_v1_8_0">Verbesserte Audiowiedergabe.\n\nDie App kann jetzt über das Navigationsmenü beendet werden.</string>
```

Assign the message resource to the exact version code in:

`app/src/main/java/de/lattemacchiato/soundboardng/WhatsNewContent.kt`

For example:

```kotlin
private val releaseMessages: Map<Int, Int> =
    mapOf(
        1008000 to R.string.whats_new_v1_8_0,
    )
```

Version 1.8.0 and its example messages are illustrative only.
They do not define the next release version or its actual content.

Retain existing mappings unless their removal is a deliberate cleanup.
Only an exact version-code match can display a message. Older messages
are never used as a fallback.

For a release without What's New content, do not add a mapping for its
version code. The application automatically acknowledges that version
without displaying a dialog.

#### Review and validate editorial changes

Apply editorial changes to the current Release Please PR branch only
after successful automatic metadata synchronization.

Before committing:

- Verify the PR identity, branch, current head and synchronization status.
- Confirm that the assigned version code matches the release metadata.
- Verify that both localized resources exist and are appropriate.
- Ensure no temporary acceptance-test content or mappings remain.
- Run the full local quality gate.

Use a targeted Conventional Commit, for example:

```text
chore: prepare localized What's New content for release X.Y.Z
```

Do not manually change `version.txt`, Gradle version literals,
the Release Please manifest, generated changelogs or release tags
as part of this editorial operation.

After pushing the editorial commit, review the complete release PR diff
again. Verify that automatic synchronization remains valid and that all
required checks pass for the new current head.

Do not force-push or bypass branch protection. If Release Please updates
the PR concurrently, inspect the new head and revalidate the content
assignment before continuing.

The editorial integration with the automated Release Please workflow
has not yet been validated through an actual release. Validate branch
permissions, commit handling, synchronization behaviour and required
checks during the first regular release containing UF-08.

Do not create an artificial release solely to validate this workflow.

## 4. Merge the release PR

After synchronization, completion of the What's New editorial decision
and successful required checks for the current head, use
**Merge pull request** (normal merge, not squash or rebase). Release Please creates the GitHub Release and tag `vX.Y.Z`.

```bash
gh run list --workflow release-please.yml --limit 5
gh release view vX.Y.Z
git switch main
git pull --ff-only origin main
git fetch origin --tags
git status -sb
git show -s --format='%h %s' vX.Y.Z
git rev-parse HEAD
git rev-parse 'vX.Y.Z^{commit}'
bash scripts/sync-version.sh --print
bash scripts/sync-version.sh --check --expect-version X.Y.Z
```

Replace `X.Y.Z` with the actual version. Confirm that the checkout corresponds to the tagged release commit. If `main` has advanced, use a clean checkout of the tagged commit instead. Run `bash scripts/check-all.sh` before building production artifacts. A GitHub Release alone does not establish that signed binaries have been built or tested.

## 5. Build and verify the signed APK locally

A local `keystore.properties` supplies the release signing credentials; see `keystore.properties.example`. Keep the real file and keystore out of Git.

```bash
./gradlew clean assembleRelease
ls -lh app/build/outputs/apk/release/
```

Verify the APK rather than assuming that `assembleRelease` produced a signed artifact:

```bash
APKSIGNER="$(find "$HOME/Android/Sdk/build-tools" -name apksigner -type f | sort -V | tail -n 1)"
"$APKSIGNER" verify --verbose --print-certs \
  app/build/outputs/apk/release/app-release.apk
```

Check for `Verifies`, the expected signer certificate, and an appropriate signing scheme. **APK Signature Scheme v2 is sufficient for Android 8.1 (API 27)**; v1 is not mandatory for that device. A build intended to support Android versions below 7.0 must also meet their signing requirements. Java native-access warnings from the verification tool are not by themselves APK signature failures.

## 6. Install and smoke-test on the physical device

```bash
adb devices
adb install -r app/build/outputs/apk/release/app-release.apk
```

Expect `Success`. `-r` updates the installed app while preserving its data. If `INSTALL_FAILED_UPDATE_INCOMPATIBLE` appears, **do not uninstall**; investigate certificate compatibility first.

Minimum smoke test:

1. Confirm the displayed version is correct.
2. Confirm existing boards and sounds remain present.
3. Play FILE and FOLDER sounds.
4. Create a Full ZIP Backup containing folder sounds.
5. Save the ZIP outside the app before restoring it; then restore and verify playback.

Add targeted regression tests for the changes included in the release. Preserve compatibility with existing boards, audio references and supported backup formats.

Verify What's New behaviour using the actual signed release artifact:

- For a release with assigned content, verify the displayed version,
  intended localized message and explicit acknowledgement.
- Restart the application and verify that the acknowledged message
  does not appear again.
- For a release without assigned content, verify that no What's New
  dialog appears.
- Confirm that existing boards, sounds and settings remain intact.

Use an installation that has not already acknowledged the tested version.
Do not clear production application data merely to reproduce the dialog.

See [UF-08 acceptance](testing/uf-08-acceptance.md) for the detailed
feature acceptance procedure and its limitations.

## 7. Publish the tested APK to the existing GitHub Release

Prepare a clearly named copy and verify it is byte-for-byte identical to the tested APK:

```bash
mkdir -p dist
cp app/build/outputs/apk/release/app-release.apk dist/Soundboard-NG-vX.Y.Z.apk
sha256sum app/build/outputs/apk/release/app-release.apk dist/Soundboard-NG-vX.Y.Z.apk
git status --short
```

`dist/` is a local distribution directory, not a source-code commit. The two SHA-256 values must match.

Using an authenticated GitHub CLI (`gh auth status`):

```bash
gh release upload vX.Y.Z dist/Soundboard-NG-vX.Y.Z.apk \
  --repo lattemacchiato/soundboard

gh release view vX.Y.Z \
  --repo lattemacchiato/soundboard \
  --json assets \
  --jq '.assets[] | "\(.name) (\(.size) bytes)"'
```

Do not use `--clobber` by default; an existing asset should not be silently overwritten. Verify the uploaded asset name and size against the locally tested APK.

## Versioning and Conventional Commits

`version.txt` is the release version source of truth; Release Please updates it. `scripts/sync-version.sh` derives:

```text
version.txt
  -> app/build.gradle.kts: versionName and versionCode
  -> fastlane/metadata/android/en-US/changelogs/<versionCode>.txt
```

`versionCode = major * 1000000 + minor * 1000 + patch`. Keep `versionName` and `versionCode` as literal values in Gradle if downstream F-Droid tooling parses them. The synchronization script validates version format, Android version code range, release metadata consistency, Gradle assignments and generated release notes. Notes are limited to 500 Unicode code points including the final newline.

| Command                                                       | Purpose                          |
|---------------------------------------------------------------|----------------------------------|
| `bash scripts/sync-version.sh`                                | Synchronize derived files        |
| `bash scripts/sync-version.sh --check`                        | Check without writing            |
| `bash scripts/sync-version.sh --print`                        | Print version and version code   |
| `bash scripts/sync-version.sh --check --expect-version X.Y.Z` | Also verify the expected version |

The optional `--expect-version X.Y.Z` argument works with all three modes. `--print` is not a full consistency check. Both `scripts/test-sync-version.sh` and `scripts/test-sync-release-pr.sh` are included in the quality gate and CI.

| Commit subject                                 | Release effect                          |
|------------------------------------------------|-----------------------------------------|
| `feat: ...`                                    | Minor version                           |
| `fix: ...`, `perf: ...`                        | Patch version                           |
| Breaking-change marker                         | Depends on Release Please configuration |
| `docs:`, `chore:`, `ci:`, `refactor:`, `test:` | Normally no release by themselves       |

Consult `release-please-config.json` for the actual versioning policy; older pre-1.0 guidance is not applicable to current 1.x releases.

## Signing and distribution compatibility

Android update compatibility depends on package ID and signing identity. Preserve the existing production keystore and credentials securely; never upload them to GitHub.

- **GitHub Release APK:** signed locally with the project release key.
- **Google Play:** signed AAB uploaded manually through Play Console. Account for Play App Signing when assessing compatibility with locally signed APKs.
- **f-droid.org:** normally builds and signs with its own key; its distribution is not automatically interchangeable with GitHub APKs. Reproducible-build workflows may offer a route to matching signatures.

See [secrets.md](secrets.md) for signing credential management and recovery.

## Other distribution paths

### Google Play

Soundboard NG is publicly available on [Google Play](https://play.google.com/store/apps/details?id=de.lattemacchiato.soundboardng).

Version v1.7.1 (versionCode 1007001) was submitted to Closed Alpha testing on 2026-12-06. Public availability on the production track was confirmed on 2026-12-14.

Future releases may be tested in a closed testing track before production rollout.

Build the signed AAB locally from the same verified release commit:

```bash
./gradlew bundleRelease
ls -lh app/build/outputs/bundle/release/
jarsigner -verify -verbose -certs app/build/outputs/bundle/release/app-release.aab
keytool -printcert -jarfile app/build/outputs/bundle/release/app-release.aab
```

Confirm the intended signing identity, package identity, versionName and versionCode. Upload manually through Play Console. Review the track, release notes, rollout settings and warnings before submission. Confirm actual review and availability separately. No GitHub workflow uploads or promotes a Play release.

#### Store metadata and screenshots

The canonical source for store listing metadata is `fastlane/metadata/android/`. Maintain English (`en-US`) and German (`de-DE`) listings in the repository.

    fastlane/metadata/android/
      en-US/
        title.txt
        short_description.txt
        full_description.txt
        changelogs/
          <versionCode>.txt
        images/
          icon.png
          featureGraphic.png
          phoneScreenshots/
          tenInchScreenshots/
      de-DE/
        title.txt
        short_description.txt
        full_description.txt
        images/
          icon.png
          featureGraphic.png
          phoneScreenshots/
          tenInchScreenshots/

Maintenance rules:

- Store text files use UTF-8 without BOM and LF line endings.
- Keep the English and German descriptions consistent with the released functionality.
- Respect Google Play limits: 30 characters for the title, 80 for the short description and 4000 for the full description.
- Use identical app icons (512 x 512 pixels) and feature graphics (1024 x 500 pixels) in both locales.
- Maintain eight phone screenshots and eight tablet screenshots per locale, using numbered filenames to preserve the intended display order.
- Use authentic screenshots of the released application and preserve the original image quality.
- Reference store screenshots directly from the README rather than maintaining duplicate image files.
- Keep additional documentation screenshots under `docs/screenshots/`.
- Release automation generates English release notes in `en-US/changelogs/`. German release notes are not generated automatically.

Update the repository metadata first, then transfer the intended changes manually to Play Console. Verify the approved listing and its public presentation. If changes are made during the Play Console review process, synchronize the final approved metadata back into the repository.

Store listing updates are independent of binary releases. No GitHub workflow uploads store metadata or screenshots to Google Play.

### F-Droid

The repository contains F-Droid-related metadata and scripts, including `scripts/fdroid-publish.sh` and `fdroid/` files. Confirm current paths, configuration and URLs before using optional self-hosted publication. Historical configuration may reference `508-dev` or `dev.co508.soundboard` instead of `de.lattemacchiato.soundboardng`.

Official f-droid.org submission is separate. As of 2026-12-14, the submission is pending review and Soundboard NG is not yet available through the official F-Droid catalog.

Consult current submission requirements and validate metadata, package identity, build configuration and signing or reproducibility requirements. Publishing a GitHub Release or a Google Play release does not establish F-Droid acceptance.

## 8. Complete the release and synchronize branches

Synchronize `main` and integrate released version metadata back into `develop` using the agreed PR workflow. Preserve released metadata and resolve conflicts carefully. Run the full quality gate and confirm local and remote branches are synchronized before continuing development. Review obsolete release branches and delete them only after confirming they are merged and no longer needed. Record acceptance results and actual publication status for each channel.

## Troubleshooting and safeguards

- **Authentication fails:** inspect the PAT and repository secret configuration in [secrets.md](secrets.md).
- **Synchronization fails:** correct the cause and use the manual synchronization workflow if appropriate.
- **Initial version check fails:** wait for synchronization and inspect checks for the current head.
- **Release PR checks stay pending:** inspect PAT-triggered PR events, GitHub Actions and branch protection. Do not bypass checks.
- **PR changes during synchronization:** inspect its current state before retrying.
- **Google Play review pending:** distinguish submission from approval and availability.
- **No local tag after release:** `git fetch origin --tags`.
- **Unsigned APK:** inspect `keystore.properties` and verify with `apksigner` before installing.
- **Signature mismatch on update:** do not uninstall until app data has been backed up and signing identities compared.
- **APK upload conflicts:** inspect existing release assets; do not overwrite them without an explicit decision.
- **Never manually create a release tag during the normal Release Please flow.** Manual release recovery requires its own coordinated procedure to avoid desynchronizing the release manifest.

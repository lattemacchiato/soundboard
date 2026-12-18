# GitHub Workflows

This document describes the GitHub Actions architecture of Soundboard NG.
For the operational release procedure, see [deployment.md](deployment.md).
For authentication and token management, see [secrets.md](secrets.md).
For supply-chain security, see [supply-chain.md](supply-chain.md).

## Rollout Status

The automated release synchronization architecture was integrated into
`develop` and `main` on 2026-12-16.

The following rollout steps are complete:

- Local regression tests on Windows and Ubuntu.
- Static workflow validation and GitHub CI validation.
- Provisioning the `RELEASE_PLEASE_TOKEN` repository secret.
- Integration of the workflows into `develop` and `main`.
- Activation of the repository-wide Actions security settings.
- Successful workflow execution after the security settings were activated.

The automated release procedure is now the standard procedure.

Production end-to-end validation remains pending until the next
legitimate release. This includes authenticated release PR creation,
automatic synchronization of derived version files, CI triggering,
maintainer approval, merge, tagging and GitHub release creation.

Do not create artificial releases solely to test the automation.

## Workflow Overview

| Workflow                   | Trigger                                                        | Purpose                                                        |
|----------------------------|----------------------------------------------------------------|----------------------------------------------------------------|
| `ci.yml`                   | Pull requests, pushes to `main` and `develop`, manual dispatch | Regression tests, version consistency, code quality, debug APK |
| `pr-title.yml`             | PR opened, edited, reopened or synchronized                    | Conventional Commit title validation                           |
| `release-please.yml`       | Push to `main`, manual dispatch                                | Release PR management, GitHub tags and releases                |
| `sync-release-version.yml` | Reusable workflow call, manual dispatch                        | Validate a release PR and synchronize derived version files    |

The obsolete `release.yml` placeholder has been removed.
No workflow automatically signs or publishes Android binaries to
Google Play or F-Droid.

## Continuous Integration

The CI workflow performs the following checks:

1. Test the version synchronization script, including symbolic links.
2. Test release PR validation.
3. Check consistency of derived version files.
4. Run ktlint.
5. Run unit tests.
6. Run Android lint.
7. Assemble a debug APK.
8. Upload the debug APK as a CI artifact.

The debug APK artifact is retained for 14 days. It is not a signed
production release artifact.

The local equivalent is `scripts/check-all.sh`. See
[development.md](development.md) for the required development quality
gate and [tooling.md](tooling.md) for the toolchain.

## Pull Request Title Validation

The `pr-title.yml` workflow validates PR titles against the project's
Conventional Commit pattern.

Feature and fix PRs are normally squash-merged into `develop`, making
the PR title the resulting commit subject. Normal merge commits from
`develop` into `main` preserve those commit subjects for Release Please.

The title check deliberately uses a plain Bash regular expression
instead of an external action. It requires neither a repository
checkout nor network access.

The PR title is passed to the script through an environment variable
rather than interpolated directly into shell code.

## Release Automation

### Release Please

The `release-please.yml` workflow runs on pushes to `main` and can also
be dispatched manually from `main`.

It uses:

- `release-please-config.json` as the active configuration.
- `.release-please-manifest.json` as the release manifest.
- `RELEASE_PLEASE_TOKEN` for authenticated GitHub write operations.

Release Please creates or updates the release PR, including:

- `version.txt`
- `.release-please-manifest.json`
- `CHANGELOG.md`

When the action returns a release PR with a positive integer PR
number, the workflow calls `sync-release-version.yml`.

If the action returns no PR output or reports PR number `0` (no
code changes), synchronization is skipped successfully. Invalid PR
numbers cause the workflow to fail.

After the release PR is manually merged, Release Please creates the
corresponding Git tag and GitHub Release.

### Release Version Synchronization

The `sync-release-version.yml` workflow is shared by automatic release
synchronization and manual recovery.

It runs only in the `main` workflow context and checks out the trusted
synchronization scripts from the triggering commit.

The synchronization procedure:

1. Validate the release PR using `scripts/sync-release-pr.sh`.
2. Determine its head branch, exact head SHA and expected version.
3. Check out the validated release commit.
4. Run the trusted `scripts/sync-version.sh` against that worktree.
5. Verify the synchronized version files.
6. Stage only the permitted derived files.
7. Commit changes if synchronization is necessary.
8. Revalidate the release PR before pushing.
9. Push the synchronization commit using the release PAT.

The PR validator checks the PR number, state, draft status, repositories,
base branch, authenticated author, pending-release label, head branch,
head SHA and release title.

The expected version is extracted from the release PR title and checked
against the release metadata.

The derived files are:

- `app/build.gradle.kts`
- `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`

The synchronization script checks consistency between `version.txt`,
the release manifest and the latest changelog entry.

No commit is created if the derived files are already synchronized.

The workflow uses a normal fast-forward push. It does not force-push
the release branch. If the PR changes during synchronization, the
workflow fails rather than intentionally overwriting newer changes.

### Release PR CI

The fine-grained PAT is used for Release Please and the synchronization
push so that normal pull request events can trigger CI without the
restrictions associated with bot-generated `GITHUB_TOKEN` events.

The initial release PR may trigger CI before its derived files have
been synchronized. That initial version check may fail.

This is acceptable: the synchronization commit triggers a new PR
validation run, and the required checks must pass for the current PR
head before merging.

The synchronization workflow does not manually dispatch CI.

### Manual Recovery

If automatic synchronization fails, inspect the failed workflow and
resolve its underlying cause first.

Release Please normally returns no PR output when an existing release
PR remains unchanged. Rerunning Release Please alone may therefore
not retry a previously failed synchronization. Use the manual
recovery workflow in this case.

The `Sync release version` workflow can then be dispatched from `main`
using the open release PR number:

    gh workflow run sync-release-version.yml --ref main -f pr_number=42

Replace `42` with the actual release PR number.

The manual dispatch uses the same validation and synchronization logic
as the automatic workflow.

Do not bypass required checks, force-push release branches or manually
create release tags to work around a synchronization failure.

See [deployment.md](deployment.md) for the operational release and
recovery procedure.

## CI Concurrency

Normal pull requests use a PR-specific concurrency group. A newer run
can cancel an older run in the same group.

Release PRs use a concurrency group that additionally includes the PR
head SHA. They are identified by the Release Please head-branch prefix.

This prevents a delayed run for an older release commit from cancelling
the validation run for a newer release commit.

Runs for the same release commit may still cancel one another.
Different release commits may be validated concurrently.

Pushes to `main` retain branch-specific concurrency without cancelling
an already running job. Other branch and manual CI runs retain the
existing ref-based concurrency behavior.

## Branch Protection

The `main` branch requires the following GitHub Actions checks:

- `conventional-commit`
- `build`

Strict status checks require the PR branch to be up to date before
merging.

Release PRs are merged manually after successful validation. No workflow
automatically approves or merges a PR.

The release automation does not change the existing branch protection
configuration.

## Workflow Security

All active workflows explicitly restrict `GITHUB_TOKEN` permissions to:

    permissions:
      contents: read

The release PAT provides the separate write access required by the
release workflows. A missing or invalid PAT must not silently fall back
to `GITHUB_TOKEN`.

All external action references are pinned to full commit SHAs.
Local reusable workflows are referenced by their repository paths.

Harden-Runner is used in audit mode in CI, Release Please and release
version synchronization.

The PR title workflow deliberately remains free of external actions.

All checkout steps use `persist-credentials: false`.

The `main` context checks are operational safeguards, not an
independent security boundary against users who can modify trusted
workflow code. Repository write access and workflow changes must
therefore remain controlled.

Audit mode provides network visibility but does not enforce an
outbound network allowlist.

Repository-wide SHA-pinning enforcement and restrictive default
workflow permissions have been active since 2026-12-16.

See [supply-chain.md](supply-chain.md) for the security policy and
[secrets.md](secrets.md) for token management.

## Repository Templates

The repository retains the following lightweight collaboration
templates:

- `.github/PULL_REQUEST_TEMPLATE.md`
- `.github/ISSUE_TEMPLATE/bug_report.yml`
- `.github/ISSUE_TEMPLATE/feature_request.yml`
- `.github/ISSUE_TEMPLATE/docs_request.yml`
- `.github/ISSUE_TEMPLATE/config.yml`

Keep these templates concise and focused on reproducibility,
validation and relevant risks.

## Optional Security and Collaboration Features

The following inherited templates are optional and are not part of
the active workflow architecture:

- `extras/github/gitleaks.yml.example`
- `extras/github/dependency-review.yml.example`
- `extras/github/CODEOWNERS.example`
- `extras/github/community/DISCUSSION_TEMPLATE/questions.yml`

Enable secret scanning or Dependency Review only after deciding how
findings will be reviewed and maintained.

Dependency Review requires GitHub's dependency graph and is primarily
a dependency-change, vulnerability and license reporting mechanism.

Enable CODEOWNERS only with real maintainers or teams and after
considering its interaction with required reviews.

Use discussion templates only if GitHub Discussions becomes part of
the project's support or feedback process.

No additional scanners, ownership rules or collaboration workflows
are introduced by the release automation changes.

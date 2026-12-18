# Dependency Supply-Chain Policy

## Renovate

`renovate.json` sets `minimumReleaseAge: "7 days"` — Renovate holds a new
dependency release for 7 days before opening a PR for it, giving the
ecosystem time to catch and report problems. Renovate understands Gradle
version catalogs natively, so it opens PRs directly against
`gradle/libs.versions.toml` without extra configuration.

Unlike Bun/uv/pnpm/Bundler (the devkit's other package managers), Gradle has
no first-party cooldown flag of its own — Renovate's `minimumReleaseAge` is
the enforcement point for this project, not a per-tool setting.

## Locked, Verified Builds

- The Gradle wrapper (`gradle/wrapper/gradle-wrapper.properties`) pins an
  exact Gradle version with `distributionSha256Sum`, so CI and every
  contributor build with the same, integrity-checked Gradle — never a
  floating "latest."
- `gradle/libs.versions.toml` pins every dependency to an exact version
  (Gradle version catalogs don't support ranges the way some ecosystems do
  by convention, and this repo doesn't opt into ranges).
- CI uses the committed wrapper and version catalog. Explicit dependency
  versions are pinned; this alone does not guarantee a fully locked or
  independently verified transitive dependency graph.

## Bumping A Pinned Version

Prefer letting Renovate open the PR (it respects the 7-day cooldown
automatically). If bumping by hand — e.g. an urgent fix — is unavoidable:

1. Check the new version's release notes for breaking changes.
2. Update the version in `gradle/libs.versions.toml`.
3. Run the full quality gate (`bash scripts/check-all.sh`).
4. Update `docs/tooling.md`'s pinned-version table and its "set" date.
5. Note the exception (why it skipped the cooldown) in the PR.

## GitHub Actions Supply-Chain Security

### Action Pinning

- Pin every external GitHub Action to its full commit SHA.
- Include the corresponding release or major version in a comment
  for maintainability.
- Review action updates and their release notes before changing pins.
- Prefer supported action runtimes and avoid unrelated major-version
  upgrades during maintenance.
- Local reusable workflows are referenced by their repository paths
  and do not require external SHA pins.

SHA pinning prevents silent changes through mutable tags. It does
not establish that the pinned action is free of vulnerabilities.

### Runner Hardening

The CI, Release Please and release synchronization jobs use
`step-security/harden-runner`, pinned to a full commit SHA,
with `egress-policy: audit`.

Audit mode provides visibility into network activity. It does not
block unexpected outbound connections.

The lightweight PR-title workflow deliberately avoids third-party
actions and does not introduce an additional runner-hardening action.

### Workflow Permissions

- Declare minimal `GITHUB_TOKEN` permissions explicitly.
- Current workflows use `contents: read`.
- Disable persistent checkout credentials with
  `persist-credentials: false`.
- Do not grant write permissions to ordinary PR validation jobs.
- Keep production signing credentials outside GitHub Actions.

### Release Automation Credentials

Release Please and release synchronization use a repository-scoped
fine-grained PAT supplied through `RELEASE_PLEASE_TOKEN`.

Grant only the permissions required for release management.
Token configuration, rotation and recovery are documented in
[secrets.md](secrets.md).

The current workflow definitions pass the PAT only to release
automation. Ordinary PR validation does not require the PAT.

The PAT acts with the identity and applicable repository privileges
of its owner. Minimal `GITHUB_TOKEN` permissions do not restrict
the separate PAT.

Repository writers who can modify executable workflows must be
trusted. A workflow-level branch check is a safeguard against
accidental execution, not an independent authorization boundary.

### Trusted Release Synchronization

The synchronization workflow:

- Requires execution from `main`.
- Loads trusted validation and synchronization scripts from the
  workflow's triggering `main` commit.
- Validates release PR identity, repository, branch, author,
  pending label, head SHA and expected version.
- Checks out the validated release commit in a separate worktree.
- Executes trusted scripts rather than scripts from the release PR.
- Restricts committed changes to the intended derived version files.
- Revalidates the PR before pushing a normal fast-forward update.

No force-push, automatic PR approval or automatic PR merge is used.

Required checks and maintainer review remain part of the release
procedure. See [github-workflows.md](github-workflows.md).

### Repository-Wide Actions Settings

The following settings were activated on 2026-12-16 after the updated
workflows had been integrated into `main`:

- Require full commit SHA pinning for external actions.
- Set default `GITHUB_TOKEN` permissions to read-only.
- Disable PR creation and approval by `GITHUB_TOKEN`.

The existing allowed-actions policy, fork approval policy and
branch protection remain unchanged.

GitHub CI and Release Please workflow execution were successfully
validated after activation of these settings.

Production end-to-end validation of the release automation remains
pending until the next legitimate release.

Do not weaken these security settings to work around release
automation failures.

## Security Workflows

Opt-in, not default:

- `extras/github/gitleaks.yml.example` — CI secret scanning. Add only when
  ready to triage baseline/historic findings.
- `extras/github/dependency-review.yml.example` — GitHub dependency-graph
  based vulnerability/license/change reporting on PRs. Requires the repo's
  dependency graph to be enabled.

## Free-Software Constraint

See `docs/tooling.md` → "Free-Software Constraint (F-Droid)" and
`DECISIONS.md` → "GPL-3, Targeting F-Droid." A dependency that isn't itself
free software is a supply-chain problem specific to this project, not just a
license-hygiene nit — it can block F-Droid distribution entirely.

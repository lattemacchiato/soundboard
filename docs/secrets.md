# Secrets

Soundboard NG operates offline and requires no API keys, backend
credentials or runtime secrets.

Project credentials are used exclusively for release management,
local Android signing and publication.

GitHub authentication and Android signing are deliberately separated.

## GitHub Actions Secrets

The release automation requires one repository secret:

| Secret                 | Purpose                                                         | Behavior if unavailable                                         |
|------------------------|-----------------------------------------------------------------|-----------------------------------------------------------------|
| `RELEASE_PLEASE_TOKEN` | Authenticate Release Please and release version synchronization | Release automation fails without falling back to `GITHUB_TOKEN` |

The secret contains a fine-grained personal access token (PAT).

No Android signing keys, signing passwords or Google Play service
account credentials are required by the active GitHub workflows.

## Release Automation Token

### Configuration

Create a fine-grained PAT with the following configuration:

| Setting             | Value                      |
|---------------------|----------------------------|
| Token name          | `soundboard-ng-release`    |
| Resource owner      | `lattemacchiato`           |
| Repository access   | Only selected repositories |
| Selected repository | `soundboard`               |
| Expiration          | No expiration              |
| Repository secret   | `RELEASE_PLEASE_TOKEN`     |

Use the following initial repository permissions:

| Permission    | Access         |
|---------------|----------------|
| Contents      | Read and write |
| Pull requests | Read and write |
| Metadata      | Read           |

All other repository and account permissions should remain disabled.

In particular, do not grant Actions, Administration, Workflows or
Checks write permissions.

The initial permission set must be confirmed during production
validation. If Release Please requires an additional permission,
identify the failing API operation before extending the token scope.

Do not grant broader permissions merely to work around an
authentication or authorization error.

### Token Creation

Open the GitHub fine-grained token settings:

https://github.com/settings/personal-access-tokens

1. Select **Generate new token**.
2. Enter the token name and an appropriate description.
3. Select **No expiration**.
4. Select `lattemacchiato` as the resource owner.
5. Restrict repository access to `soundboard`.
6. Configure the repository permissions listed above.
7. Generate the token.
8. Store it securely in the maintainer's password manager.

The token value is displayed only when it is generated.
Never store it in repository files or development documentation.

### Repository Secret

Open:

https://github.com/lattemacchiato/soundboard/settings/secrets/actions

Create a repository secret named `RELEASE_PLEASE_TOKEN` and enter
the generated token as its value.

Alternatively, use GitHub CLI in interactive mode:

    gh secret set RELEASE_PLEASE_TOKEN --repo lattemacchiato/soundboard

Enter the token at the interactive prompt.

Do not pass the token as a command-line argument, where it could
appear in shell history or process information.

Verify that the secret exists:

    gh secret list --repo lattemacchiato/soundboard --app actions

This lists secret names and metadata, not their values.

The presence of the secret does not prove that the token is valid
or that its permissions are sufficient.

## Authentication Model

All active workflows explicitly restrict their regular `GITHUB_TOKEN`
permissions to `contents: read`.

The release PAT is used by:

- `release-please.yml` for release PR management, tags and GitHub releases.
- `sync-release-version.yml` for release PR validation and pushing
  derived version-file changes.

Using a PAT allows release PR creation and synchronization pushes
to trigger normal GitHub pull request events and CI checks.

The PAT acts with the identity of its owner, not the identity of
`github-actions[bot]`.

The release PR validator determines the authenticated GitHub user
and verifies that the release PR was created by that user.

The token must therefore belong to the maintainer responsible for
the release automation.

The PAT is not required by the ordinary CI or PR title workflows.

No workflow automatically approves or merges release PRs.

## Security Boundaries

A fine-grained PAT is restricted to the selected repository and
permissions, but it still acts on behalf of its owner.

It is not restricted to particular release branches or files.

If the token owner can bypass branch protection, the token may
inherit that capability. The release automation must never
intentionally use such a bypass.

Repository secrets are not inherently restricted to specific
workflow files or branches. Control repository write access and
review workflow changes carefully.

The release workflows check that they run in the `main` context.
These checks are operational safeguards, not an independent
security boundary against someone who can modify workflow code.

Never expose the PAT to code executed from an untrusted pull request.

The synchronization workflow checks out trusted scripts separately
from the release worktree and does not execute synchronization
scripts supplied by the release PR.

All checkout steps use `persist-credentials: false`.

See [github-workflows.md](github-workflows.md) for the workflow
architecture and [supply-chain.md](supply-chain.md) for the
repository security policy.

## Token Lifetime and Rotation

The release PAT is intentionally configured without an expiration
date. This is a deliberate maintainer decision to avoid release
interruptions caused by expired credentials.

This decision accepts the increased potential exposure period
in the event of an undetected token compromise.

Risk mitigation relies on secure credential storage, least-privilege
permissions and restriction to a single repository.

Use a separate PAT for each project. Do not extend the Soundboard NG
release PAT to other repositories.

No calendar-based token rotation is required. Review the token scope
and permissions when the release architecture or security requirements
change.

Replace or revoke the token when it is no longer required, when its
permissions need to change, or when compromise is suspected.

For planned token replacement:

1. Create a replacement fine-grained PAT with the same repository
   scope and validated permissions.
2. Update the `RELEASE_PLEASE_TOKEN` repository secret.
3. Verify that the secret has been updated.
4. Validate the replacement token during the next legitimate
   release operation.
5. Revoke the previous token once the replacement is validated.
6. Update the password manager entry.

Use the same GitHub account for the replacement token so that
existing release PR author validation remains compatible.

Do not create artificial releases solely to test token rotation.

If a token is suspected of being compromised, revoke it immediately
rather than waiting for replacement validation.

## Authentication Failure Recovery

| Symptom                       | Possible cause                                                     |
|-------------------------------|--------------------------------------------------------------------|
| Missing token error           | Repository secret is absent or unavailable                         |
| HTTP 401                      | Invalid, expired or revoked token                                  |
| HTTP 403                      | Insufficient permissions, repository restrictions or rate limits   |
| HTTP 404                      | Incorrect resource or insufficient repository access               |
| Unexpected PR author          | Release PR was created by a different identity                     |
| Missing pending-release label | Unexpected release PR state or incomplete Release Please operation |

Inspect the failed workflow and identify the underlying cause.

Replace an expired or revoked token, or correct its permissions
only when the failing operation demonstrates a legitimate need.

Do not disable release PR validation, weaken branch protection
or introduce a fallback to `GITHUB_TOKEN`.

After correcting the cause, rerun Release Please or dispatch the
release synchronization workflow as appropriate.

See [deployment.md](deployment.md) for the operational procedure.

Never print a token value to diagnose an authentication failure.

## Local Android Release Signing

Android release signing remains a local maintainer responsibility.

The signing configuration and private key are not uploaded to
GitHub Actions.

For local release builds:

1. Use the existing production signing keystore.
2. Configure `keystore.properties` using
   `keystore.properties.example` as the template.
3. Keep the keystore and its credentials outside version control.
4. Build and verify signed release artifacts locally.
5. Perform the required physical-device acceptance tests before
   publication.

Do not generate a new production signing key for routine releases.

Debug builds use Android's automatically generated debug keystore
and do not require production signing credentials.

The Gradle signing configuration also supports the following
environment variables:

- `SOUNDBOARD_KEYSTORE_FILE`
- `SOUNDBOARD_KEYSTORE_PASSWORD`
- `SOUNDBOARD_KEY_ALIAS`
- `SOUNDBOARD_KEY_PASSWORD`

These variables are supported configuration inputs, not required
GitHub Actions secrets.

Without signing configuration, release builds are unsigned.
This is appropriate for external build services that sign their
own artifacts, such as the official F-Droid build infrastructure.

## Signing Key Protection and Recovery

The existing production signing identity must be preserved.

Android normally requires signing identity continuity when updating
an installed application. Losing or replacing a signing key can
prevent existing installations from receiving updates.

Maintain secure offline backups of:

- The production keystore.
- Its passwords and key alias.
- The information required to restore the signing configuration.

Keep at least one backup separate from the development workstations.

A signing key compromise requires a dedicated incident response.
The recovery options depend on the distribution channel, Android
version and signing configuration.

Do not automatically generate a replacement signing key or publish
artifacts signed with a different key.

Removing leaked credentials from Git history alone is insufficient.

## Publication Credentials

Google Play publication remains a controlled manual operation.

The active GitHub workflows do not require a Google Play Developer
API service account.

Any credentials required for optional self-hosted F-Droid publication
are managed separately from the release automation.

The official F-Droid submission process is independent of the
GitHub release PAT.

See [deployment.md](deployment.md) for the publication procedures.

## User Data Is Not Ours To Leak

The app holds URIs pointing at the user's own audio files, plus
the read grants for them.

Treat a user's sound library configuration or backup archive as
personal data. It may contain file names, paths, board names and
audio content from the user's device.

Do not attach such data to public issues without the user's
permission and appropriate sanitization.

## Maintainer and Agent Rules

- Never print the contents of `keystore.properties`, a keystore
  file or a credential-bearing environment variable.
- Never print or commit a PAT.
- If a real signing configuration, keystore or credential file
  appears staged for commit, stop and investigate.
- Use explicit staging paths rather than `git add -A` for release
  automation changes.
- Preserve the credential protection and explicit staging behavior
  of `scripts/fdroid-publish.sh`.
- Report security concerns through GitHub Private Vulnerability
  Reporting, as described in `SECURITY.md`.

## Rollout Status

The fine-grained PAT architecture has been implemented and
validated through local regression tests and GitHub CI.

The release PAT and the `RELEASE_PLEASE_TOKEN` repository secret
were provisioned on 2026-12-16.

The repository secret has been verified to exist. Its functional
validity and permissions have not yet been confirmed through a
production release operation.

Integration of the new release workflows into `develop` and `main`
and activation of the repository-wide security settings were
completed on 2026-12-16.

GitHub CI and Release Please workflow execution were successfully
validated after activation. These checks do not replace functional
validation of authenticated release write operations.

The initial token permissions, authenticated PR author validation,
release PR labels and automatic CI triggering must be confirmed
during the next legitimate release.

No signing credentials are migrated to GitHub as part of this
rollout.

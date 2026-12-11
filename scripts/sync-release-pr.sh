#!/usr/bin/env bash
set -euo pipefail

export LC_ALL=C.UTF-8

script_root=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
sync_script="$script_root/sync-version.sh"

usage() {
    echo "Usage: scripts/sync-release-pr.sh --pr-number NUMBER"
}

fail() {
    echo "Error: $*" >&2
    exit 1
}

argument_error() {
    echo "Error: $*" >&2
    usage >&2
    exit 2
}

pr_number=""

while (($# > 0)); do
    case "$1" in
        --pr-number)
            [[ -z $pr_number ]] ||
                argument_error "Duplicate --pr-number."
            (($# >= 2)) ||
                argument_error "Missing PR number."
            [[ $2 =~ ^[1-9][0-9]*$ ]] ||
                argument_error "Invalid PR number: $2"
            pr_number=$2
            shift 2
            ;;
        *)
            argument_error "Unknown argument: $1"
            ;;
    esac
done

[[ -n $pr_number ]] ||
    argument_error "--pr-number is required."

[[ -n ${GH_TOKEN:-} ]] ||
    fail "GH_TOKEN is required."

[[ -n ${GITHUB_REPOSITORY:-} ]] ||
    fail "GITHUB_REPOSITORY is required."

[[ $GITHUB_REPOSITORY =~ ^[a-zA-Z0-9._-]+/[a-zA-Z0-9._-]+$ ]] ||
    fail "Invalid GITHUB_REPOSITORY."

for tool in git gh jq; do
    command -v "$tool" >/dev/null 2>&1 ||
        fail "Required tool not found: $tool"
done

[[ -f $sync_script && ! -L $sync_script ]] ||
    fail "Trusted synchronization script not found."

echo "Validated prerequisites for $GITHUB_REPOSITORY PR #$pr_number." >&2

# Resolve the identity associated with the supplied token.
authenticated_user=$(
    gh api user --jq '.login'
) || fail "Unable to determine authenticated GitHub user."

[[ $authenticated_user =~ ^[a-zA-Z0-9-]+$ ]] ||
    fail "Invalid authenticated GitHub user."

validate_release_pr() {
    local pr_data

    pr_data=$(
        gh api "repos/$GITHUB_REPOSITORY/pulls/$pr_number"
    ) || fail "Unable to retrieve PR #$pr_number."

    jq -e 'type == "object"' <<<"$pr_data" >/dev/null ||
        fail "Invalid PR API response."

    jq -e --arg number "$pr_number" \
        '(.number | tostring) == $number' \
        <<<"$pr_data" >/dev/null ||
        fail "Unexpected PR number."

    jq -e '.state == "open"' <<<"$pr_data" >/dev/null ||
        fail "PR #$pr_number is not open."

    jq -e '.draft == false' <<<"$pr_data" >/dev/null ||
        fail "Draft PRs are not allowed."

    jq -e --arg repo "$GITHUB_REPOSITORY" \
        '.base.repo.full_name == $repo and
         .head.repo.full_name == $repo' \
        <<<"$pr_data" >/dev/null ||
        fail "Unexpected base or head repository."

    jq -e '.base.ref == "main"' <<<"$pr_data" >/dev/null ||
        fail "Unexpected base branch."

    jq -e --arg author "$authenticated_user" \
        '.user.login == $author' \
        <<<"$pr_data" >/dev/null ||
        fail "Unexpected PR author."

    jq -e 'any(.labels[]?; .name == "autorelease: pending")' \
        <<<"$pr_data" >/dev/null ||
        fail "Missing autorelease: pending label."

    head_branch=$(jq -er '.head.ref' <<<"$pr_data") ||
        fail "Missing PR head branch."

    local branch_pattern
    branch_pattern='^release-please--branches--main(--components--[a-zA-Z0-9._-]+)?$'

    [[ $head_branch =~ $branch_pattern ]] ||
        fail "Unexpected release branch."

    git check-ref-format "refs/heads/$head_branch" >/dev/null ||
        fail "Invalid release branch ref."

    head_sha=$(jq -er '.head.sha' <<<"$pr_data") ||
        fail "Missing PR head SHA."

    [[ $head_sha =~ ^[0-9a-f]{40}$ ]] ||
        fail "Invalid PR head SHA."

    local pr_title title_pattern
    pr_title=$(jq -er '.title' <<<"$pr_data") ||
        fail "Missing PR title."

    title_pattern='^chore\(main\): release ((0|[1-9][0-9]{0,3})\.(0|[1-9][0-9]{0,2})\.(0|[1-9][0-9]{0,2}))$'

    [[ $pr_title =~ $title_pattern ]] ||
        fail "Unexpected release PR title."

    expected_version=${BASH_REMATCH[1]}
}

validate_release_pr

echo "Validated release PR #$pr_number." >&2

jq -n \
    --argjson pr_number "$pr_number" \
    --arg head_branch "$head_branch" \
    --arg head_sha "$head_sha" \
    --arg expected_version "$expected_version" \
    '{
        pr_number: $pr_number,
        head_branch: $head_branch,
        head_sha: $head_sha,
        expected_version: $expected_version
    }'

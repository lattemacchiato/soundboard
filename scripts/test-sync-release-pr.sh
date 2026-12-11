#!/usr/bin/env bash
set -euo pipefail

export LC_ALL=C.UTF-8

script_root=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
sync_script="$script_root/sync-release-pr.sh"

if (($# != 0)); then
    echo "Usage: scripts/test-sync-release-pr.sh" >&2
    exit 2
fi

for tool in bash git jq mktemp mkdir rm chmod cat; do
    command -v "$tool" >/dev/null 2>&1 || {
        echo "Required tool not found: $tool" >&2
        exit 1
    }
done

temp_dir=$(mktemp -d)
trap 'rm -rf -- "$temp_dir"' EXIT

mock_bin="$temp_dir/bin"
mkdir -p "$mock_bin"

export MOCK_PR_FILE="$temp_dir/pr.json"
export MOCK_USER="test-owner"
export MOCK_USER_EXIT=0
export MOCK_PR_EXIT=0

export GH_TOKEN="dummy-test-token"
export GITHUB_REPOSITORY="test-owner/soundboard"

# Never delegate unexpected requests to the real GitHub CLI.
cat > "$mock_bin/gh" <<'MOCK'
#!/usr/bin/env bash
set -euo pipefail

case "${1:-}" in
    api)
        case "${2:-}" in
            user)
                [[ $# -eq 4 &&
                   $3 == --jq &&
                   $4 == .login ]] || exit 99

                if ((MOCK_USER_EXIT != 0)); then
                    exit "$MOCK_USER_EXIT"
                fi

                printf '%s\n' "$MOCK_USER"
                ;;
            repos/test-owner/soundboard/pulls/42)
                [[ $# -eq 2 ]] || exit 99

                if ((MOCK_PR_EXIT != 0)); then
                    exit "$MOCK_PR_EXIT"
                fi

                cat "$MOCK_PR_FILE"
                ;;
            *)
                echo "Unexpected mock API request." >&2
                exit 99
                ;;
        esac
        ;;
    *)
        echo "Unexpected mock gh command." >&2
        exit 99
        ;;
esac
MOCK

chmod +x "$mock_bin/gh"
export PATH="$mock_bin:$PATH"

[[ $(command -v gh) == "$mock_bin/gh" ]] || {
    echo "Unable to activate mock GitHub CLI." >&2
    exit 1
}

passed=0
failed=0
actual_exit=0
actual_output=""

reset_fixture() {
    export MOCK_USER="test-owner"
    export MOCK_USER_EXIT=0
    export MOCK_PR_EXIT=0
    export GH_TOKEN="dummy-test-token"
    export GITHUB_REPOSITORY="test-owner/soundboard"

    cat > "$MOCK_PR_FILE" <<'JSON'
{
  "number": 42,
  "state": "open",
  "draft": false,
  "title": "chore(main): release 1.8.0",
  "user": {
    "login": "test-owner"
  },
  "base": {
    "ref": "main",
    "repo": {
      "full_name": "test-owner/soundboard"
    }
  },
  "head": {
    "ref": "release-please--branches--main--components--soundboard-ng",
    "sha": "0123456789abcdef0123456789abcdef01234567",
    "repo": {
      "full_name": "test-owner/soundboard"
    }
  },
  "labels": [
    {
      "name": "autorelease: pending"
    }
  ]
}
JSON
}

mutate_pr() {
    jq "$1" "$MOCK_PR_FILE" > "$temp_dir/modified.json"
    mv "$temp_dir/modified.json" "$MOCK_PR_FILE"
}

run_sync() {
    actual_exit=0

    bash "$sync_script" "$@" \
        > "$temp_dir/stdout.txt" \
        2> "$temp_dir/stderr.txt" ||
        actual_exit=$?

    actual_stdout=$(cat "$temp_dir/stdout.txt")
    actual_stderr=$(cat "$temp_dir/stderr.txt")
    actual_output="$actual_stdout"$'\n'"$actual_stderr"
}

pass_test() {
    printf 'PASS: %s\n' "$1"
    passed=$((passed + 1))
}

fail_test() {
    printf 'FAIL: %s\n' "$1"
    printf '  Exit code: %s\n' "$actual_exit"
    printf '  Output:\n%s\n' "$actual_output"
    failed=$((failed + 1))
}

assert_result() {
    local name=$1
    local expected_exit=$2
    local expected_text=$3

    if [[ $actual_exit -eq $expected_exit &&
          $actual_output == *"$expected_text"* ]]; then
        pass_test "$name"
    else
        fail_test "$name"
    fi
}

assert_rejected_pr() {
    local name=$1
    local expected_text=$2

    run_sync --pr-number 42

    if [[ $actual_exit -eq 1 &&
          $actual_output == *"$expected_text"* &&
          -z $actual_stdout && $actual_stderr != *"Validated release PR #42."* ]]; then
        pass_test "$name"
    else
        fail_test "$name"
    fi
}

assert_validated_pr() {
    local name=$1
    local expected_branch=$2

    run_sync --pr-number 42

    if [[ $actual_exit -eq 0 &&
          $actual_stderr == *"Validated release PR #42."* ]] &&
        jq -e -s --arg branch "$expected_branch" '
            length == 1 and
            .[0] == {
                pr_number: 42,
                head_branch: $branch,
                head_sha: "0123456789abcdef0123456789abcdef01234567",
                expected_version: "1.8.0"
            }
        ' <<<"$actual_stdout" >/dev/null; then
        pass_test "$name"
    else
        fail_test "$name"
    fi
}

echo
echo "=== Argument validation ==="

reset_fixture
run_sync
assert_result "Missing arguments" 2 "--pr-number is required."

run_sync --unknown
assert_result "Unknown argument" 2 "Unknown argument: --unknown"

run_sync --pr-number
assert_result "Missing PR number" 2 "Missing PR number."

run_sync --pr-number abc
assert_result "Invalid PR number" 2 "Invalid PR number: abc"

run_sync --pr-number 0
assert_result "Zero PR number" 2 "Invalid PR number: 0"

run_sync --pr-number -1
assert_result "Negative PR number" 2 "Invalid PR number: -1"

run_sync --pr-number 042
assert_result "Leading zero" 2 "Invalid PR number: 042"

run_sync --pr-number 42 --pr-number 43
assert_result "Duplicate argument" 2 "Duplicate --pr-number."

run_sync --pr-number 42 extra
assert_result "Unexpected extra argument" 2 "Unknown argument: extra"

echo
echo "=== Environment validation ==="

reset_fixture
unset GH_TOKEN
run_sync --pr-number 42
assert_result "Missing token" 1 "GH_TOKEN is required."

reset_fixture
unset GITHUB_REPOSITORY
run_sync --pr-number 42
assert_result "Missing repository" 1 "GITHUB_REPOSITORY is required."

reset_fixture
export GITHUB_REPOSITORY=invalid
run_sync --pr-number 42
assert_result "Invalid repository" 1 "Invalid GITHUB_REPOSITORY."

reset_fixture
run_sync --pr-number 42
assert_result "Valid prerequisites" 0 \
    "Validated prerequisites for test-owner/soundboard PR #42."

echo
echo "=== Release PR validation ==="

reset_fixture
assert_validated_pr "PR-01: Valid release PR" \
    "release-please--branches--main--components--soundboard-ng"

reset_fixture
export MOCK_USER_EXIT=1
assert_rejected_pr "PR-02: User API failure" \
    "Unable to determine authenticated GitHub user."

reset_fixture
export MOCK_USER="invalid user"
assert_rejected_pr "PR-03: Invalid authenticated user" \
    "Invalid authenticated GitHub user."

reset_fixture
export MOCK_PR_EXIT=1
assert_rejected_pr "PR-04: PR API failure" \
    "Unable to retrieve PR #42."

reset_fixture
printf '%s\n' '{invalid json' > "$MOCK_PR_FILE"
assert_rejected_pr "PR-05: Invalid JSON" \
    "Invalid PR API response."

reset_fixture
mutate_pr '.number = 43'
assert_rejected_pr "PR-06: Wrong PR number" \
    "Unexpected PR number."

reset_fixture
mutate_pr '.state = "closed"'
assert_rejected_pr "PR-07: Closed PR" \
    "PR #42 is not open."

reset_fixture
mutate_pr '.draft = true'
assert_rejected_pr "PR-08: Draft PR" \
    "Draft PRs are not allowed."

reset_fixture
mutate_pr '.base.repo.full_name = "other-owner/soundboard"'
assert_rejected_pr "PR-09: Wrong base repository" \
    "Unexpected base or head repository."

reset_fixture
mutate_pr '.head.repo.full_name = "other-owner/soundboard"'
assert_rejected_pr "PR-10: Fork PR" \
    "Unexpected base or head repository."

reset_fixture
mutate_pr '.base.ref = "develop"'
assert_rejected_pr "PR-11: Wrong base branch" \
    "Unexpected base branch."

reset_fixture
mutate_pr '.user.login = "other-user"'
assert_rejected_pr "PR-12: Unexpected PR author" \
    "Unexpected PR author."

reset_fixture
mutate_pr '.labels = []'
assert_rejected_pr "PR-13: Missing release label" \
    "Missing autorelease: pending label."

reset_fixture
mutate_pr '.head.ref = "feature/unrelated"'
assert_rejected_pr "PR-14: Wrong head branch" \
    "Unexpected release branch."

reset_fixture
mutate_pr '.head.ref = "release-please--branches--main--components--sound..board"'
assert_rejected_pr "PR-15: Invalid Git ref" \
    "Invalid release branch ref."

reset_fixture
mutate_pr '.head.sha = "invalid-sha"'
assert_rejected_pr "PR-16: Invalid head SHA" \
    "Invalid PR head SHA."

reset_fixture
mutate_pr '.title = "feat: unrelated change"'
assert_rejected_pr "PR-17: Invalid PR title" \
    "Unexpected release PR title."

reset_fixture
mutate_pr '.title = "chore(main): release 01.8.0"'
assert_rejected_pr "PR-18: Invalid version format" \
    "Unexpected release PR title."

reset_fixture
mutate_pr '.head.ref = "release-please--branches--main"'
assert_validated_pr "PR-19: Branch without component suffix" \
    "release-please--branches--main"

echo
echo "=== Test summary ==="
printf 'PASS: %d\n' "$passed"
printf 'FAIL: %d\n' "$failed"

if ((failed != 0)); then
    exit 1
fi

#!/usr/bin/env bash
# Regression tests for sync-version.sh.
# Uses isolated, synthetic release fixtures; never modifies repository files.
#
# Usage:
#   scripts/test-sync-version.sh
#   scripts/test-sync-version.sh --require-symlinks

set -euo pipefail
export LC_ALL=C.UTF-8

# --- configuration -----------------------------------------------------------

script_root=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd -P)
sync_script="$script_root/scripts/sync-version.sh"

require_symlinks=false

case $# in
    0)
        ;;
    1)
        if [[ $1 == --require-symlinks ]]; then
            require_symlinks=true
        else
            echo "Unknown argument: $1" >&2
            exit 2
        fi
        ;;
    *)
        echo "Usage: $0 [--require-symlinks]" >&2
        exit 2
        ;;
esac

# Fixed synthetic release version, independent of the repository version.
test_version="1.7.1"
test_version_code=1007001

notes_dir="fastlane/metadata/android/en-US/changelogs"
notes_file="$notes_dir/${test_version_code}.txt"
gradle_file="app/build.gradle.kts"

# --- prerequisites -----------------------------------------------------------

for tool in bash awk sed grep cat diff cmp iconv dd \
    mktemp mkdir rm cp mv find sort xargs sha256sum \
    ln printf tr; do

    if ! command -v "$tool" >/dev/null 2>&1; then
        echo "Missing required tool: $tool" >&2
        exit 1
    fi
done

if [[ ! -f $sync_script ]]; then
    echo "Missing synchronization script: $sync_script" >&2
    exit 1
fi

# --- isolated test environment -----------------------------------------------

temp_dir=$(mktemp -d)
trap 'rm -rf -- "$temp_dir"' EXIT

worktree="$temp_dir/worktree"

passed=0
failed=0
skipped=0

actual_exit=0
actual_output=""

# --- test reporting ----------------------------------------------------------

pass_test() {
    printf 'PASS: %s\n' "$1"
    passed=$((passed + 1))
}

fail_test() {
    printf 'FAIL: %s\n' "$1" >&2

    if [[ $# -gt 1 ]]; then
        printf '      %s\n' "$2" >&2
    fi

    failed=$((failed + 1))
}

skip_test() {
    printf 'SKIP: %s (%s)\n' "$1" "$2"
    skipped=$((skipped + 1))
}

section() {
    printf '\n=== %s ===\n' "$1"
}

# --- synthetic fixtures ------------------------------------------------------

reset_fixture() {
    rm -rf -- "$worktree"

    mkdir -p "$worktree/app"
    mkdir -p "$worktree/$notes_dir"

    printf '%s\n' "$test_version" > "$worktree/version.txt"

    printf '{\n  ".": "%s"\n}\n' "$test_version" \
        > "$worktree/.release-please-manifest.json"

    cat > "$worktree/CHANGELOG.md" <<'EOF'
# Changelog

## [1.7.1](https://example.invalid/compare/v1.7.0...v1.7.1) (2026-01-02)

### Bug Fixes

* Fix audio playback

## [1.7.0](https://example.invalid/compare/v1.6.0...v1.7.0) (2026-01-01)

### Features

* Previous release feature
EOF

    cat > "$worktree/$gradle_file" <<'EOF'
android {
    defaultConfig {
        versionCode = 1007001
        versionName = "1.7.1"
    }
}
EOF

    printf 'Bug Fixes:\n\n- Fix audio playback\n' \
        > "$worktree/$notes_file"
}

# --- shared test helpers -----------------------------------------------------

run_sync() {
    actual_exit=0

    actual_output=$(
        RELEASE_WORKTREE="$worktree" bash "$sync_script" "$@" 2>&1
    ) || actual_exit=$?
}

snapshot() {
    (
        cd "$worktree"
        find . -type f -print0 |
            sort -z |
            xargs -0 sha256sum
    )
}

# --- smoke tests -------------------------------------------------------------

section "Test infrastructure"

reset_fixture

run_sync --print

expected_output=$(
    printf 'version=%s\nversion_code=%s\n' \
        "$test_version" "$test_version_code"
)

if [[ $actual_exit == 0 && $actual_output == "$expected_output" ]]; then
    pass_test "Synthetic fixture: print"
else
    fail_test "Synthetic fixture: print" \
        "Exit=$actual_exit; output=$actual_output"
fi

before=$(snapshot)

run_sync --check

after=$(snapshot)

if [[ $actual_exit == 0 &&
      -z $actual_output &&
      $before == "$after" ]]; then

    pass_test "Synthetic fixture: check without modifications"
else
    fail_test "Synthetic fixture: check without modifications" \
        "Exit=$actual_exit; output=$actual_output"
fi

run_sync

after=$(snapshot)

if [[ $actual_exit == 0 && $before == "$after" ]]; then
    pass_test "Synthetic fixture: idempotent write"
else
    fail_test "Synthetic fixture: idempotent write" \
        "Exit=$actual_exit; output=$actual_output"
fi

# --- argument validation ----------------------------------------------------

section "Argument validation"

test_arguments() {
    local name=$1
    local expected_exit=$2
    local expected_text=$3
    shift 3

    local before after

    reset_fixture
    before=$(snapshot)

    run_sync "$@"

    after=$(snapshot)

    if [[ $actual_exit == "$expected_exit" &&
          $actual_output == *"$expected_text"* &&
          $before == "$after" ]]; then

        pass_test "$name"
    else
        fail_test "$name" \
            "Expected exit=$expected_exit; actual=$actual_exit; output=$actual_output"
    fi
}

test_arguments \
    "Print mode" 0 "version_code=1007001" \
    --print

test_arguments \
    "Check mode" 0 "" \
    --check

test_arguments \
    "Print with expected version" 0 "version_code=1007001" \
    --print --expect-version 1.7.1

test_arguments \
    "Expected version before print mode" 0 "version_code=1007001" \
    --expect-version 1.7.1 --print

test_arguments \
    "Check with expected version" 0 "" \
    --check --expect-version 1.7.1

test_arguments \
    "Expected version mismatch in check mode" 1 "Version mismatch" \
    --check --expect-version 1.7.0

test_arguments \
    "Expected version mismatch in write mode" 1 "Version mismatch" \
    --expect-version 1.7.0

test_arguments \
    "Missing expected version argument" 2 "requires a version" \
    --expect-version

test_arguments \
    "Invalid expected version argument" 2 "Invalid expected version" \
    --expect-version invalid

test_arguments \
    "Duplicate expected version argument" 2 "specified more than once" \
    --expect-version 1.7.1 --expect-version 1.7.1

test_arguments \
    "Multiple execution modes" 2 "Multiple execution modes" \
    --print --check

test_arguments \
    "Unknown option" 2 "Unknown argument" \
    --unknown

test_arguments \
    "Explicit write argument rejected" 2 "Unknown argument" \
    write

test_arguments \
    "Unexpected positional argument" 2 "Unknown argument" \
    --check unexpected

# --- numeric version validation ---------------------------------------------

section "Numeric version validation"

test_version_value() {
    local name=$1
    local version_value=$2
    local expected_exit=$3
    local expected_code=${4:-}

    local before after expected_output

    reset_fixture

    printf '%s\n' "$version_value" > "$worktree/version.txt"

    before=$(snapshot)

    run_sync --print

    after=$(snapshot)

    if [[ $actual_exit != "$expected_exit" ||
          $before != "$after" ]]; then

        fail_test "$name" \
            "Expected exit=$expected_exit; actual=$actual_exit; output=$actual_output"
        return
    fi

    if [[ $expected_exit == 0 ]]; then
        expected_output=$(
            printf 'version=%s\nversion_code=%s\n' \
                "$version_value" "$expected_code"
        )

        if [[ $actual_output != "$expected_output" ]]; then
            fail_test "$name" \
                "Unexpected version output: $actual_output"
            return
        fi
    elif [[ $actual_output != *"canonical MAJOR.MINOR.PATCH"* &&
            $actual_output != *"outside the supported Google Play range"* ]]; then

        fail_test "$name" \
            "Unexpected validation error: $actual_output"
        return
    fi

    pass_test "$name"
}

test_version_value "Standard version" \
    "1.7.1" 0 1007001

test_version_value "Minimum valid versionCode" \
    "0.0.1" 0 1

test_version_value "Zero versionCode" \
    "0.0.0" 1

test_version_value "Leading zero in minor" \
    "1.08.1" 1

test_version_value "Leading zero in major" \
    "01.7.1" 1

test_version_value "Embedded whitespace" \
    "1. 7.1" 1

test_version_value "Trailing whitespace" \
    "1.7.1 " 1

test_version_value "Minor exceeds 999" \
    "1.1000.1" 1

test_version_value "Patch exceeds 999" \
    "1.7.1000" 1

test_version_value "Just below maximum versionCode" \
    "2099.999.999" 0 2099999999

test_version_value "Maximum versionCode" \
    "2100.0.0" 0 2100000000

test_version_value "Just above maximum versionCode" \
    "2100.0.1" 1

test_version_value "Major exceeds versionCode limit" \
    "2101.0.0" 1

test_version_value "Excessively large major" \
    "999999999999.0.0" 1

test_version_value "Incomplete version" \
    "1.7" 1

test_version_value "Pre-release suffix" \
    "1.7.1-beta" 1

test_version_value "Negative major" \
    "-1.7.1" 1

test_version_value "Empty version" \
    "" 1

# --- release metadata validation --------------------------------------------

section "Release metadata validation"

assert_unchanged_result() {
    local name=$1
    local expected_exit=$2
    local expected_text=$3
    shift 3

    local before after

    before=$(snapshot)
    run_sync "$@"
    after=$(snapshot)

    if [[ $actual_exit == "$expected_exit" &&
          $actual_output == *"$expected_text"* &&
          $before == "$after" ]]; then

        pass_test "$name"
    else
        fail_test "$name" \
            "Expected exit=$expected_exit; actual=$actual_exit; output=$actual_output"
    fi
}

make_gradle_stale() {
    sed -i \
        -e 's/versionCode = 1007001$/versionCode = 1007000/' \
        -e 's/versionName = "1.7.1"$/versionName = "1.7.0"/' \
        "$worktree/$gradle_file"
}

reset_fixture
assert_unchanged_result \
    "Consistent release metadata" 0 "" --check

reset_fixture
printf '{".":"1.7.1"}\n' \
    > "$worktree/.release-please-manifest.json"
assert_unchanged_result \
    "Compact manifest JSON" 0 "" --check

reset_fixture
printf '{".":"1.7.0"}\n' \
    > "$worktree/.release-please-manifest.json"
assert_unchanged_result \
    "Manifest version mismatch" 1 "Manifest version mismatch" --check

reset_fixture
rm -- "$worktree/.release-please-manifest.json"
assert_unchanged_result \
    "Missing manifest" 1 "Unsafe release path" --check

reset_fixture
printf '{".":"1.7.1"\n' \
    > "$worktree/.release-please-manifest.json"
assert_unchanged_result \
    "Malformed manifest JSON" 1 "Unexpected release manifest format" --check

reset_fixture
printf '{"other":"1.7.1"}\n' \
    > "$worktree/.release-please-manifest.json"
assert_unchanged_result \
    "Incorrect manifest package key" 1 "Unexpected release manifest format" --check

reset_fixture
printf '{".":"1.7.1","other":"1.7.1"}\n' \
    > "$worktree/.release-please-manifest.json"
assert_unchanged_result \
    "Multiple manifest package keys" 1 "Unexpected release manifest format" --check

reset_fixture
printf '{".":"1.7.1",".":"1.7.1"}\n' \
    > "$worktree/.release-please-manifest.json"
assert_unchanged_result \
    "Duplicate manifest package key" 1 "Unexpected release manifest format" --check

reset_fixture
sed -i 's/^## \[1\.7\.1\]/## [1.7.2]/' \
    "$worktree/CHANGELOG.md"
assert_unchanged_result \
    "Changelog version mismatch" 1 "Changelog version mismatch" --check

reset_fixture
rm -- "$worktree/CHANGELOG.md"
assert_unchanged_result \
    "Missing changelog" 1 "Unsafe release path" --check

reset_fixture
printf '# Changelog\n\nNo release heading.\n' \
    > "$worktree/CHANGELOG.md"
assert_unchanged_result \
    "Missing release heading" 1 "Missing or invalid release heading" --check

reset_fixture
sed -i '/^## \[1\.7\.1\]/i ## Invalid heading' \
    "$worktree/CHANGELOG.md"
assert_unchanged_result \
    "Invalid latest heading before valid release" \
    1 "Missing or invalid release heading" --check

reset_fixture
make_gradle_stale
printf '{".":"1.7.0"}\n' \
    > "$worktree/.release-please-manifest.json"
assert_unchanged_result \
    "Write rejected for inconsistent manifest" 1 "Manifest version mismatch"

reset_fixture
make_gradle_stale
sed -i 's/^## \[1\.7\.1\]/## [1.7.2]/' \
    "$worktree/CHANGELOG.md"
assert_unchanged_result \
    "Write rejected for inconsistent changelog" 1 "Changelog version mismatch"

reset_fixture
rm -- "$worktree/.release-please-manifest.json" \
    "$worktree/CHANGELOG.md"
assert_unchanged_result \
    "Print independent of manifest and changelog" \
    0 "version_code=1007001" --print

# --- Gradle version literal validation ---------------------------------------

section "Gradle version literal validation"

reset_fixture
assert_unchanged_result \
    "Valid Gradle version literals" 0 "" --check

reset_fixture
sed -i '/^[[:space:]]*versionCode =/d' \
    "$worktree/$gradle_file"
assert_unchanged_result \
    "Missing versionCode assignment" 1 "Expected exactly one" --check

reset_fixture
sed -i '/^[[:space:]]*versionName =/d' \
    "$worktree/$gradle_file"
assert_unchanged_result \
    "Missing versionName assignment" 1 "Expected exactly one" --check

reset_fixture
printf '\nversionCode = 1007001\n' \
    >> "$worktree/$gradle_file"
assert_unchanged_result \
    "Duplicate versionCode assignment" 1 "Expected exactly one" --check

reset_fixture
printf '\nversionName = "1.7.1"\n' \
    >> "$worktree/$gradle_file"
assert_unchanged_result \
    "Duplicate versionName assignment" 1 "Expected exactly one" --check

reset_fixture
printf '\nversionCode = calculateVersionCode()\n' \
    >> "$worktree/$gradle_file"
assert_unchanged_result \
    "Additional dynamic versionCode assignment" 1 "Expected exactly one" --check

reset_fixture
sed -i 's/versionCode = 1007001/versionCode = calculateVersionCode()/' \
    "$worktree/$gradle_file"
assert_unchanged_result \
    "Dynamic versionCode assignment" 1 "plain numeric version literals" --check

reset_fixture
sed -i 's/versionName = "1.7.1"/versionName = calculateVersionName()/' \
    "$worktree/$gradle_file"
assert_unchanged_result \
    "Dynamic versionName assignment" 1 "plain numeric version literals" --check

reset_fixture
rm -- "$worktree/$gradle_file"
assert_unchanged_result \
    "Missing Gradle build file" 1 "Unsafe release path" --check

reset_fixture
make_gradle_stale
assert_unchanged_result \
    "Check detects stale Gradle version" 1 "Derived version files are stale" --check

reset_fixture
expected_snapshot=$(snapshot)
make_gradle_stale

run_sync

if [[ $actual_exit == 0 &&
      $(snapshot) == "$expected_snapshot" ]]; then

    pass_test "Write restores correct Gradle version"
else
    fail_test "Write restores correct Gradle version" \
        "Exit=$actual_exit; output=$actual_output"
fi

reset_fixture
assert_unchanged_result \
    "Idempotent Gradle synchronization" 0 "version 1.7.1"

reset_fixture
make_gradle_stale
printf '\nversionCode = 1007000\n' \
    >> "$worktree/$gradle_file"
assert_unchanged_result \
    "Write rejected for duplicate Gradle assignment" 1 "Expected exactly one"

# --- changelog and Unicode validation ----------------------------------------

section "Changelog and Unicode validation"

# Explicit UTF-8 byte sequences, independent of the source file encoding.
umlaut=$'\xC3\xA4'
emoji=$'\xF0\x9F\x98\x80'

repeat_text() {
    local value=$1
    local count=$2
    local i

    for ((i = 0; i < count; i++)); do
        printf '%s' "$value"
    done
}

write_changelog_body() {
    local body=$1

    printf '# Changelog\n\n## [1.7.1] (2026-01-02)\n\n%s\n' \
        "$body" > "$worktree/CHANGELOG.md"
}

test_changelog() {
    local name=$1
    local input=$2
    local expected=$3

    local gradle_before gradle_after
    local before after

    reset_fixture
    write_changelog_body "$input"

    printf '%s\n' "$expected" > "$temp_dir/expected-notes.txt"

    gradle_before=$(sha256sum "$worktree/$gradle_file")

    run_sync

    if [[ $actual_exit != 0 ]]; then
        fail_test "$name" \
            "Write failed: exit=$actual_exit; output=$actual_output"
        return
    fi

    if ! cmp -s "$temp_dir/expected-notes.txt" \
        "$worktree/$notes_file"; then

        fail_test "$name" "Generated release notes differ from expected content."
        return
    fi

    if ! iconv -f UTF-8 -t UTF-8 \
        "$worktree/$notes_file" >/dev/null; then

        fail_test "$name" "Generated release notes contain invalid UTF-8."
        return
    fi

    gradle_after=$(sha256sum "$worktree/$gradle_file")

    if [[ $gradle_before != "$gradle_after" ]]; then
        fail_test "$name" "Gradle file changed unexpectedly."
        return
    fi

    before=$(snapshot)

    run_sync --check

    if [[ $actual_exit != 0 ||
          $(snapshot) != "$before" ]]; then

        fail_test "$name" \
            "Check failed: exit=$actual_exit; output=$actual_output"
        return
    fi

    run_sync
    after=$(snapshot)

    if [[ $actual_exit == 0 &&
          $before == "$after" ]]; then

        pass_test "$name"
    else
        fail_test "$name" \
            "Repeated write failed or changed files."
    fi
}

ascii_498=$(repeat_text "a" 498)
ascii_499=$(repeat_text "a" 499)
ascii_500=$(repeat_text "a" 500)
ascii_501=$(repeat_text "a" 501)

test_changelog \
    "Short ASCII release notes" \
    "Short release notes." \
    "Short release notes."

test_changelog \
    "498 ASCII characters" \
    "$ascii_498" "$ascii_498"

test_changelog \
    "499 ASCII characters" \
    "$ascii_499" "$ascii_499"

test_changelog \
    "500 ASCII characters" \
    "$ascii_500" "$ascii_499"

test_changelog \
    "501 ASCII characters" \
    "$ascii_501" "$ascii_499"

test_changelog \
    "600 UTF-8 umlauts" \
    "$(repeat_text "$umlaut" 600)" \
    "$(repeat_text "$umlaut" 499)"

test_changelog \
    "600 supplementary Unicode characters" \
    "$(repeat_text "$emoji" 600)" \
    "$(repeat_text "$emoji" 499)"

test_changelog \
    "Supplementary Unicode character at truncation boundary" \
    "${ascii_498}${emoji}b" \
    "${ascii_498}${emoji}"

# Generate a large input without a million individual shell iterations.
large_ascii=$(
    printf '%1048576s' '' | tr ' ' 'a'
)

test_changelog \
    "One MiB of ASCII without SIGPIPE" \
    "$large_ascii" "$ascii_499"

unset large_ascii

test_changelog \
    "Empty release section fallback" \
    "" "Version 1.7.1."

test_changelog \
    "Whitespace-only release section fallback" \
    $'   \n\t\n   ' "Version 1.7.1."

test_changelog \
    "Duplicate changelog entries removed" \
    $'* Fix playback\n* Fix playback\n* Fix volume' \
    $'- Fix playback\n- Fix volume'

test_changelog \
    "Markdown headings, bullets and links converted" \
    $'### Bug Fixes\n\n* Fix [playback](https://example.invalid) ([abc123](https://example.invalid/commit/abc123))' \
    $'Bug Fixes:\n\n- Fix playback'

test_changelog \
    "Only latest release section rendered" \
    $'* Current fix\n\n## [1.7.0] (2026-01-01)\n\n* Previous fix' \
    "- Current fix"

test_changelog \
    "Leading and repeated blank lines normalized" \
    $'\n\nFirst line   \n\n\nSecond line   \n\n' \
    $'First line\n\nSecond line'

# --- invalid UTF-8 validation ------------------------------------------------

section "Invalid UTF-8 validation"

test_invalid_utf8() {
    local name=$1
    local input=$2

    local before after_write after_check
    local write_exit check_exit
    local write_output check_output

    reset_fixture
    make_gradle_stale
    write_changelog_body "$input"

    before=$(snapshot)

    run_sync
    write_exit=$actual_exit
    write_output=$actual_output
    after_write=$(snapshot)

    run_sync --check
    check_exit=$actual_exit
    check_output=$actual_output
    after_check=$(snapshot)

    if [[ $write_exit == 1 &&
          $check_exit == 1 &&
          $write_output == *"CHANGELOG.md contains invalid UTF-8."* &&
          $check_output == *"CHANGELOG.md contains invalid UTF-8."* &&
          $before == "$after_write" &&
          $before == "$after_check" ]]; then

        pass_test "$name"
    else
        fail_test "$name" \
            "Write=$write_exit; check=$check_exit; write output=$write_output; check output=$check_output"
    fi
}

test_invalid_utf8 \
    "Invalid UTF-8 byte FF" \
    $'\xFF'

test_invalid_utf8 \
    "Incomplete two-byte UTF-8 sequence" \
    $'\xC3'

test_invalid_utf8 \
    "Incomplete four-byte UTF-8 sequence" \
    $'\xF0\x9F\x98'

test_invalid_utf8 \
    "Invalid UTF-8 continuation byte" \
    $'\xC3\x28'

test_invalid_utf8 \
    "Invalid UTF-8 beyond truncation boundary" \
    "$(repeat_text "a" 600)"$'\xFF'

test_invalid_utf8 \
    "Incomplete Unicode sequence after long valid input" \
    "$(repeat_text "a" 10000)"$'\xF0\x9F\x98'

test_invalid_utf8 \
    "Invalid UTF-8 in historical release" \
    $'* Current fix\n\n## [1.7.0] (2026-01-01)\n\n* Historical fix \xFF'

test_invalid_utf8 \
    "Invalid UTF-8 in discarded Markdown link URL" \
    $'* Fix [playback](https://example.invalid/\xFF)'

# --- filesystem path validation ----------------------------------------------

section "Filesystem path validation"

filesystem_snapshot() {
    (
        cd "$worktree"

        find . -printf '%y %p\n' | sort

        find . -type f -print0 |
            sort -z |
            xargs -0 sha256sum
    )
}

test_unsafe_path() {
    local name=$1
    local path=$2
    local replacement_type=$3

    local before after_write after_check
    local write_exit check_exit
    local write_output check_output
    local expected_error

    reset_fixture
    make_gradle_stale

    rm -rf -- "$worktree/$path"

    case "$replacement_type" in
        directory)
            mkdir -p "$worktree/$path"
            ;;
        file)
            printf 'Unexpected regular file.\n' \
                > "$worktree/$path"
            ;;
        *)
            fail_test "$name" "Unknown replacement type."
            return
            ;;
    esac

    expected_error="Unsafe release path '$path'"

    before=$(filesystem_snapshot)

    run_sync
    write_exit=$actual_exit
    write_output=$actual_output
    after_write=$(filesystem_snapshot)

    run_sync --check
    check_exit=$actual_exit
    check_output=$actual_output
    after_check=$(filesystem_snapshot)

    if [[ $write_exit == 1 &&
          $check_exit == 1 &&
          $write_output == *"$expected_error"* &&
          $check_output == *"$expected_error"* &&
          $before == "$after_write" &&
          $before == "$after_check" ]]; then

        pass_test "$name"
    else
        fail_test "$name" \
            "Write=$write_exit; check=$check_exit; write output=$write_output; check output=$check_output"
    fi
}

test_unsafe_path \
    "version.txt is a directory" \
    "version.txt" directory

test_unsafe_path \
    "Release manifest is a directory" \
    ".release-please-manifest.json" directory

test_unsafe_path \
    "CHANGELOG.md is a directory" \
    "CHANGELOG.md" directory

test_unsafe_path \
    "app directory replaced by regular file" \
    "app" file

test_unsafe_path \
    "Gradle build file is a directory" \
    "$gradle_file" directory

test_unsafe_path \
    "fastlane directory replaced by regular file" \
    "fastlane" file

test_unsafe_path \
    "metadata directory replaced by regular file" \
    "fastlane/metadata" file

test_unsafe_path \
    "android directory replaced by regular file" \
    "fastlane/metadata/android" file

test_unsafe_path \
    "en-US directory replaced by regular file" \
    "fastlane/metadata/android/en-US" file

test_unsafe_path \
    "changelogs directory replaced by regular file" \
    "$notes_dir" file

test_unsafe_path \
    "Release notes target is a directory" \
    "$notes_file" directory

test_missing_output() {
    local name=$1
    local path=$2

    local expected_snapshot before after
    local check_exit check_output

    reset_fixture
    expected_snapshot=$(filesystem_snapshot)

    rm -rf -- "$worktree/$path"

    before=$(filesystem_snapshot)

    run_sync --check
    check_exit=$actual_exit
    check_output=$actual_output

    if [[ $check_exit != 1 ||
          $check_output != *"missing release notes"* ||
          $(filesystem_snapshot) != "$before" ]]; then

        fail_test "$name" \
            "Initial check failed: exit=$check_exit; output=$check_output"
        return
    fi

    run_sync

    if [[ $actual_exit != 0 ||
          $(filesystem_snapshot) != "$expected_snapshot" ]]; then

        fail_test "$name" \
            "Write failed to restore fixture: exit=$actual_exit; output=$actual_output"
        return
    fi

    run_sync --check
    after=$(filesystem_snapshot)

    if [[ $actual_exit == 0 &&
          -z $actual_output &&
          $after == "$expected_snapshot" ]]; then

        pass_test "$name"
    else
        fail_test "$name" \
            "Final check failed: exit=$actual_exit; output=$actual_output"
    fi
}

test_missing_output \
    "Missing release notes created correctly" \
    "$notes_file"

test_missing_output \
    "Missing fastlane directory tree created correctly" \
    "fastlane"

# --- native symlink validation ------------------------------------------------

section "Native symlink validation"

# Request real native symlinks under Git Bash/MSYS.
# This has no effect on Linux.
export MSYS=winsymlinks:nativestrict

symlink_probe="$temp_dir/symlink-probe"
external_dir="$temp_dir/external-targets"

native_symlinks_available() {
    mkdir -p "$symlink_probe/directory"

    printf 'Symlink capability probe.\n' \
        > "$symlink_probe/file"

    ln -s file "$symlink_probe/file-link" 2>/dev/null &&
        ln -s directory "$symlink_probe/directory-link" 2>/dev/null &&
        ln -s missing "$symlink_probe/dangling-link" 2>/dev/null &&
        [[ -L $symlink_probe/file-link ]] &&
        [[ -f $symlink_probe/file-link ]] &&
        [[ -L $symlink_probe/directory-link ]] &&
        [[ -d $symlink_probe/directory-link ]] &&
        [[ -L $symlink_probe/dangling-link ]] &&
        [[ ! -e $symlink_probe/dangling-link ]]
}

symlink_snapshot() {
    (
        cd "$temp_dir"

        find worktree external-targets \
            -printf '%y %p -> %l\n' | sort

        find worktree external-targets \
            -type f -print0 |
            sort -z |
            xargs -0 sha256sum
    )
}

test_symlink_path() {
    local name=$1
    local path=$2
    local link_type=$3

    local target
    local before after_write after_check
    local write_exit check_exit
    local write_output check_output
    local expected_error

    reset_fixture
    make_gradle_stale

    rm -rf -- "$external_dir"
    mkdir -p "$external_dir"

    target="$external_dir/target"

    case "$link_type" in
        existing)
            mv -- "$worktree/$path" "$target"
            ;;
        dangling)
            rm -rf -- "$worktree/$path"
            ;;
        *)
            fail_test "$name" "Unknown symlink type."
            return
            ;;
    esac

    if ! ln -s "$target" "$worktree/$path"; then
        fail_test "$name" "Could not create native symlink."
        return
    fi

    if [[ ! -L $worktree/$path ]]; then
        fail_test "$name" "Created object is not a native symlink."
        return
    fi

    if [[ $link_type == existing && ! -e $worktree/$path ]]; then
        fail_test "$name" "Existing symlink target is inaccessible."
        return
    fi

    if [[ $link_type == dangling && -e $worktree/$path ]]; then
        fail_test "$name" "Dangling symlink unexpectedly resolves."
        return
    fi

    expected_error="Unsafe release path '$path'"

    before=$(symlink_snapshot)

    run_sync
    write_exit=$actual_exit
    write_output=$actual_output
    after_write=$(symlink_snapshot)

    run_sync --check
    check_exit=$actual_exit
    check_output=$actual_output
    after_check=$(symlink_snapshot)

    if [[ $write_exit == 1 &&
          $check_exit == 1 &&
          $write_output == *"$expected_error"* &&
          $check_output == *"$expected_error"* &&
          $write_output == *"symbolic links are not allowed"* &&
          $check_output == *"symbolic links are not allowed"* &&
          $before == "$after_write" &&
          $before == "$after_check" ]]; then

        pass_test "$name"
    else
        fail_test "$name" \
            "Write=$write_exit; check=$check_exit; write output=$write_output; check output=$check_output"
    fi
}

symlink_cases=(
    "version.txt|version.txt|existing"
    "Release manifest|.release-please-manifest.json|existing"
    "CHANGELOG.md|CHANGELOG.md|existing"
    "app directory|app|existing"
    "Gradle build file|$gradle_file|existing"
    "fastlane directory|fastlane|existing"
    "metadata directory|fastlane/metadata|existing"
    "android directory|fastlane/metadata/android|existing"
    "en-US directory|fastlane/metadata/android/en-US|existing"
    "changelogs directory|$notes_dir|existing"
    "Release notes file|$notes_file|existing"
    "Dangling release notes link|$notes_file|dangling"
    "Dangling changelogs directory link|$notes_dir|dangling"
)

if native_symlinks_available; then

    echo "Native symlink support available."

    for test_case in "${symlink_cases[@]}"; do
        IFS='|' read -r name path link_type <<< "$test_case"

        test_symlink_path "$name" "$path" "$link_type"
    done

elif [[ $require_symlinks == true ]]; then

    for test_case in "${symlink_cases[@]}"; do
        IFS='|' read -r name path link_type <<< "$test_case"

        fail_test "$name" \
            "Native symlink support required but unavailable."
    done

else

    for test_case in "${symlink_cases[@]}"; do
        IFS='|' read -r name path link_type <<< "$test_case"

        skip_test "$name" "Native symlink support unavailable"
    done

fi

# --- NUL byte validation -----------------------------------------------------

section "NUL byte validation"

test_nul_input() {
    local name=$1
    local path=$2
    shift 2

    local before after
    local mode
    local expected_error

    reset_fixture
    make_gradle_stale

    # Append a real NUL byte directly to the file.
    printf '\000' >> "$worktree/$path"

    expected_error="Unexpected NUL byte or read error in '$path'."
    before=$(snapshot)

    for mode in "$@"; do
        if [[ $mode == write ]]; then
            run_sync
        else
            run_sync "$mode"
        fi
        after=$(snapshot)

        if [[ $actual_exit != 1 ||
              $actual_output != *"$expected_error"* ||
              $before != "$after" ]]; then

            fail_test "$name" \
                "Mode=$mode; exit=$actual_exit; output=$actual_output"
            return
        fi
    done

    pass_test "$name"
}

test_nul_input \
    "NUL byte in version.txt: print" \
    "version.txt" --print

test_nul_input \
    "NUL byte in version.txt: write and check" \
    "version.txt" write --check

test_nul_input \
    "NUL byte in release manifest" \
    ".release-please-manifest.json" write --check

test_nul_input \
    "NUL byte in CHANGELOG.md" \
    "CHANGELOG.md" write --check

test_nul_input \
    "NUL byte in Gradle build file" \
    "$gradle_file" write --check

reset_fixture
expected_snapshot=$(snapshot)

printf '\000' >> "$worktree/$notes_file"
before=$(snapshot)

run_sync --check

if [[ $actual_exit != 1 ||
      $actual_output != *"Derived version files are stale"* ||
      $(snapshot) != "$before" ]]; then

    fail_test "NUL byte in generated release notes" \
        "Check failed: exit=$actual_exit; output=$actual_output"
else
    run_sync

    if [[ $actual_exit != 0 ||
          $(snapshot) != "$expected_snapshot" ]]; then

        fail_test "NUL byte in generated release notes" \
            "Repair failed: exit=$actual_exit; output=$actual_output"
    else
        run_sync --check

        if [[ $actual_exit == 0 &&
              -z $actual_output &&
              $(snapshot) == "$expected_snapshot" ]]; then

            pass_test "NUL byte in generated release notes"
        else
            fail_test "NUL byte in generated release notes" \
                "Final check failed: exit=$actual_exit; output=$actual_output"
        fi
    fi
fi

# --- summary ----------------------------------------------------------------

section "Test summary"

printf 'Passed:  %d\n' "$passed"
printf 'Failed:  %d\n' "$failed"
printf 'Skipped: %d\n' "$skipped"
printf 'Total:   %d\n' "$((passed + failed + skipped))"

((failed == 0))

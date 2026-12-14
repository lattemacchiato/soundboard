#!/usr/bin/env bash
# Propagate version.txt into the files that must carry a literal version.
#
#   version.txt                                  <- release-please owns this
#     -> app/build.gradle.kts                       versionName + versionCode
#     -> fastlane/metadata/android/en-US/changelogs/<versionCode>.txt
#
# versionCode is derived, never chosen: major * 1000000 + minor * 1000 + patch.
# That keeps it strictly increasing across any semver bump (Play rejects a
# versionCode that does not increase, permanently), while staying far below
# Play's 2100000000 ceiling. Both values stay plain literals on their own lines
# because F-Droid's update bot regex-parses them out of build.gradle.kts to
# decide there is a new version to build — an expression it cannot parse means
# no automatic F-Droid releases. See docs/deployment.md.
#
# Usage:
#   scripts/sync-version.sh            rewrite the derived files
#   scripts/sync-version.sh --check    fail if they are out of date (CI)
#   scripts/sync-version.sh --print    emit `version=`/`version_code=` for eval
#
# --print exists so nothing else has to reimplement the formula above. Callers
# do: eval "$(scripts/sync-version.sh --print)".
set -euo pipefail
# Use deterministic UTF-8 character handling on all supported platforms.
export LC_ALL=C.UTF-8
# Default to the repository containing this script.
# RELEASE_WORKTREE allows a trusted copy to operate on another checkout.
script_root=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
cd "${RELEASE_WORKTREE:-$script_root}"

usage() {
    echo "usage: ${BASH_SOURCE[0]##*/} [--check|--print] [--expect-version VERSION]" >&2
}

argument_error() {
    echo "Error: $1" >&2
    usage
    exit 2
}

# Reject symlinks and unexpected filesystem object types before accessing
# release files, especially when operating on a separate release worktree.
path_error() {
    echo "Unsafe release path '$1': $2" >&2
    exit 1
}

# Bash command substitution silently discards NUL bytes.
# Reject them before reading textual release inputs into variables.
reject_nul_bytes() {
    local path=$1

    if ! cmp -s "$path" <(tr -d '\000' < "$path"); then
        echo "Unexpected NUL byte or read error in '$path'." >&2
        exit 1
    fi
}

require_regular_file() {
    local path=$1

    if [[ -L $path ]]; then
        path_error "$path" "symbolic links are not allowed"
    fi

    if [[ ! -f $path ]]; then
        path_error "$path" "expected an existing regular file"
    fi

    reject_nul_bytes "$path"
}

validate_optional_file() {
    local path=$1

    if [[ -L $path ]]; then
        path_error "$path" "symbolic links are not allowed"
    fi

    if [[ -e $path && ! -f $path ]]; then
        path_error "$path" "expected a regular file"
    fi
}

validate_directory() {
    local path=$1

    if [[ -L $path ]]; then
        path_error "$path" "symbolic links are not allowed"
    fi

    if [[ -e $path && ! -d $path ]]; then
        path_error "$path" "expected a directory"
    fi
}

version_pattern='^(0|[1-9][0-9]{0,3})\.(0|[1-9][0-9]{0,2})\.(0|[1-9][0-9]{0,2})$'

mode=write
mode_seen=false
expected_version=""

while (($# > 0)); do
    case "$1" in
        --check | --print)
            if [[ $mode_seen == true ]]; then
                argument_error "Multiple execution modes specified."
            fi
            mode=$1
            mode_seen=true
            shift
            ;;
        --expect-version)
            if [[ -n $expected_version ]]; then
                argument_error "--expect-version specified more than once."
            fi
            if (($# < 2)); then
                argument_error "--expect-version requires a version."
            fi
            if [[ ! $2 =~ $version_pattern ]]; then
                argument_error "Invalid expected version: '$2'."
            fi
            expected_version=$2
            shift 2
            ;;
        *)
            argument_error "Unknown argument: '$1'."
            ;;
    esac
done

require_regular_file version.txt

version=$(cat version.txt)

if [[ ! $version =~ $version_pattern ]]; then
    echo "version.txt must hold a canonical MAJOR.MINOR.PATCH version, got: '$version'" >&2
    exit 1
fi

major=${BASH_REMATCH[1]}
minor=${BASH_REMATCH[2]}
patch=${BASH_REMATCH[3]}

if [[ -n $expected_version && $version != "$expected_version" ]]; then
    echo "Version mismatch: expected '$expected_version', found '$version'." >&2
    exit 1
fi

version_code=$((major * 1000000 + minor * 1000 + patch))

if ((version_code < 1 || version_code > 2100000000)); then
    echo "VersionCode $version_code is outside the supported Google Play range (1..2100000000)." >&2
    exit 1
fi

if [[ $mode == --print ]]; then
    printf 'version=%s\nversion_code=%s\n' "$version" "$version_code"
    exit 0
fi

# Validate the release metadata before checking or writing derived files.
manifest_file=".release-please-manifest.json"

require_regular_file "$manifest_file"

manifest_pattern='^[[:space:]]*\{[[:space:]]*"\."[[:space:]]*:[[:space:]]*"([0-9]+\.[0-9]+\.[0-9]+)"[[:space:]]*\}[[:space:]]*$'
manifest_content=$(cat "$manifest_file")

if [[ ! $manifest_content =~ $manifest_pattern ]]; then
    echo "Unexpected release manifest format: $manifest_file" >&2
    exit 1
fi

manifest_version=${BASH_REMATCH[1]}

if [[ $manifest_version != "$version" ]]; then
    echo "Manifest version mismatch: expected '$version', found '$manifest_version'." >&2
    exit 1
fi

require_regular_file CHANGELOG.md

# Validate UTF-8 before any text processing can discard invalid bytes.
if ! iconv -f UTF-8 -t UTF-8 CHANGELOG.md >/dev/null; then
    echo "CHANGELOG.md contains invalid UTF-8." >&2
    exit 1
fi

changelog_heading=$(awk '/^## / { print; exit }' CHANGELOG.md)
changelog_pattern='^## \[([0-9]+\.[0-9]+\.[0-9]+)\](\(|[[:space:]]|$)'

if [[ ! $changelog_heading =~ $changelog_pattern ]]; then
    echo "Missing or invalid release heading in CHANGELOG.md." >&2
    exit 1
fi

changelog_version=${BASH_REMATCH[1]}

if [[ $changelog_version != "$version" ]]; then
    echo "Changelog version mismatch: expected '$version', found '$changelog_version'." >&2
    exit 1
fi

gradle_file=app/build.gradle.kts
changelog_file="fastlane/metadata/android/en-US/changelogs/${version_code}.txt"

# Validate parent directories from top to bottom before accessing files.
validate_directory app
require_regular_file "$gradle_file"

validate_directory fastlane
validate_directory fastlane/metadata
validate_directory fastlane/metadata/android
validate_directory fastlane/metadata/android/en-US
validate_directory fastlane/metadata/android/en-US/changelogs
validate_optional_file "$changelog_file"

# Require exactly one literal assignment for each Gradle version field.

version_code_count=$(awk '
    /^[[:space:]]*versionCode[[:space:]]*=/ { count++ }
    END { print count+0 }
' "$gradle_file")

version_name_count=$(awk '
    /^[[:space:]]*versionName[[:space:]]*=/ { count++ }
    END { print count+0 }
' "$gradle_file")

if ((version_code_count != 1 || version_name_count != 1)); then
    echo "Expected exactly one versionCode and one versionName assignment in $gradle_file." >&2
    echo "Found: versionCode=$version_code_count, versionName=$version_name_count." >&2
    exit 1
fi

if ! grep -qE '^[[:space:]]*versionCode = [0-9]+$' "$gradle_file" ||
    ! grep -qE '^[[:space:]]*versionName = "[0-9]+\.[0-9]+\.[0-9]+"$' "$gradle_file"; then
    echo "Gradle version assignments must be plain numeric version literals." >&2
    exit 1
fi

# --- app/build.gradle.kts ----------------------------------------------------
gradle_updated=$(sed -E \
    -e "s/^([[:space:]]*)versionCode = [0-9]+$/\1versionCode = ${version_code}/" \
    -e "s/^([[:space:]]*)versionName = \".*\"$/\1versionName = \"${version}\"/" \
    "$gradle_file")

# A typo'd or reformatted literal would silently no-op the sed above, so prove
# the result actually says what we intended rather than trusting the rewrite.
if ! grep -qE "^[[:space:]]*versionCode = ${version_code}$" <<<"$gradle_updated" ||
    ! grep -qE "^[[:space:]]*versionName = \"${version}\"$" <<<"$gradle_updated"; then
    echo "could not set the version literals in $gradle_file." >&2
    echo "They must each be a plain literal on its own line." >&2
    exit 1
fi

# --- release notes -----------------------------------------------------------
# Play and F-Droid both read a plain-text, <=500-char changelog keyed by
# versionCode. Render it from the top section of the CHANGELOG release-please
# generates, stripping the Markdown they would show verbatim.

# Truncate UTF-8 by Unicode code points, independently of platform-specific
# multibyte character handling (notably MSYS/Git Bash on Windows).
truncate_utf8() {
    local max_chars=$1

    iconv -f UTF-8 -t UTF-32LE |
        {
            dd bs=4 count="$max_chars" iflag=fullblock status=none || exit 1
            # Drain remaining input to prevent SIGPIPE upstream.
            cat >/dev/null
        } |
        iconv -f UTF-32LE -t UTF-8
}

render_changelog() {
    awk '
        /^## / { if (seen++) exit; next }   # start at section 1, stop at section 2
        seen                                 # print the body in between
    ' CHANGELOG.md |
        sed -E \
            -e 's/^#+ +(.*)$/\1:/' \
            -e 's/^\* /- /' \
            -e 's/ ?\(\[[^]]*\]\([^)]*\)\)//g' \
            -e 's/\[([^]]*)\]\([^)]*\)/\1/g' \
            -e 's/[[:space:]]+$//' |
        awk '
            /^- / {
                if (seen_item[$0]++) next
            }
            { print }
        ' |
        cat -s |
        sed -e '/./,$!d'
}
changelog_body=$(render_changelog)
[[ -n ${changelog_body//[[:space:]]/} ]] || changelog_body="Version ${version}."

# Limit release notes to 500 Unicode code points, including the final LF.
# Always validate and truncate UTF-8 independently of the Bash locale.
max_changelog_chars=499
changelog_body=$(
    printf '%s' "$changelog_body" |
        truncate_utf8 "$max_changelog_chars"
)

# --- write or verify ---------------------------------------------------------
if [[ $mode == --check ]]; then
    status=0
    diff -u "$gradle_file" - <<<"$gradle_updated" || status=1
    if [[ ! -f $changelog_file ]]; then
        echo "missing release notes: $changelog_file" >&2
        status=1
    elif ! diff -u "$changelog_file" - <<<"$changelog_body"; then
        status=1
    fi
    if ((status != 0)); then
        echo >&2
        echo "Derived version files are stale. Run: scripts/sync-version.sh" >&2
    fi
    exit $status
fi

printf '%s\n' "$gradle_updated" > "$gradle_file"
mkdir -p "$(dirname "$changelog_file")"
printf '%s\n' "$changelog_body" > "$changelog_file"
echo "version ${version} -> versionCode ${version_code}, ${changelog_file}"

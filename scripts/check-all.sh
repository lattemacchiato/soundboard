#!/usr/bin/env bash
# Everything CI runs: ktlint, Android lint, unit tests, debug assembly.
# No emulator required.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
bash scripts/test-sync-version.sh
bash scripts/test-sync-release-pr.sh
bash scripts/sync-version.sh --check

./gradlew check assembleDebug

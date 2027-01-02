#!/usr/bin/env bash
# Both app builds use the same debug key. Each has an instrumentation APK built against its own APIs.
set -euo pipefail

old=$1
candidate=$2
seed_probe=$3
verify_probe=$4
package=io.github.abolfazlrwm.hesab.debug
component="$package.test/io.github.abolfazlrwm.hesab.upgrade.InstalledLedgerProbe"

[[ "$(adb -e get-serialno)" == emulator-* ]] || { echo 'A disposable emulator is required.' >&2; exit 1; }
installed=$(adb -e shell pm list packages "$package" | tr -d '\r')
if grep -Fxq "package:$package" <<< "$installed"; then
  echo 'The target is already installed. Refusing to touch an existing ledger.' >&2
  exit 1
fi
if cmp -s "$old" "$candidate"; then
  echo 'The baseline and candidate are the same APK.' >&2
  exit 1
fi

check_phase() {
  local phase=$1 result
  if ! result=$(timeout 120 adb -e shell am instrument -w -r "$component" 2>&1 | tr -d '\r'); then
    printf '%s\n' "$result" >&2
    return 1
  fi
  printf '%s\n' "$result"
  grep -Fxq "INSTRUMENTATION_RESULT: ledgerCheck=$phase passed" <<< "$result"
  grep -Fxq 'INSTRUMENTATION_CODE: -1' <<< "$result"
}

check_runner() {
  local registered
  registered=$(adb -e shell pm list instrumentation | tr -d '\r')
  if ! grep -Fxq "instrumentation:$component (target=$package)" <<< "$registered"; then
    echo "The test APK did not register $component for $package." >&2
    return 1
  fi
}

adb -e install -t "$old"
adb -e install -t "$seed_probe"
check_runner
check_phase seed
adb -e install -r -t "$candidate"
adb -e install -r -t "$verify_probe"
check_runner
adb -e shell am start -W -n "$package/io.github.abolfazlrwm.hesab.MainActivity"
check_phase verify

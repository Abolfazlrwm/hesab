#!/usr/bin/env bash
# A fresh emulator, two builds signed by the same debug key, and one test-only instrumentation APK.
set -euo pipefail

old=$1
candidate=$2
probe=$3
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
  result=$(timeout 120 adb -e shell am instrument -w -r -e phase "$phase" "$component" | tr -d '\r')
  printf '%s\n' "$result"
  grep -Fxq "INSTRUMENTATION_RESULT: ledgerCheck=$phase passed" <<< "$result"
  grep -Fxq 'INSTRUMENTATION_CODE: -1' <<< "$result"
}

adb -e install -t "$old"
adb -e install -t "$probe"
check_phase seed
adb -e install -r -t "$candidate"
adb -e shell am start -W -n "$package/io.github.abolfazlrwm.hesab.MainActivity"
check_phase verify

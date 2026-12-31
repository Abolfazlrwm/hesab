#!/usr/bin/env bash
# An APK has to request exactly these permissions. A new one, even from a library, needs a change here.
set -euo pipefail

aapt2="$(ls -d "$ANDROID_HOME"/build-tools/*/ | sort -V | tail -1)aapt2"

for apk in "$@"; do
  dump="$("$aapt2" dump permissions "$apk")"
  package="$(sed -n 's/^package: //p' <<< "$dump")"
  requested="$(sed -n "s/^uses-permission[^:]*: name='\([^']*\)'.*/\1/p" <<< "$dump" | sort)"
  # AndroidX adds the last one so that other apps can't reach receivers registered at runtime.
  expected="$(printf '%s\n' \
    android.permission.READ_SMS \
    android.permission.RECEIVE_SMS \
    android.permission.USE_BIOMETRIC \
    "$package.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION" | sort)"
  if ! diff <(echo "$expected") <(echo "$requested"); then
    echo "::error file=app/src/main/AndroidManifest.xml::The permissions of $apk have changed"
    exit 1
  fi
  echo "$apk requests the expected permissions"
done

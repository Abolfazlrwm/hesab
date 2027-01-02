# Publish a signed Android release

[GitHub Releases](https://github.com/Abolfazlrwm/hesab/releases) is the download channel. Pushing a version tag triggers the [Release workflow](../.github/workflows/release.yml); it does not submit the app to a store.

## Prepare the release pull request

1. Compare `main` with the last published tag. In [the Android build](../app/build.gradle.kts), increment `versionCode` by one and set `versionName` to the new version without the leading `v`. [CI compares both](../.github/scripts/check-version.sh) with the last tag and looks for the changelog section below.
2. Move the [unreleased changes](../CHANGELOG.md) under `## [X.Y.Z] - YYYY-MM-DD`. Keep an empty **Unreleased** heading and update the comparison and release links. The workflow copies the version section verbatim into the release notes. Check the Persian download link and English notes. Stores show a shorter text: write it in `fastlane/metadata/android/*/changelogs/N.txt`, where `N` is the version code, in at most 500 characters.
3. Wait for [CI](../.github/workflows/ci.yml) and inspect the relevant screenshots.
4. Run the [Emulator workflow](../.github/workflows/emulator.yml) on the branch. On Android 8, 11 and 15 it starts as a new user without SMS, updates 0.4.0, then tries the widget, a new SMS, a cash entry and the lock. It only notices missing text, so look at the pictures in its artifacts too.
5. Record device testing separately, including anything still untested. Squash the pull request into `main`.

## Check an installed parser upgrade

Run [Installed ledger upgrade](../.github/workflows/installed-ledger-upgrade.yml) on a candidate
containing the parser update, the reported-fee summary and the read-only preview. It builds debug
APKs of the `v0.6.0` sources and the candidate on the same runner. Each app gets a test APK
compiled against its own APIs. On a fresh API 30 emulator the old app seeds six synthetic rows,
including an annotated fee-only debit. The candidate replaces it with `adb install -r`; its
verification probe is installed separately. Neither step clears the app's on-disk Room database.

Both `seed passed` and `verify passed` must appear in the final step. The checks compare complete
rows including IDs and user edits, follow a cash expense back to its original withdrawal, and
check a 2,000-rial debit that loses only its separate fee, and require a preview and rescan to leave
the original row, ID, fee and note intact. No inbox, device backup, production
signing key or store APK is used. This tests package replacement and data compatibility;
it does not replace the minified, release-APK smoke test above. Do not ship the instrumentation APK.

## Update the store listing

Texts are in [fastlane/metadata/android](../fastlane/metadata/android), in Persian and English. The images in `en-US` are for both languages. Every claim there has to match the app and [the privacy policy](../PRIVACY.md). When a screen changes, copy the `store-*.png` files from the `screenshots` artifact of CI. They come from [a test](../app/src/test/java/io/github/abolfazlrwm/hesab/ui/StoreListingTest.kt) with fictional messages and are 1080×1920, because Myket requires 9:16.

## Tag the reviewed commit

Use the existing signing identity for updates. The workflow reads the signing material from repository secrets. Keep a separate protected copy of the original key. Never put a keystore, password or local signing file in a commit, issue or build log.

Replace `vX.Y.Z` and `MERGE_SHA` below. Verify that the commit is the reviewed squash merge on `main` and that the tag is unused. The push publishes the release if the workflow succeeds.

```sh
git tag -a vX.Y.Z -m "vX.Y.Z" MERGE_SHA
git push origin refs/tags/vX.Y.Z
```

## Check the published assets

The workflow repeats the version check with the tag, runs tests and lint and signs the APK. It stops if the certificate differs from earlier releases or the [permissions have changed](../.github/scripts/check-permissions.sh). It publishes `hesab-vX.Y.Z.apk` and `SHA256SUMS.txt`. Confirm that both are available on the [release page](https://github.com/Abolfazlrwm/hesab/releases/latest) and that the checksum names the right APK and matches its digest.

If a runner fails before publication, check whether a release already exists before retrying the failed job. Never move an existing tag or replace an APK to ship a code change. Use a new version and a new version code.

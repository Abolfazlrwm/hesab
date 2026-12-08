# Releasing

1. Create an upload keystore **once** and keep it safe (losing it means users cannot update):
   ```bash
   keytool -genkeypair -v -keystore hesab-release.jks -alias hesab -keyalg RSA -keysize 4096 -validity 10000
   ```
2. Add repository secrets (Settings → Secrets and variables → Actions), or with the GitHub CLI:
   ```bash
   base64 -w0 hesab-release.jks | gh secret set HESAB_KEYSTORE_BASE64
   gh secret set HESAB_KEYSTORE_PASSWORD
   gh secret set HESAB_KEY_ALIAS --body hesab
   gh secret set HESAB_KEY_PASSWORD
   ```
3. Bump `versionCode` / `versionName` in `app/build.gradle.kts`, move *Unreleased* in `CHANGELOG.md` to the new version.
4. Tag and push: `git tag -a v0.1.0 -m "v0.1.0" && git push origin v0.1.0`.
   The *Release* workflow tests, builds, signs, verifies (signature + no network permission) and publishes
   `hesab-v0.1.0.apk` with `SHA256SUMS.txt`.

For a local signed build, create a git-ignored `keystore.properties` in the repo root:

```properties
storeFile=/absolute/path/hesab-release.jks
storePassword=...
keyAlias=hesab
keyPassword=...
```

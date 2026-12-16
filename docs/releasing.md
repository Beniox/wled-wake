# Releasing

Releases are built by GitHub Actions ([.github/workflows/release.yml](../.github/workflows/release.yml)). Pushing a version tag such as `v0.2.0` makes it:

1. check that the tag matches `versionName` and that CHANGELOG.md has a section for that version;
2. run the unit tests, lint, detekt and ktlint;
3. build the release APK and sign it with the release key;
4. verify the signature;
5. create a GitHub Release named "WLED Wake v0.2.0" with the CHANGELOG section as notes and `wled-wake-v0.2.0.apk` attached.

If any step fails, no release is created.

## One-time setup

### 1. Create the release key

Run this on your own computer, not in the repository folder:

```sh
keytool -genkeypair -v -keystore wled-wake-release.jks -alias wled-wake \
  -keyalg RSA -keysize 4096 -validity 10000
```

`keytool` asks for a keystore password and your name. Use a long, random password. You can use the same password for the key when it asks.

**Back up `wled-wake-release.jks` and the password**, for example in your password manager. Every future update must be signed with this exact key. If it is lost, users cannot update the app and must uninstall it and set it up again.

Never commit the key. `*.jks` and `*.keystore` are already in `.gitignore`.

### 2. Add the repository secrets

On GitHub, open the repository → **Settings → Secrets and variables → Actions → New repository secret**, and add these four:

| Name | Value |
| --- | --- |
| `RELEASE_KEYSTORE_BASE64` | The key file as base64. On macOS: `base64 -i wled-wake-release.jks \| pbcopy`, then paste. |
| `RELEASE_KEYSTORE_PASSWORD` | The keystore password |
| `RELEASE_KEY_ALIAS` | `wled-wake` (the `-alias` from step 1) |
| `RELEASE_KEY_PASSWORD` | The key password (the keystore password if you used the same one) |

Or with the GitHub CLI, from the folder containing the key:

```sh
base64 -i wled-wake-release.jks | gh secret set RELEASE_KEYSTORE_BASE64
gh secret set RELEASE_KEYSTORE_PASSWORD
gh secret set RELEASE_KEY_ALIAS --body wled-wake
gh secret set RELEASE_KEY_PASSWORD
```

Turn on two-factor authentication for your GitHub account: anyone who controls the account could use these secrets to sign builds.

## Making a release

1. In `app/build.gradle.kts`, raise `versionCode` by one and set `versionName`, for example `0.2.0`.
2. In `CHANGELOG.md`, add a section `## [0.2.0] - YYYY-MM-DD` with the changes, newest version at the top.
3. Commit, then tag and push:

   ```sh
   git tag v0.2.0
   git push origin main v0.2.0
   ```

4. Watch the run under the repository's **Actions** tab. When it finishes, the release is on the **Releases** page.

If the run fails, fix the problem, then move the tag to the new commit and push it again:

```sh
git tag -f v0.2.0
git push -f origin v0.2.0
```

## Building a signed APK locally

The same signing works on your own machine, for example to test a release build:

```sh
export RELEASE_KEYSTORE_FILE=/path/to/wled-wake-release.jks
export RELEASE_KEYSTORE_PASSWORD=...
export RELEASE_KEY_ALIAS=wled-wake
export RELEASE_KEY_PASSWORD=...
./gradlew assembleRelease
```

Without these variables, `./gradlew assembleRelease` builds an unsigned APK, and `-PlocalRelease=true` signs it with your debug key for quick local installs.

# LNSpeed Android release

The signed release workflow is available at **Actions → LNSpeed Android Release**.

## One-time signing setup

Keep the upload keystore private. Never commit the JKS file, passwords, or Base64 content to this repository.

Create these repository Actions secrets under **Settings → Secrets and variables → Actions → New repository secret**:

| Secret | Value |
| --- | --- |
| `KEYSTORE_BASE64` | The complete one-line Base64 content of `LNSpeed-upload-key.jks` |
| `STORE_PASSWORD` | The keystore password |
| `KEY_PASSWORD` | The private-key password |

The key alias is `upload`.

## Build and publish

1. Open **Actions → LNSpeed Android Release**.
2. Choose **Run workflow**.
3. Enter the release version (for example `1.0.0`).
4. Keep **Publish a GitHub Release** enabled to publish the APK after the build passes.

The workflow runs `assembleRelease` and `testDebugUnitTest` (AGP 9 tidak lagi membuat task `testReleaseUnitTest`), verifies the APK signature, uploads the APK and SHA-256 checksum as an Actions artifact, and optionally publishes a GitHub Release.

## Important

Back up the JKS keystore and its passwords in a secure location. Every future update of the same Android application must be signed with the same key. If the keystore is lost, users generally cannot install an in-place update signed with a different key.

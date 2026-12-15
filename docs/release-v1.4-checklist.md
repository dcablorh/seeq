# Seeq v1.4 release checks

The public v1.4 APK was built from `f207d53f1ac78da84a8a52886575cab7ae2fd71c`. The release build, JVM tests, and API 34 offline text search checks passed. A physical-phone upgrade check is still pending.

## Build and compatibility

- v1.3 and v1.4 use `com.example.locallens` on ARM64 Android 10 and newer. v1.3 has version code 4. v1.4 has version code 5.
- On an authorized build host, check out the exact candidate commit, verify a clean tree, and run `bash gradlew :app:testDebugUnitTest :app:assembleRelease --console=plain`. Record the commit and dependency/toolchain versions.
- Use the existing v1.3 signing authority via an approved host or signing service. A fresh Gradle debug key will **not** replace the v1.3 install. Do not expose a keystore, password, or signing secret. Verify a single matching signer with `apksigner verify --verbose --print-certs seeq-1.4-arm64.apk`; compare the SHA-256 certificate digest of the unmodified v1.3 asset against the new APK. The expected digest from the v1.3 publish verification is `931efbd0236c858a1ba506010e4196f95546c6c48fa4b75658e573db142b09e3`.
- The historical publish-v1.3 workflow reconstructs a particular signed v1.3 binary; it is not a signing service. Do not trigger it, supply it new code, overwrite v1.3, or use its old build artifact.
- Check manifest package/version and ARM64 native libraries in the signed APK rather than relying on its filename.

## Upgrade and offline verification

- On a test device with nonprivate fixtures, install actual public v1.3 and create representative local app state. Record it; install signed v1.4 **over it**, without uninstalling or clearing data. Verify first launch, settings, Recycle Bin state, selected gallery permissions and existing CLIP assets/index as applicable. Use cold restart and real permission changes. Also verify fresh installs separately.
- Grant photo access without installing CLIP. Text search is enabled by default. Test exact printed text in airplane mode after a restart and after adding a local screenshot. Then complete visual model setup while online, switch back to airplane mode, and verify semantic and literal searches, opt-out erasure, and no-network behavior.
- The [published v1.4 APK](https://github.com/dcablorh/seeq/releases/tag/v1.4) has SHA-256 `04a073ddb0a303e46151231da89773603859d4bf3e93d97ee1b643382f0eaef9` and the same signing certificate as v1.3.

Official references: [Android app signing](https://developer.android.com/studio/publish/app-signing), [apksigner](https://developer.android.com/tools/apksigner), [app versions](https://developer.android.com/studio/publish/versioning).

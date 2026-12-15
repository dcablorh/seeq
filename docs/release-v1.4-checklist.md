# Seeq v1.4 candidate release checks

This review branch prepares a candidate, not a published release. Baseline is the combined notebook redesign and offline search on `cca43f7b25bf4529fcfccaf4c43bacbb58005619`. Use the exact approved release commit when building and tagging. The public v1.3 APK stays available and unchanged.

## Build and compatibility

- Current v1.3 release: `com.example.locallens`, version code 4, Android 10+, ARM64. Candidate: same application ID and ARM64 support, code 5 and name 1.4. No review-only package suffixes on the public APK.
- On an authorized build host, check out the exact candidate commit, verify a clean tree, and run `bash gradlew :app:testDebugUnitTest :app:assembleRelease --console=plain`. Record the commit and dependency/toolchain versions.
- Use the existing v1.3 signing authority via an approved host or signing service. A fresh Gradle debug key will **not** replace the v1.3 install. Do not expose a keystore, password, or signing secret. Verify a single matching signer with `apksigner verify --verbose --print-certs seeq-1.4-arm64.apk`; compare the SHA-256 certificate digest of the unmodified v1.3 asset against the new APK. The expected digest from the v1.3 publish verification is `931efbd0236c858a1ba506010e4196f95546c6c48fa4b75658e573db142b09e3`.
- The historical publish-v1.3 workflow reconstructs a particular signed v1.3 binary; it is not a signing service. Do not trigger it, supply it new code, overwrite v1.3, or use its old build artifact.
- Check manifest package/version and ARM64 native libraries in the signed APK rather than relying on its filename.

## Upgrade and offline verification

- On a test device with nonprivate fixtures, install actual public v1.3 and create representative local app state. Record it; install signed v1.4 **over it**, without uninstalling or clearing data. Verify first launch, settings, Recycle Bin state, selected gallery permissions and existing CLIP assets/index as applicable. Use cold restart and real permission changes. Also verify fresh installs separately.
- Enable Text in photos without installing CLIP; test exact printed text in airplane mode after restart and after adding a local screenshot. Then complete visual model setup while online, switch back to airplane mode and verify semantic and literal searches, opt-out erasure, and no-network behavior. Smoke the combined redesign on the same release APK.
- Only after pass on the exact bytes, record SHA-256 and APK size locally; tag the exact approved commit and publish a new v1.4 asset. Fetch the public asset unauthenticated, compare the SHA-256 and signer to the verified candidate, and verify the release/latest link. Avoid calling a review/emulator APK the public release.

Official references: [Android app signing](https://developer.android.com/studio/publish/app-signing), [apksigner](https://developer.android.com/tools/apksigner), [app versions](https://developer.android.com/studio/publish/versioning).

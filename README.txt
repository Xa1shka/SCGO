SCGO: CI APK signature verification patch

This patch adds an explicit Android apksigner verification step before artifacts are uploaded and before a GitHub Release is published.

Apply:
1. Replace .github/workflows/build-apk.yml in the SCGO repository with the file in this patch.
2. Commit and push to main.
3. Open GitHub Actions. The run summary will show the signing certificate SHA-256 for both APKs, or fail before publishing if either APK is unsigned/invalid.

Important security note:
The current public repository exposes app/scgo-release.jks and the Gradle signing credentials. Treat that signing key as compromised. Do not reuse it for future public releases. Creating a replacement signing key changes the Android signing certificate: devices with an app installed under the old certificate generally need the old app uninstalled before the new-signed APK can be installed. Back up any app data first. Configure replacement key material and passwords as GitHub Actions Secrets before removing the old key from the workflow.

This patch only adds a CI signature check. It does not claim that a particular APK is signed; the actual APK must still be verified. The APK referred to in the chat was not present in the received files, so it could not be inspected here.

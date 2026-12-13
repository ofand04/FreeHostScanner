# Validation report

## Performed in this environment

- Checked the generated project tree and required source/configuration files.
- Parsed the Android manifest as XML.
- Parsed the GitHub Actions workflow as YAML.
- Checked the workflow action versions against their current upstream releases: checkout v7, setup-java v6, setup-android v4, setup-gradle v6 and upload-artifact v7.
- Corrected SSH host-key fingerprints to use Apache MINA's SSH-format SHA-256 fingerprint utility.
- Changed the SSH password field to clear after both successful and failed authentication attempts.
- Checked that the workflow installs JDK 17, Gradle 9.6.0, Android platform 37 and Build Tools 36.0.0.
- Confirmed the workflow runs unit tests and `assembleDebug`, uploads the APK and SHA-256 file as a named artifact, and publishes release assets for `v*` tags.
- Checked source package contents and created a ZIP integrity test.

## Not performed in this environment

- No Android Gradle build was run here. This environment has no Gradle installation, Android SDK or dependency cache, and cannot reach Maven/Google repositories.
- No APK was generated or tested on a physical Android device.
- WireGuard connection behavior, imported profile compatibility and SSH authentication must be tested against authorized server configurations on-device.

The first GitHub Actions run is the actual compile/build verification. If it fails, use the failed step's Gradle output as the source of truth before changing dependencies or code.

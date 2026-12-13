# FreeHost Scanner

FreeHost Scanner is a native Android application for ordinary host diagnostics, curated domain-list management, local blocklist filtering, encrypted VPN profile storage, WireGuard connections, and SSH server identity checks.

## Features

- DNS resolution, TCP/443 connectivity, TLS certificate inspection, and standard HTTPS HEAD checks.
- A small curated domain catalog grouped by topic, with TXT export.
- Import of local host blocklists. Entries in the imported list are skipped by the scanner.
- AES-GCM encrypted profile storage using an Android Keystore key.
- WireGuard `.conf` validation, encrypted storage, and userspace tunnel connect/disconnect through the official WireGuard Android tunnel library.
- OpenVPN `.ovpn` import and encrypted storage. The OpenVPN 3 native engine is not included.
- SSH host-key fingerprint pinning and password-authentication diagnostics using Apache MINA SSHD. SSH SOCKS forwarding and SSH full-device VPN are not included.
- A repeatable HTTPS response-time sample. It is not a throughput test.
- No analytics SDK, advertising SDK, account system, Android ID collection, or automatic scan uploads.

## Build and download the APK

The repository includes `.github/workflows/android.yml`.

1. Create a GitHub repository and upload or push the contents of this project to its root.
2. Open **Actions** and select **Android Build**.
3. Run the workflow manually, or push to `main` or `master`.
4. When the workflow succeeds, open that run and download the `FreeHostScanner-debug-apk` artifact.
5. The workflow also publishes the APK as a GitHub Release asset when a version tag beginning with `v` is pushed (for example, `v0.1.0`).

The workflow installs JDK 17, Gradle 9.6.0, Android platform 37 and Build Tools 36.0.0. It runs unit tests and assembles the debug APK before uploading the APK and its SHA-256 checksum.

For a local build, use Gradle 9.6.0 with JDK 17 and Android SDK platform 37, then run:

```bash
gradle --no-daemon clean testDebugUnitTest assembleDebug
```

The generated APK is at `app/build/outputs/apk/debug/app-debug.apk`.

## Requirements

- Android 8.0 (API 26) or newer.
- Compile SDK 37; target SDK 37.
- JDK 17 and Gradle 9.6.0 for builds.
- A user-provided, authorized WireGuard peer configuration for VPN connectivity.

## Important limitations

This application does not discover billing loopholes, generate carrier-bypass payloads, or claim that any hostname gives free mobile data. Zero-rating is determined by the mobile operator's billing policy. DNS resolution, TCP reachability, a valid TLS certificate, an HTTP response, and a successful VPN connection cannot independently establish that traffic is free or excluded from a data allowance.

The built-in domain catalog is a small curated set. It is not a Domain Authority or Domain Rating dataset, a real-time popularity ranking, or a reputation feed. Proprietary SEO scores must not be inferred from popularity. A domain absent from an imported blocklist is not verified safe.

The SSH screen verifies a pinned SSH server identity and tests password authentication. It is not a SOCKS proxy or an SSH-to-TUN implementation. OpenVPN configuration import is available, but OpenVPN 3 Core/JNI integration is not part of this release. Performance measurements are limited to HTTPS response time and do not claim download or upload throughput.

## Privacy and credentials

Profile contents are encrypted with AES-GCM. The encryption key is generated in Android Keystore and is not exported by the app. SSH passwords are used only during the active connection test and are cleared from the UI when each test attempt finishes. Do not use this application to test hosts or connect to servers without permission.

## License

The application source is licensed under the MIT License. Third-party components retain their own licenses; see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

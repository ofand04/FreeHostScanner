# FreeHost Scanner

FreeHost Scanner is a native Android application for host diagnostics, ranked and custom domain-list management, local threat-list filtering, encrypted VPN profile storage, WireGuard connections, and SSH server identity checks.

## Features

- Single-host diagnostics for DNS resolution, TCP/443 connectivity, TLS certificate inspection, and standard HTTPS HEAD checks.
- Batch diagnostics for saved catalog, Tranco-ranked, and custom domains, with adjustable batch size, bounded concurrency, pause/resume/cancel controls, and CSV export.
- Local threat-list filtering before both single-host and batch connection attempts.
- A small built-in curated domain catalog, plus ranked CSV/ZIP and plain-text domain imports.
- AES-GCM encrypted profile storage using an Android Keystore key.
- WireGuard `.conf` validation, encrypted storage, and userspace tunnel connect/disconnect through the official WireGuard Android tunnel library.
- OpenVPN `.ovpn` import and encrypted storage. The OpenVPN 3 native engine is not included.
- SSH host-key fingerprint pinning and password-authentication diagnostics using Apache MINA SSHD. SSH SOCKS forwarding and SSH full-device VPN are not included.
- A repeatable HTTPS response-time sample. It is not a throughput test.
- No analytics SDK, advertising SDK, account system, Android ID collection, or automatic scan uploads.

## Batch scanning

The batch scanner combines the built-in catalog with imported ranked and custom domains, removes duplicates, excludes domains matched by the local threat list, and orders ranked entries by source rank. Each batch can contain up to 500 hosts, with 1–8 concurrent workers. Each host receives only DNS resolution, a TCP connection check to port 443, and a normal HTTPS HEAD request with certificate validation. Results remain in the current scan session and can be exported as CSV.

Pause prevents workers from starting another host after their current check finishes. Cancel stops the queue after any in-flight blocking network checks return. A completed batch advances to the next set of domains; cancelled work remains available to retry, and already completed hosts are not repeated when continuing that batch.

Only scan hosts you own, administer, or are otherwise permitted to test. A successful response does not establish that a hostname is safe, zero-rated, or a VPN gateway. Popularity ranks are not reputation scores.

## Build and download the APK

The repository includes `.github/workflows/android.yml`.

1. Open **Actions** and select **Android Build**.
2. Run the workflow manually, or push to `main` or `master`.
3. When the workflow succeeds, open that run and download the `FreeHostScanner-debug-apk` artifact.
4. The workflow also publishes the APK as a GitHub Release asset when a version tag beginning with `v` is pushed (for example, `v0.1.0`).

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

The built-in domain catalog is a small curated set. Popularity rankings are not Domain Authority, Domain Rating, or reputation scores. A domain absent from an imported blocklist is not verified safe. Batch scanning is deliberately limited to ordinary DNS, TCP/443, and HTTPS checks; it does not perform broad port scanning or custom Host/SNI payload testing.

The SSH screen verifies a pinned SSH server identity and tests password authentication. It is not a SOCKS proxy or an SSH-to-TUN implementation. OpenVPN configuration import is available, but OpenVPN 3 Core/JNI integration is not part of this release. Performance measurements are limited to HTTPS response time and do not claim download or upload throughput.

## Privacy and credentials

Profile contents are encrypted with AES-GCM. The encryption key is generated in Android Keystore and is not exported by the app. SSH passwords are used only during the active connection test and are cleared from the UI when each test attempt finishes. Scan results remain on the device until exported by the user; no automatic scan uploads are performed.

## License

The application source is licensed under the MIT License. Third-party components retain their own licenses; see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

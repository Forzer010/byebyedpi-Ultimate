# Uploading ByeByeDPI Ultimate to GitHub

This archive is the **UI alpha**, not a working DPI bypass application.

## Upload from a phone

1. Create an empty GitHub repository named `ByeByeDPI-Ultimate`.
2. Extract this ZIP on the phone (do not upload the ZIP itself as one file).
3. Upload the *contents* of the extracted folder so that `app`, `.github`, `build.gradle.kts`, and `settings.gradle.kts` are at the repository root.
4. Commit to the `main` branch.
5. Open **Actions** → **Build Android APK** → **Run workflow**.
6. When the run finishes successfully, open it and download the `ByeByeDPI-Ultimate-debug` artifact.

If GitHub's mobile interface does not allow uploading folders, use GitHub's web interface in a desktop browser mode, or upload the extracted files while preserving their paths. Do not upload the ZIP as a single repository file.

## What the resulting APK contains

It contains the bilingual Compose interface only. The Connect button is a placeholder. No VPN service, ByeDPI engine, SOCKS tunnel, or native `hev-socks5-tunnel` binary is included yet. A successful Actions build therefore proves only that the UI project compiles; it does not prove DPI bypass functionality.

## Engine integration path

The candidate is the upstream GPL-3.0 project https://github.com/dovecoteescapee/ByeDPIAndroid . Its README describes the local proxy + Android VPN redirection architecture and lists Android SDK, NDK, and CMake build requirements. The engine must be reviewed and integrated as a whole (including submodules/native build and license notices), not approximated with an empty `VpnService` class.

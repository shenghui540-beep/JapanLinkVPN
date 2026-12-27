# JapanLink VPN — Android prototype 0.7.0

Orange/white Android VPN client prototype for Android 8.0+ (tested build target API 35; Android 16 device compatibility still requires an actual build/device test).

## Included
- Native Kotlin Android app shell.
- WireGuard Android tunnel library dependency (`com.wireguard.android:tunnel:1.0.20260102`).
- Android VPN consent flow and tunnel up/down calls.
- Import of standard WireGuard `.conf` profiles using Android document picker.
- Basic required-field validation.
- Local profile persistence encrypted with AES-256-GCM using an Android Keystore key. The key is non-exportable; the profile is not written as plaintext to app preferences.
- Delete saved profile control.
- Displays supported device ABIs for diagnostics.

## Not included / not yet working
- Cloudflare WARP protocol/backend. The WARP button is a clearly marked placeholder and does not connect.
- Bundled Japan exit server, free public node list, account service, or fixed Japanese IP. A fixed Japanese public IP requires a Japan-hosted server/provider that assigns a stable IPv4 address and a matching WireGuard server configuration.
- Public-IP geolocation verification, kill switch, always-on VPN integration, DNS leak tests, IPv6 leak handling, and production security review.
- A built APK. This source archive has not been compiled or tested in an Android SDK/Gradle environment in this workspace.

## Build APK

### Cloud build with GitHub Actions
1. Upload this project folder to a GitHub repository (the workflow is `.github/workflows/android-apk.yml`).
2. Open the repository's **Actions** tab and run **Build JapanLink APK** (or push to `main`).
3. When the workflow succeeds, open its run and download the `JapanLink-debug-apk` artifact.
4. Extract `app-debug.apk` and install it on Android 16. Android will ask you to allow installation from that source.

### Local build
Open this folder in Android Studio with JDK 17 and Android SDK 35 installed. Allow Gradle to sync dependencies, then build the `debug` variant. The project uses Android Gradle Plugin 8.7.3, Kotlin 2.0.21, compileSdk 35, minSdk 26, and Java 17.

This workspace does not contain Android SDK/Gradle, so no APK has been built or validated here. The GitHub workflow is a build recipe, not proof of a successful build.

Before installing a debug APK, review the source and only import WireGuard profiles from a provider/server you trust. A WireGuard profile contains a private key and should be treated like a password. Never share it in chat.

## WireGuard profile
Import a standard `.conf` containing `[Interface]`, `PrivateKey`, `Address`, `[Peer]`, `PublicKey`, and `Endpoint`. Importing a profile does not mean it is a Japanese node; the server operator and endpoint determine the actual exit country and IP.

## Security notes
The app uses Android's VPN permission prompt. It does not silently bypass user consent. The encrypted saved profile is stored in app-private preferences, protected by an Android Keystore AES-GCM key. Uninstalling the app or clearing its data removes the stored profile. This prototype is not yet a production-hardened VPN client.

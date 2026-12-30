# Installation

## 1. Signing key (once)

> If the key changes, the app cannot be updated. It has to be removed and installed again, and the music is lost. Set up the key before adding real music.

On a computer with a JDK:

```bash
keytool -genkeypair -v -keystore kipmusic.jks -alias kipmusic -keyalg RSA -keysize 4096 -validity 10000 -storetype PKCS12
base64 -w0 kipmusic.jks > kipmusic.txt     # macOS: base64 -i kipmusic.jks -o kipmusic.txt
```

In the GitHub repository, add three secrets under **Settings → Secrets and variables → Actions → New repository secret**:

| Name | Value |
|---|---|
| `KIP_KEYSTORE_BASE64` | The content of `kipmusic.txt` |
| `KIP_KEYSTORE_PASSWORD` | The password given to `keytool` |
| `KIP_KEY_ALIAS` | `kipmusic` |

Keep `kipmusic.jks` and the password in a safe place outside the repository. Delete `kipmusic.txt`. A lost key cannot be recovered.

Without the secrets the build still works, but each APK is signed with a different test key. A new version cannot be installed over the old one.

The workflow releases only an APK signed with the key whose SHA-256 fingerprint stands in `APP_CERT` in `.github/workflows/apk.yml`. An app that is already installed can only be updated with the key it was signed with. With a new key, change the fingerprint too:

```bash
keytool -list -v -keystore kipmusic.jks -alias kipmusic | grep SHA256     # write it in small letters and without colons
```

## 2. Download the APK

Open the [releases page](https://github.com/csgn/kipmusic/releases) and download the APK of the latest version.

## 3. Install it on the phone

1. Open the APK on the phone.
2. Android asks for permission to install unknown apps from the app that opened the file. Allow it.
3. With a computer, this works too: `adb install -r app-release.apk`.

Later versions come through the app: tap the notification or open **Settings → Update**. The first time, Android asks for permission to install apps from kipmusic. If the app says that the phone did not install the version, the APK was signed with another key.

## Music from another app

The run screen can pause apps such as Spotify and YT Music and skip to the next or previous song. No permission is needed.

1. Choose **New run → Another app** and start the music in its own app.
2. Return to kipmusic and start the run.

The song title and the remaining time are not shown. That would need notification access, and Google Play Protect blocks APK files that ask for it from being installed on the phone.

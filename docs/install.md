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

## 2. Download the APK

1. On GitHub, open **Actions → APK** and choose the latest green run.
2. Download `kipmusic-apk` under **Artifacts**. It is a zip file, extract the APK from it.

## 3. Install it on the phone

1. Open the APK on the phone.
2. Android asks for permission to install unknown apps from the app that opened the file. Allow it.
3. With a computer, this works too: `adb install -r app-release.apk`.

## Music from another app

The run screen can pause apps such as Spotify and YT Music and skip to the next or previous song. No permission is needed.

1. Choose **New run → Another app** and start the music in its own app.
2. Return to kipmusic and start the run.

The song title and the remaining time are not shown. That would need notification access, and Google Play Protect blocks APK files that ask for it from being installed on the phone.

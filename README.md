# gogogo-android

An Android front end for [gogogo](https://github.com/peggypig/gogogo) that runs
local port forwards and exposes services running on the phone.

Forward rules listen on `127.0.0.1:<port>` and tunnel to `<client>/<service>`
through your existing gogogo relay. Expose rules publish `<service>` on the
relay so other clients can forward to `<this-client>/<service>`. The app
bundles the official Go CLI as `libgogogo.so` and executes it in a foreground
service.

## Scope

- Local `--forward listen=target/service` rules.
- Named `--expose name=host:port` services with `--expose-mode` and
  `--allow-client` restrictions.
- No VPN/TUN device, SOCKS5 proxy, UDP forwarding, or transparent routing.
- Android 14 (API 34) or newer, arm64 only.
- Package name `cn.peggypig.gogogo`.

## Requirements

- JDK 17 or newer.
- Go 1.27.4.
- Android SDK platform 36 and build-tools 36.0.0.
- The core CLI source, by default cloned at tag `v0.1.1`.

## Build

```bash
bash scripts/build-core.sh
./gradlew :app:assembleDebug
```

`build-core.sh` clones the core repository into `.core/gogogo`, checks out the
ref in `GOGOGO_CORE_REF`, builds the arm64 PIE executable, and verifies its ELF
interpreter and 16 KB page alignment.

On networks where Maven Central is slow, add `-PuseMirror=true` to use the
Aliyun mirrors configured in `settings.gradle.kts`.

Install the debug APK on a connected device:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Release

Pushing a tag such as `android-v0.1.0` runs
`.github/workflows/android-release.yml`. The workflow:

1. Checks out this repository and the core repository at `v0.1.1`.
2. Builds and verifies the arm64 CLI.
3. Builds a signed release APK.
4. Verifies the signature and 16 KB zip alignment.
5. Publishes the APK, `sha256sums.txt`, and `build-info.txt` to the GitHub
   Release.

The tag must contain a semantic version: `android-vMAJOR.MINOR.PATCH`.
`versionCode` is `MAJOR * 10000 + MINOR * 100 + PATCH`.

### Signing secrets

Add these repository secrets before the first release:

| Secret | Purpose |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | Base64 of the release keystore |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password |
| `ANDROID_KEY_ALIAS` | Key alias |
| `ANDROID_KEY_PASSWORD` | Key password |

Keep the keystore and passwords stable: Android only allows an update to
replace an installed APK when both are signed by the same key.

Generate a keystore outside this repository:

```bash
keytool -genkeypair -v \
  -keystore ~/gogogo-release.jks \
  -alias gogogo \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -dname "CN=gogogo, O=gogogo"
base64 < ~/gogogo-release.jks | pbcopy
```

Never commit the keystore or its passwords.

## Signed release locally

```bash
export ANDROID_KEYSTORE_FILE="$HOME/gogogo-release.jks"
export ANDROID_KEYSTORE_PASSWORD='...'
export ANDROID_KEY_ALIAS='gogogo'
export ANDROID_KEY_PASSWORD='...'
./gradlew :app:assembleRelease -PappVersionName=0.1.0 -PappVersionCode=100
```

## Notes

- The relay hostname is resolved by Android and the CLI receives an IP
  address, because the pure-Go resolver cannot use Android's DNS stack with
  cgo disabled.
- The CLI receives `--server-name` explicitly so relay TLS verification still
  uses the configured hostname.
- Direct connections are disabled by default and can be enabled in Settings.
- Certificates are stored in app-private storage; backups and device transfer
  are disabled.

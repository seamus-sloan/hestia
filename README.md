# Hestia

Runs a home theater from a tablet or phone: projector, receiver, lights, and picking something from Jellyfin to play on the big screen. One Kotlin codebase for Android, iPhone and iPad.

- `shared/` is the app itself: every screen, and the clients for Home Assistant, Jellyfin and Seerr.
- `app/` wraps it for Android and `ios/` for iPhone and iPad.
- `opener/` is a tiny app for the projector. Google TV's remote protocol can't open Jellyfin itself, so this opens it when asked for `theater://jellyfin`.

## Your own home

The servers, Home Assistant entities and Google client are built in from `.env`, which is never committed. `.env.example` explains each one.

```bash
cp .env.example .env    # then fill it in
```

## Android

```bash
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
./gradlew :app:installDebug             # install on the connected device
scripts/provision.sh                    # optional: sign in from this computer instead of on the device
```

## iPhone and iPad

On a Mac with Xcode 27:

```bash
brew install openjdk@21
brew trust --cask xtool-org/tap/xtool && brew install --cask xtool-org/tap/xtool
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties   # Gradle downloads the platform it needs
scripts/ios.sh --simulator       # build and open in the simulator
scripts/ios.sh                   # build and install on the connected device, after `xtool auth login`
```

The simulator only reaches the servers once macOS allows it under System Settings > Privacy & Security > Local Network.

On Linux, `./gradlew :shared:compileKotlinIosArm64` still catches code that won't compile for iOS.

## Tests

```bash
./gradlew :shared:verifyRoborazziAndroidHostTest   # everything, as CI runs it
./gradlew :shared:recordRoborazziAndroidHostTest   # record new screenshots after changing a screen on purpose
```

They live in `shared/src/androidHostTest` and need no device:

- **Unit:** plain Kotest specs, such as `RoomTest`.
- **Component:** one composable on Robolectric, such as `SetupScreenTest`.
- **Screenshot:** `ScreenshotTest` compares screens at phone and tablet size with the pictures in `screenshots/`.
- **Integration:** `TheaterIntegrationTest` runs the real clients against `FakeServers`, a local server that plays Home Assistant and Jellyfin.

## TestFlight

The TestFlight workflow builds, signs and uploads the iPhone and iPad app when started from the Actions tab. Before its first run:

1. In App Store Connect, create an app with the bundle id `com.sloan.hestia`.
2. Under Users and Access > Integrations, create a team API key with the Admin role, which signing without a certificate of our own requires.
3. Add the repository secrets:

| Secret | Value |
|---|---|
| `ASC_API_KEY_BASE64` | `base64 -i AuthKey_XXXX.p8` |
| `ASC_KEY_ID` | the key's id |
| `ASC_ISSUER_ID` | the issuer id above the list of keys |
| `HESTIA_ENV` | the whole `.env`: `gh secret set HESTIA_ENV < .env` |

The build number comes from the run. The version is `MARKETING_VERSION` in `ios/project.yml`.

## Signing in

The app asks once for a Home Assistant long-lived access token, then shows a code to approve in Jellyfin under Quick Connect. Both last until someone revokes them, or ten years for Home Assistant. Seerr signs itself in: the app approves Seerr's own Quick Connect code with its Jellyfin sign-in, and does it again whenever the session ends.

The YouTube tab needs `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET` in `.env` when the app is built. Create them in a Google Cloud project, under Google Auth Platform > Clients.

## Renaming

The name appears in `app_name` (`app/src/main/res/values/strings.xml`), `rootProject.name` (`settings.gradle.kts`), `HestiaApp`, the device name in `SignIn.kt`, `ios/`, the scripts, this file and the GitHub repository. The package and bundle id `com.sloan.hestia` carry it too, but stay as they are: changing them makes every device treat the app as a new one.

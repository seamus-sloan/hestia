# Hestia

Runs a home theater from a tablet or phone: the projector, the receiver, the lights, and picking something to play on the big screen. It talks straight to your own Home Assistant and Jellyfin, with one Kotlin codebase for Android, iPhone and iPad. It only runs in landscape.

- **Home:** carry on with what you were watching, or let it surprise you.
- **Movies, Shows and Anime:** your Jellyfin libraries as a wall of posters, played on the projector.
- **Cast and more:** who is in it and how old they were, scores from IMDb, TMDB and Rotten Tomatoes, where it was filmed, and what else you have with the same people. While something plays, "Who's in this?" on Remote opens it.
- **Movie theater lights:** they fade out when a film starts and come back with the credits.
- **Your score:** ten stars for any movie or show, owned or not, asked for after a movie and kept in a TMDB account of yours.
- **YouTube:** new videos from your subscriptions, and search.
- **Seerr:** look into and request what the library doesn't have yet.
- **Remote:** the room's remote, with buttons for Jellyfin, YouTube and Crunchyroll. When something starts it opens by itself, with the film and its controls beside the pad, including captions and the sound track.
- **Lights:** their brightness and scenes.
- **Other rooms:** pick the room at the top, and the app shows what that room has. The bedroom has a Samsung TV that plays the library and YouTube, and the living room has a Roku TV that does too. So far the gaming area and the office have only lights.

## What it needs

- [Home Assistant](https://www.home-assistant.io), with a projector that runs Google TV and an AV receiver. The projector needs its own integration plus Android TV Remote and Google Cast, and a Wake on LAN button.
- [Jellyfin](https://jellyfin.org), with libraries named Movies, Shows and Anime, and its Android TV app on the projector.
- [Seerr](https://github.com/seerr-team/seerr), for requests.

A few names from the first home it was built for are still in the code: the inputs `TV Audio`, `PlayStation 5`, `Home` and `HDMI 3`, the volume limits in `gear/Tv.kt`, and the rooms in `gear/Room.kt`.

## Setting it up

Your servers, Home Assistant entities and Google client are built in from `.env`, which is never committed. `.env.example` explains each one.

```bash
cp .env.example .env    # then fill it in
```

### Away from home

Home Assistant, Jellyfin and Seerr can each have a second address in `.env`, such as `HOME_ASSISTANT_EXTERNAL_URL`. The app asks both and uses whichever answers first. An address over [Tailscale](https://tailscale.com) works while Tailscale is on. The bedroom TV has no second address, so starting its apps and changing its picture need the home network, or a Tailscale subnet route to it.

### Android

Needs JDK 21 and the Android SDK.

```bash
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
./gradlew :app:installDebug             # the tablet or phone
./gradlew :app:assembleRelease          # faster and smaller, for a device that stays put
./gradlew :opener:installDebug          # the projector
```

On Linux, `scripts/provision.sh` can sign a connected tablet in from the computer instead of on the device. It needs the debug build. A release build installed over that one keeps the sign-ins.

### iPhone and iPad

On a Mac with Xcode 27:

```bash
brew install openjdk@21
brew trust --cask xtool-org/tap/xtool && brew install --cask xtool-org/tap/xtool
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties   # Gradle downloads the platform it needs
scripts/ios.sh --simulator       # build and open in the simulator
scripts/ios.sh                   # build and install on the connected device, after `xtool auth login`
```

The simulator only reaches the servers once macOS allows it under System Settings > Privacy & Security > Local Network.

### Signing in

- **Home Assistant:** paste a long-lived access token, once.
- **Jellyfin:** approve the code the app shows, under Quick Connect.
- **Seerr:** nothing to do. The app approves Seerr's own Quick Connect code with its Jellyfin sign-in.
- **YouTube:** optional. Create an OAuth client for "TVs and Limited Input devices" in a Google Cloud project, put it in `.env`, and rebuild. Google asks for a public home page and privacy policy, which are the two pages in `site/`.
- **TMDB:** optional, for your scores. Make an account for the household, and under Settings > API ask for a key. Put its "API Read Access Token" in `.env` as `TMDB_TOKEN`. Then, with that token as `$TOKEN`:
  1. `curl -H "Authorization: Bearer $TOKEN" https://api.themoviedb.org/3/authentication/token/new` gives a `request_token`.
  2. Signed in to TMDB as that account, open `https://www.themoviedb.org/authenticate/<request_token>` and approve it.
  3. `curl -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' -d '{"request_token":"<request_token>"}' https://api.themoviedb.org/3/authentication/session/new` gives the `session_id` for `TMDB_SESSION`.

  Both are built into the app, so anyone who has the app file can change that account's scores. Give the app only to people you would give the account to.

## Working on it

| Folder | What's in it |
|---|---|
| `shared/` | the app itself: every screen, and the clients for each server |
| `app/`, `ios/` | the wrappers for Android, and for iPhone and iPad |
| `opener/` | a tiny app for the projector. Google TV's remote protocol can't open Jellyfin itself, so this opens it when asked for `theater://jellyfin` |
| `site/` | the pages Google asks for |

[PRODUCT.md](PRODUCT.md) says who Hestia is for and what it must keep doing. [DESIGN.md](DESIGN.md) describes how it looks.

### Tests

```bash
./gradlew :shared:verifyRoborazziAndroidHostTest   # everything, as CI runs it
./gradlew :shared:recordRoborazziAndroidHostTest   # record new screenshots after changing a screen on purpose
./gradlew :shared:compileKotlinIosArm64            # catches code that won't compile for iOS, on Linux too
```

They live in `shared/src/androidHostTest` and need no device:

- **Unit:** plain Kotest specs, such as `RoomTest`.
- **Component:** one composable on Robolectric, such as `SetupScreenTest`.
- **Screenshot:** `ScreenshotTest` compares screens at phone and tablet size with the pictures in `screenshots/`.
- **Integration:** `TheaterIntegrationTest` runs the real clients against `FakeServers`, a local server that plays Home Assistant and Jellyfin.

### TestFlight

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

The package and bundle id `com.sloan.hestia` must never change: every device would treat the app as a new one.

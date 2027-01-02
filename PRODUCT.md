# Product

<!-- impeccable:product-schema 1 -->

<!-- Drawn from the code and the owner's earlier roadmap, not from an interview. -->

## Platform

adaptive

One Compose Multiplatform interface for Android, iPhone and iPad. It looks the same on all of them and adapts to the room the screen gives, not to the operating system.

## Users

One household, in its own home theater. The main device is a tablet that stays in the theater, shared by everyone and used in a dim room, often from a seat and at a glance. The same app runs on each person's phone, held on its side. Whoever holds it wants to get something playing, or change the sound or the lights, without finding four remotes.

## Product Purpose

Hestia runs the whole theater from one place: it wakes the projector, sets the receiver, starts the film, and handles the volume and the lights while it plays. It works when an evening needs no other remote and nobody has to know which device does what.

## Positioning

- **The evening is the unit, not the device.** Picking a film wakes the projector, switches every input and starts it. No screen is about a single box.
- **It talks straight to the home's own servers.** There is no Hestia account and no Hestia server. Only YouTube, posters and the household's scores at TMDB, and filming locations from Wikidata come from outside.

## Operating Context

- **Home Assistant** controls the projector, receiver and lights, and reports their state live.
- **Jellyfin** holds the library and plays on the projector. Its libraries are Movies, Shows and Anime.
- **The Samsung TV** opens its own apps when asked over the home network, which Home Assistant can't do.
- **Seerr** takes requests for what the library lacks, signed in through Jellyfin.
- **Wikidata** says where a title was filmed. It is asked with the title's IMDb id and nothing else.
- **YouTube** plays in the projector's own app, from each person's subscriptions.
- **The `opener/` app** on the projector starts Jellyfin, because the remote protocol can't.
- One home's servers and entities are built in from `.env`.

## Capabilities and Constraints

- **Pages:** Home, Movies, Shows, Anime, YouTube, Seerr, Remote and Lights. Remote opens by itself when something starts, and shows it beside the pad.
- **Rooms:** Theater, Gaming, Living room, Bedroom and Office, picked at the top of every page and remembered by each device. A room shows only what it has: Gaming and Office have only lights, and the Living room and Bedroom have every page but Lights.
- **Home** opens on "Continue watching": half-watched films and episodes and the next episode of each series, last watched first. Anything watched for less than two minutes is left out. Removing something hides it on every device of that Jellyfin user until it is watched again, and changes nothing about its place or history.
- **A title's page** shows its scores, its cast with their age when it came out, more like it, and where it was filmed, whether or not the library has it. For the library, the cast, birthdays and lookalikes come from Jellyfin. Everything else comes from Seerr. Shows have no IMDb score, because Seerr has none, and Wikidata knows where only about half of the library was filmed. What a source doesn't know is left out.
- **A shelf gives its posters the room.** Scrolling down a wall of posters slides the top bar and the search row out of the way, and scrolling back up returns them. The theater's tablet shows seven posters across.
- **Holding a poster, an episode or something in "Continue watching"** offers to mark it as watched, or to undo that. A show counts with every episode of it. It is the signed-in Jellyfin user's history. Watched posters have a check.
- **The household's score:** when a movie ends, Hestia asks for one score in stars out of ten, half a star at a time. The household settles on it out loud, and Hestia only notes it down. The page of a movie or a show has it beside the critics' scores, where a tap changes it, and offers to rate one that has none, whether or not the library has it. A show gets one score for all of it. Rated, on the Seerr page, lists everything scored, the best first. One TMDB account keeps the scores, so every device shows the same ones, and TMDB's own site lists and changes them too. A score given there shows here within ten minutes. Jellyfin doesn't get them: its own score is one person's, it only covers what the library has, and its apps don't show it. Built without a TMDB account, the app has no scores.
- **A person's page** shows their life, what else the library has them in, what they were in within a year of the title it was opened from, and the movies the library lacks. No source has filming dates, so their age when filming counts on a year before the release and says "about".
- **Titles and people lead to each other** as far as anyone taps, and Back retraces it. The dock follows along: a title in the library opens on its shelf, and one that isn't opens on the Seerr page, where it can be requested.
- **IMDb's own pages** for titles, trivia, filming locations and actors open outside Hestia.
- **Replacing what's playing** asks first, wherever the tap was, and so does turning it off with a tap. The next episode button and holding Turn off don't.
- **The Bedroom's Samsung TV** plays the library and opens YouTube videos, but doesn't tell which video is on, so those get only the remote. It has no modes, only on and off.
- **The Living room's Roku TV** does the same, and wakes when something starts. Jellyfin's server can't control its Jellyfin app, so pause, skip and stop press the remote's keys, the bar only shows the place, and captions are changed on the TV. When YouTube asks who's watching, the app presses OK, which picks whoever YouTube suggests. It tells neither its volume nor its picture mode, so neither is shown.
- **Modes:** Movie, PlayStation and Off, on Home. Off is on Remote too. A tap turns off the screen and its sound and leaves the lights, and a hold turns off everything in the room. While the screen is off, that button turns it on instead.
- **Lights:** the Theater has its own and the Bar's. The Theater's and the Gaming area's have a switch at the top of every Theater page.
- **The theater's lights follow the film,** whichever remote started it. They fade out over 20 seconds when a movie or an episode starts, and fade back to how they were when the credits start, or to 20% if they were off. A series stays dark from one episode to the next, and its lights return after the last one, or 20 seconds after it stops. Lights someone turns on during the film stay as they are, and so does the Bar. This needs Hestia open on some device.
- **Where the credits start** comes from Jellyfin: from a plugin that finds them, or from the names of the chapters. When neither knows, the lights wait until the movie stops.
- **The sound track,** such as another language or 5.1 instead of 7.1, is picked beside the captions when there is more than one. The Living room's TV can't be told to change it.
- **The picture mode** is beside the volume in the Theater and the Bedroom. The bedroom's TV offers Filmmaker, Movie, Standard and Dynamic. The projector's choices follow what is playing, and differ between Dolby Vision, HDR and the rest. Its menu starts with its brightness, which goes low enough to sleep under. The projector answers a switch to Filmmaker with an error and makes it anyway, so Hestia waits 20 seconds for the mode to show before it reports one.
- **The volume has a ceiling** in each room (`Tv.maxVolume`), whatever the finger does.
- **An Android device's volume buttons** turn the theater's volume while the app is open there and the receiver is on. iOS has no way to do this.
- **A finger wins over the device for two seconds,** so a dial never jumps back while the receiver catches up.
- **After five minutes without a touch,** the app shows a sleep screen that keeps moving so nothing burns in. On Android it keeps the screen on, but on battery it lets the tablet turn it off after half an hour without a touch when nothing is playing. An iPad stays on. An iPhone stays awake for 45 seconds after a touch, and only then starts its own timer, so it outlasts a short video between swipes.
- **Crunchyroll** only opens, from a button on every TV's remote. It has no official way for other apps to read its shows or what an account has watched, so it has no page of its own.
- **YouTube** allows 100 searches a day, has no home feed, Watch Later or history, and counts a video for the profile picked on the projector. When it asks who's watching, Hestia opens the video again, which plays it as the last profile used.
- **PlayStation** is only an input. The app can't launch games or show what is being played.
- **Next:** the TV in the living room.
- **Undecided:** a kiosk mode for the tablet, music, and richer PlayStation support.

## Brand Commitments

- The name is **Hestia**, after the Greek goddess of the hearth. The fire is the identity.
- The voice is plain and short, and speaks to someone about to watch a film: "Surprise me", "Who's watching?", "Nothing here yet". Errors say what happened and what to do next.
- People see names like Movie, Theater and Captions, never entity ids, protocols or device models.

## Evidence on Hand

- Recorded screenshots of the first sign-in screen: `shared/src/androidHostTest/screenshots/`.
- The public pages Google requires: `site/`. They must stay public and never describe the home network.
- No users outside the household, testimonials, reviews or benchmarks exist. Don't invent any.

## Product Principles

- **One tap for what happens every night,** two for what happens once.
- **Show the real state.** What is lit, playing or loud comes from the device, not from what was last pressed.
- **The film comes first.** While something plays, the app steps back and leaves only what someone might reach for.
- **Nothing sudden.** A stray touch never jumps the volume, and nothing flashes in a dark room.
- **Nothing about the home leaves it.** Addresses, entity ids and keys stay in `.env`.

## Accessibility & Inclusion

- Every control has a name, a role and a state for screen readers, and dials can be set without dragging.
- The animated fire stands still when the device turns animations off.
- No formal standard has been chosen.

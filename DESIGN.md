---
name: Hestia
description: A home theater remote lit by its own fire.
colors:
  ember: "#FF9446"
  ember-light: "#FFC27A"
  ember-deep: "#F06A35"
  highlight: "#FFB469"
  night: "#2B0913"
  well: "#260713D1"
  solid-well: "#2B0815"
  raised: "#4A1522"
  track: "#57202C"
  cream: "#FFF0DA"
  apricot: "#FFD0A6"
  ink: "#3D0A12"
typography:
  headline:
    fontFamily: "Gabarito"
    fontSize: "42sp"
    fontWeight: 600
    lineHeight: 1.08
    letterSpacing: "-0.01em"
  title:
    fontFamily: "Gabarito"
    fontSize: "22sp"
    fontWeight: 600
    lineHeight: 1.08
    letterSpacing: "-0.01em"
  body:
    fontFamily: "Gabarito"
    fontSize: "17sp"
    fontWeight: 500
    lineHeight: "25sp"
  label:
    fontFamily: "Gabarito"
    fontSize: "17sp"
    fontWeight: 600
    lineHeight: 1.25
  detail:
    fontFamily: "Gabarito"
    fontSize: "16sp"
    fontWeight: 500
    lineHeight: 1.25
rounded:
  poster: "16dp"
  row: "20dp"
  menu: "22dp"
  scene: "24dp"
  art: "26dp"
  key: "28dp"
  room: "30dp"
  full: "9999px"
spacing:
  gap-sideways: "8dp"
  gap-roomy: "16dp"
  margin-phone: "14dp"
  margin-roomy: "40dp"
components:
  pill-button-lit:
    backgroundColor: "{colors.ember}"
    textColor: "{colors.ink}"
    rounded: "{rounded.full}"
    height: "56dp"
    padding: "0 22dp"
  pill-button:
    backgroundColor: "{colors.well}"
    textColor: "{colors.cream}"
    rounded: "{rounded.full}"
    height: "56dp"
    padding: "0 22dp"
  chip:
    backgroundColor: "{colors.well}"
    textColor: "{colors.cream}"
    rounded: "{rounded.full}"
    height: "48dp"
    padding: "0 18dp"
  chip-selected:
    backgroundColor: "{colors.highlight}"
    textColor: "{colors.ink}"
    rounded: "{rounded.full}"
    height: "48dp"
    padding: "0 18dp"
  field:
    backgroundColor: "{colors.well}"
    textColor: "{colors.cream}"
    rounded: "{rounded.full}"
    height: "48dp"
    padding: "0 18dp"
  menu:
    backgroundColor: "{colors.solid-well}"
    textColor: "{colors.cream}"
    rounded: "{rounded.menu}"
  scene-button:
    backgroundColor: "{colors.raised}"
    textColor: "{colors.cream}"
    rounded: "{rounded.scene}"
---

# Design System: Hestia

The tokens live in `shared/src/commonMain/kotlin/com/sloan/hestia/ui/TheaterTheme.kt`, and the controls in `Controls.kt`. When this file and the code disagree, the code is right.

## Overview

**Creative North Star: "The Hearth"**

The tablet is the fireplace of the theater. A fire glows from below the bottom edge of every page, and it is the volume: turn the sound up and it swells, turn it down and it sinks. Controls are pieces of dark glass in front of it, and whatever is on or picked takes the colour of the flames.

While something plays, the glow dies down so the film is the brightest thing in the room.

It is made for a dark room and tired eyes at arm's length: large targets, few words, no white and no blue light.

**Key Characteristics:**
- One light source, always from below.
- Dark wells for controls at rest, ember for what is lit.
- Round-ended shapes everywhere a finger goes.
- One typeface in three weights.
- Slow, continuous motion that means something.

## Colors

Every colour belongs to a fire at night: burgundy dark, orange flame, cream light.

### Primary
- **Ember** (`ember`, drawn as a gradient from `ember-light` through `ember` to `ember-deep`): whatever is on, current, or the one thing to press.
- **Highlight** (`highlight`): the flat stand-in for Ember where a gradient would be too much, such as a selected chip, the border of the picked card, progress, and the current choice in a menu.

### Neutral
- **Night** (`night`): the background, and the coldest edge of the glow.
- **Well** (`well`): the see-through dark glass under controls. **Solid Well** is the same colour made opaque, for menus and badges that sit over pictures.
- **Raised** (`raised`): a step up from a Well, for controls inside one and for pictures still loading.
- **Track** (`track`): the empty part of a slider.
- **Cream** (`cream`): text and icons on anything dark.
- **Apricot** (`apricot`): smaller, secondary text.
- **Ink** (`ink`): text and icons on anything lit.

### Named Rules
**The Lit Rule.** Ember means "on", "here" or "press this". It never decorates.

**The Ink Rule.** Cream on dark, Ink on lit. `Pressable` sets this by itself, so content inside one never picks its own colour.

**The No Cold Light Rule.** No white, grey, blue or green in the interface. Pictures are the only things allowed other colours.

## Typography

**Font:** Gabarito, bundled in Medium (500), SemiBold (600) and Bold (700)

**Character:** Round and sturdy, friendly without being childish, and easy to read from a seat.

### Hierarchy
- **Headline** (`headline`, 30sp on phones): the name of an open title, and of what is playing.
- **Title** (`title`): section names such as "New in your library", and room names, which grow to 32sp on a tablet. "Continue watching" is 28sp, or 26sp on phones, because it leads Home.
- **Body** (`body`): stories and instructions, at most 480dp wide when centered.
- **Label** (`label`): the words on controls, from 14 to 22sp by the size of the control.
- **Detail** (`detail`): the smaller print beside a label, in Apricot.
- **Clock** (600, 128sp on a tablet, 80sp on a phone): the sleep screen only.

### Named Rules
**The Weight Rule.** Hierarchy comes from size and from Cream against Apricot. Bold is kept for the current choice in a menu and the letter strip.

**The Sentence Rule.** Words are written in sentence case, never in capitals.

## Layout

Always landscape, in two sizes of room, chosen by the space the window has and never by the kind of device:

| Space | When | Margin | Gap | Bar height |
|---|---|---|---|---|
| Sideways | shorter than 520dp | 14dp | 8dp | 48dp |
| Roomy | everything else | 40dp | 16dp | 48dp |

- **The frame never changes.** A bar on top holds the light switches, what's playing, the room and the volume. A dock at the bottom holds the pages, in rooms with more than one. Only the middle crossfades.
- **The dock** is 4dp taller than a bar. It puts names beside its icons from 860dp, and under them below that.
- **A wall of posters takes the room it can.** A scroll down the wall slides the top bar and the search row out of the way, and a scroll back up returns them. The dock stays.
- **Posters** fill the width in columns of at least 132dp when Roomy, which is seven across on the theater's tablet, and 108dp otherwise.
- **Typing** hides the dock, and the top bar too when Sideways.
- **What needs saying** sits in the top bar's spare room: what the app is busy with, or what went wrong. Nothing on the page moves when it comes and goes. A phone's bar has no spare room, so the theater's lamps make way for it. It brings back a bar that a wall of posters had slid away.
- **Lists melt** away over 14dp at their top and bottom instead of being cut off.

## Elevation & Depth

There are no shadows. Depth comes from light: the glow is furthest back, Wells let it through, Raised sits on a Well, and lit things look closest because they are brightest.

### Named Rules
**The No Shadow Rule.** If something needs to stand out, light it or raise its tone.

**The One Fire Rule.** Light comes from the bottom of the screen. A scene button glows from below too, about as brightly as its scene lights the room.

## Shapes

Anything pressed is round-ended or a circle. Pictures and blocks have soft corners that grow with their size: 16dp for a poster, 20dp for a row or card, 24dp for a scene, 26dp for large pictures, 28dp for a remote key and 30dp for a room.

## Components

### Buttons
Calm until they matter.
- **Shape:** fully rounded, 56dp tall.
- **Lit:** the Ember gradient with Ink, for the one thing to press, such as "Resume".
- **At rest:** a Well with Cream, for everything beside it, such as "Details" or "Back".
- **Icon buttons:** 56dp circles with a 26dp icon and no background of their own.

### Chips
- **Style:** 48dp tall, a Well with Cream.
- **State:** Highlight with Ink when selected.

### Cards / Containers
- **Posters** are 2:3 and show their title until the picture arrives. A badge is a Solid Well pill along the bottom.
- **Continue watching cards** are 16:9 with the name and what is left under them, and progress as a 6dp Highlight line along the bottom. The picture plays, the name opens the details, and three dots open a menu to remove it.
- **Lights and series** sit in a Well. Containers have no borders.

### Inputs / Fields
- **Style:** a 48dp Well with the hint in Apricot inside it and an Ember cursor.

### Questions
Only something that would end the film asks first. A Raised card over a dimmed page names what starts and what stops, with the change lit. A tap beside it keeps the film on.

### Navigation
- **The dock:** one Well with eight equal tabs. The current one is lit, and the others have no background.
- **Light switches:** the whole pill, marked with a bulb, lights up with the lights.
- **The room menu:** a pill marked with a door. **The picture menu** is a circle with a picture frame beside the volume, in the rooms whose screen has picture modes. It fades while there is nothing to pick, and its menu says why. The projector's menu starts with a brightness slider, above the modes so a phone shows it without a scroll.
- **Menus:** Solid Well, with 56dp rows.

### Dials
- **The volume pill** has minus and plus at its ends. Its number mutes on a tap and turns on a sideways drag.
- **Sliders** are a 12dp bar with a 13dp knob, filled with a gradient that gets hotter toward the knob.
- Dragging moves a dial from where it is. Touching a spot never jumps to it.

### The Glow
The fire behind every page (`Glow.kt`). Its height follows the volume, or the lights in a room without any, and a ring of light spreads through it when that changes. It darkens while something plays and stops while the app sleeps. It is drawn at an eighth of its size and stretched, because a tablet can't fill the screen with this many gradients in time.

### A Title's Page
The same for the library and for what can be requested. Rows of 116dp tiles, each a poster or a portrait with its name and one or two details under it (`AboutPage.kt`). Scores are 48dp Wells beside the story, Raised where they sit in a Well already, and each opens its source. On a phone they come after the buttons, so Play stays in reach. A show keeps all this behind "Cast and more", next to its seasons, and opens on it when an episode is playing. A pill with an arrow leaving a box goes outside Hestia. Back stays put while the page scrolls under it.

### The Pad
Four arrows around OK (`RemotePage.kt`). A swipe anywhere on it, OK included, moves one step as soon as the finger has gone 32dp. It moves against the swipe, because a swipe drags what is on the screen the way it does on a phone: a swipe up goes down to the next thing. Anything shorter is still a tap on whatever is under it. OK is lit while nothing plays; while the screen is off, Turn on is lit instead.

### The Player
What the Remote page shows beside the pad while something plays (`Player.kt`): the picture, the name, how far in it is, and the controls. Pause is the only lit control, so the pad's OK rests until nothing plays. Next episode shows only when there is one. The picture opens who is in it, with a "Who's in this?" badge, for anything from the library. Dragging the bar jumps when the finger lets go. A video that doesn't tell its length gets only pause and stop.

### The Sleep Screen
Posters drift past a dark vignette with a slowly wandering clock. While something plays, its poster, its name and when it ends wander along with the clock. PlayStation shows a gamepad.

### Motion
- Pages crossfade in 180ms. The glow follows the volume over 600ms and darkens over 1.2s.
- The fire runs at about 30 frames a second and the sleep screen at 15, which takes 40% less of the tablet's processor than 30. Both stand still when the device turns animations off.

## Do's and Don'ts

### Do:
- **Do** build on `Pressable`, `PillButton`, `Chip`, `Heading`, `Label` and `Detail` before drawing something new.
- **Do** keep anything pressed at least 48dp tall.
- **Do** check every screen Sideways and Roomy.
- **Do** give every control a name, and a selected or on state where it has one.
- **Do** tie new motion to something real, such as the volume, the lights or how far in the film is.

### Don't:
- **Don't** add shadows, white surfaces or a light theme.
- **Don't** use Ember for something that is neither on, current nor the main action.
- **Don't** put two lit buttons side by side unless both are really on.
- **Don't** show entity ids, device models or server names where a person's word would do.

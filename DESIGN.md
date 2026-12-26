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
  tile: "#FFE9C0"
  tile-ink: "#8F2716"
typography:
  display:
    fontFamily: "Gabarito"
    fontSize: "58sp"
    fontWeight: 600
    lineHeight: 1.08
    letterSpacing: "-0.01em"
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
  tile: "10dp"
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
  gap-upright: "10dp"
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
  hearth-tile:
    backgroundColor: "{colors.tile}"
    textColor: "{colors.tile-ink}"
    rounded: "{rounded.tile}"
---

# Design System: Hestia

The tokens live in `shared/src/commonMain/kotlin/com/sloan/hestia/ui/TheaterTheme.kt`, and the controls in `Controls.kt`. When this file and the code disagree, the code is right.

## Overview

**Creative North Star: "The Hearth"**

The tablet is the fireplace of the theater. A fire glows from below the bottom edge of every page, and it is the volume: turn the sound up and it swells, turn it down and it sinks. Controls are pieces of dark glass in front of it, and whatever is on or picked takes the colour of the flames.

While something plays, the glow dies down and a real hearth takes its place: the picture hangs over a mantel, candles stand for the lights, one more burns down with the film, and the tiles around the fire are the controls. The scene is drawn, warm and a little storybook, but every part of it works.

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

### Secondary
- **Tile** and **Tile Ink** (`tile`, `tile-ink`): the glazed tiles beside the fire on the Playing page, and nowhere else.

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
- **Display** (`display`, 34sp on phones): the title to carry on with on Home.
- **Headline** (`headline`, 30sp on phones): the name of an open title, and of what is playing.
- **Title** (`title`): section names such as "New in your library", and room names, which grow to 32sp on a tablet.
- **Body** (`body`): stories and instructions, at most 480dp wide when centered.
- **Label** (`label`): the words on controls, from 14 to 22sp by the size of the control.
- **Detail** (`detail`): the smaller print beside a label, in Apricot.
- **Clock** (600, 136sp on a tablet, 84sp or 68sp on a phone): the sleep screen only.

### Named Rules
**The Weight Rule.** Hierarchy comes from size and from Cream against Apricot. Bold is kept for the current choice in a menu and the letter strip.

**The Sentence Rule.** Words are written in sentence case, never in capitals.

## Layout

Three sizes of room, chosen by the space the window has and never by the kind of device:

| Space | When | Margin | Gap | Bar height |
|---|---|---|---|---|
| Upright | narrower than 600dp | 14dp | 10dp | 48dp |
| Sideways | shorter than 520dp | 14dp | 8dp | 48dp |
| Roomy | everything else | 40dp | 16dp | 56dp |

- **The frame never changes.** A bar on top holds the light switches, what's playing, the room and the volume. A dock at the bottom holds the pages, in rooms with more than one. Only the middle crossfades.
- **Upright** moves the volume above the dock, where a thumb reaches it, and stacks what sits side by side elsewhere.
- **The dock** puts names beside its icons from 860dp, and under them below that.
- **Posters** fill the width in columns of at least 165dp when Roomy and 108dp otherwise.
- **Typing** hides the dock, and the top bar too when Sideways.
- **Lists melt** away over 14dp at their top and bottom instead of being cut off.

## Elevation & Depth

There are no shadows. Depth comes from light: the glow is furthest back, Wells let it through, Raised sits on a Well, and lit things look closest because they are brightest.

### Named Rules
**The No Shadow Rule.** If something needs to stand out, light it or raise its tone.

**The One Fire Rule.** Light comes from the bottom of the screen. A scene button glows from below too, about as brightly as its scene lights the room.

## Shapes

Anything pressed is round-ended or a circle. Pictures and blocks have soft corners that grow with their size: 16dp for a poster, 20dp for a row or card, 24dp for a scene, 26dp for large pictures, 28dp for a remote key and 30dp for a room.

The Playing page is the exception, because it is built from masonry: a square-shouldered gilt frame (4dp), a flat mantel (8dp), glazed tiles (10dp) and an arched firebox.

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
- **Up next cards** are 16:9, with progress as a 6dp Highlight line along the bottom and a 4dp Highlight border when picked.
- **Lights and series** sit in a Well. Containers have no borders.

### Inputs / Fields
- **Style:** a 48dp Well with the hint in Apricot inside it and an Ember cursor.

### Navigation
- **The dock:** one Well with eight equal tabs. The current one is lit, and the others have no background.
- **Light switches:** the whole pill, marked with a bulb, lights up with the lights.
- **The room menu:** a pill marked with a door, which the phone held upright leaves out.
- **Menus:** Solid Well, with 56dp rows.

### Dials
- **The volume pill** has minus and plus at its ends. Its number mutes on a tap and turns on a sideways drag.
- **Sliders** are a 12dp bar with a 13dp knob, filled with a gradient that gets hotter toward the knob.
- Dragging moves a dial from where it is. Touching a spot never jumps to it.

### The Glow
The fire behind every page (`Glow.kt`). Its height follows the volume, or the lights in a room without any, and a ring of light spreads through it when that changes. It darkens while something plays or the app sleeps.

### The Mantel
The Playing page (`MantelPage.kt`, `Fire.kt`). The flames follow the volume and sink to embers when paused. The mantel's edge shows how far in the film is, and dragging along it seeks. The outer candles switch the Theater and Gaming lights.

### The Sleep Screen
Posters drift past under a dim layer and a slowly wandering clock. While something plays, it is the mantel at about half brightness instead.

### Motion
- Pages crossfade in 180ms. The glow follows the volume over 600ms and darkens over 1.2s.
- The fire runs at about 30 frames a second, and stands still when the device turns animations off.

## Do's and Don'ts

### Do:
- **Do** build on `Pressable`, `PillButton`, `Chip`, `Heading`, `Label` and `Detail` before drawing something new.
- **Do** keep anything pressed at least 48dp tall, and 56dp when Roomy.
- **Do** check every screen Upright, Sideways and Roomy.
- **Do** give every control a name, and a selected or on state where it has one.
- **Do** tie new motion to something real, such as the volume, the lights or how far in the film is.

### Don't:
- **Don't** add shadows, white surfaces or a light theme.
- **Don't** use Ember for something that is neither on, current nor the main action.
- **Don't** put two lit buttons side by side unless both are really on.
- **Don't** use the tiles, gilt or mantel outside the Playing page.
- **Don't** show entity ids, device models or server names where a person's word would do.

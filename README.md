# Pocket Locker Reborn

A custom lock screen for Android handhelds, inspired by the Nintendo Switch lock screen.
When the display wakes up, the lock screen shows three dots — unlock it by pressing any
button (or tapping the screen) three times.

Originally built for the **Retroid Pocket Nova** (Android 13, 4:3 screen), but it should
work on any Android 8.1+ device.

> **AI-assisted project.** Pocket Locker Reborn is built with the help of AI coding assistants.

## Screenshots

### On a dual-screen handheld

The top screen shows the lock too, with the same theme or one of its own. While you edit, it becomes a live preview.

<table>
  <tr>
    <td><img src="docs/screenshots/dual-arcade.png" alt="Arcade theme on both screens" /></td>
    <td><img src="docs/screenshots/dual-retro.png" alt="Retro handheld theme on both screens" /></td>
  </tr>
  <tr>
    <td align="center">Arcade</td>
    <td align="center">Retro handheld</td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/dual-dotmatrix.png" alt="Dot matrix theme on both screens" /></td>
    <td><img src="docs/screenshots/dual-hearts.png" alt="Hearts theme on both screens" /></td>
  </tr>
  <tr>
    <td align="center">Dot matrix</td>
    <td align="center">Hearts</td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/dual-dashboard.png" alt="Dashboard theme on both screens" /></td>
    <td><img src="docs/screenshots/dual-mood.png" alt="Battery mood theme on both screens" /></td>
  </tr>
  <tr>
    <td align="center">Dashboard</td>
    <td align="center">Battery mood</td>
  </tr>
  <tr>
    <td colspan="2" align="center"><img src="docs/screenshots/dual-editor.png" alt="Lock editor on the bottom screen with the live preview on the top screen" width="50%" /></td>
  </tr>
  <tr>
    <td colspan="2" align="center">Lock editor with the live preview on top</td>
  </tr>
</table>

### Console-style prompts

<table>
  <tr>
    <td><img src="docs/screenshots/prompt-wii.png" alt="Wii-style prompt: Press A to continue" /></td>
    <td><img src="docs/screenshots/prompt-playstation.png" alt="PlayStation-style prompt: Press X to continue" /></td>
  </tr>
  <tr>
    <td align="center">Wii-style</td>
    <td align="center">PlayStation-style</td>
  </tr>
</table>

### App

<table>
  <tr>
    <td><img src="docs/screenshots/lock.png" alt="Lock screen" /></td>
    <td><img src="docs/screenshots/lock-press.png" alt="Lock screen with the A-button prompt" /></td>
  </tr>
  <tr>
    <td align="center">Lock screen</td>
    <td align="center">Unlock prompt</td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/setup.png" alt="Settings" /></td>
    <td><img src="docs/screenshots/permissions.png" alt="Permissions" /></td>
  </tr>
  <tr>
    <td align="center">Settings</td>
    <td align="center">Permissions</td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/editor.png" alt="Lock editor" /></td>
    <td><img src="docs/screenshots/editor-top.png" alt="Lock editor preview on the second screen" /></td>
  </tr>
  <tr>
    <td align="center">Lock editor</td>
    <td align="center">Live preview on the second screen</td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/buttons.png" alt="Unlock buttons" /></td>
    <td><img src="docs/screenshots/passcode.png" alt="Button password" /></td>
  </tr>
  <tr>
    <td align="center">Unlock buttons</td>
    <td align="center">Button password</td>
  </tr>
</table>

## Features

- **3-press unlock** — any button, trigger or screen tap counts; progress shown as three dots.
- **Console-style prompts** — instead of the dots, pick a nostalgic prompt: Wii-style
  *Press Ⓐ to continue*, Xbox-style *Press Ⓐ to start*, PlayStation-style *Press ✕ to continue*,
  a blinking arcade *PRESS START* or a Game Boy-green *PRESS START*. One press of the shown
  button opens the lock.
- **Button password** — set a combination of 3–10 buttons (face buttons, D-pad, shoulders,
  triggers, Start/Select). It works the same in Retroid's *Retro* and *Xbox* button layouts
  (A/B and X/Y are matched as pairs), and screen taps never unlock while it is set.
- **Lock on wake** — appears automatically every time the display turns on.
- **Apps are paused while locked** — the lock screen is an opaque activity above the running app,
  so music or gameplay does not continue in the background.
- **Screen-off timeout** — if you accidentally wake the device and don't unlock it, the screen
  turns off again after the chosen time (5 s – 2 min, or *Never*). Requires the device
  administrator permission.
- **No flash** — with the system lock set to *None*, the lock screen is a pre-attached overlay,
  so the first frame after wake-up is the lock screen itself.
- **Slide-down unlock animation.**
- **Click sound & vibration** (can be turned off).
- **Custom appearance** — your own background photo (stored losslessly as WebP/PNG, up to 4096 px),
  animated GIF or looping video (muted, plays only while the screen is on), pan/zoom, plus dot
  size, position and colors from a palette.
- **Aspect-ratio independent** — positions are stored as fractions of the screen, so the same
  settings adapt to any resolution (16:9, 4:3, ...).
- **No ads, no analytics, no internet permission.**

## Installation

1. Download the latest `PocketLock-<version>.apk` from the [Releases](../../releases) page.
2. Copy it to the device and install it (allow installation from unknown sources), or use adb:

```
adb install -r PocketLock-1.0.apk
```

## Setup

1. Open **Pocket Locker Reborn**.
2. **Permissions** tab: grant *Display over other apps* and disable battery optimization.
3. Android Settings → Security → Screen lock → set **None** (recommended) or *Swipe*.
4. **Options** tab: turn on **Lock enabled**.
5. Optional: grant **Device administrator** (Permissions tab, needed to turn the screen off again
   when the lock screen is not unlocked) and pick a time in **Screen off after**.
6. Full instructions are available under the **(i)** button in the app.

## Appearance

Open **Appearance…** from the Options tab:

- **Style** — three dots (Switch-style) or one of the console prompts.
- **Background** — choose your own photo, GIF or video, or keep the black background;
  pan/zoom it.
- **Dots** — size, spacing and position of the dots or the prompt.
- **Colors** — color palette + opacity for the active and inactive dot.

## Button password

Options tab → **Button password…**: press your combination on the console, tap *Next*, press it
again to confirm. *Remove password* turns it off. If no gamepad is connected (e.g. a phone), the
password is ignored so the lock can never get stuck.

## Building from source

Requirements: JDK 17, Android SDK (platform 35, build-tools 35.0.0), Gradle 8.11.1.

```
./gradlew assembleRelease
```

For a signed release build, create `keystore.properties` in the project root:

```
storeFile=keystore/your.jks
storePassword=...
keyAlias=...
keyPassword=...
```

## Disclaimer

This is a personal hobby project. **The code, documentation and release process were created
with the help of AI** (an AI coding assistant, see the note at the top). The app is provided "as is", without any
warranty, use it at your own risk. It is not a security-grade lock (it can be bypassed via
ADB/recovery) and it is not affiliated with Retroid, Nintendo or any other company.

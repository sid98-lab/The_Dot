# The Dot

![The Dot](store/feature-graphic-1024x500.png)

A tiny black dot waits in the corner of the screen. Every few swipes it grows, until it covers everything and the screen goes black, so doom scrolling becomes something you can see. Take a short break from the app and it starts fresh.

No timers, no limits, no nagging notifications. The dot itself is the signal to close the app.

## How it works

- Open a watched app and a 12dp black dot appears near the bottom-right corner.
- Every few swipes it jumps bigger. After 12 jumps the whole screen is black, with a calm message.
- **Friction** is a 7-stop stepper (Gentle, Medium, Firm): each jump takes 28, 24, 20, 16, 12, 8 or 4 swipes. New users start at Medium (16). A small phone preview shows the dot growing at the chosen level.
- Each jump is bigger than the last, so it creeps at first, then takes over.
- Drag the dot anywhere. It leaves a grey ghost trail and bounces when you drop it (the "Drop" in Dot & Drop).
- Leaving the app hides the dot, but a quick peek or a brush of the gesture bar doesn't reset it. Only about 30 seconds away from the app starts it fresh.
- **When it's full** decides what happens once it covers the screen:
  - **Gentle:** black everywhere except the navigation buttons. Close the app for 30 seconds to reset.
  - **Harsh:** the dot covers everything, navigation bar included. Locking the phone starts it fresh.
  - **Cooldown:** black, with a countdown you choose (30s, 1, 2, 3 or 5 minutes), even if you reopen the app.
- Safety: going home, locking the phone or pulling down notifications hides the dot instantly, so nobody gets stuck.
- **Pause the dot:** for 15 minutes, 1 hour, 2 hours, or until you resume.
- **Status:** a ring when off, a green dot when on, a yellow split dot when paused.
- **Help (?)**: steps written for the phone's brand and Android version: switching The Dot on or off, paying with UPI, and keeping it running.
- **Light and dark:** follows the phone at first; the sun or moon button switches it. The dot and the black screen stay black.
- **Auto Dot** is in the code but hidden (`AutoDot.ENABLED = false`), kept for later.

## Privacy

The Dot uses Android's Accessibility Service API only to know which app is open, when it scrolls, and to draw the dot on top. It never reads what is on screen, never taps or types for you, and has no internet access. Nothing leaves the phone. See [store/privacy-policy.html](store/privacy-policy.html).

## Project

| Folder | What's in it |
| --- | --- |
| `app/` | The Android app (Kotlin, no extra libraries) |
| `store/` | Google Play assets: icon, feature graphic, privacy policy |
| `README.txt` | How to run it on a phone from Android Studio |

Targets Android 16 (API 36), minimum Android 8.0 (API 26).

## Status

- **1.0.0:** first release, getting ready for a Google Play closed test.
- **1.0.1:** Help page, light theme, status dot, new pause options, 7-stop Friction, About with privacy and contact sheets. Lite mode moved to its own test app ([The Dot Lite](https://github.com/sid98-lab/The-Dot-Lite)).

Made by SidLab. Figma: Dot & Drop.

## Credits

The app uses the [Inter](https://rsms.me/inter/) typeface by Rasmus Andersson, bundled under the SIL Open Font License 1.1 (see `app/src/main/assets/fonts/Inter-OFL.txt`), and [Material Symbols](https://fonts.google.com/icons) icons by Google under the Apache License 2.0 (see `app/src/main/assets/material-symbols-LICENSE.txt`).

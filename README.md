# The Dot

![The Dot](store/feature-graphic-1024x500.png)

A tiny black dot waits in the corner of the screen. Every few swipes it grows, until it covers everything and the screen goes black, so doom scrolling becomes something you can see. Take a short break from the app and it starts fresh.

No timers, no limits, no nagging notifications. The dot itself is the signal to close the app.

## How it works

- Open a watched app and a 12dp black dot appears near the bottom-right corner.
- Every few swipes it jumps bigger. After 12 jumps the whole screen is black, with a calm message.
- **Welcome:** three animated screens on first launch: what The Dot is, switching it on in Accessibility (it notices when you come back and moves on), and the battery setting for your phone's brand.
- **How fast it grows** is a 7-stop stepper (Slow, Medium, Fast): each jump takes 28, 24, 20, 16, 12, 8 or 4 swipes. New users start at Medium (16). A small phone preview shows the dot growing at the chosen level.
- Each jump is bigger than the last, so it creeps at first, then takes over.
- Drag the dot anywhere. It leaves a grey ghost trail and bounces when you drop it (the "Drop" in Dot & Drop).
- Leaving the app hides the dot, but a quick peek or a brush of the gesture bar doesn't reset it. Only about 30 seconds away from the app starts it fresh.
- **Break time:** once the dot covers the screen it stays black for the time you choose (30s, 45s, 3m or 5m), even if you reopen the app, with "Just relax." and a big countdown. The navigation buttons stay.
- **Your apps:** where the dot appears. While the dot is paused, these settings are locked.
- **Dot customization** (free for now; `DotLook.FREE`): the dot's colour or a photo from your gallery (copied into the app's private storage), opacity (the centre stays solid, the edge softens), where it starts (bottom right or left, top right or left, centre), and growth speed at the start and near the end (Slow to Fast, blended jump by jump). Colour and opacity change on the dot straight away.
- **Help** is a folding FAQ: UPI payment blocked, switching The Dot on or off, the dot stopped showing up, changing how the dot looks.
- App pages have a faint dotted-notebook background, so they don't look like the phone's own settings. Buttons carry icons (pause, play, arrow, customize, info).
- **Home has two states, On and Paused.** If The Dot is switched off (for a UPI payment, say) or the phone stops it, opening the app shows the "Switch on The Dot" screen again; once it's on, you're back home. Accessibility settings open with The Dot highlighted where the phone's Settings app supports it.
- Safety: going home, locking the phone or pulling down notifications hides the dot instantly, so nobody gets stuck.
- **Pause the dot:** for 15 minutes, 1 hour, 2 hours, or until you resume.
- **Status:** a ring when off, a green dot when on, a yellow split dot when paused.
- **Help (?)**: steps written for the phone's brand and Android version: switching The Dot on or off, paying with UPI, and keeping it running.
- **Light and dark:** follows the phone at first; the sun or moon button switches it, with a small dot that grows out of the icon and covers the page in the new theme (`ThemeReveal.kt`). The dot and the black screen stay black.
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
- **1.0.1:** Help page, light theme, status dot, new pause options, 7-stop growth speed, welcome screens, Break time, About with privacy and contact sheets. Dot customization, Help as a FAQ.
- **1.0.2 (versionCode 6):** the theme change grows out of the sun or moon icon as a dot; new support email. The build for the closed test. The Dot Lite is on hold.

Made by SidLab. Figma: Dot & Drop.

## Credits

The app uses the [Inter](https://rsms.me/inter/) typeface by Rasmus Andersson, bundled under the SIL Open Font License 1.1 (see `app/src/main/assets/fonts/Inter-OFL.txt`), and [Material Symbols](https://fonts.google.com/icons) icons by Google under the Apache License 2.0 (see `app/src/main/assets/material-symbols-LICENSE.txt`).

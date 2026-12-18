# The Dot

![The Dot](store/feature-graphic-1024x500.png)

A tiny black dot waits in the corner of the screen. Every few swipes it grows, until it covers everything and the screen goes black, so doom scrolling becomes something you can see. Leave the app and it's gone.

No timers, no limits, no nagging notifications. The dot itself is the signal to close the app.

## How it works

- Open a watched app and a 12dp black dot appears near the bottom-right corner.
- Every swipe makes it a little bigger, until the whole screen is black.
- An **Intensity** slider, from Gentle to Harsh, sets how fast: about 120 swipes to black at Gentle, about 10 at Harsh. A small phone preview in settings shows the dot growing as you move it.
- Each swipe grows it by the same proportion, so it creeps at first, then takes over.
- Drag the dot anywhere. It leaves a grey ghost trail and bounces when you drop it (the "Drop" in Dot & Drop).
- Leave the app and the dot resets.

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

- **v1.2:** simpler settings screen: title, status, Accessibility button, Intensity, apps. No visit counts are kept.
- **v1.1:** Intensity slider with a live preview, in place of the 1 / 2 / 4 / 8 swipe choices.
- **v1.0:** ready for a Google Play closed test.

Designed by SibiSiddharth. Figma: Dot & Drop.

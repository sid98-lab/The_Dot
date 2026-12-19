# The Dot

![The Dot](store/feature-graphic-1024x500.png)

A tiny black dot waits in the corner of the screen. Every few swipes it grows, until it covers everything and the screen goes black, so doom scrolling becomes something you can see. Leave the app and it's gone.

No timers, no limits, no nagging notifications. The dot itself is the signal to close the app.

## How it works

- Open a watched app and a 12dp black dot appears near the bottom-right corner.
- Every few swipes it jumps bigger. After 12 jumps the whole screen is black, with a calm message: "Your phone is fine. Close the app to clear the screen."
- An **Intensity** slider, from Gentle to Harsh, sets how many swipes each jump takes. It snaps in steps of 4: every 32, 28, 24, 20, 16, 12, 8 or 4 swipes (black after 384 down to 48). New users start at every 16. A small phone preview in settings shows the dot growing as you move the slider.
- Each jump is bigger than the last, so it creeps at first, then takes over.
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

- **v1.6:** the navigation bar always stays visible, so Back / Home buttons (or the gesture bar) are never covered.
- **v1.5:** calm message on the black screen so nobody panics.
- **v1.4:** Intensity slider snaps in steps of 4 swipes (32 down to 4).
- **v1.3:** gentler Intensity range (every 32 to every 4 swipes) with visible jumps; new users start at every 16.
- **v1.2:** simpler settings screen: title, status, Accessibility button, Intensity, apps. No visit counts are kept.
- **v1.1:** Intensity slider with a live preview, in place of the 1 / 2 / 4 / 8 swipe choices.
- **v1.0:** ready for a Google Play closed test.

Designed by SibiSiddharth. Figma: Dot & Drop.

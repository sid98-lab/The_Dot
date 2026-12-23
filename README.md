# The Dot

![The Dot](store/feature-graphic-1024x500.png)

A tiny black dot waits in the corner of the screen. Every few swipes it grows, until it covers everything and the screen goes black, so doom scrolling becomes something you can see. Take a short break from the app and it starts fresh.

No timers, no limits, no nagging notifications. The dot itself is the signal to close the app.

## How it works

- Open a watched app and a 12dp black dot appears near the bottom-right corner.
- Every few swipes it jumps bigger. After 12 jumps the whole screen is black, with a calm message.
- A **Friction** slider (Gentle, Medium, Firm) sets how many swipes each jump takes. It snaps in steps of 4: every 32, 28, 24, 20, 16, 12, 8 or 4 swipes (black after 384 down to 48). New users start at every 16. A small phone preview in settings shows the dot growing as you move the slider.
- Each jump is bigger than the last, so it creeps at first, then takes over.
- Drag the dot anywhere. It leaves a grey ghost trail and bounces when you drop it (the "Drop" in Dot & Drop).
- Leaving the app hides the dot, but a quick peek or a brush of the gesture bar doesn't reset it. Only about 30 seconds away from the app starts it fresh.
- Once it covers the screen, the **Ending** setting decides what happens (an A/B/C test):
  - **Soft:** black everywhere except the navigation buttons. "Your phone is fine. The dot filled the screen. Close the app for 30 seconds to reset."
  - **Harsh:** the dot covers everything from the start, navigation bar included. "Press the power button, then unlock." Locking the phone starts it fresh.
  - **Cooldown:** black, with a countdown you choose (30s, 1, 2, 3 or 5 minutes), even if you reopen the app.
- Safety: going home, locking the phone or pulling down notifications hides the dot instantly, so nobody gets stuck.
- **Auto Dot:** a 14, 30 or 66-day plan. The dot starts gentle and gets stricter by itself, but only after a good day (one black screen or fewer). The Friction slider locks while the plan runs, and a calendar of dots shows progress.
- **Pause dot:** switches the dot off for 24 hours; it comes back by itself.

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
- **1.1.0:** Lite mode, for phones where UPI and bank apps block Accessibility apps.

Made by SidLab. Figma: Dot & Drop.

## Lite mode (1.1.0)

Some UPI and bank apps refuse to work while any Accessibility app is switched on. Lite mode runs The Dot without Accessibility:

- **Usage access** tells it which app is in front (checked twice a second while the screen is on).
- **Display over other apps** draws the dot.
- A foreground service keeps it running, so Android shows a small "The Dot is on" notification.

Differences from Full mode: the dot appears and hides up to about half a second late; it grows with taps instead of scrolls; Harsh can't cover the navigation buttons (instead, every watched app stays black until you lock and unlock); and the square around the dot can't be tapped through.

## Credits

The app uses the [Inter](https://rsms.me/inter/) typeface by Rasmus Andersson, bundled under the SIL Open Font License 1.1 (see `app/src/main/assets/fonts/Inter-OFL.txt`).

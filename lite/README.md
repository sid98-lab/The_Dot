# The Dot Lite

The Dot without Accessibility, so UPI and bank apps keep working.

A black dot sits on top of the apps you choose (Instagram by default). Every few touches it grows, until the screen goes black. Leave the app and it's gone; stay away 30 seconds and it starts fresh. Same Friction, Endings (Soft, Harsh, Cooldown), Auto Dot and Pause as The Dot.

- Package: `com.sidlab.thedot.lite` · version 1.0.0
- Permissions: Usage access (which app is open) and Display over other apps (draws the dot). A foreground service keeps it running, so Android shows a small "The Dot Lite is on" notification.
- No internet, no ads, no analytics, no third-party code.

## Differences from The Dot (Accessibility version)

- The dot appears and hides up to about half a second late (it checks the front app twice a second while the screen is on).
- It grows with touches on the screen instead of scrolls.
- Harsh can't cover the navigation buttons. Instead, once black, every watched app stays black until you lock and unlock the phone.
- The square around the dot can't be tapped through.

## Play Console

New app, separate from The Dot: its own listing, review and closed test. Declare the foreground service (special use) under App content. No Accessibility declaration is needed.

## Credits

Uses the [Inter](https://rsms.me/inter/) typeface by Rasmus Andersson, under the SIL Open Font License 1.1 (`app/src/main/assets/fonts/Inter-OFL.txt`).

Made by SidLab.

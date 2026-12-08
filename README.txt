THE DOT  -  Android app (v1.0)
Designed by SibiSiddharth. Figma: Dot & Drop.

WHAT IT DOES
- Open Instagram (or another app you tick in The Dot) and a 12dp black dot appears
  near the bottom-right corner.
- Every few swipes it takes one step bigger. You choose how many in The Dot:
  Grow every 1, 2, 4 or 8 swipes. After 12 steps the screen is black, so that is
  12, 24, 48 or 96 swipes. Each step is bigger than the last. No timer.
- Drag it anywhere. It leaves a grey ghost trail and bounces when you drop it.
- Keep doom scrolling and it covers everything: the whole screen goes black.
- Leave the app (home, recents, another app) and the dot is gone. Next time it starts small.

RUN IT ON YOUR PHONE
1. Unzip this folder somewhere easy, e.g. Documents\TheDot.
2. Android Studio > File > Open > choose the TheDot folder (the one with settings.gradle.kts).
3. Wait for "Gradle sync" to finish (bottom bar). The first time it downloads things,
   so it can take a few minutes. If it asks to install Android SDK 35, click Install.
4. On your phone: Settings > About phone > Software information > tap "Build number"
   7 times. Then Settings > Developer options > turn on USB debugging.
5. Plug the phone in with USB, allow debugging on the phone, pick your phone in the
   device menu at the top of Android Studio, and press the green Run button.
6. The Dot opens on your phone. Tap "Turn on in Accessibility settings", find
   The Dot under Installed apps, and switch it on.
7. Open Instagram and scroll.

IF SOMETHING GOES WRONG
- Switch is greyed out: Settings > Apps > The Dot > three dots (top right) >
  Allow restricted settings. Then try again.
- Build errors in Android Studio: copy the red error text and send it to Claude.
- To stop it: switch The Dot off in Accessibility settings, or untick the apps.

PRIVACY
The Dot only knows which app is in front and when it scrolls. It does not read
what is on screen (canRetrieveWindowContent is off) and has no internet access.

TUNING (app/src/main/java/com/sibisiddharth/thedot/DotService.kt, near the bottom)
- STEPS: how many size jumps from the small dot to a black screen (12).
- SWIPE_GAP_MS: how long a pause separates two swipes.
- START_DP / START_RIGHT_DP / START_BOTTOM_DP: starting size and spot.

GOOGLE PLAY (v1.0)
- Targets Android 16 (API 36), as Google Play requires for new apps.
- Shows a disclosure screen (Agree / No thanks) before Accessibility settings.
- The store folder has the privacy policy page, the 512 px icon and the feature graphic.
- Follow "The Dot: Play Store publishing guide" for the steps.

THE DOT  -  Android app (1.0.2)
Made by SidLab. Figma: Dot & Drop.

WHAT IT DOES
- Open Instagram (or another app you tick in The Dot) and a 12dp black dot appears
  near the bottom-right corner.
- Every few swipes it jumps bigger; after 12 jumps the screen is black. The "How fast
  it grows" stepper in The Dot (7 stops, Slow / Medium / Fast) sets how many swipes each jump
  takes: 28, 24, 20, 16, 12, 8 or 4 (new users start at Medium, 16). A small phone in
  settings previews it. No timer.
- Drag it anywhere. It leaves a grey ghost trail and bounces when you drop it.
- Keep doom scrolling and it covers everything: the whole screen goes black, with a
  white dot, "Just relax." and a big countdown. Break time in The Dot picks how long it
  stays black (30s, 45s, 3m or 5m); the navigation buttons stay.
  Going home, locking the phone or pulling down notifications always hides the dot.
  The navigation bar (Back / Home buttons or the gesture bar) is never covered.
- Leave the app and the dot hides. Come back within 30 seconds and it's exactly as before;
  stay away 30 seconds or more and it starts small again.
- Pause the dot for 15 minutes, 1 hour, 2 hours, or until you resume.
- The ? button opens Help, written for your phone's brand and Android version.
- The sun / moon button switches light and dark (it follows the phone until you tap it).
  A small dot grows out of the icon and covers the page in the new theme.

RUN IT ON YOUR PHONE
1. Unzip this folder somewhere easy, e.g. Documents\TheDot.
2. Android Studio > File > Open > choose the TheDot folder (the one with settings.gradle.kts).
3. Wait for "Gradle sync" to finish (bottom bar). The first time it downloads things,
   so it can take a few minutes. If it asks to install an Android SDK, click Install.
4. On your phone: Settings > About phone > Software information > tap "Build number"
   7 times. Then Settings > Developer options > turn on USB debugging.
5. Plug the phone in with USB, allow debugging on the phone, pick your phone in the
   device menu at the top of Android Studio, and press the green Run button.
6. The Dot opens on its three welcome screens. On the second, tap "Agree and continue",
   find The Dot under Downloaded apps (Installed apps on Samsung), switch it on and come
   back. On the third, open battery settings for your phone, then Finish.
7. Open Instagram and scroll.

IF SOMETHING GOES WRONG
- Xiaomi / Redmi / POCO (and some Oppo, Vivo, Realme): these phones stop background
  services. Settings > Apps > The Dot: turn on Autostart, set Battery saver to
  "No restrictions", and lock The Dot in recent apps. After every install from
  Android Studio, switch The Dot off and on again in Accessibility settings.
- "Service is malfunctioning" / "Not working" in Accessibility settings: switch The Dot
  off and on again. The Dot's own screen also says when this has happened.
- Switch is greyed out: Settings > Apps > The Dot > three dots (top right) >
  Allow restricted settings. Then try again.
- Build errors in Android Studio: copy the red error text and send it to Claude.
- To stop it: switch The Dot off in Accessibility settings, or untick the apps.

PRIVACY
The Dot only knows which app is in front and when it scrolls. It does not read
what is on screen (canRetrieveWindowContent is off) and has no internet access.

TUNING (DotService.kt near the bottom, and Growth.kt)
- GENTLE_EVERY / HARSH_EVERY / STEP_SIZE / STEPS (Growth.kt): stepper ends, gap between stops, and jumps to black.
- SWIPE_GAP_MS: how long a pause separates two swipes.
- START_DP / START_RIGHT_DP / START_BOTTOM_DP: starting size and spot.

GOOGLE PLAY
- Targets Android 16 (API 36), as Google Play requires for new apps.
- Shows the "How The Dot uses Accessibility" dialog (Agree and continue; Back cancels)
  before Accessibility settings.
- The store folder has the privacy policy page, the 512 px icon and the feature graphic.
- Follow "The Dot: Play Store publishing guide" for the steps.
- Each upload needs a higher versionCode (app/build.gradle.kts). 1.0.2 is versionCode 6.
- The full privacy policy is written into the app (Policy.kt). Keep it the same as
  store/privacy-policy.html, the page Google Play links to.

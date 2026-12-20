THE DOT  -  Android app (1.0.0)
Made by SidLab. Figma: Dot & Drop.

WHAT IT DOES
- Open Instagram (or another app you tick in The Dot) and a 12dp black dot appears
  near the bottom-right corner.
- Every few swipes it jumps bigger; after 12 jumps the screen is black. The Friction
  slider in The Dot (Gentle / Medium / Firm) sets how many swipes each jump takes, in steps of 4: every 32, 28,
  24, 20, 16, 12, 8 or 4 (new users start at every 16). A small phone in settings previews it. No timer.
- Drag it anywhere. It leaves a grey ghost trail and bounces when you drop it.
- Keep doom scrolling and it covers everything: the whole screen goes black, and a
  small message fades in: "Your phone is fine. The dot filled the screen." plus what to do. The Ending setting picks the version:
  Soft (navigation buttons stay), Harsh (covers the navigation bar too; press the power
  button and unlock to start fresh) or Cooldown (black for a set time).
  Going home, locking the phone or pulling down notifications always hides the dot.
  The navigation bar (Back / Home buttons or the gesture bar) is never covered.
- Leave the app and the dot hides. Come back within 30 seconds and it's exactly as before;
  stay away 30 seconds or more and it starts small again.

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

TUNING (app/src/main/java/com/sidlab/thedot/DotService.kt, near the bottom)
- GENTLE_EVERY / HARSH_EVERY / STEP_SIZE / STEPS (Growth.kt): slider ends, gap between stops, and jumps to black.
- SWIPE_GAP_MS: how long a pause separates two swipes.
- START_DP / START_RIGHT_DP / START_BOTTOM_DP: starting size and spot.

GOOGLE PLAY
- Targets Android 16 (API 36), as Google Play requires for new apps.
- Shows a disclosure screen (Agree / No thanks) before Accessibility settings.
- The store folder has the privacy policy page, the 512 px icon and the feature graphic.
- Follow "The Dot: Play Store publishing guide" for the steps.

BEFORE PUBLISHING
- Once the privacy policy is online, put its link in AboutActivity.kt (PRIVACY_POLICY_URL).

THE DOT LITE  -  Android app (1.0.0)
Made by SidLab. The Dot without Accessibility, so UPI and bank apps keep working.

RUN IT ON YOUR PHONE
1. Unzip this folder somewhere easy, e.g. Documents\TheDotLite.
2. Android Studio > File > Open > choose the TheDotLite folder (the one with settings.gradle.kts).
3. Wait for "Gradle sync" to finish. If Android Studio offers to upgrade Gradle or the
   Android Gradle Plugin, say no.
4. Phone: Developer options > USB debugging on (Xiaomi: also "Install via USB").
5. Plug in, pick your phone at the top of Android Studio, press the green Run button.
6. In The Dot Lite, tap "Turn on The Dot Lite", tap Agree, then:
   - Usage access: find The Dot Lite and switch it on, then press Back.
   - Display over other apps: switch it on, then press Back.
   It starts by itself, and a small "The Dot Lite is on" notification appears.

IT CAN BE INSTALLED NEXT TO THE DOT
It has its own package (com.sidlab.thedot.lite), so both apps can be on one phone.
Don't run both at once: if The Dot (Accessibility) is still switched on, UPI apps
will still complain, and you'll see two dots.

XIAOMI / VIVO / OPPO PHONES
Turn on Autostart for The Dot Lite and set Battery saver to "No restrictions",
or the phone may stop it in the background.

PLAY CONSOLE
This is a new app: create it in Play Console as "The Dot Lite", upload the signed
.aab, and fill in App content. Declare the foreground service as "special use".
No Accessibility declaration is needed.

# Screenshots

Every picture of the app lives in four places, and all four must be kept current:

1. `docs/screenshots/*.jpg`, used by the README.
2. The website pictures: `landing/assets/surf-*.jpg` in the LiquidTube Web repo.
3. The website gallery (`landing/assets/gallery.js`, entry `ls-gallery`, page `/liquidsurf/gallery`), which shows every screen under its own heading.
4. The GitHub README itself.

**Any visual change retakes the affected pictures and updates all four.** A new screen gets a new picture and a gallery entry.

## How to take them

`app/src/androidTest/java/com/example/liquidsurf/GalleryShots.kt` drives the real app on the test emulator and saves a picture of each screen, one section at a time:

```
adb shell am instrument -w -e class com.example.liquidsurf.GalleryShots [-e only account,reader] <package>.test/androidx.test.runner.AndroidJUnitRunner
adb pull /sdcard/Android/data/<package>/files/shots
```

Use a demo account with password sync on (and `PasswordSeed` for the sample logins). Never use the owner's phone. Pictures are 540 px wide JPEGs.

Notes from the 2.0.0 run:
- It runs against the debug build (`./gradlew :app:installDebug :app:installDebugAndroidTest`, package `io.github.enesgithub.liquidsurf.debug`). Android-test coverage is opt-in (`-PandroidTestCoverage`); with it on, the debug build fails.
- The demo account is `surfdemo` (its login is kept outside the repo). The released app on the same emulator, signed in to it too, is the "other device" for the Continue card, sent pages and other-device tabs.
- Set up by hand first: a tab group "New Group" of three Wikipedia tabs (Rainbow, Comet, Glass), and a few ordinary tabs. Sections can set settings before they launch (`prefs = mapOf(...)`: theme, wallpaper, bar look, tab bar, tour, language, What's New); they are put back afterwards.
- Run a few sections at a time with `-e only` (the whole run takes long and the emulator is heavy on memory). Leave out `signin` unless you pass `-e user` / `-e pass`.
- Private tabs can't be pictured (they are hidden from screenshots on purpose), only the empty Private view. Picture-in-picture shows over the launcher, so it isn't in the gallery.

## Check every picture before it is published

Open each picture next to its caption and make sure it really shows that screen: no launcher, no voice-search screen, no half-open menu. `GalleryShots` only saves a picture when the screen's title is visible (`shot(name, title)`), but a title check is not a substitute for looking. Retake anything wrong; never publish a guess.

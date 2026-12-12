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

## Check every picture before it is published

Open each picture next to its caption and make sure it really shows that screen: no launcher, no voice-search screen, no half-open menu. `GalleryShots` only saves a picture when the screen's title is visible (`shot(name, title)`), but a title check is not a substitute for looking. Retake anything wrong; never publish a guess.

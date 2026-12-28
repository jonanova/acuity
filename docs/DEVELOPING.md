# Developing Acuity

How Acuity is built and why it works the way it does. What it is and how to get it
is in the [README](../README.md).

## Two front-ends, one engine

The DSP and training logic live in three pure-JVM modules with no Android
dependency. Both front-ends are thin shells over them, so an exercise is the same on
every device.

- **`desktop`** - the app for Windows and macOS. Packages to a real `.exe`, or to a
  Mac app and `.dmg`.
- **`app`** - the Android app.

## Building

Requires JDK 17 and Gradle 8.5. The Android module additionally needs an
Android SDK with API 34.

```powershell
# Run the desktop app from source.
gradle :desktop:run

# All tests except those of the Android app; no Android SDK needed.
gradle :core-dsp:test :core-training:test :core-media:test :desktop:test

# The desktop app, for the system you build on.
gradle :desktop:createDistributable

# A Windows installer.
gradle :desktop:packageExe

# The Android app. Needs sdk.dir in local.properties or ANDROID_HOME set.
gradle :app:testDebugUnitTest :app:assembleDebug "-Pandroid.overrideVersionCheck=true"
```

On Windows the app lands in `dist\main\app\Acuity\Acuity.exe`.

`settings.gradle.kts` skips the `:app` module when no SDK is present, so
everything except the Android build runs on a machine with only a JDK. When an
SDK is present, every command needs `"-Pandroid.overrideVersionCheck=true"`,
because the Android plugin asks for Gradle 8.7.

### Build it for the Mac

Each system's package has to be built on that system, so this needs a Mac. You
do not need to know Gradle, the build tool. Everything happens in the Terminal
app.

1. **Install Java 17.** On <https://adoptium.net/temurin/releases/?version=17>
   choose macOS, JDK and, for Apple silicon (M1 or later), `aarch64`. Download
   the `.pkg` file and open it. Do not use Homebrew's JDK: the app carries a copy
   of the Java it was built with, and Homebrew's needs files that exist only on
   your Mac.

2. **Get Gradle 8.5.** Run these two lines once. They put Gradle into your home
   folder and change nothing else.

   ```bash
   curl -L -o ~/gradle-8.5-bin.zip https://services.gradle.org/distributions/gradle-8.5-bin.zip
   unzip -q ~/gradle-8.5-bin.zip -d ~
   ```

3. **Get the code.** On <https://github.com/jonanova/acuity> press the green
   "Code" button, choose "Download ZIP" and unpack the file. `git clone` works
   as well.

4. **Go to this project's folder.** Type `cd` and a space, drag the folder from
   Finder into the Terminal window and press Return.

5. **Build.** The first of the two builds makes the app, the second a disk image
   to pass on. Each ends with `BUILD SUCCESSFUL`. The first run also downloads
   the libraries it needs, so it takes longer.

   ```bash
   export JAVA_HOME=$(/usr/libexec/java_home -v 17)
   ~/gradle-8.5/bin/gradle :desktop:createDistributable
   ~/gradle-8.5/bin/gradle :desktop:packageDmg
   ```

| Command | Where the result lands |
| --- | --- |
| `:desktop:createDistributable` | `dist/macos/main/app/Acuity.app` |
| `:desktop:packageDmg` | `dist/macos/main/dmg/Acuity-<version>.dmg` |

Good to know:

- A new build deletes the previous one of the same kind.
- A package built on Apple silicon runs only on Apple silicon.
- The app is not signed with an Apple Developer account. macOS therefore warns
  about any copy it marks as downloaded, for example one that reached another Mac
  through a browser or AirDrop, and does not open it at first. To open it anyway,
  try once, then go to System Settings > Privacy & Security and choose "Open
  Anyway".
- macOS may ask whether Terminal may control Finder. That only arranges the
  window of the disk image, and the build normally goes on if you refuse.
- If the build stops with `Minimum supported Gradle version is 8.7`, it has found
  an Android SDK on your Mac. Add `-Pandroid.overrideVersionCheck=true` to the
  end of the command.

## The check on GitHub

`.github/workflows/check.yml` runs all tests and builds the Mac, Windows and Android
app for every pull request. `main` takes nothing that has not passed it.
[CLAUDE.md](../CLAUDE.md) tells how a change gets its version number and what has to
be looked at before it is done.

## Architecture

```
core-dsp/        Pure Kotlin. Biquads, filters, spatial and dynamics effects,
                 pink noise, loudness, looping, the A/B render core, the
                 frequency-response model, and the plot geometry shared by both
                 front-ends.
core-media/      Pure Kotlin. Programme material abstraction, the capability
                 model, the random track pool and the decoded-audio cache.
core-training/   Pure Kotlin. Exercise interface, level ladders, adaptive rule,
                 session engine, category rotation, listening hints, the
                 hearing calibration, lifetime statistics, and the 26-category
                 registry.
desktop/         Compose Desktop. JavaSound output, file decoding, and the
                 desktop harness. Packages to an .exe or a .dmg.
app/             Android. AudioTrack engine, MediaCodec decoding, Compose UI.
```

The three `core-*` modules have no Android dependency at all. That is
deliberate: the parts that have to be numerically correct are testable on a
plain JVM, with no emulator and no device, and they run in a couple of seconds.

### Adding a training category

Implement `Exercise` and register it in `CategoryRegistry`. If it plays tracks
from the pool, say in `MaterialChoice` which built-in ones suit it. Nothing else
changes: the session engine, the answer plot and the UI shell all read from the
registry. Its help page goes into `ExerciseGuides`, and what each answer sounds like
into `AnswerSounds`. `CategoryRegistryTest` then checks the new category automatically for
usable effects, unambiguous labels, unique badges and a sane level ladder.

### The answer plot

Spectral categories draw their candidate answers as response curves on a log
frequency axis, each tagged with a badge (`1`, `2`, `-1`), and the listener taps
the curve. `Exercise.responseCurves` returns an empty list for categories whose
parameter has no frequency response, and those fall back to the option grid
rather than showing a misleading flat line.

## Programme material

Of the built-in recordings, each exercise uses only those on which its effect can be
heard: noise and hum on speech and on voice with guitar, for example, and width never
on a mono one. The table is in `MaterialChoice`, and `MaterialUsefulnessTest` checks
it: it runs every effect over every built-in track and compares the audible change.
The listener's own tracks are used for every exercise, except Mix balance and Mix
check, which mix a real band from its separate channels.

Rotation is not a convenience feature. A listener who hears the same eight bars
for twenty questions starts recognising the passage rather than the processing.
`MaterialPool` never plays the same track twice in a row, and
`ProgramMaterialCache` keeps decoded audio in memory so rotation does not cause
a gap between questions.

### Content-aware starting points

A purely random offset prevents memorisation but creates a worse problem: it
can land somewhere the effect is inaudible. A compressor does nothing audible
on a sustained pad however hard it is working, and a 16 kHz low-pass does
nothing on a bass solo. Those questions are not hard, they are unanswerable.

Each file is analysed once at import into overlapping segments measured for
crest factor, transient density, spectral spread, stereo content and quiet
moments. Each exercise declares what it needs:

| Exercise | Preference | Needs |
| --- | --- | --- |
| Low-pass, high-pass, Band ID | `BROADBAND` | energy across the spectrum |
| Pan, delay, width | `STEREO_RICH` | real stereo content, not near-mono |
| Dynamics | `TRANSIENT_RICH` | peaks and decays for the compressor to act on |
| Noise, hum | `QUIET_MOMENTS` | audible programme with pauses or quiet moments, where noise is not masked |

Questions then start at a randomly chosen point from the best **quarter** of
segments, not the single best one. Always picking the best would make every
question use the same passage, reintroducing exactly the memorisation problem
the random offset exists to avoid.

## Design decisions worth knowing

- **Level compensation is on by default** wherever loudness is not the question. A
  low-pass removes energy, so without compensation a listener can score well by
  noticing "the processed one is quieter" and never learn to hear the cutoff.
  `LevelCompensation.matchingGainDb` measures the loudness change (BS.1770) on the
  recording that is playing and cancels it. Measuring it on pink noise alone was
  off by up to 10 dB on music.
- **Tests judge what is heard, not what is set.** `AnswerIsTrueTest` reads the
  words on the button and measures the sound from outside; comparing a setting
  with itself passes even when left and right are swapped. A new exercise needs
  an entry there, and the test fails until it has one.
- **Every text is written in both languages at once.** A text is a `Words(en, de)`,
  or `tr(en, de)` on a screen, so nobody can add one language and forget the other,
  and a text that is already on the screen can change its language. `EveryTextTest`
  and `ScreenSourcesTest` find what is missing. Results are saved with the English
  names, so another language changes no file.
- **Effect swaps fade out, swap, then fade in.** Swapping instantly and fading
  in afterwards still steps at the swap instant. The duck is applied to the
  processed path only, because the reference path is not changing.
- **Loop seams use an equal-power crossfade at the start of the loop body.**
  Fading at the end leaves a discontinuity at the wrap point; an equal-gain
  crossfade dips 3 dB on uncorrelated material.
- **Interchannel level differences are energy-normalised.** A plain +/- half the
  difference raises total energy by almost 1 dB at a 6 dB pan, which would be a
  loudness cue rather than a position cue.
- **No `INTERNET` permission.** The trainer works entirely offline. Adding
  network access must be a deliberate, reviewed change.

## Known gaps

- **Nothing has been run on a physical Android device.** Real latency, glitches,
  routing, Bluetooth behaviour and headset unplug are all unverified. This is the
  largest remaining risk.
- 20 of the 26 categories in `CategoryRegistry` exist. The other six are only planned,
  including all three that need binaural rendering.
- The screens of both apps are drawn and used by tests, but neither in a real window,
  nor on a real phone, nor with a real sound device. The tests of the Android screens
  are in `desktop/src/test` (`PhoneTest`, `PhoneTourTest`), because a computer can draw
  them without an emulator. They use the letters of the computer, so a line may break
  elsewhere on a phone.
- The German texts and the plain help pages have not been proofread by a person, and
  no child has tried them. Tests only measure how easy the sentences are.
- CSV export is started; the apps do not use it yet.

## The pictures in the README

They are in `docs/images`, taken from what `ScreenTourTest` and `PhoneTourTest` draw
into `desktop/build/screens/en`. Take new ones when a screen on them has changed.

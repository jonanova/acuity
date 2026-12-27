# Upmix Trainer

An Android critical-listening trainer in the style of desktop tools such as
Harman's "How to Listen": it applies a hidden processing change to programme
material, lets you compare the processed and unprocessed versions instantly,
and adapts the difficulty to how well you are doing.

This is an independent implementation from functional descriptions. It contains
no code, audio, artwork or scoring formulas from any other product.

## Two front-ends, one engine

The DSP and training logic live in three pure-JVM modules with no Android
dependency. Both front-ends are thin shells over them, so what you tune on
Windows is what runs on the phone.

- **`desktop`** - a Windows/macOS/Linux app for trying the training design
  quickly. Packages to a real `.exe`, or to a Mac app and `.dmg`.
- **`app`** - the Android app.

### Try it on Windows first

```powershell
# Run from source
gradle :desktop:run

# Or build a native Windows app with a launcher exe
gradle :desktop:createDistributable
.\dist\main\app\Acuity\Acuity.exe

# Or build an installer
gradle :desktop:packageExe
```

Point it at a folder of audio, pick a category, and train. WAV and AIFF are
handled by the JDK; MP3, OGG and FLAC decoders are bundled with the
distributable.

**What the desktop build is good for:** judging whether an exercise is too easy
or too hard, whether the processing sounds right, whether the level ladder
moves sensibly, and whether the answer plot reads clearly. **What it is not
good for:** latency and audio-path measurements. Desktop Java audio has its own
buffering and Windows may resample, so the latency targets must still be
measured on a real phone.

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

## Versions

[CHANGELOG.md](CHANGELOG.md) tells what each version brought. The number itself is
written in one place, `AppInfo.VERSION`; the apps and all packages take it from
there.

## What works today

| Area | State |
| --- | --- |
| DSP core (filters, EQ, pan, delay, width, compressor) | Implemented and unit tested |
| A/B render engine (click-free switching, effect swap, limiter) | Implemented and unit tested |
| Adaptive training framework (levels, sessions, scoring) | Implemented and unit tested |
| Random rotation over a pool of tracks, the built-in ones only where they suit the exercise | Implemented and unit tested |
| Content-aware segment selection | Implemented and unit tested |
| Mixed-category sessions with per-category ladders | Implemented and unit tested |
| Listening hints after a wrong answer | Implemented and unit tested |
| Persistent settings and statistics | Implemented and unit tested |
| Play/pause holding position | Implemented and unit tested |
| Training categories | 20 of 26 implemented, 6 catalogued as planned |
| Mix check (which part of a mix is too loud or too quiet) | Implemented and unit tested |
| Windows desktop app (.exe) | Implemented, runs |
| Mac desktop app (.dmg) | Builds and starts on Apple silicon with macOS 15 |
| Android app | Not yet run on a physical device. Builds only with `-Pandroid.overrideVersionCheck=true` on Gradle 8.5 |
| German and English, with a setting in both apps | Implemented and unit tested |
| CSV export | Started; the apps do not use it yet |
| Binaural categories | Not started |

## Programme material

You supply the music; a small [built-in set](#recordings) covers you until you
do. Load five to ten tracks you know well; each question
picks one **at random** and starts it at a point where the effect can actually
be heard.

Your own tracks are used for every exercise, except Mix balance and Mix check,
which mix a real band from its separate channels. Of the built-in ones, each
exercise uses only those on which its effect can be heard: noise and hum on
speech and on voice with guitar, for example, and width never on a mono one. The
table is in `MaterialChoice`, and `MaterialUsefulnessTest` checks it: it runs
every effect over every built-in track and compares the audible change.

Rotation is not a convenience feature. A listener who hears the same eight bars
for twenty questions starts recognising the passage rather than the processing.
`MaterialPool` never plays the same track twice in a row, and
`ProgramMaterialCache` keeps decoded audio in memory so rotation does not cause
a gap between questions.

### Recordings

The built-in set is seven short excerpts of real recordings (speech, voice and
guitar, a funk groove, two bands, an electronic track and a dense mix).

| Title | Artist | Licence | Source |
| --- | --- | --- | --- |
| Groove: Fender Funk | Mr Smith | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) | [source](https://freemusicarchive.org/music/mr-smith/fever-dreams-1/fender-funk/) |
| Voice and guitar: Aimless | Josh Woodward | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) | [source](https://freemusicarchive.org/music/Josh_Woodward/Addressed_to_the_Stars_1995/JoshWoodward-AttS-11-Aimless_1497/) |
| Speech: Psalm 23 (World English Bible) | Stefan Schmelz, LibriVox | [Public domain](https://creativecommons.org/publicdomain/mark/1.0/) | [source](https://archive.org/details/psalms_selections_librivox) |
| Band: Ready For the King | Troy Sustarsic | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) | [source](https://freemusicarchive.org/music/troy-sustarsic/lord-youre-amazing/ready-for-the-king/) |
| Band: Love and Grace | PlayingOutside | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) | [source](https://freemusicarchive.org/music/playingoutside/i-will-rise/love-and-grace/) |
| Electronic: Macht Hoch die Tür | Timo Versemann | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) | [source](https://freemusicarchive.org/music/timoversemann/goodbye-golgatha/macht-hoch-die-tur/) |
| Dense mix: Shout Of Praise | Troy Sustarsic | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) | [source](https://freemusicarchive.org/music/troy-sustarsic/lord-youre-amazing/shout-of-praise/) |

Mix balance and Mix check use nine passages of four more songs, recorded on
separate channels:

| Title | Artist | Licence | Source |
| --- | --- | --- | --- |
| Mix tape | Jim's Big Ego | [CC BY-SA 1.0](https://creativecommons.org/licenses/by-sa/1.0/) | [source](https://zenodo.org/records/4064926) (BASS-dB) |
| Extraordinary | Tom McKenzie | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) | [source](https://zenodo.org/records/19683001) (AlbumDB) |
| An Evening To Myself | Tom McKenzie | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) | [source](https://zenodo.org/records/19683001) (AlbumDB) |
| Let The Light In | Tom McKenzie | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) | [source](https://zenodo.org/records/19683001) (AlbumDB) |

They are cut into loops and mixed anew; some tracks are added up to one channel,
and a few quiet ones are left out. ShareAlike means that the files in
`core-media/src/main/resources/multitrack/mix-tape` and mixes made from them stay
under the same licence.

The recordings are short excerpts, converted to 48 kHz and level-matched. The
artists do not endorse this app. These licences cover the recordings, not the
source code.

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

## Architecture

```
core-dsp/        Pure Kotlin. Biquads, filters, spatial and dynamics effects,
                 pink noise, loudness, looping, the A/B render core, the
                 frequency-response model, and the plot geometry shared by both
                 front-ends.
core-media/      Pure Kotlin. Programme material abstraction, the capability
                 model, the random track pool and the decoded-audio cache.
core-training/   Pure Kotlin. Exercise interface, level ladders, adaptive rule,
                 session engine, category rotation, listening hints, lifetime
                 statistics, and the 26-category registry.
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

## Building

Requires JDK 17 and Gradle 8.5. The Android module additionally needs an
Android SDK with API 34.

```powershell
# Core logic and the desktop harness; no Android SDK needed.
gradle :core-dsp:test :core-training:test :core-media:test :desktop:test

# The desktop app, for the system you build on.
gradle :desktop:createDistributable

# The Android app. Needs sdk.dir in local.properties or ANDROID_HOME set.
gradle :app:testDebugUnitTest :app:assembleDebug "-Pandroid.overrideVersionCheck=true"
```

`settings.gradle.kts` skips the `:app` module when no SDK is present, so
everything except the Android build runs on a machine with only a JDK. When an
SDK is present, every command needs `"-Pandroid.overrideVersionCheck=true"`,
because the Android plugin asks for Gradle 8.7.

## Known gaps

These are tracked as work, not as finished features:

- **Nothing has been run on a physical Android device.** Real latency,
  glitches, routing, Bluetooth behaviour and headset unplug are all unverified.
  This is the largest remaining risk, and the desktop harness does not reduce
  it.
- Six categories are catalogued but not implemented, including all three that
  need binaural rendering.
- The screens of both apps are drawn and used by tests, but neither in a real
  window, nor on a real phone, nor with a real sound device. The tests of the
  Android screens are in `desktop/src/test` (`PhoneTest`, `PhoneTourTest`), because
  a computer can draw them without an emulator. They use the letters of the
  computer, so a line may break elsewhere on a phone.
- The hearing calibration exists only on Mac and Windows.
- The German texts and the plain help pages have not been proofread by a person, and
  no child has tried them. Tests only measure how easy the sentences are.


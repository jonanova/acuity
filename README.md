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
  quickly. Packages to a real `.exe`.
- **`app`** - the Android app.

### Try it on Windows first

```powershell
# Run from source
gradle :desktop:run

# Or build a native Windows app with a launcher exe
gradle :desktop:createDistributable
.\desktop\build\compose\binaries\main\app\UpmixTrainer\UpmixTrainer.exe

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

## What works today

| Area | State |
| --- | --- |
| DSP core (filters, EQ, pan, delay, width, compressor) | Implemented and unit tested |
| A/B render engine (click-free switching, effect swap, limiter) | Implemented and unit tested |
| Adaptive training framework (levels, sessions, scoring) | Implemented and unit tested |
| Random rotation over a pool of tracks | Implemented and unit tested |
| Content-aware segment selection | Implemented and unit tested |
| Mixed-category sessions with per-category ladders | Implemented and unit tested |
| Listening hints after a wrong answer | Implemented and unit tested |
| Persistent settings and statistics | Implemented and unit tested |
| Play/pause holding position | Implemented and unit tested |
| Training categories | 20 of 26 implemented, 6 catalogued as planned |
| Mix check (which part of a generated mix is wrong, and which way) | Implemented and unit tested |
| Windows desktop app (.exe) | Implemented, runs |
| Android app | Not yet run on a physical device. Builds only with `-Pandroid.overrideVersionCheck=true` on Gradle 8.5, and without two unused files that do not compile (`DataStoreTrainerStore.kt`, `CsvExporter.kt`). Still missing: controls for Feedback ring-out and Mix balance, and correct marking of two-interval questions |
| CSV export, localisation | Started; the apps do not use them yet |
| Binaural categories | Not started |

## Programme material

You supply the music. Load five to ten tracks you know well; each question
picks one **at random** and starts it at a point where the effect can actually
be heard.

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
crest factor, transient density, spectral spread and stereo content. Each
exercise declares what it needs:

| Exercise | Preference | Needs |
| --- | --- | --- |
| Low-pass, high-pass, Band ID | `BROADBAND` | energy across the spectrum |
| Pan, delay, width | `STEREO_RICH` | real stereo content, not near-mono |
| Dynamics | `TRANSIENT_RICH` | peaks and decays for the compressor to act on |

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
                 Windows harness. Packages to an .exe.
app/             Android. AudioTrack engine, MediaCodec decoding, Compose UI.
```

The three `core-*` modules have no Android dependency at all. That is
deliberate: the parts that have to be numerically correct are testable on a
plain JVM, with no emulator and no device, and they run in a couple of seconds.

### Adding a training category

Implement `Exercise` and register it in `CategoryRegistry`. Nothing else
changes: the session engine, the answer plot and the UI shell all read from the
registry. `CategoryRegistryTest` then checks the new category automatically for
usable effects, unambiguous labels, unique badges and a sane level ladder.

### The answer plot

Spectral categories draw their candidate answers as response curves on a log
frequency axis, each tagged with a badge (`1`, `2`, `-1`), and the listener taps
the curve. `Exercise.responseCurves` returns an empty list for categories whose
parameter has no frequency response, and those fall back to the option grid
rather than showing a misleading flat line.

## Design decisions worth knowing

- **Level compensation is on by default** where a category supports it. A
  low-pass removes energy, so without compensation a listener can score well by
  noticing "the processed one is quieter" and never learn to hear the cutoff.
  `LevelCompensation` measures the loudness change on pink noise and cancels it.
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

Requires JDK 17. The Android module additionally needs an Android SDK with
API 34.

```powershell
# Core logic and the desktop harness; no Android SDK needed.
gradle :core-dsp:test :core-training:test :core-media:test :desktop:test

# The Windows app.
gradle :desktop:createDistributable

# The Android app. Needs sdk.dir in local.properties or ANDROID_HOME set.
gradle :app:assembleDebug
```

`settings.gradle.kts` skips the `:app` module when no SDK is present, so
everything except the Android build runs on a machine with only a JDK.

## Known gaps

These are tracked as work, not as finished features:

- **Nothing has been run on a physical Android device.** Real latency,
  glitches, routing, Bluetooth behaviour and headset unplug are all unverified.
  This is the largest remaining risk, and the desktop harness does not reduce
  it.
- On Android, an assessment that is ended early is not saved. Finished ones keep
  their levels and scores.
- Six categories are catalogued but not implemented, including all three that
  need binaural rendering.
- Neither UI has automated interaction tests; both are verified by building,
  launching and unit-testing the logic behind them.
- Both apps are in English only. The Android project has translation files for six
  other languages, but the app does not read them.


<p align="center">
  <img src="desktop/src/main/resources/icons/icon-256.png" width="128" alt="Acuity logo: two level meters">
</p>

<h1 align="center">Acuity</h1>

<p align="center">
  <b>Ear training for people who work with sound.</b><br>
  Learn to hear EQ, compression, reverb, panning and distortion, and to balance a mix.
</p>

<p align="center">
  <a href="https://github.com/jonanova/acuity/actions/workflows/check.yml"><img src="https://github.com/jonanova/acuity/actions/workflows/check.yml/badge.svg?branch=main" alt="Result of the automatic check"></a>
  <img src="https://img.shields.io/badge/platform-Windows%20%7C%20macOS%20%7C%20Android-4fc3f7" alt="Windows, macOS and Android">
  <img src="https://img.shields.io/badge/language-English%20%7C%20Deutsch-ffb000" alt="English and German">
</p>

<p align="center">
  <a href="#what-you-can-train">Exercises</a> ·
  <a href="#get-acuity">Get Acuity</a> ·
  <a href="CHANGELOG.md">What's new</a> ·
  <a href="docs/DEVELOPING.md">For developers</a>
</p>

![A question in Acuity: which part of the sound was boosted, with the right answer, your answer and a tip on what to listen for](docs/images/question.png)

Acuity is a critical listening trainer for audio engineers, live sound technicians,
music producers, musicians and everybody who wants better ears. It changes a piece of
music, you switch between the original and the changed version as often as you like,
and you say what you hear. The better you get, the smaller the differences become.

## Why it works

- **Instant A/B comparison.** The music goes on at the same place when you switch, so
  the only thing that changes is the sound. After your answer you can also listen to
  the right one and to your own.
- **It adapts to you.** Three right answers in a row take you up a level, two wrong
  ones in a row take you down. Every exercise has a level of its own.
- **It tells you what to listen for.** After a mistake you get a tip on how the right
  answer sounds, and every exercise has a help page in plain words.
- **No giveaways.** Both versions are made equally loud wherever loudness is not the
  question, so you cannot guess from the volume.
- **Real music, and yours too.** Real recordings are built in, and you can add songs
  you know well. Every question starts where the change can be heard.
- **Practice or Assessment.** Practice as much as you like; only an Assessment counts
  towards your progress.
- **Private.** Acuity works offline, without an account.

## What you can train

There are 20 exercises, most of them with eight levels.

![The start page of Acuity with the exercises to choose from](docs/images/exercises.png)

### Frequency and EQ

| Exercise | What you learn to hear |
| --- | --- |
| **Lowpass ID** | From which frequency on the high tones are missing |
| **Highpass ID** | Up to which frequency the low tones are missing |
| **Band ID** | Which frequency band an equalizer boosts or cuts |
| **Bright / dull** | More or less treble |
| **Full / thin** | More or less bass |
| **Coloured / uncoloured** | Narrow peaks and dips that colour the sound |

### Stereo and space

| Exercise | What you learn to hear |
| --- | --- |
| **Interchannel level (pan)** | How far a sound is panned to the left or right |
| **Interchannel delay** | Which side comes later, and by how much |
| **Width / decorrelation** | How narrow or wide the stereo image is |
| **Reverberant / dry** | How much reverb was added |

### Dynamics and noise

| Exercise | What you learn to hear |
| --- | --- |
| **Dynamics** | How strongly a compressor works |
| **Noisy / noise-free** | How much noise there is behind the music |
| **Audible hum** | How loud the mains hum is |
| **Distortion & clipping** | How far a system is overdriven |
| **Level match** | Which version is louder, and by how many decibels |

### Mixing and live sound

| Exercise | What you learn to hear |
| --- | --- |
| **Mix balance** | How to set the faders of a real band so that you hear every instrument |
| **Mix check** | Which part of a mix is too loud or too quiet: vocals, instruments, drums or reverb |
| **Feedback ring-out** | Which frequency is feeding back |
| **Room modes** | At which low frequency a room rings |
| **Stage wash** | How many open microphones blur the sound |

<table>
  <tr>
    <td width="50%"><img src="docs/images/mix-balance.png" alt="Mix balance: faders for the channels of a band, with the bass 12 dB too quiet"></td>
    <td width="50%"><img src="docs/images/mix-check.png" alt="Mix check: the drums were too loud"></td>
  </tr>
  <tr>
    <td align="center">Mix balance</td>
    <td align="center">Mix check</td>
  </tr>
</table>

### On the phone

The Android app has the same exercises, levels, help pages and hearing calibration.

<p align="center">
  <img src="docs/images/android-question.png" width="30%" alt="Lowpass ID on Android, with the right answer and a tip">
  <img src="docs/images/android-mix-balance.png" width="30%" alt="Mix balance on Android">
  <img src="docs/images/android-help.png" width="30%" alt="The help page about dynamics on Android">
</p>

## Get Acuity

There is no release to download yet. Until then there are two ways:

**Take the newest build.** GitHub builds every version of `main`. You need to be signed
in to GitHub.

1. Open the [builds of `main`](https://github.com/jonanova/acuity/actions/workflows/check.yml?query=branch%3Amain)
   and choose the newest one with a green tick.
2. At the bottom, under "Artifacts", choose **Windows app**, **Mac app** or
   **Android app**. They are kept for 14 days.
3. Unpack the file. On Windows start `Acuity.exe`, on a Mac open the `.dmg`, on Android
   install the `.apk`. The Mac app is built for Intel; a Mac with an Apple chip runs it
   through Rosetta and offers to install that if it is missing.

The apps are not signed with a paid developer account, so your system may warn you
before it opens them for the first time. On a Mac go to System Settings > Privacy &
Security after the first try and choose "Open Anyway".

**Build it yourself.** [Developing Acuity](docs/DEVELOPING.md) shows how, step by step
for the Mac.

Use headphones with a cable if you have some, and do not listen too loud.

## What to know

- The Android app has not been tried on a real phone yet, only in tests that draw and
  use its screens.
- The hearing calibration in Preferences finds out which tones you hear, and leaves out
  the others, as long as at least 3 answers are left. It is not a hearing test and does
  not replace one.
- No person has proofread the German texts yet.

Found a fault, or missing an exercise? [Open an issue](https://github.com/jonanova/acuity/issues).

## Credits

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

### Licence

The source code has no licence yet, so all rights stay with the author.

Acuity is an independent implementation, written from functional descriptions. It
contains no code, audio, artwork or scoring formulas from any other product and is not
affiliated with any other ear trainer.

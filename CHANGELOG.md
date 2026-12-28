# Release history

What changed in each version of Acuity, newest first. New features raise the
middle number (1.2.0 to 1.3.0), bug fixes alone raise the last one (1.2.0 to
1.2.1). The app shows its version in the window title and under Preferences.

## Unreleased

## 1.9.0 (2026-12-28)

### Added

- Android: the hearing calibration, as on Mac and Windows. The app plays tones, and you
  say which ones you hear: each ear on its own with headphones, or both together with
  speakers. You find it in Preferences. After it, the app leaves out tones that you
  cannot hear, as long as at least 3 answers are left.
- Android: the start page tells you which tones you hear.

### Changed

- The manual no longer says that only the app for Mac and Windows has the calibration.
- Preferences and the manual now say when the app still asks you about a tone that you
  cannot hear: only if fewer than 3 answers would be left. That happens on some levels
  if you hear no deep tones, for example with small speakers.
- The line under the level counts the tones that are really there to choose from. If the
  calibration leaves one of six out, it says "5 cutoffs". Band ID now writes "2 boosts"
  instead of "Two boosts".

### Fixed

- Mac and Windows: after the calibration the app still asked you about tones that you
  cannot hear, and a curve in the plot could stand for another answer than the one you
  got. Now it really leaves these tones out. If you have measured already, you do not
  need to do it again.
- Mac and Windows: if you measured while a song with a low sample rate was open, for
  example an old or very small sound file, the highest tones came out much too deep. If
  you did that, measure again.
- Mac and Windows: the calibration showed the tone of 31.5 Hz as "31 Hz". Now it writes
  every tone as the result does, for example "31.5 Hz" and "16 kHz".
- Mac and Windows: a channel check no longer looks as if it were still playing after a
  calibration.

## 1.8.0 (2026-12-28)

### Changed

- Mac and Windows: after your answer the space bar goes through everything you can
  listen to: the reference, the right answer, your own answer, and round again.
  Before, it left your own answer out unless you had clicked it. This holds for every
  exercise that has these three.

## 1.7.0 (2026-12-27)

### Added

- Android: "What should I listen for?" is now in every question. It opens the help
  page of the exercise and leads back to the same question.
- Android: a channel check in Preferences. It tells you whether left and right
  really come out left and right.
- Android: after a mistake the app tells you what to listen for next time, as it
  does on Mac and Windows. A bar shows how far it is to the next level, and
  Progress shows how often you were right on every level.
- The manual tells you which setting of an Android phone can mix left and right
  together.

### Changed

- The manual says that only the app for Mac and Windows has the calibration.
- Android: after an answer the verdict takes the place of the question, so that the
  whole plot stays in sight.

### Fixed

- Android: a new level in an Assessment is saved at once. Before, it was lost when
  you closed the app in the middle of a session.
- Android: in English, the button for Preferences was squeezed so small on narrow
  phones that it was hard to find.
- Android: on a phone lying on its side the question was missing.
- Android: long German words were cut in two in titles and on buttons, and some
  names of versions were cut off.
- Android: in plots with many curves the numbers ran into one another.
- In Feedback ring-out the curve no longer runs through its name when the tone is
  very high.
- German: above the faders of "Mix ausbalancieren" it now says "verglichen mit den
  anderen" instead of "verglichen mit: die anderen".

## 1.6.0 (2026-12-27)

### Added

- Acuity speaks German. The whole app and the manual are in German or in English.
  It starts in the language of your computer or phone. You choose the other one in
  Preferences, under "Language · Sprache".
- The help page of an exercise has a table that says what every answer sounds like,
  for example 2:1, 4:1 and 20:1 in Dynamics.

### Changed

- "What should I listen for?" is written anew for all 20 exercises, in words a
  child of ten knows. It starts with something from everyday life, says what the
  two buttons play, and then leads you step by step. The usual mistake and ways to
  practise come next. What only professionals need stands at the end, under "For
  experts".
- The rest of the manual, the questions and the tips after a wrong answer use
  simple words too.
- Mac and Windows: some names are simpler, for example "Next question" instead of
  "Next trial", "My mix is ready" instead of "Commit mix", "This is the frequency"
  instead of "Commit notch", and "Volume" instead of "Output".

### Fixed

- Mac and Windows: when an exercise had many answers, the last line of the
  explanation after a wrong answer could be cut off.
- Mac and Windows: a page of the manual starts at its top. Before, it opened as far
  down as you had scrolled the page before.

## 1.5.0 (2026-12-27)

### Added

- After the last trial you see how the session went, also in practice: "Your last
  session: 14 of 20 correct", and the level you reached.

### Fixed

- The new logo is now inside the app as well. The top bar and the page "About"
  still showed the old blue bars.
- Mac and Windows: at the hardest levels the question did not fit its answers. It
  asked "How much has been added?" when the answers were "First" and "Second".
- Mac and Windows: small letters sat too low in buttons and labels, and some were
  cut off at the bottom.
- Low-pass and high-pass filter: every curve has its number at its cutoff. Before,
  the numbers of all high-pass curves lay on top of each other in a corner. A click
  on a number now chooses its curve.
- Mac and Windows: with more than nine answers, the list moves to the correct one
  after you have answered. Before, it could be out of sight.
- Mix balance: a fader could stand on its mark and still be shown as wrong. Marks
  and figures now say the same.
- A wrong answer says how far off you were only where that helps, and in words
  people use: "out by 2 octaves", not "out by 200000.0 us".
- Mac and Windows: the line at the bottom names only the keys that do something at
  that moment.
- Mac and Windows: in a long session the dots of your answers no longer squeeze
  "correct" and "wrong" into two lines.
- Mac and Windows: while the sound is paused, the app says "Paused on A" instead of
  "Now hearing A".
- Distortion and clipping: the two hardest levels promised "4 amounts" but ask which
  of two versions is distorted. Their names say so now.
- Windows: in the mix exercises the faders moved a little at the moment the result
  appeared, so the marks were not where you had been looking. They stay in place.
- When the same track was used again, by "Different track" or for the next
  question, the sound could jump for a moment while the app got ready. The two
  versions could also differ a little in loudness.
- "About" counts all the recordings and songs in the app. It still spoke of one
  band.

## 1.4.1 (2026-12-26)

### Fixed

- Feedback ring-out: turning the notch onto the ringing stops it now. On levels 1
  and 2 it went on wherever the notch stood.
- Android: when the kick is wrong in Mix balance, the kick is named. Before, the
  answer named another channel that was right.
- Android: the numbers under the faders in Mix balance are written with a point
  on every phone, like all the others.

## 1.4.0 (2026-12-26)

### Added

- Three more songs in Mix balance and Mix check: "Extraordinary", "An Evening To
  Myself" and "Let The Light In" by Tom McKenzie. With "Mix tape" that makes nine
  passages, and never the same song twice in a row.

### Changed

- New app icon, the same on computer and phone: two level meters, the right one a
  step louder.

### Fixed

- Mix check: several answers could fit the same mix. With the vocals too loud,
  "Drums too quiet" was just as true and still counted as wrong. Now all answers
  to a question go the same way, too loud or too quiet, and only one fits.
- No exercise with four or more answers asks for the same one three times in a
  row any more.
- In ten exercises one version was louder than the other, by up to 10 dB, so you
  could answer without hearing what the question was about. Both versions are now
  equally loud on the recording that is playing, also with your own songs.
- Most exercises start in twice as many places of each recording.
- High-pass filter starts at 100 Hz instead of 63 Hz. On small speakers nobody
  could hear the lower steps.
- Numbers look the same everywhere: some buttons said "3,0 dB", others "0.5 dB".

## 1.3.0 (2026-12-26)

### Changed

- Mix balance and Mix check play a real band with a real singer instead of
  artificial sounds: "Mix tape" by Jim's Big Ego.
- Mix balance has 4 to 7 channels instead of 4 to 9, and the lead vocal is there
  from the first level. The right balance comes from the band's own mix.
- Every Mix balance question starts at the same loudness.

### Fixed

- Mix balance loaded one of your own songs in the background and showed its name,
  although it never played it.

## 1.2.0 (2026-12-26)

The first build of this version still called itself 1.0.0.

### Added

- Android: Feedback ring-out and Mix balance can be played. They had no controls
  before.
- Android: the training screen says what to do, and shows a sign while a track
  loads.
- This release history.

### Changed

- Noise, hum, clipping, high-pass and room modes: no step is too quiet any more
  at an ordinary volume in a quiet room. Higher levels have steps that are closer
  together instead of quieter ones.
- Low-pass, high-pass, band identification and room modes no longer ask for the
  very lowest and highest frequencies, which many speakers cannot play.
- Stage wash plays only tracks with a clear voice, and more open mics always mean
  more spill.
- Hum, clipping, reverb, pan and delay use the built-in tracks that show them
  best.

### Fixed

- "Different track" could silence a session.
- Mix balance marked every other channel red when only the kick was out. It now
  names the kick. The score is the same as before. (Desktop only.)
- "Compensate loudness" did nothing in Stage wash and room modes.
- Android: on the top levels of nine exercises a right answer was right only by
  chance.
- Android: a session that was ended early lost its answers.
- Android: titles and other text were black on a dark background, and the right
  answer was not shown in green.
- Android: after "Hear yours", the buttons could name the wrong version.
- Android: the start screen says correctly which tracks will play.

## 1.1.0 (2026-12-23)

This version still called itself 1.0.0.

### Added

- Mix check: find out which part of a mix is wrong, and in which way.
- An app for the Mac, with a disk image.
- Seven real recordings as built-in tracks. They replace the artificial ones.
- Each exercise uses only the built-in tracks on which its effect can be heard.

### Changed

- Exercises without a plot use the whole window.
- Noise and hum questions start where the music pauses.

### Fixed

- OGG files seemed to be empty.
- A track that could not be read left the session loading for good. There is now
  a message and "Try again".
- Hearing an answer again could play the wrong version or silence the session.
- A channel check or a calibration silenced the open question.
- Enter after a mouse click chose the answer again instead of confirming it.
- A number key without an answer could stop the app.
- Mac: the picture could sit too high in the window, so that clicks missed the
  buttons.
- Android: the last question of a session could stop the app.

## 1.0.0 (2026-10-03)

The first version, as an app for Windows. The Android app could be built from the
source code.

- Exercises for frequency, space, dynamics and live sound, with levels that adapt
  to how well you do.
- Practice and assessment modes, and a listening hint after a wrong answer.
- Hearing calibration for each ear.
- Your own music as training material.
- Statistics and a manual in the app.

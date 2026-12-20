# Mix check: design

Date: 2026-12-20. Status: approved for implementation.

## What it is

A new Acuity category that tests how well a listener judges the mix of four
parts: **vocals, instruments, drums and reverb**. Each question plays a mix in
which exactly one part is wrong. The listener names the part and the direction.
At the end they get a score per part, for example "Drums 5 of 6, reverb 1 of 5".

**Interpretation to confirm.** "A test for how well the vocal, instruments, drums
and reverb are being mixed" can be read two ways. This design tests the
*listener's ear*, which is what every other Acuity category does. Grading the
user's *own finished song* is a different product: it needs separate stems or
machine-learning stem separation. It is out of scope here.

## What the research says

### Existing tools

| Tool | What it does for balance and reverb | Gap |
| --- | --- | --- |
| [Mix Chops](https://mixchops.com/balance) (closest competitor) | Seven balance exercises, one without a reference. Versions are loudness-matched. | Reverb is a separate module |
| [SoundGym](https://www.musicindustryhowto.com/soundgym-review/) | Balance Memory and Reverb Wizard | Two unrelated games |
| [Bedroom Producer](https://www.bedroomproducer.io/ear-training-for-mixing) | Fader Grader | No reverb |
| [Ronter](https://rontersound.com/mixtraining-level-olive/) | Vocal level sandbox, separate reverb A/B | No scoring in the sandbox |
| [MixJudge](https://arxiv.org/pdf/2610.30783) (research, 2026) | AI critic naming one of 11 vocal-mix faults with a severity | Judges audio, does not train people |
| Acuity's own Mix balance | Faders for 4 to 9 channels | No reverb, no grouping, no naming of the fault |

No tool found puts vocals, instruments, drums and reverb in one question. That is
the opening. From the same list, two ideas are worth copying: loudness-matched
versions (Mix Chops, MixJudge) and a named fault plus severity (MixJudge).

### Measured mixing practice

From [De Man's PhD thesis](http://www.brechtdeman.com/publications/pdf/PhD-thesis.pdf)
and the [2017 reverb paper](http://www.brechtdeman.com/publications/pdf/jaes-DREAMS-hires.pdf),
paraphrased. Levels are relative to the whole mix.

- Lead vocal sits near -3 LU, with little spread between engineers. Another study
  in the thesis found below -6 LU, so this is a norm and not a law.
- Drums sit between about -6.5 and -8.5 LU, depending on song and genre.
- Reverb sits near -14 LU. Every mix at -9 LU or above was judged too reverberant.
- The just-noticeable difference for direct-to-reverberant ratio is 5 to 6 dB.
- Too much reverb costs more preference than too little
  ([Mix Evaluation Dataset](https://www.dafx17.eca.ed.ac.uk/papers/DAFx17_paper_49.pdf)).

### What people ask for

| Need | Source | How it was read |
| --- | --- | --- |
| Target levels per part; own mixes lack presence next to commercial tracks | [KVR](https://www.kvraudio.com/forum/viewtopic.php?t=299096) | Full thread |
| Cannot judge reverb on their own vocal; singer ends up distant | [KVR](https://www.kvraudio.com/forum/viewtopic.php?t=287150) | Full thread |
| Mixes come out too wet | [Gearspace](https://gearspace.com/threads/making-mixes-too-wet.486898/) | Search excerpt only |
| How to find the vocal level | [Gearspace](https://gearspace.com/board/so-much-gear-so-little-time/35174-how-figure-out-vocal-level.html), [Homerecording](https://homerecording.com/bbs/threads/what-level-for-vocals.365046/) | Search excerpt only |
| Ear games feel unlike mixing; why train towards a wrong balance | [SoundGym](https://www.soundgym.co/space/talk?id=NASZ2448MAR&t=Y4UJ4UZKNSO) | Search excerpt only |

**Limits of this evidence.** Only two threads were read in full. Reddit, Gearspace,
Homerecording and SoundGym refused automated reading. This is a set of recurring
complaints, not a survey, and it says nothing about how common each one is.

## Decisions

1. **One fault per question, named in words.** Options are "Vocals too loud",
   "Vocals too quiet", the same for instruments and drums, then "Too much reverb"
   and "Too little reverb".
2. **The balanced mix uses these targets**, relative to the whole mix:

   | Part | Contains | Target |
   | --- | --- | --- |
   | Vocals | Lead, harmony | -3.0 LU |
   | Instruments | Bass, guitar, keys | -5.5 LU |
   | Drums | Kick, snare, hi-hat, tom | -7.5 LU |
   | Reverb | Shared return fed by all three | -14.0 LU |

   Vocals, drums and reverb come from the thesis. Instruments is derived: it is
   what remains for the four to add up to the whole.
3. **Reverb behaves like a console return.** Raising a part raises its reverb
   too. A reverb fault moves only the return.
4. **Loudness is not a clue.** Every version is matched to -20 LKFS using the
   ITU-R BS.1770 K-weighting.
5. **Seven levels.** Reverb faults never go below 7 dB, which stays above the 5 to
   6 dB just-noticeable difference and keeps every "too much reverb" above the
   -9 LU line. The last two levels hide the balanced mix until the listener has
   answered, because real mixing has no reference. Their faults are larger than
   level 5 for that reason.

   | Level | Name | Options | Vocals, instruments, drums | Reverb | Balanced mix |
   | --- | --- | --- | --- | --- | --- |
   | 1 | One part too loud | 4 | 9 dB | 12 dB | Audible |
   | 2 | Too loud or too quiet | 8 | 9 dB | 12 dB | Audible |
   | 3 | Moderate faults | 8 | 7 dB | 10 dB | Audible |
   | 4 | Small faults | 8 | 5 dB | 9 dB | Audible |
   | 5 | Fine faults | 8 | 3.5 dB | 7 dB | Audible |
   | 6 | No reference | 8 | 7 dB | 10 dB | Hidden until answered |
   | 7 | No reference, small faults | 8 | 5 dB | 9 dB | Hidden until answered |

6. **After answering**, the listener can hear the balanced mix, the actual fault
   and the fault they named, all at the same playback position.
7. **A score per part** appears at the end of the session. A part that never came
   up says so and does not read as 0 %.
8. **Generated audio only.** MUSDB18 is limited to non-commercial, educational use
   ([Zenodo](https://zenodo.org/records/1117372)), and the terms of other stem sets
   were not confirmed. The arrangement changes from question to question.
9. **Works on desktop and Android.** It is multiple choice, so it needs no fader
   screen, which Android does not have.
10. **The desktop app also packages for macOS**, as an unsigned `.dmg` for the kind
    of Mac it is built on. The user asked for this after the first version of the
    plan. Signing needs an Apple Developer account and is out of scope.

## Checked with a prototype

A throwaway C program reproduced the synthesis, the reverb and the loudness
measurement across 12 arrangements, all faults and all levels. It is a
reimplementation, not the app's own code, so the plan repeats each check as a test.

| Check | Result |
| --- | --- |
| K-weighting on a 997 Hz full-scale sine in one channel | -3.010 LKFS (the standard says -3.01) |
| Drift of each part from its target | 0.11 dB at most |
| Highest peak at -20 LKFS | -2.99 dBFS (the limiter acts at -1) |
| Smallest fault, as difference from the balanced mix | -20.2 dB (the repo's floor is -35) |

## Known limits

- The parts are synthesised and loop every ten seconds. Skill may transfer less
  well to real recordings than training on real stems would.
- The hidden-reference levels teach one norm, taken from the thesis. Genres differ.
- No evidence was found that any ear-training game makes people mix better.

## Out of scope

Grading the user's own songs, using the user's own stems, setting the four parts
with faders, EQ or compression faults, saving the per-part score between runs,
and showing the per-part score on Android.

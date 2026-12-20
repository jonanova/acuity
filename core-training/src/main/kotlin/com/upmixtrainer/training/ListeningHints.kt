package com.upmixtrainer.training

import com.upmixtrainer.dsp.MixPart
import com.upmixtrainer.dsp.ThirdOctave
import kotlin.math.abs

/**
 * Coaching shown after a wrong answer.
 *
 * [listenFor] is the short cue to attend to next time. [why] explains the
 * mistake that was actually made, which is the part that teaches: "you were an
 * octave low" is far more useful than "wrong".
 */
data class ListeningHint(
    val listenFor: String,
    val why: String? = null,
)

/**
 * What each part of the spectrum sounds like, in the vocabulary mixing
 * engineers actually use.
 *
 * These descriptions are the heart of the coaching. A listener who has been
 * told that a dip around 300 Hz sounds "hollow, with less body" has something
 * concrete to attend to; being told they picked the wrong number teaches
 * nothing. The bands and terms follow long-standing studio convention.
 */
object FrequencyCharacter {

    private data class Band(
        val upperHz: Double,
        val name: String,
        val boosted: String,
        val cut: String,
    )

    private val bands = listOf(
        Band(40.0, "sub-bass", "rumble and physical weight", "loses the deepest rumble"),
        Band(80.0, "deep bass", "boom and power", "thin, with the bottom removed"),
        Band(160.0, "bass", "fullness and weight", "thin, lacking foundation"),
        Band(250.0, "lower mid", "muddy and thick", "cleaner but losing warmth"),
        // 250 Hz to 500 Hz is the classic boxy/hollow region: a boost here
        // sounds like a cardboard box, a cut here hollows out the body.
        Band(500.0, "low mid", "boxy, like a cardboard box", "hollow, with less body"),
        Band(1000.0, "mid", "honky, like cupped hands", "scooped and distant"),
        Band(2000.0, "upper mid", "nasal and telephone-like", "loses attack and definition"),
        Band(4000.0, "presence", "forward and hard, vocals push out", "dull and recessed"),
        Band(8000.0, "presence", "harsh and edgy, consonants bite", "soft, vocals sit back"),
        Band(12500.0, "brilliance", "sibilant and sharp", "dark, transients lose bite"),
        Band(Double.MAX_VALUE, "air", "airy and glassy", "closed in, loses air and sparkle"),
    )

    private fun bandFor(frequencyHz: Double): Band =
        bands.first { frequencyHz <= it.upperHz }

    /** "presence", "lower mid". */
    fun regionName(frequencyHz: Double): String = bandFor(frequencyHz).name

    /** What a boost at [frequencyHz] sounds like. */
    fun boostCharacter(frequencyHz: Double): String = bandFor(frequencyHz).boosted

    /** What a cut at [frequencyHz] sounds like. */
    fun cutCharacter(frequencyHz: Double): String = bandFor(frequencyHz).cut

    /**
     * Coaching for confusing [chosenHz] with [correctHz].
     *
     * Direction is given in octaves because that is how the ear scales, and
     * because "you were an octave low" is directly actionable.
     */
    fun confusionAdvice(chosenHz: Double, correctHz: Double): String? {
        if (chosenHz <= 0.0 || correctHz <= 0.0) return null
        val octaves = ThirdOctave.stepsBetween(chosenHz, correctHz) / 3.0
        if (abs(octaves) < 0.15) return null

        val distance = when {
            abs(octaves) >= 1.75 -> "about ${Math.round(abs(octaves))} octaves"
            abs(octaves) >= 0.75 -> "about an octave"
            else -> "about a third of an octave"
        }
        val direction = if (octaves > 0) "higher" else "lower"
        return "You were $distance too ${if (octaves > 0) "low" else "high"}: " +
            "the change was $distance $direction than where you were listening."
    }
}

/**
 * Builds the hint shown after a wrong answer.
 *
 * Kept out of [Exercise] implementations so that adding a category does not
 * mean rewriting the coaching vocabulary, and so the wording can be reviewed
 * and tested in one place.
 */
object ListeningHints {

    /**
     * Coaching for a two-interval question.
     *
     * The option values in that task are presentation slots, not parameter
     * values, so the value-based hints would produce nonsense. What helps at
     * threshold is advice on *how* to listen rather than what to listen for.
     */
    fun forDiscrimination(exercise: Exercise): ListeningHint {
        val what = when (exercise) {
            is ColouredExercise -> "a resonance that makes some notes jump out"
            is ReverberantExercise -> "a tail continuing after each note stops"
            is NoisyExercise -> "a steady hiss that does not follow the music"
            is HumExercise -> "a steady low buzz at a fixed pitch"
            is DistortionExercise -> "a hardness on transients where there should be air"
            is LevelMatchExercise -> "a small level difference, in one direction or the other"
            else -> "the difference"
        }
        return ListeningHint(
            listenFor = "One of the two had $what. At this level it is close to the " +
                "threshold, so it will not be obvious.",
            why = "Switch quickly and repeatedly between the two rather than listening to " +
                "each one for a long time. Near threshold the ear detects a change far " +
                "better than it judges an absolute quality, and a long listen just lets " +
                "your memory of the first one fade.",
        )
    }

    fun forAnswer(
        exercise: Exercise,
        correctValue: Double,
        chosenValue: Double,
    ): ListeningHint? = when (exercise) {
        is BandIdExercise -> bandHint(correctValue, chosenValue)
        is LowpassIdExercise -> lowpassHint(correctValue, chosenValue)
        is HighpassIdExercise -> highpassHint(correctValue, chosenValue)
        is InterchannelLevelExercise -> panHint(correctValue, chosenValue)
        is InterchannelDelayExercise -> delayHint(correctValue, chosenValue)
        is StereoWidthExercise -> widthHint(correctValue, chosenValue)
        is DynamicsExercise -> dynamicsHint(correctValue, chosenValue)
        is BrightDullExercise -> brightDullHint(correctValue, chosenValue)
        is FullThinExercise -> fullThinHint(correctValue, chosenValue)
        is ColouredExercise -> colouredHint(correctValue, chosenValue)
        is ReverberantExercise -> reverberantHint(correctValue, chosenValue)
        is NoisyExercise -> noisyHint(correctValue, chosenValue)
        is HumExercise -> humHint(correctValue, chosenValue)
        is FeedbackNotchExercise -> feedbackHint(correctValue, chosenValue)
        is MixBalanceExercise -> mixBalanceHint(exercise, correctValue, chosenValue)
        is RoomModeExercise -> roomModeHint(correctValue, chosenValue)
        is StageWashExercise -> stageWashHint(correctValue, chosenValue)
        is DistortionExercise -> distortionHint(correctValue, chosenValue)
        is LevelMatchExercise -> levelMatchHint(correctValue, chosenValue)
        is MixCheckExercise -> mixCheckHint(correctValue, chosenValue)
        else -> null
    }

    private fun mixCheckHint(correct: Double, chosen: Double): ListeningHint {
        val fault = MixFault.of(correct)
        val picked = MixFault.of(chosen)
        val listenFor = when (fault.part to fault.tooMuch) {
            MixPart.VOCALS to true -> "The singer sits in front of the band, as if pasted on top, and the groove feels small."
            MixPart.VOCALS to false -> "You have to lean in for the words. The band swallows the ends of lines."
            MixPart.INSTRUMENTS to true -> "Bass, guitar and keys crowd the singer, and the drums lose their edge."
            MixPart.INSTRUMENTS to false -> "Drums and voice are left on their own. The harmony is thin and the low end loses its floor."
            MixPart.DRUMS to true -> "Kick and snare jab out of the mix, and each hit pulls your ear off the singer."
            MixPart.DRUMS to false -> "The beat is there but does not push. Kick and snare sit behind the band."
            MixPart.REVERB to true -> "Everything sits further away. Word endings smear and the gaps between hits never empty."
            else -> "Everything is close and bare. Notes stop dead and the parts do not share a room."
        }
        val why = when {
            picked.part == fault.part ->
                "You found the right part and heard it the other way round. Ask whether it pulls your ear or makes you search for it."
            picked.part == MixPart.REVERB || fault.part == MixPart.REVERB ->
                "Distance has two causes. A part that is only too quiet keeps clean endings; too much reverb blurs them. " +
                    "Listen to what happens just after a word or a snare hit stops."
            else ->
                "You named the ${picked.part.label.lowercase()}. Take the parts one at a time: follow only that part for a few seconds, " +
                    "ask whether you would move its fader, then go to the next."
        }
        return ListeningHint(listenFor, why)
    }

    private fun roomModeHint(correct: Double, chosen: Double): ListeningHint {
        val character = when {
            correct < 63.0 -> "A slow chest-thump that arrives late and hangs on, felt as much as heard."
            correct < 100.0 -> "The classic hall boom: one bass note far louder than the ones around it."
            correct < 160.0 -> "A woody thickening in the low mids that muddies anything sustained."
            else -> "An upper-bass honk that makes the room sound small and boxy."
        }
        val direction = when {
            chosen > correct * 1.05 -> "You went too high. Sing the note that booms, then drop until it matches."
            chosen < correct * 0.95 -> "You went too low. The mode was higher and tighter than you placed it."
            else -> "Close. Listen for which note rings on after the rest of the bass has stopped."
        }
        return ListeningHint(
            listenFor = "$character (${ThirdOctave.format(correct)})",
            why = "$direction A mode is not a general lack of bass: it is one pitch behaving " +
                "differently from its neighbours, so compare notes against each other rather " +
                "than judging the bass as a whole.",
        )
    }

    private fun stageWashHint(correct: Double, chosen: Double): ListeningHint {
        val direction = if (chosen < correct) {
            "You heard fewer mics than were open. Each extra one is quieter than the last, " +
                "so the step from five to six is far smaller than two to three."
        } else {
            "You heard more mics than were open. Comb filtering can sound like a lot of " +
                "channels when it is really two arrivals close together."
        }
        return ListeningHint(
            listenFor = "${correct.toInt()} mics were open. The cue is hollowness and distance, " +
                "not level: the voice sounds further away and harder to follow.",
            why = "$direction Listen to consonants. Wash blurs the start of words first, which " +
                "is why intelligibility goes before anyone notices the tone has changed.",
        )
    }

    private fun distortionHint(correct: Double, chosen: Double): ListeningHint {
        val direction = if (chosen < correct) {
            "You under-read it. Hard clipping stays subtle until it suddenly is not, " +
                "because only the peaks are touched until the level comes up."
        } else {
            "You over-read it. Transient material sounds aggressive even when it is clean, " +
                "so a lively recording is easy to mistake for a driven one."
        }
        return ListeningHint(
            listenFor = "It was ${"%.2f".format(correct)} dB into clipping. Listen to cymbals " +
                "and the leading edge of drum hits: clipping flattens the attack and replaces " +
                "air with a fine grit.",
            why = "$direction The level is matched, so loudness is not the cue. Sustained " +
                "notes tell you as much as transients: they harden and lose their bloom.",
        )
    }

    private fun levelMatchHint(correct: Double, chosen: Double): ListeningHint {
        val sameDirection = (correct > 0) == (chosen > 0)
        val why = if (!sameDirection) {
            "The direction was wrong, which matters more than the amount. When a difference " +
                "is small the ear often reports change without reporting which way, so decide " +
                "louder or quieter first and only then estimate how much."
        } else {
            "Right direction, wrong amount. Use a known step as a ruler: find something you " +
                "are sure is 1 dB and judge everything against it rather than guessing in the " +
                "abstract."
        }
        return ListeningHint(
            listenFor = "B was ${"%.2f".format(kotlin.math.abs(correct))} dB " +
                (if (correct > 0) "louder" else "quieter") + " than A.",
            why = "$why Switch on a sustained passage rather than a transient one: a change of " +
                "level is easiest to hear on something steady.",
        )
    }

    private fun feedbackHint(correct: Double, chosen: Double): ListeningHint {
        val region = FrequencyCharacter.regionName(correct)
        val character = when {
            correct < 250.0 -> "A low boom or chest-thump that hangs on after the source stops."
            correct < 1000.0 -> "A hollow, wooden honk, the classic wedge-monitor ring."
            correct < 4000.0 -> "A hard, nasal ring that cuts through everything else."
            else -> "A thin whistle or shriek sitting on top of the mix."
        }
        return ListeningHint(
            listenFor = "$character (${ThirdOctave.format(correct)}, the $region)",
            why = FrequencyCharacter.confusionAdvice(chosen, correct)
                ?: "Close, but not the band that was ringing. Feedback has a definite pitch: " +
                "try to hum the note before looking at the options, then find it on the list.",
        )
    }

    private fun mixBalanceHint(
        exercise: MixBalanceExercise,
        correct: Double,
        chosen: Double,
    ): ListeningHint = ListeningHint(
        listenFor = "${exercise.formatValue(correct)} was the channel pulled down. " +
            "Listen for what stops contributing, not for what changes tone.",
        why = "You picked ${exercise.formatValue(chosen)}, which was still there. " +
            "Scanning a mix works better as a checklist than as an impression: " +
            "name each channel in turn and confirm you can hear it, rather than " +
            "waiting for something to sound wrong.",
    )

    private fun brightDullHint(correct: Double, chosen: Double): ListeningHint {
        val brighter = correct > 0
        val listenFor = if (brighter) {
            "More air and edge: cymbals, breath and the 's' in vocals come forward."
        } else {
            "Less air: cymbals lose their shimmer and the top sounds covered."
        }
        val why = if ((chosen > 0) != brighter) {
            "You heard the shift the wrong way round. Pick one bright element, a hi-hat or " +
                "a vocal sibilant, and follow only that between A and B instead of judging " +
                "the whole balance."
        } else {
            "Right direction, but the shift was smaller than you expected. At these sizes " +
                "the change is in the top octave only, not in the overall tone."
        }
        return ListeningHint(listenFor, why)
    }

    private fun fullThinHint(correct: Double, chosen: Double): ListeningHint {
        val fuller = correct > 0
        val listenFor = if (fuller) {
            "More weight and body: bass and lower vocals gain warmth, and it can get thick."
        } else {
            "Less body: the sound gets lighter and smaller, with the foundation pulled back."
        }
        val why = if ((chosen > 0) != fuller) {
            "You heard the shift the wrong way round. Follow the bass or a low vocal note " +
                "rather than the overall loudness, which is compensated."
        } else {
            "Right direction, smaller than you thought. This shelf sits around 250 Hz, so " +
                "it changes body and warmth rather than deep bass."
        }
        return ListeningHint(listenFor, why)
    }

    private fun colouredHint(correct: Double, chosen: Double): ListeningHint {
        val listenFor = when {
            correct >= 8.0 -> "Obvious resonance: certain notes jump out or hollow out as the music moves."
            correct >= 4.0 -> "Uneven tone: some pitches sound emphasised and others recessed."
            correct >= 2.0 -> "A slight nasal or hollow quality that comes and goes with the notes."
            else -> "Very subtle: sustained notes wobble in level as they change pitch."
        }
        val why = if (chosen > correct) {
            "You heard more colouration than there was. Narrow peaks only show on the notes " +
                "that happen to land on them, so listen across a phrase rather than one chord."
        } else {
            "You heard less than there was. Colouration shows up as notes changing character " +
                "with pitch, not as a general tonal shift."
        }
        return ListeningHint(listenFor, why)
    }

    private fun reverberantHint(correct: Double, chosen: Double): ListeningHint {
        // Values are wet mix percentages: larger means more reverberant.
        val listenFor = when {
            correct >= 18.0 -> "An obvious tail: the sound continues after each note stops."
            correct >= 8.0 -> "A sense of space around the instruments rather than an audible tail."
            correct >= 3.0 -> "Very slight: the decay of notes is a little longer and softer."
            else -> "Near threshold: judge the silence between notes, not the notes themselves."
        }
        val why = if (chosen > correct) {
            "You heard more reverberation than there was. Listen to the gaps after transients; " +
                "a busy passage hides a small tail entirely."
        } else {
            "You heard less than there was. Reverberation shows in how a note ends, so follow " +
                "the decay rather than the attack."
        }
        return ListeningHint(listenFor, why)
    }

    private fun noisyHint(correct: Double, chosen: Double): ListeningHint {
        // Values are how far the noise sits below the programme, so a larger
        // number is a quieter, cleaner signal.
        val listenFor = when {
            correct <= 30.0 -> "A clear hiss sitting behind the music throughout."
            correct <= 42.0 -> "A faint hiss, easiest to hear in quiet passages and fades."
            else -> "Near threshold: listen to the quietest moments, where the noise is exposed."
        }
        val why = if (chosen > correct) {
            "You judged the noise quieter than it was. Noise is steady while music is not, " +
                "so check whether the hiss persists through a gap."
        } else {
            "You judged the noise louder than it was. Find the quietest passage and listen " +
                "to what actually remains underneath it."
        }
        return ListeningHint(listenFor, why)
    }

    private fun humHint(correct: Double, chosen: Double): ListeningHint {
        // As with noise, a larger number means the hum sits further down.
        val listenFor = when {
            correct <= 24.0 -> "An obvious low buzz, steady and unrelated to the music."
            correct <= 36.0 -> "A faint buzz at the bottom, most audible between phrases."
            else -> "Near threshold: a low steady tone under the quietest moments."
        }
        val why = if (chosen > correct) {
            "You judged the hum quieter than it was. It is a buzz rather than a pure tone, " +
                "so listen for its harmonics as well as the fundamental."
        } else {
            "You judged the hum louder than it was. Hum sits at a fixed pitch and does not " +
                "move with the music, so a low bass note is not hum."
        }
        return ListeningHint(listenFor, why)
    }

    private fun bandHint(correct: Double, chosen: Double): ListeningHint {
        val frequency = abs(correct)
        val isBoost = correct > 0
        val character = if (isBoost) {
            FrequencyCharacter.boostCharacter(frequency)
        } else {
            FrequencyCharacter.cutCharacter(frequency)
        }
        val region = FrequencyCharacter.regionName(frequency)

        val why = if (abs(chosen) == frequency && (chosen > 0) != isBoost) {
            // Right band, wrong polarity: the most instructive mistake in this
            // category, and worth naming explicitly.
            "You had the right band but the wrong direction. A boost pushes that region " +
                "forward; a cut pulls it back. Switch A/B and ask which one has more " +
                "energy there, not just which sounds different."
        } else {
            FrequencyCharacter.confusionAdvice(abs(chosen), frequency)
        }

        return ListeningHint(
            listenFor = "${character.replaceFirstChar { it.uppercase() }} " +
                "(${ThirdOctave.format(frequency)}, the $region).",
            why = why,
        )
    }

    private fun lowpassHint(correct: Double, chosen: Double): ListeningHint {
        val listenFor = when {
            correct <= 500.0 -> "Everything above a muffled thump is gone; only weight remains."
            correct <= 2000.0 -> "Consonants and cymbals disappear, the sound is behind a door."
            correct <= 6000.0 -> "Loss of air and bite; cymbals dull but words still clear."
            else -> "Only the very top sparkle is missing; listen to cymbal decay and 's' sounds."
        }
        val why = if (chosen > correct) {
            "You guessed higher than it was, so the filter was doing more than you heard. " +
                "Listen further down: how much presence has gone, not just the air."
        } else {
            "You guessed lower than it was, so the filter was gentler than you heard. " +
                "Check whether vocals are genuinely muffled or only lacking top."
        }
        return ListeningHint(listenFor, why)
    }

    private fun highpassHint(correct: Double, chosen: Double): ListeningHint {
        val listenFor = when {
            correct <= 80.0 -> "Only the deepest rumble goes; weight is otherwise intact."
            correct <= 250.0 -> "Bass loses foundation; kick and bass guitar thin out."
            correct <= 800.0 -> "Body and warmth are gone, the sound gets small and boxy."
            else -> "It is becoming a telephone: almost all body removed."
        }
        val why = if (chosen > correct) {
            "You guessed higher, so you heard more removal than there was. " +
                "Ask whether the body is really gone or only the deep weight."
        } else {
            "You guessed lower, so more was removed than you noticed. " +
                "Listen to the body of the sound, not only the very bottom."
        }
        return ListeningHint(listenFor, why)
    }

    private fun panHint(correct: Double, chosen: Double): ListeningHint {
        val side = if (correct > 0) "right" else "left"
        val magnitude = abs(correct)
        val listenFor = when {
            magnitude >= 9.0 -> "Image sits well to the $side, close to that speaker."
            magnitude >= 3.0 -> "Image clearly off centre to the $side."
            magnitude >= 1.0 -> "A slight but definite pull to the $side."
            else -> "Barely off centre: judge the middle of the image, not the edges."
        }
        val why = when {
            (chosen > 0) != (correct > 0) ->
                "You picked the wrong side. Find the centre of the image first with A, " +
                    "then ask which way it moves in B."

            abs(chosen) > magnitude ->
                "You heard more movement than there was. Small shifts move the phantom " +
                    "centre without moving the whole mix."

            else ->
                "You heard less movement than there was. Focus on a centred element such " +
                    "as a lead vocal and track where it sits."
        }
        return ListeningHint(listenFor, why)
    }

    private fun delayHint(correct: Double, chosen: Double): ListeningHint {
        val side = if (correct > 0) "right" else "left"
        val magnitude = abs(correct)
        val listenFor = when {
            magnitude >= 3000.0 -> "A distinct slap echo on the $side."
            magnitude >= 500.0 -> "Smearing and a sense of space rather than a clean image."
            magnitude >= 100.0 -> "Image pulls toward the earlier side, with no audible echo."
            else -> "Pure localisation: the image leans away from the $side with no echo."
        }
        val why = when {
            (chosen > 0) != (correct > 0) ->
                "Wrong side. With a delay the image pulls toward the channel that arrives " +
                    "first, which is the opposite of the one being delayed."

            abs(chosen) > magnitude ->
                "You heard more delay than there was. Below about 1 ms there is no echo, " +
                    "only a shift in position."

            else ->
                "You heard less delay than there was. Listen for width and smearing as " +
                    "well as position."
        }
        return ListeningHint(listenFor, why)
    }

    private fun widthHint(correct: Double, chosen: Double): ListeningHint {
        val listenFor = when {
            correct == 0.0 -> "Fully mono: everything collapses to a point between your ears."
            correct < 0.9 -> "Narrower: reverb and side detail pull toward the centre."
            correct > 1.1 -> "Wider: reverb and side detail spread past the speakers."
            else -> "Very close to unchanged: judge the edges, not the centre."
        }
        val why = if (chosen > correct) {
            "You heard it as wider than it was. Width shows most in reverb tails and " +
                "doubled guitars, not in the lead vocal."
        } else {
            "You heard it as narrower than it was. Listen to how far the ambience extends " +
                "beyond the speakers."
        }
        return ListeningHint(listenFor, why)
    }

    private fun dynamicsHint(correct: Double, chosen: Double): ListeningHint {
        val listenFor = when {
            correct >= 8.0 -> "Heavily squashed: level barely moves, and you can hear it breathe."
            correct >= 3.0 -> "Obvious pumping on loud hits, quiet parts pulled up."
            correct >= 1.5 -> "Gentle levelling; transients softened rather than crushed."
            else -> "Very subtle: listen to the decay after a loud hit, not the hit itself."
        }
        val why = if (chosen > correct) {
            "You heard more compression than there was. Loudness is matched, so judge how " +
                "much the level moves, not how loud it is."
        } else {
            "You heard less compression than there was. Listen to what happens between the " +
                "hits: the release is where compression shows."
        }
        return ListeningHint(listenFor, why)
    }
}





package com.upmixtrainer.training

import com.upmixtrainer.language.Words
import kotlin.math.abs

/** What the listener is told after an answer. Both front ends say it in the same words. */
object Verdicts {

    fun choice(result: AnswerResult): Words {
        val correct = result.answered.question.correctOption.label
        val right = Words("The right answer is ", "Richtig ist: ") + correct
        if (result.answered.isCorrect) return right

        val chosen = result.answered.chosenOption.label
        return right + Words(". You chose ", ". Du hast gewählt: ") + chosen + result.distancePhrase + "."
    }

    fun ring(exercise: Exercise, targetHz: Double, chosenHz: Double, result: AnswerResult): Words {
        val whistled = Words("It was whistling at ", "Es hat bei ") + exercise.formatValue(targetHz) + Words(".", " gepfiffen.")
        if (result.answered.isCorrect) return whistled
        return whistled + Words(" You set ", " Du hast eingestellt: ") + exercise.formatValue(chosenHz) + result.distancePhrase + "."
    }

    /** How far the listener's [offsetsDb] are from the reference of [setup]. [comparedWith] stands above the figures. */
    fun balance(setup: MixSetup, offsetsDb: List<Double>, correct: Boolean): Words {
        if (correct) {
            val tolerance = Words.figure("${setup.toleranceDb} dB")
            return Words(
                "Well balanced: no fader is more than ${tolerance.en} off. Switch to \"${REFERENCE.en}\" and hear how close you are.",
                "Gut ausbalanciert: Kein Fader liegt mehr als ${tolerance.de} daneben. Schalte auf „${REFERENCE.de}“ und hör, wie nah du dran bist.",
            )
        }
        val worst = setup.worstChannel(offsetsDb)
        val offBy = setup.deviationsDb(offsetsDb)[worst]
        val amount = Words.figure("${decimal(abs(offBy))} dB")
        val name = setup.channelNames[worst]
        return Words(
            "The furthest off is \"${name.en}\": ${amount.en} ${if (offBy > 0) "too loud" else "too quiet"}. " +
                "Switch to \"${REFERENCE.en}\" and listen for it.",
            "Am weitesten daneben ist „${name.de}“: ${amount.de} ${if (offBy > 0) "zu laut" else "zu leise"}. " +
                "Schalte auf „${REFERENCE.de}“ und achte darauf.",
        )
    }

    /** The heading of the figures: they count from the channel [anchor], or from the others if that one is off itself. */
    fun comparedWith(anchor: Words?): Words =
        if (anchor == null) {
            Words("dB, compared with the others", "dB, verglichen mit den anderen")
        } else {
            Words("dB, compared with ${anchor.en}", "dB, verglichen mit ${anchor.de}")
        }

    /** Beside the bar that fills up on the way to the next level. */
    fun correctInARow(correct: Int, needed: Int): Words =
        Words("$correct of $needed correct in a row", "$correct von $needed richtig nacheinander")

    fun levelChange(change: LevelChange): Words =
        if (change.isPromotion) {
            Words("Level up: ${change.from} to ${change.to}", "Aufgestiegen: von Stufe ${change.from} auf ${change.to}")
        } else {
            Words("Level down: ${change.from} to ${change.to}", "Eine Stufe zurück: von ${change.from} auf ${change.to}")
        }

    private val REFERENCE get() = CategoryRegistry.exercise("live-mix-balance").processedLabel

    private fun decimal(value: Double) = String.format(java.util.Locale.ROOT, "%.1f", value)
}

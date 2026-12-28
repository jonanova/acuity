package com.upmixtrainer.training

import com.upmixtrainer.dsp.ChannelCheckSignal
import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.dsp.ThirdOctave
import com.upmixtrainer.dsp.decibelsToLinear
import com.upmixtrainer.language.Words

/** Stages of the calibration, in the order they run. */
enum class CalibrationStage { SET_LEVEL, HIGH_END, LOW_END, DONE }

/**
 * Progress through the hearing calibration, the same in every app. An app only
 * plays [signal], shows [prompt] and [explanation], and passes on the answers.
 *
 * Calibration is per listening setup rather than per person: a tone you cannot
 * hear might be your ears or might be your headphones, and for choosing which
 * options to offer the distinction does not matter. What does matter is that
 * the answer changes completely when you change headphones.
 *
 * The level step comes first and is not optional. A frequency range measured
 * at whatever volume happened to be set is not a measurement of the setup, it
 * is a measurement of the volume knob, and every result after it would inherit
 * that error.
 */
data class CalibrationState(
    /** True for headphones: left high, left low, right high, right low. Speakers are measured once, for both ears. */
    val perEar: Boolean,
    val stage: CalibrationStage = CalibrationStage.SET_LEVEL,
    val ear: Ear = Ear.BOTH,
    private val index: Int = 0,
    private val left: EarRange = EarRange(),
    private val right: EarRange = EarRange(),
) {
    private val sweep: List<Double>
        get() = when (stage) {
            CalibrationStage.HIGH_END -> ListeningProfile.HIGH_TEST_FREQUENCIES
            CalibrationStage.LOW_END -> ListeningProfile.LOW_TEST_FREQUENCIES
            else -> emptyList()
        }

    /** The tone that is asked about, or null while there is none. */
    val frequencyHz: Double? get() = sweep.getOrNull(index)

    /** The same tone as the listener reads it, written as in the result. */
    val frequency: Words get() = frequencyHz?.let(ThirdOctave::format) ?: Words.NONE

    /** The listener has set a volume they are happy to work at. */
    fun levelIsSet(): CalibrationState =
        if (stage == CalibrationStage.SET_LEVEL) at(CalibrationStage.HIGH_END, if (perEar) Ear.LEFT else Ear.BOTH) else this

    /** The next step, after the listener has said whether they hear the tone. */
    fun answered(heard: Boolean): CalibrationState {
        val tone = frequencyHz ?: return this
        // The first audible tone in the sweep is the edge of the range. If there
        // is none, the last one counts, so the range is narrow rather than unknown.
        return if (heard || index == sweep.lastIndex) edgeFound(tone) else copy(index = index + 1)
    }

    private fun edgeFound(hz: Double): CalibrationState {
        fun EarRange.withEdge() = if (stage == CalibrationStage.HIGH_END) copy(highestHz = hz) else copy(lowestHz = hz)
        val measured = copy(left = if (ear.left) left.withEdge() else left, right = if (ear.right) right.withEdge() else right)
        return when {
            stage == CalibrationStage.HIGH_END -> measured.at(CalibrationStage.LOW_END, ear)
            ear == Ear.LEFT -> measured.at(CalibrationStage.HIGH_END, Ear.RIGHT)
            else -> measured.at(CalibrationStage.DONE, ear)
        }
    }

    private fun at(stage: CalibrationStage, ear: Ear) = copy(stage = stage, ear = ear, index = 0)

    /** What has to be heard now. Tones are as loud as the noise the volume was set with. Null when it is over. */
    fun signal(sampleRate: Int): LoopBuffer? = when (stage) {
        CalibrationStage.SET_LEVEL ->
            ChannelCheckSignal.referenceNoise(sampleRate, targetDbfsRms = ListeningProfile.REFERENCE_LEVEL_DBFS)

        else -> frequencyHz?.let {
            ChannelCheckSignal.tone(
                frequencyHz = it,
                sampleRate = sampleRate,
                amplitude = decibelsToLinear(ListeningProfile.REFERENCE_LEVEL_DBFS),
                leftEnabled = ear.left,
                rightEnabled = ear.right,
            )
        }
    }

    /** [profile] with what was measured, at a volume of [trimDb]. */
    fun addTo(profile: ListeningProfile, trimDb: Double, nowEpochMs: Long = System.currentTimeMillis()): ListeningProfile =
        profile.copy(perEar = perEar, left = left, right = right, referenceTrimDb = trimDb, calibratedEpochMs = nowEpochMs)

    val prompt: Words
        get() = when (stage) {
            CalibrationStage.SET_LEVEL -> Words("Set a comfortable volume", "Stell eine angenehme Lautstärke ein")
            CalibrationStage.HIGH_END, CalibrationStage.LOW_END ->
                ear.label + Words(": can you hear this tone?", ": Hörst du diesen Ton?")
            CalibrationStage.DONE -> Words("Done", "Fertig")
        }

    val explanation: Words
        get() = when (stage) {
            CalibrationStage.SET_LEVEL -> Words(
                "Turn it up until you hear this noise clearly and it is still pleasant, so that you could " +
                    "listen for an hour. Do not change the volume after that. If it is too quiet, " +
                    "you miss tones that you could really hear.",
                "Dreh lauter, bis du dieses Rauschen deutlich hörst und es noch angenehm ist, so dass du eine " +
                    "Stunde zuhören könntest. Verstell die Lautstärke danach nicht mehr. Ist sie zu leise, " +
                    "überhörst du Töne, die du eigentlich hören kannst.",
            )

            CalibrationStage.HIGH_END -> Words(
                "The tones start very high and get lower. Not hearing one is not a mistake. " +
                    "If you say yes without hearing it, the app will ask you about sounds that you cannot hear.",
                "Die Töne fangen ganz hoch an und werden tiefer. Einen Ton nicht zu hören, ist kein Fehler. " +
                    "Sagst du ja, ohne ihn zu hören, fragt dich die App nach Klängen, die du nicht hören kannst.",
            )

            CalibrationStage.LOW_END -> Words(
                "Now the tones start very deep and get higher. Small headphones cannot play the deepest ones, " +
                    "so it is normal to hear nothing at first.",
                "Jetzt fangen die Töne ganz tief an und werden höher. Kleine Kopfhörer können die tiefsten nicht spielen. " +
                    "Es ist also normal, dass du am Anfang nichts hörst.",
            )

            CalibrationStage.DONE -> Words.NONE
        }
}

/** What Preferences and the calibration itself say about it, in every app. */
object Calibration {
    /**
     * What the output needs to play the highest tone. Some songs have a lower
     * sample rate, and at theirs it would come out as a much deeper one.
     */
    const val MIN_SAMPLE_RATE = 44_100

    val TITLE = Words("Hearing calibration", "Gehör kalibrieren")

    /** Above its steps. */
    val HEADING = Words("Calibration", "Kalibrierung")

    val PURPOSE = Words(
        "The app plays tones, and you say which ones you hear. If one is missing, that can be your ears " +
            "or your headphones. So measure again when you use other headphones.",
        "Die App spielt Töne, und du sagst, welche du hörst. Fehlt einer, kann das an deinen Ohren " +
            "oder an deinen Kopfhörern liegen. Miss darum neu, wenn du andere Kopfhörer nimmst.",
    )

    val HEADPHONES = Words("Headphones", "Kopfhörer")
    val EACH_EAR = Words("each ear on its own", "jedes Ohr einzeln")
    val SPEAKERS = Words("Speakers", "Boxen")
    val BOTH_EARS = Words("both together", "beide zusammen")

    /** Under a range that was measured. */
    val WHAT_IT_CHANGES = Words(
        "The app leaves out tones outside this range. Only if fewer than ${ListeningProfile.MINIMUM_OPTIONS} answers would be left, it keeps them all.",
        "Töne außerhalb dieses Bereichs lässt die App weg. Nur wenn dann weniger als ${ListeningProfile.MINIMUM_OPTIONS} Antworten übrig bleiben, behält sie alle.",
    )

    val EARS_DIFFER = Words(
        "Your ears hear the high tones differently well. That makes the exercises about space harder. It is not your fault.",
        "Deine Ohren hören die hohen Töne verschieden gut. Das macht die Übungen zum Raum schwerer. Dafür kannst du nichts.",
    )

    val DELETE = Words("Delete", "Löschen")
    val LEVEL_IS_SET = Words("This is comfortable", "So ist es angenehm")
    val HEARD = Words("I can hear it", "Ich höre ihn")
    val NOT_HEARD = Words("I hear nothing", "Ich höre nichts")
    val CANCEL = Words("Cancel", "Abbrechen")

    /** The result, or that there is none yet. */
    fun result(profile: ListeningProfile): Words =
        if (profile.isCalibrated) Words("You hear: ", "Du hörst: ") + profile.describe() else profile.describe()

    fun start(profile: ListeningProfile): Words =
        if (profile.isCalibrated) Words("Measure again", "Neu messen") else Words("Start measuring", "Messung starten")
}

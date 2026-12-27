package com.upmixtrainer.training

import com.upmixtrainer.language.Words

/**
 * The family a category belongs to, for grouping in the picker.
 *
 * Grouping is by the kind of listening involved, not by how the effect is
 * implemented: bright/dull and band identification are both spectral judgements
 * even though one is a shelf and the other a bell. A listener choosing what to
 * train thinks in terms of the skill, so that is what the grouping follows.
 */
enum class CategoryFamily(val displayName: Words) {
    SPECTRAL(Words("Spectral", "Klang")),
    SPATIAL(Words("Spatial", "Raum")),
    DYNAMICS(Words("Dynamics & noise", "Dynamik & Geräusche")),
    LIVE(Words("Live sound", "Live-Sound")),
}

/** Delivery state of a category, so the catalogue screen can be honest. */
enum class CategoryStatus {
    /** Implemented, tested and playable. */
    AVAILABLE,

    /** Specified in the catalogue but not yet implemented. */
    PLANNED,
}

/**
 * Catalogue entry for one of the thirteen categories (section 7).
 *
 * Planned categories are listed with [exercise] null so the UI can show the
 * full roadmap without pretending the work is done.
 */
data class CategoryEntry(
    val number: Int,
    val id: String,
    val workingTitle: Words,
    /** What the exercise varies, for whoever reads this list. Not on any screen. */
    val hiddenParameter: String,
    val family: CategoryFamily,
    val status: CategoryStatus,
    val exercise: Exercise?,
) {
    init {
        require((status == CategoryStatus.AVAILABLE) == (exercise != null)) {
            "Category $number: status $status is inconsistent with exercise presence"
        }
    }
}

/**
 * The training catalogue.
 *
 * Categories 1 to 13 are the upmix-oriented list from the specification.
 * 14 onward are the attribute exercises: naming the character of a change
 * rather than its value, which is what the desktop trainers call Attribute
 * tasks.
 *
 * Registering a category here is the only wiring an implementer has to do
 * (FR-1), apart from a line in [MaterialChoice] for one that plays tracks from
 * the pool: the catalogue screen, the session engine and persistence all read
 * from this list.
 */
object CategoryRegistry {

    val entries: List<CategoryEntry> = listOf(
        available(1, Words("Lowpass ID", "Tiefpass erkennen"), "Cutoff (1/3 oct), slope", CategoryFamily.SPECTRAL, LowpassIdExercise()),
        available(2, Words("Highpass ID", "Hochpass erkennen"), "Cutoff, slope", CategoryFamily.SPECTRAL, HighpassIdExercise()),
        available(3, Words("Band ID", "Frequenzband erkennen"), "Which band is boosted or cut", CategoryFamily.SPECTRAL, BandIdExercise()),
        planned(4, "cat04-eq-depth-q", Words("EQ depth and Q", "EQ-Stärke und Güte"), "Gain (dB) and Q at a shown frequency", CategoryFamily.SPECTRAL),
        planned(5, "cat05-spectral-tilt", Words("Spectral tilt / shelves", "Klangneigung / Shelving-Filter"), "Low or high shelf gain and corner", CategoryFamily.SPECTRAL),
        available(6, Words("Interchannel level (pan)", "Links/rechts: Pegel"), "L/R level difference", CategoryFamily.SPATIAL, InterchannelLevelExercise()),
        available(7, Words("Interchannel delay", "Links/rechts: Zeit"), "Delay (us to ms), precedence region", CategoryFamily.SPATIAL, InterchannelDelayExercise()),
        available(8, Words("Width / decorrelation", "Stereobreite"), "M/S ratio or decorrelation amount", CategoryFamily.SPATIAL, StereoWidthExercise()),
        planned(9, "cat09-ambience-level", Words("Ambience extraction level", "Raumanteil hinten"), "Rear-channel ambience level", CategoryFamily.SPATIAL),
        planned(10, "cat10-centre-extraction", Words("Centre extraction", "Center-Extraktion"), "Centre level and focus", CategoryFamily.SPATIAL),
        planned(11, "cat11-surround-delay", Words("Surround delay", "Surround-Verzögerung"), "Rear-channel delay relative to front", CategoryFamily.SPATIAL),
        planned(12, "cat12-bass-management", Words("LFE / bass management", "LFE / Bass-Management"), "Crossover frequency and slope to LFE", CategoryFamily.SPECTRAL),
        available(13, Words("Dynamics", "Dynamik"), "Compression ratio / release (pumping)", CategoryFamily.DYNAMICS, DynamicsExercise()),

        // Attribute exercises. Front/rear and fade are deliberately absent:
        // they need more than two speakers and the binaural renderer, which is
        // category 9 to 11 work.
        available(14, Words("Bright / dull", "Hell / dumpf"), "High shelf, up or down", CategoryFamily.SPECTRAL, BrightDullExercise()),
        available(15, Words("Full / thin", "Voll / dünn"), "Low shelf, up or down", CategoryFamily.SPECTRAL, FullThinExercise()),
        available(16, Words("Coloured / uncoloured", "Verfärbt / neutral"), "Narrow resonant peaks and dips", CategoryFamily.SPECTRAL, ColouredExercise()),
        available(17, Words("Reverberant / dry", "Hallig / trocken"), "Amount of added reverberation", CategoryFamily.SPATIAL, ReverberantExercise()),
        available(18, Words("Noisy / noise-free", "Verrauscht / rauschfrei"), "Level of added broadband noise", CategoryFamily.DYNAMICS, NoisyExercise()),
        available(19, Words("Audible hum", "Netzbrummen"), "Level of mains hum and harmonics", CategoryFamily.DYNAMICS, HumExercise()),

        // Live-sound skills. These are not in the original specification; they
        // come from the day job the tool is meant to support.
        available(20, Words("Feedback ring-out", "Rückkopplung finden"), "Which frequency is feeding back", CategoryFamily.LIVE, FeedbackNotchExercise()),
        available(21, Words("Mix balance", "Mix ausbalancieren"), "Setting every channel so it is audible", CategoryFamily.LIVE, MixBalanceExercise()),
        available(22, Words("Room modes", "Raummoden"), "Which low frequency the room rings at", CategoryFamily.LIVE, RoomModeExercise()),
        available(23, Words("Stage wash", "Offene Mikrofone"), "How many microphones are open", CategoryFamily.LIVE, StageWashExercise()),

        // Two gaps that should never have been gaps. Judging level is the
        // skill every other category depends on, and judging drive is a
        // nightly decision for anyone running a system.
        available(24, Words("Distortion & clipping", "Verzerrung & Clipping"), "How far into clipping the system is driven", CategoryFamily.DYNAMICS, DistortionExercise()),
        available(25, Words("Level match", "Lautstärke vergleichen"), "Level difference, and which way", CategoryFamily.DYNAMICS, LevelMatchExercise()),
        available(26, Words("Mix check", "Mix-Check"), "Which part of the mix is too loud or too quiet", CategoryFamily.LIVE, MixCheckExercise()),
    )

    /** Live-sound exercises. */
    val liveEntries: List<CategoryEntry> get() = entries.filter { it.number >= 20 }

    /** The upmix-oriented categories from the specification. */
    val upmixEntries: List<CategoryEntry> get() = entries.filter { it.number <= 13 }

    /** The attribute exercises. */
    val attributeEntries: List<CategoryEntry> get() = entries.filter { it.number > 13 }

    val availableExercises: List<Exercise> = entries.mapNotNull { it.exercise }

    /** Playable categories grouped by family, in catalogue order. */
    fun playableByFamily(): List<Pair<CategoryFamily, List<CategoryEntry>>> =
        CategoryFamily.entries.mapNotNull { family ->
            val members = entries.filter {
                it.family == family && it.status == CategoryStatus.AVAILABLE
            }
            if (members.isEmpty()) null else family to members
        }

    /** Every playable category id, which is the default selection. */
    val playableIds: List<String> =
        entries.filter { it.status == CategoryStatus.AVAILABLE }.map { it.id }

    fun familyOf(id: String): CategoryFamily = entry(id).family

    fun entry(id: String): CategoryEntry =
        entries.firstOrNull { it.id == id }
            ?: throw IllegalArgumentException("Unknown category: $id")

    fun exercise(id: String): Exercise =
        entry(id).exercise
            ?: throw IllegalStateException("Category $id is not implemented yet")

    private fun available(
        number: Int,
        workingTitle: Words,
        hiddenParameter: String,
        family: CategoryFamily,
        exercise: Exercise,
    ) = CategoryEntry(
        number,
        exercise.id,
        workingTitle,
        hiddenParameter,
        family,
        CategoryStatus.AVAILABLE,
        exercise,
    )

    private fun planned(
        number: Int,
        id: String,
        workingTitle: Words,
        hiddenParameter: String,
        family: CategoryFamily,
    ) = CategoryEntry(number, id, workingTitle, hiddenParameter, family, CategoryStatus.PLANNED, null)
}






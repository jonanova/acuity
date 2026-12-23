package com.upmixtrainer.media

import kotlin.random.Random

/**
 * A small set of tracks, the listener's or the built-in ones, drawn from at
 * random among those that suit the exercise on hand.
 *
 * Training on a rotating pool rather than one fixed track matters: a listener
 * who hears the same eight bars for twenty questions starts recognising the
 * passage instead of the processing, and their score stops measuring the skill
 * the exercise is for.
 *
 * The pool avoids playing the same track twice in a row, but is otherwise
 * uniform. Stronger shuffling (a full permutation per round) was considered and
 * rejected: it makes the next track predictable near the end of a round, which
 * is its own kind of cue.
 */
class MaterialPool(
    references: List<MaterialReference>,
    private val random: Random = Random.Default,
) {

    val references: List<MaterialReference> = references.distinctBy { it.externalId }

    init {
        require(this.references.isNotEmpty()) { "A material pool needs at least one track" }
    }

    val size: Int get() = references.size

    private var lastIndex: Int = -1

    /** The track most recently returned by [next], or null before the first call. */
    var current: MaterialReference? = null
        private set

    /**
     * Picks the next track among those that [accept] lets through, avoiding an
     * immediate repeat when there is more than one.
     *
     * When it lets none through the whole pool is used: the listener chose
     * those tracks, and a poor one is better than no question.
     */
    fun next(accept: (MaterialReference) -> Boolean = { true }): MaterialReference {
        val accepted = references.indices.filter { accept(references[it]) }
        val index = when (accepted.size) {
            0, references.size -> drawFromAll()
            1 -> accepted.single()
            else -> (accepted - lastIndex).random(random)
        }
        lastIndex = index
        val reference = references[index]
        current = reference
        return reference
    }

    private fun drawFromAll(): Int {
        if (references.size == 1) return 0
        // Draw from the other entries and map around the last index, which
        // is uniform over the remaining tracks without a retry loop.
        val draw = random.nextInt(references.size - 1)
        return if (draw >= lastIndex) draw + 1 else draw
    }

    fun reset() {
        lastIndex = -1
        current = null
    }

    companion object {
        /**
         * The pool size the training design assumes. Fewer than [MIN_RECOMMENDED]
         * and passages become familiar within a session; many more and the
         * memory cost of decoding grows without improving the training.
         */
        const val MIN_RECOMMENDED = 5
        const val MAX_RECOMMENDED = 10
    }
}

/**
 * Keeps decoded material in memory so a rotating pool does not re-decode the
 * same file every few questions.
 *
 * Decoding is far too slow to do between questions: a minute of FLAC takes
 * hundreds of milliseconds, which would be an audible gap in the middle of a
 * session. The cache is bounded because decoded PCM is large, roughly 23 MB per
 * minute of 48 kHz stereo float.
 */
class ProgramMaterialCache(private val maxEntries: Int = MaterialPool.MAX_RECOMMENDED) {

    private val entries = LinkedHashMap<String, ProgramMaterial>()

    val size: Int get() = entries.size

    /**
     * Returns the cached material and marks it as most recently used.
     *
     * Re-inserting on a hit is what makes this least-recently-*used* rather
     * than least-recently-*inserted*. Without it, a track the pool keeps
     * choosing would still age out and be re-decoded mid-session.
     */
    fun get(reference: MaterialReference): ProgramMaterial? {
        val material = entries.remove(reference.externalId) ?: return null
        entries[reference.externalId] = material
        return material
    }

    fun put(reference: MaterialReference, material: ProgramMaterial) {
        entries.remove(reference.externalId)
        entries[reference.externalId] = material
        while (entries.size > maxEntries) {
            val oldest = entries.keys.first()
            entries.remove(oldest)
        }
    }

    /** Returns the cached material, or loads and caches it via [loader]. */
    suspend fun getOrLoad(
        reference: MaterialReference,
        loader: suspend (MaterialReference) -> ProgramMaterial,
    ): ProgramMaterial = get(reference) ?: loader(reference).also { put(reference, it) }

    fun clear() = entries.clear()
}

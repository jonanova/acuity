package com.upmixtrainer.training

/**
 * The application's colours, as plain ARGB values.
 *
 * Held here, in the module both front ends already depend on, rather than
 * beside either user interface. The desktop and Android trees drifted apart
 * once already; colours defined twice would drift the same way, and a training
 * application that looks different on two machines undermines the one thing it
 * is asking the listener to trust.
 *
 * Values rather than Color objects because this module has no Compose
 * dependency, which is also what keeps it unit-testable on a plain JVM.
 */
object Palette {

    // Surfaces, from the working area down to sunken controls.
    const val BACKGROUND = 0xFF12161BL
    const val CHROME = 0xFF171C23L
    const val SUNKEN = 0xFF0E1216L
    const val SELECTED = 0xFF141E26L
    const val DIVIDER = 0xFF262D37L
    const val OUTLINE = 0xFF2E3641L

    // Text, brightest first.
    const val TEXT = 0xFFE6EAEFL
    const val BODY = 0xFFB6BEC8L
    const val MUTED = 0xFF8A94A0L
    const val DIM = 0xFF6E7884L
    const val DISABLED = 0xFF4A535FL

    /** The accent. Used for selection, focus and anything actionable. */
    const val ACCENT = 0xFF4FC3F7L

    /** Dark enough to read against [ACCENT] and the other filled colours. */
    const val ON_ACCENT = 0xFF08121AL

    const val CORRECT = 0xFF66BB6AL
    const val WRONG = 0xFFEF5350L

    /**
     * Assessment, and anything else that is being recorded.
     *
     * Deliberately not the accent: a run that counts should not look like
     * every other control on the screen.
     */
    const val RECORDING = 0xFFFFB74DL

    /** Ending a session. Distinct from [RECORDING], which already means "live". */
    const val STOP = 0xFFE5645FL
    const val ON_STOP = 0xFF210A09L

    /** The colour identifying each category family in the picker. */
    fun familyColour(family: CategoryFamily): Long = when (family) {
        CategoryFamily.SPECTRAL -> ACCENT
        CategoryFamily.SPATIAL -> 0xFFBA68C8L
        CategoryFamily.DYNAMICS -> RECORDING
        CategoryFamily.LIVE -> CORRECT
    }
}

package com.upmixtrainer.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Keeps the category picker honest.
 *
 * The start screen groups categories by family, so a category with the wrong
 * family lands under a heading that misdescribes it, and a family with nothing
 * in it draws an empty card.
 */
class CategoryFamilyTest {

    @Test
    fun `every category has a family and appears exactly once`() {
        val grouped = CategoryRegistry.playableByFamily()
        val listed = grouped.flatMap { it.second }.map { it.id }

        assertEquals(
            "a category is listed under more than one family",
            listed.size,
            listed.toSet().size,
        )
        assertEquals(
            "the grouped picker does not offer every playable category",
            CategoryRegistry.playableIds.toSet(),
            listed.toSet(),
        )
    }

    @Test
    fun `no family is shown empty`() {
        for ((family, members) in CategoryRegistry.playableByFamily()) {
            assertTrue("$family has no playable categories", members.isNotEmpty())
        }
    }

    @Test
    fun `the live sound family holds exactly the live sound work`() {
        // These came out of the day job rather than the specification, and
        // they are the ones a live engineer will look for first.
        val live = CategoryRegistry.playableByFamily()
            .first { it.first == CategoryFamily.LIVE }
            .second
            .map { it.id }

        assertEquals(
            setOf(
                "live-feedback-notch",
                "live-mix-balance",
                "live-mix-check",
                "live-room-modes",
                "live-stage-wash",
            ),
            live.toSet(),
        )
    }

    @Test
    fun `level and distortion sit with dynamics rather than with timbre`() {
        // Both judge how hard the signal is being driven rather than what
        // colour it has, which is what puts them here and not under spectral.
        val dynamics = CategoryRegistry.playableByFamily()
            .first { it.first == CategoryFamily.DYNAMICS }
            .second
            .map { it.id }

        assertTrue("distortion is not in dynamics", "dyn-distortion" in dynamics)
        assertTrue("level match is not in dynamics", "dyn-level-match" in dynamics)
    }

    @Test
    fun `no family is large enough to need scrolling`() {
        // The picker shows families side by side in fixed-height cards. More
        // than six rows and the start screen would have to scroll, which is
        // the thing the redesign set out to remove.
        for ((family, members) in CategoryRegistry.playableByFamily()) {
            assertTrue(
                "$family has ${members.size} categories, which will not fit the picker",
                members.size <= 6,
            )
        }
    }
}

package com.upmixtrainer.app.ui.screens

import com.upmixtrainer.training.CategoryRegistry
import org.junit.Assert.assertEquals
import org.junit.Test

/** What the start screen offers, the training screen has to be able to finish. */
class EveryCategoryTest {

    @Test
    fun `every category on offer can be answered`() {
        val stuck = CategoryRegistry.playableIds.filterNot { category ->
            var answered = false
            TestSession.use {
                start(category)
                if (state.optionLabels.isNotEmpty()) model.select(0)
                model.submit()
                answered = state.revealAnswer
            }
            answered
        }

        assertEquals(emptyList<String>(), stuck)
    }
}

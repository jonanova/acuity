package com.upmixtrainer.app.ui.screens

import android.content.Context
import androidx.compose.ui.test.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertDoesNotExist
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.upmixtrainer.app.audio.AudioEngine
import com.upmixtrainer.app.ui.components.ResponsePlot
import com.upmixtrainer.dsp.BypassEffect
import com.upmixtrainer.media.BuiltInTrackProvider
import com.upmixtrainer.media.MaterialCatalog
import com.upmixtrainer.media.MaterialReference
import com.upmixtrainer.training.CategoryRegistry
import com.upmixtrainer.training.FocusPlan
import com.upmixtrainer.training.ListeningProfile
import com.upmixtrainer.training.TrainingMode
import com.upmixtrainer.training.TrainingStatistics
import kotlinx.coroutines.runBlocking
import org.hamcrest.CoreMatchers.allOf
import org.hamcrest.CoreMatchers.not
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented tests for TrainingScreen.
 * Tests navigation, category selection, answer flow, and controls.
 */
@RunWith(AndroidJUnit4::class)
class TrainingScreenInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule()

    private lateinit var context: Context
    private lateinit var audioEngine: AudioEngine
    private lateinit var catalog: MaterialCatalog
    private lateinit var viewModel: TrainingViewModel

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext<Context>()
        audioEngine = AudioEngine(context)
        catalog = MaterialCatalog(BuiltInTrackProvider())
        viewModel = TrainingViewModel(audioEngine, catalog)
    }

    @Test
    fun testStartScreenNavigation() = runBlocking {
        composeRule.setContent {
            com.upmixtrainer.app.ui.screens.StartScreen(
                viewModel = viewModel,
                onNavigateToTraining = { /* no-op */ },
                onNavigateToPreferences = { /* no-op */ },
                onNavigateToProgress = { /* no-op */ },
            )
        }

        composeRule.onNodeWithText("Acuity").assertIsDisplayed()
        composeRule.onNodeWithText("Training").assertIsDisplayed()
        composeRule.onNodeWithText("Preferences").assertIsDisplayed()
        composeRule.onNodeWithText("Progress").assertIsDisplayed()
    }

    @Test
    fun testCategorySelection() = runBlocking {
        composeRule.setContent {
            com.upmixtrainer.app.ui.screens.StartScreen(
                viewModel = viewModel,
                onNavigateToTraining = { plan, materials, mode, questionCount, compensateLevel ->
                    // Verify plan contains expected category
                    assertTrue("Plan should have categories", plan.categoryIds.isNotEmpty())
                },
                onNavigateToPreferences = {},
                onNavigateToProgress = {},
            )
        }

        // Click on a category to start training
        composeRule.onNodeWithText("Low-pass cutoff").performClick()

        // Should navigate to training screen
        composeRule.onNodeWithText("Low-pass cutoff").assertIsDisplayed()
    }

    @Test
    fun testTrainingScreenBasicElements() = runBlocking {
        val materials = listOf(
            MaterialReference("builtin", "speech_male")
        )

        viewModel.startSession(
            plan = FocusPlan("lowpass_id"),
            materials = materials,
            mode = TrainingMode.TEST,
            questionCount = 5,
        )

        // Wait for first question to load
        runBlocking {
            kotlinx.coroutines.delay(2000)
        }

        composeRule.setContent {
            TrainingScreen(
                viewModel = viewModel,
                onFinished = {},
            )
        }

        // Verify key UI elements are present
        composeRule.onNodeWithText("Low-pass cutoff".uppercase()).assertIsDisplayed()
        composeRule.onNodeWithText("A").assertIsDisplayed()
        composeRule.onNodeWithText("B").assertIsDisplayed()
        composeRule.onNodeWithText("Done").assertIsDisplayed()
        composeRule.onNodeWithText("Level").assertIsDisplayed()
        composeRule.onNodeWithText("Trial").assertIsDisplayed()
        composeRule.onNodeWithText("Score").assertIsDisplayed()
    }

    @Test
    fun testAnswerSelectionAndSubmit() = runBlocking {
        val materials = listOf(
            MaterialReference("builtin", "speech_male")
        )

        viewModel.startSession(
            plan = FocusPlan("lowpass_id"),
            materials = materials,
            mode = TrainingMode.TEST,
            questionCount = 5,
        )

        runBlocking {
            kotlinx.coroutines.delay(2000)
        }

        composeRule.setContent {
            TrainingScreen(
                viewModel = viewModel,
                onFinished = {},
            )
        }

        // Select first answer option
        composeRule.onNodeWithTag("answer_option_0").performClick()

        // Submit answer
        composeRule.onNodeWithText("Done").performClick()

        // Should reveal answer
        composeRule.onNodeWithText("Next").assertIsDisplayed()
    }

    @Test
    fun testABComparisonSwitching() = runBlocking {
        val materials = listOf(
            MaterialReference("builtin", "speech_male")
        )

        viewModel.startSession(
            plan = FocusPlan("lowpass_id"),
            materials = materials,
            mode = TrainingMode.TEST,
            questionCount = 5,
        )

        runBlocking {
            kotlinx.coroutines.delay(2000)
        }

        composeRule.setContent {
            TrainingScreen(
                viewModel = viewModel,
                onFinished = {},
            )
        }

        // Switch to B (Modified)
        composeRule.onNodeWithText("Modified").performClick()
        composeRule.onNodeWithText("Original").performClick()
    }

    @Test
    fun testMatchControlInteraction() = runBlocking {
        // Use a match-type exercise (Feedback notch)
        val materials = listOf(
            MaterialReference("builtin", "speech_male")
        )

        viewModel.startSession(
            plan = FocusPlan("feedback_notch"),
            materials = materials,
            mode = TrainingMode.TEST,
            questionCount = 5,
        )

        runBlocking {
            kotlinx.coroutines.delay(2000)
        }

        composeRule.setContent {
            TrainingScreen(
                viewModel = viewModel,
                onFinished = {},
            )
        }

        // Verify match control is displayed
        composeRule.onNodeWithText("NOTCH FILTER").assertIsDisplayed()

        // The slider should be interactable
        composeRule.onNodeWithTag("match_slider").assertIsDisplayed()
    }

    @Test
    fun testMixFaderBankInteraction() = runBlocking {
        // Mix balance exercise uses faders
        val materials = listOf(
            MaterialReference("builtin", "speech_male")
        )

        viewModel.startSession(
            plan = FocusPlan("mix_balance"),
            materials = materials,
            mode = TrainingMode.TEST,
            questionCount = 5,
        )

        runBlocking {
            kotlinx.coroutines.delay(2000)
        }

        composeRule.setContent {
            TrainingScreen(
                viewModel = viewModel,
                onFinished = {},
            )
        }

        // Verify fader bank is displayed
        composeRule.onNodeWithText("BALANCE EVERY CHANNEL BY EAR").assertIsDisplayed()
    }

    @Test
    fun testPauseResumePlayback() = runBlocking {
        val materials = listOf(
            MaterialReference("builtin", "speech_male")
        )

        viewModel.startSession(
            plan = FocusPlan("lowpass_id"),
            materials = materials,
            mode = TrainingMode.TEST,
            questionCount = 5,
        )

        runBlocking {
            kotlinx.coroutines.delay(2000)
        }

        composeRule.setContent {
            TrainingScreen(
                viewModel = viewModel,
                onFinished = {},
            )
        }

        // Test pause/play button
        composeRule.onNodeWithText("Pause").performClick()
        composeRule.onNodeWithText("Play").assertIsDisplayed()
        composeRule.onNodeWithText("Play").performClick()
        composeRule.onNodeWithText("Pause").assertIsDisplayed()
    }

    @Test
    fun testEndSessionButton() = runBlocking {
        val materials = listOf(
            MaterialReference("builtin", "speech_male")
        )

        viewModel.startSession(
            plan = FocusPlan("lowpass_id"),
            materials = materials,
            mode = TrainingMode.TEST,
            questionCount = 5,
        )

        runBlocking {
            kotlinx.coroutines.delay(2000)
        }

        composeRule.setContent {
            TrainingScreen(
                viewModel = viewModel,
                onFinished = {},
            )
        }

        // End session button should be present
        composeRule.onNodeWithText("End").assertIsDisplayed()
    }

    @Test
    fun testDifferentTrackButton() = runBlocking {
        val materials = listOf(
            MaterialReference("builtin", "speech_male")
        )

        viewModel.startSession(
            plan = FocusPlan("lowpass_id"),
            materials = materials,
            mode = TrainingMode.TEST,
            questionCount = 5,
        )

        runBlocking {
            kotlinx.coroutines.delay(2000)
        }

        composeRule.setContent {
            TrainingScreen(
                viewModel = viewModel,
                onFinished = {},
            )
        }

        // Different track button should be available (not in mix mode)
        composeRule.onNodeWithText("Different track").performClick()
        // Should show loading state
        composeRule.onNodeWithText("Loading…").assertIsDisplayed()
    }

    @Test
    fun testSessionCompletion() = runBlocking {
        val materials = listOf(
            MaterialReference("builtin", "speech_male")
        )

        var sessionFinished = false

        viewModel.startSession(
            plan = FocusPlan("lowpass_id"),
            materials = materials,
            mode = TrainingMode.TEST,
            questionCount = 2, // Short session
        )

        runBlocking {
            kotlinx.coroutines.delay(2000)
        }

        composeRule.setContent {
            TrainingScreen(
                viewModel = viewModel,
                onFinished = { sessionFinished = true },
            )
        }

        // Answer first question
        composeRule.onNodeWithTag("answer_option_0").performClick()
        composeRule.onNodeWithText("Done").performClick()
        composeRule.onNodeWithText("Next").performClick()

        runBlocking {
            kotlinx.coroutines.delay(1000)
        }

        // Answer second question
        composeRule.onNodeWithTag("answer_option_0").performClick()
        composeRule.onNodeWithText("Done").performClick()

        runBlocking {
            kotlinx.coroutines.delay(1000)
        }

        // Session should finish
        composeRule.onNodeWithText("Finish session").assertIsDisplayed()
    }

    @Test
    fun testExploreMode() = runBlocking {
        val materials = listOf(
            MaterialReference("builtin", "speech_male")
        )

        viewModel.startSession(
            plan = FocusPlan("lowpass_id"),
            materials = materials,
            mode = TrainingMode.EXPLORE,
            questionCount = 5,
        )

        runBlocking {
            kotlinx.coroutines.delay(2000)
        }

        composeRule.setContent {
            TrainingScreen(
                viewModel = viewModel,
                onFinished = {},
            )
        }

        // In explore mode, answer is revealed immediately
        // Verify the reveal state
        composeRule.onNodeWithText("Next").assertIsDisplayed()
    }

    @Test
    fun testBackNavigation() = runBlocking {
        val materials = listOf(
            MaterialReference("builtin", "speech_male")
        )

        var finished = false

        viewModel.startSession(
            plan = FocusPlan("lowpass_id"),
            materials = materials,
            mode = TrainingMode.TEST,
            questionCount = 5,
        )

        runBlocking {
            kotlinx.coroutines.delay(2000)
        }

        composeRule.setContent {
            TrainingScreen(
                viewModel = viewModel,
                onFinished = { finished = true },
            )
        }

        // Press back
        composeRule.onNodeWithContentDescription("Navigate up").performClick()

        assertTrue("Session should finish on back press", finished)
    }
}
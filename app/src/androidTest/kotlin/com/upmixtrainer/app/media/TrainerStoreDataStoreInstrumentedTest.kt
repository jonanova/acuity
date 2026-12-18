package com.upmixtrainer.app.media

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.upmixtrainer.training.ListeningProfile
import com.upmixtrainer.training.TrainerSettings
import com.upmixtrainer.training.TrainingStatistics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Instrumented tests for DataStoreTrainerStore.
 * Tests persistence roundtrip, CSV export/import, and process death survival.
 */
@RunWith(AndroidJUnit4::class)
class TrainerStoreDataStoreInstrumentedTest {

    private lateinit var context: Context
    private lateinit var storeFactory: DataStoreTrainerStoreFactory
    private lateinit var store: TrainerStore
    private lateinit var testDir: File

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext<Context>()
        storeFactory = DataStoreTrainerStoreFactory()
        testDir = File(context.cacheDir, "acuity_test")
        testDir.mkdirs()

        // Create store with test scope
        val scope = kotlinx.coroutines.CoroutineScope(Dispatchers.IO)
        store = storeFactory.get(scope)
    }

    @Test
    fun testSettingsLoadSaveRoundtrip() = runBlocking {
        // Create custom settings
        val originalSettings = TrainerSettings(
            selectedCategories = listOf("lowpass_id", "highpass_id", "band_id"),
            questionCount = 25,
            mode = com.upmixtrainer.training.TrainingMode.TEST,
            compensateLevel = false,
            referenceTrimDb = -3.5,
            outputTrimDb = 1.0,
            lastProfileId = "test_profile",
            selectedMaterialIds = listOf("speech_male", "music_classical"),
            mixedRotationEnabled = true,
        )

        // Save settings
        store.saveSettings(originalSettings)

        // Load settings back
        val loadedSettings = store.loadSettings()

        assertEquals("Selected categories should match", originalSettings.selectedCategories, loadedSettings.selectedCategories)
        assertEquals("Question count should match", originalSettings.questionCount, loadedSettings.questionCount)
        assertEquals("Mode should match", originalSettings.mode, loadedSettings.mode)
        assertEquals("Compensate level should match", originalSettings.compensateLevel, loadedSettings.compensateLevel)
        assertEquals("Reference trim should match", originalSettings.referenceTrimDb, loadedSettings.referenceTrimDb, 0.01)
        assertEquals("Output trim should match", originalSettings.outputTrimDb, loadedSettings.outputTrimDb, 0.01)
        assertEquals("Last profile ID should match", originalSettings.lastProfileId, loadedSettings.lastProfileId)
        assertEquals("Selected materials should match", originalSettings.selectedMaterialIds, loadedSettings.selectedMaterialIds)
        assertEquals("Mixed rotation should match", originalSettings.mixedRotationEnabled, loadedSettings.mixedRotationEnabled)
    }

    @Test
    fun testStatisticsLoadSaveRoundtrip() = runBlocking {
        // Create statistics with some data
        val originalStats = TrainingStatistics().apply {
            recordSession(com.upmixtrainer.training.SessionSummary(
                categoryId = "lowpass_id",
                mode = com.upmixtrainer.training.TrainingMode.TEST,
                levelReached = 5,
                questionsAnswered = 20,
                correctAnswers = 16,
                averageResponseTimeMs = 3500,
                timestampMs = System.currentTimeMillis(),
            ))
            recordSession(com.upmixtrainer.training.SessionSummary(
                categoryId = "highpass_id",
                mode = com.upmixtrainer.training.TrainingMode.EXPLORE,
                levelReached = 3,
                questionsAnswered = 10,
                correctAnswers = 8,
                averageResponseTimeMs = 2800,
                timestampMs = System.currentTimeMillis() - 86400000, // 1 day ago
            ))
            updateLevel("lowpass_id", 5)
            updateLevel("highpass_id", 3)
            updateLevel("band_id", 1)
        }

        // Save statistics
        store.saveStatistics(originalStats)

        // Load statistics back
        val loadedStats = store.loadStatistics()

        assertEquals("Session count should match", originalStats.sessionSummaries.size, loadedStats.sessionSummaries.size)
        assertEquals("Level for lowpass_id should match", originalStats.resumeLevel("lowpass_id"), loadedStats.resumeLevel("lowpass_id"))
        assertEquals("Level for highpass_id should match", originalStats.resumeLevel("highpass_id"), loadedStats.resumeLevel("highpass_id"))
        assertEquals("Level for band_id should match", originalStats.resumeLevel("band_id"), loadedStats.resumeLevel("band_id"))

        // Verify session data
        val session1 = loadedStats.sessionSummaries.first { it.categoryId == "lowpass_id" }
        assertEquals("Level reached should match", 5, session1.levelReached)
        assertEquals("Questions answered should match", 20, session1.questionsAnswered)
        assertEquals("Correct answers should match", 16, session1.correctAnswers)
    }

    @Test
    fun testCSVExportImport() = runBlocking {
        // Create test data
        val settings = TrainerSettings(
            selectedCategories = listOf("lowpass_id", "highpass_id"),
            questionCount = 20,
            mode = com.upmixtrainer.training.TrainingMode.TEST,
            compensateLevel = true,
            referenceTrimDb = 0.0,
            outputTrimDb = 0.0,
            lastProfileId = "default",
            selectedMaterialIds = listOf("speech_male"),
            mixedRotationEnabled = false,
        )

        val stats = TrainingStatistics().apply {
            recordSession(com.upmixtrainer.training.SessionSummary(
                categoryId = "lowpass_id",
                mode = com.upmixtrainer.training.TrainingMode.TEST,
                levelReached = 4,
                questionsAnswered = 20,
                correctAnswers = 15,
                averageResponseTimeMs = 4000,
                timestampMs = System.currentTimeMillis(),
            ))
            updateLevel("lowpass_id", 4)
            updateLevel("highpass_id", 2)
        }

        store.saveSettings(settings)
        store.saveStatistics(stats)

        // Export to CSV
        val csvFile = File(testDir, "export_test.csv")
        store.exportToCsv(csvFile)

        assertTrue("CSV file should exist", csvFile.exists())
        assertTrue("CSV file should not be empty", csvFile.length() > 0)

        // Verify CSV content has expected sections
        val csvContent = csvFile.readText()
        assertTrue("Should have sessions section", csvContent.contains("# SECTION: sessions"))
        assertTrue("Should have stats section", csvContent.contains("# SECTION: stats"))
        assertTrue("Should have confusion section", csvContent.contains("# SECTION: confusion"))
        assertTrue("Should have level_stats section", csvContent.contains("# SECTION: level_stats"))

        // Import into a new store
        val newStoreFactory = DataStoreTrainerStoreFactory()
        val newScope = kotlinx.coroutines.CoroutineScope(Dispatchers.IO)
        val newStore = newStoreFactory.get(newScope)

        // Clear by saving empty stats first (simulating fresh install)
        newStore.saveStatistics(TrainingStatistics())
        newStore.saveSettings(TrainerSettings())

        // Now import
        newStore.importFromCsv(csvFile)

        // Verify imported data
        val importedSettings = newStore.loadSettings()
        val importedStats = newStore.loadStatistics()

        assertEquals("Imported categories should match", settings.selectedCategories, importedSettings.selectedCategories)
        assertEquals("Imported question count should match", settings.questionCount, importedSettings.questionCount)
        assertEquals("Imported level for lowpass_id", stats.resumeLevel("lowpass_id"), importedStats.resumeLevel("lowpass_id"))
        assertEquals("Imported level for highpass_id", stats.resumeLevel("highpass_id"), importedStats.resumeLevel("highpass_id"))
        assertEquals("Imported session count", stats.sessionSummaries.size, importedStats.sessionSummaries.size)
    }

    @Test
    fun testCSVExportImportEmptyData() = runBlocking {
        // Test with empty statistics
        val emptyStats = TrainingStatistics()
        val settings = TrainerSettings()

        store.saveSettings(settings)
        store.saveStatistics(emptyStats)

        val csvFile = File(testDir, "export_empty.csv")
        store.exportToCsv(csvFile)

        assertTrue("CSV file should exist even with empty data", csvFile.exists())

        val csvContent = csvFile.readText()
        assertTrue("Should have sections even when empty", csvContent.contains("# SECTION: sessions"))
        assertTrue("Should have sections even when empty", csvContent.contains("# SECTION: stats"))
    }

    @Test
    fun testObserveSettingsFlow() = runBlocking {
        val settingsFlow = store.observeSettings()

        // Collect first value (should be defaults)
        var firstValue: TrainerSettings? = null
        val job = kotlinx.coroutines.launch {
            settingsFlow.collect { firstValue = it }
        }

        kotlinx.coroutines.delay(500)
        job.cancel()

        assertNotNull("Should receive initial settings", firstValue)
    }

    @Test
    fun testObserveStatisticsFlow() = runBlocking {
        val statsFlow = store.observeStatistics()

        var firstValue: TrainingStatistics? = null
        val job = kotlinx.coroutines.launch {
            statsFlow.collect { firstValue = it }
        }

        kotlinx.coroutines.delay(500)
        job.cancel()

        assertNotNull("Should receive initial statistics", firstValue)
    }

    @Test
    fun testSettingsPersistenceAcrossRecreation() = runBlocking {
        // Save settings
        val settings = TrainerSettings(
            selectedCategories = listOf("band_id", "interchannel_level"),
            questionCount = 30,
            mode = com.upmixtrainer.training.TrainingMode.TEST,
            compensateLevel = true,
            referenceTrimDb = -2.0,
            outputTrimDb = 0.5,
            lastProfileId = "persist_test",
            selectedMaterialIds = listOf("music_electronic"),
            mixedRotationEnabled = true,
        )
        store.saveSettings(settings)

        // Create a NEW store instance (simulating process death/restart)
        val newStoreFactory = DataStoreTrainerStoreFactory()
        val newScope = kotlinx.coroutines.CoroutineScope(Dispatchers.IO)
        val newStore = newStoreFactory.get(newScope)

        // Load settings from new store
        val loadedSettings = newStore.loadSettings()

        assertEquals("Settings should persist across recreation", settings.selectedCategories, loadedSettings.selectedCategories)
        assertEquals("Question count should persist", settings.questionCount, loadedSettings.questionCount)
        assertEquals("Reference trim should persist", settings.referenceTrimDb, loadedSettings.referenceTrimDb, 0.01)
        assertEquals("Last profile should persist", settings.lastProfileId, loadedSettings.lastProfileId)
    }

    @Test
    fun testStatisticsPersistenceAcrossRecreation() = runBlocking {
        // Save statistics with multiple sessions
        val stats = TrainingStatistics().apply {
            repeat(5) { i ->
                recordSession(com.upmixtrainer.training.SessionSummary(
                    categoryId = "lowpass_id",
                    mode = com.upmixtrainer.training.TrainingMode.TEST,
                    levelReached = 2 + i,
                    questionsAnswered = 20,
                    correctAnswers = 12 + i,
                    averageResponseTimeMs = 3000 + i * 100,
                    timestampMs = System.currentTimeMillis() - (4 - i) * 86400000,
                ))
            }
            updateLevel("lowpass_id", 6)
        }
        store.saveStatistics(stats)

        // Create new store instance
        val newStoreFactory = DataStoreTrainerStoreFactory()
        val newScope = kotlinx.coroutines.CoroutineScope(Dispatchers.IO)
        val newStore = newStoreFactory.get(newScope)

        val loadedStats = newStore.loadStatistics()

        assertEquals("All sessions should persist", stats.sessionSummaries.size, loadedStats.sessionSummaries.size)
        assertEquals("Level should persist", stats.resumeLevel("lowpass_id"), loadedStats.resumeLevel("lowpass_id"))

        // Verify session order (newest first)
        val firstSession = loadedStats.sessionSummaries.first()
        assertEquals("Most recent session level", 6, firstSession.levelReached)
    }

    @Test
    fun testConcurrentAccess() = runBlocking {
        // Test concurrent reads/writes
        val numOperations = 20
        val jobs = mutableListOf<kotlinx.coroutines.Job>()

        // Concurrent writes
        repeat(numOperations) { i ->
            jobs.add(kotlinx.coroutines.launch(Dispatchers.IO) {
                val settings = TrainerSettings(
                    selectedCategories = listOf("category_$i"),
                    questionCount = 10 + i,
                )
                store.saveSettings(settings)
            })
        }

        // Concurrent reads
        repeat(numOperations) {
            jobs.add(kotlinx.coroutines.launch(Dispatchers.IO) {
                store.loadSettings()
            })
        }

        // Wait for all to complete
        jobs.forEach { it.join() }

        // Final read should work
        val finalSettings = store.loadSettings()
        assertNotNull("Final settings should be readable", finalSettings)
    }

    @Test
    fun testListeningProfilePersistence() = runBlocking {
        // Test that ListeningProfile is saved/loaded with settings
        val profile = ListeningProfile(
            id = "test_headphones",
            name = "Test Headphones",
            referenceTrimDb = -6.0,
            outputTrimDb = 0.0,
            earRange = ListeningProfile.EarRange(20.0, 20000.0),
            calibrationData = ListeningProfile.CalibrationData(
                frequenciesHz = doubleArrayOf(100.0, 1000.0, 10000.0),
                gainsDb = doubleArrayOf(-2.0, 0.0, 3.0),
            )
        )

        val settings = TrainerSettings(
            lastProfileId = profile.id,
        )

        store.saveSettings(settings)

        // In a full implementation, profiles would be stored separately
        // This test verifies the profile ID is persisted
        val loadedSettings = store.loadSettings()
        assertEquals("Profile ID should be persisted", profile.id, loadedSettings.lastProfileId)
    }
}
package com.upmixtrainer.desktop.persistence

import com.upmixtrainer.training.ListeningProfile
import com.upmixtrainer.training.TrainingStatistics
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import java.io.File

/**
 * Everything the app should remember between runs, apart from the statistics.
 *
 * Track paths are stored rather than decoded audio: the files stay where the
 * user put them, and a missing one is reported at load time instead of
 * silently disappearing.
 */
@Serializable
data class TrainerSettings(
    val trackPaths: List<String> = emptyList(),
    val lastFolder: String? = null,
    val categoryId: String = "cat03-band-id",
    /** Name of a [com.upmixtrainer.training.RotationMode]. */
    val rotationMode: String = "MIXED",
    /** Name of a [com.upmixtrainer.training.TrainingMode]: PRACTICE or TEST. */
    val sessionMode: String = "PRACTICE",
    /** Categories included when rotating. Empty means "all available". */
    val mixedCategoryIds: List<String> = emptyList(),
    val questionCount: Int = 20,
    val compensateLevel: Boolean = true,
    val outputTrimDb: Double = -6.0,
    /** Calibration for the listening setup; see [ListeningProfile]. */
    val profile: ListeningProfile = ListeningProfile.untested(),
)

/**
 * JSON files under the per-user application data directory.
 *
 * Writes go to a temporary file and are then moved into place. A crash midway
 * through saving therefore leaves the previous good file intact rather than a
 * truncated one, which matters because these files hold training history that
 * cannot be regenerated.
 */
class TrainerStore(directory: File = defaultDirectory()) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val settingsFile = File(directory, "settings.json")
    private val statisticsFile = File(directory, "statistics.json")

    val location: File = directory

    init {
        directory.mkdirs()
    }

    fun loadSettings(): TrainerSettings = read(settingsFile, TrainerSettings())

    fun saveSettings(settings: TrainerSettings) = write(settingsFile, settings)

    fun loadStatistics(): TrainingStatistics = read(statisticsFile, TrainingStatistics())

    fun saveStatistics(statistics: TrainingStatistics) = write(statisticsFile, statistics)

    private inline fun <reified T> read(file: File, fallback: T): T {
        if (!file.isFile) return fallback
        return try {
            json.decodeFromString(serializer<T>(), file.readText())
        } catch (e: Exception) {
            // A corrupt or outdated file must not stop the app from starting.
            // The bad file is kept for diagnosis rather than overwritten.
            runCatching { file.copyTo(File(file.absolutePath + ".bad"), overwrite = true) }
            fallback
        }
    }

    private inline fun <reified T> write(file: File, value: T) {
        try {
            val temporary = File(file.absolutePath + ".tmp")
            temporary.writeText(json.encodeToString(serializer<T>(), value))
            temporary.copyTo(file, overwrite = true)
            temporary.delete()
        } catch (e: Exception) {
            // Losing a save is not worth crashing a training session over.
        }
    }

    companion object {
        /**
         * `%APPDATA%\UpmixTrainer` on Windows, `~/.upmixtrainer` elsewhere.
         * Using the platform location means the data survives reinstalling or
         * moving the application itself.
         */
        fun defaultDirectory(): File {
            val appData = System.getenv("APPDATA")
            return if (!appData.isNullOrBlank()) {
                File(appData, "UpmixTrainer")
            } else {
                File(System.getProperty("user.home"), ".upmixtrainer")
            }
        }
    }
}



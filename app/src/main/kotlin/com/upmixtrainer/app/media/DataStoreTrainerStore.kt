package com.upmixtrainer.app.media

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.getString
import androidx.datastore.preferences.core.longArray
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.preferencesKey
import androidx.datastore.preferences.rxjava3.RxPreferenceDataStoreBuilder
import androidx.datastore.preferences.rxjava3.RxPreferenceDataStoreBuilder.toDataStore
import com.google.common.util.concurrent.ListenableFuture
import com.upmixtrainer.training.CategoryStatistics
import com.upmixtrainer.training.ConfusionEntry
import com.upmixtrainer.training.LevelStatistics
import com.upmixtrainer.training.ListeningProfile
import com.upmixtrainer.training.RotationMode
import com.upmixtrainer.training.TrainerSettings
import com.upmixtrainer.training.TrainerStore
import com.upmixtrainer.training.TrainingMode
import com.upmixtrainer.training.TrainingStatistics
import io.reactivex.rxjava3.core.Completable
import io.reactivex.rxjava3.core.Single
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.await
import kotlinx.coroutines.tasks.await as taskAwait
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.serializer
import java.util.concurrent.Executors

/**
 * Android DataStore implementation of TrainerStore.
 * Uses PreferencesProtoDataStore for typed preferences (requires proto schema).
 * For simplicity, this uses Preferences DataStore with JSON strings.
 */
class DataStoreTrainerStore(
    private val context: Context,
    private val scope: CoroutineScope,
) : TrainerStore {

    companion object {
        private const val SETTINGS_KEY = "trainer_settings_json"
        private const val STATISTICS_KEY = "trainer_statistics_json"
    }

    private val dataStore = RxPreferenceDataStoreBuilder(context, "trainer_datastore").build()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    // Synchronous wrappers for UI thread access (use with caution)
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val ioDispatcher = ioExecutor.asCoroutineDispatcher()

    override fun loadSettings(): TrainerSettings {
        return scope.runBlocking {
            dataStore.data.firstOrNull()
                ?.getString(preferencesKey<String>(SETTINGS_KEY))
                ?.let { json.decodeFromString(serializer<TrainerSettings>(), it) }
                ?: TrainerSettings()
        }
    }

    override fun saveSettings(settings: TrainerSettings) {
        scope.launch(Dispatchers.IO) {
            val jsonString = json.encodeToString(serializer<TrainerSettings>(), settings)
            dataStore.edit { preferences ->
                preferences[preferencesKey<String>(SETTINGS_KEY)] = jsonString
            }.subscribeOn(ioDispatcher).await()
        }
    }

    override fun loadStatistics(): TrainingStatistics {
        return scope.runBlocking {
            dataStore.data.firstOrNull()
                ?.getString(preferencesKey<String>(STATISTICS_KEY))
                ?.let { json.decodeFromString(serializer<TrainingStatistics>(), it) }
                ?: TrainingStatistics()
        }
    }

    override fun saveStatistics(statistics: TrainingStatistics) {
        scope.launch(Dispatchers.IO) {
            val jsonString = json.encodeToString(serializer<TrainingStatistics>(), statistics)
            dataStore.edit { preferences ->
                preferences[preferencesKey<String>(STATISTICS_KEY)] = jsonString
            }.subscribeOn(ioDispatcher).await()
        }
    }

    override fun exportToCsv(): String {
        val statistics = loadStatistics()
        return CsvExporter.export(statistics)
    }

    override fun importFromCsv(csv: String) {
        val statistics = CsvExporter.importStatistics(csv)
        saveStatistics(statistics)
    }

    /**
     * Observes settings changes as a Flow.
     */
    fun observeSettings(): kotlinx.coroutines.flow.Flow<TrainerSettings> =
        dataStore.data.map { preferences ->
            preferences.getString(preferencesKey<String>(SETTINGS_KEY))
                ?.let { json.decodeFromString(serializer<TrainerSettings>(), it) }
                ?: TrainerSettings()
        }.distinctUntilChanged()

    /**
     * Observes statistics changes as a Flow.
     */
    fun observeStatistics(): kotlinx.coroutines.flow.Flow<TrainingStatistics> =
        dataStore.data.map { preferences ->
            preferences.getString(preferencesKey<String>(STATISTICS_KEY))
                ?.let { json.decodeFromString(serializer<TrainingStatistics>(), it) }
                ?: TrainingStatistics()
        }.distinctUntilChanged()

    fun shutdown() {
        ioExecutor.shutdown()
    }
}

/**
 * Factory for creating DataStoreTrainerStore with proper lifecycle.
 */
class DataStoreTrainerStoreFactory(private val context: Context) {
    private var instance: DataStoreTrainerStore? = null

    fun get(scope: CoroutineScope): DataStoreTrainerStore {
        return instance ?: DataStoreTrainerStore(context, scope).also { instance = it }
    }
}
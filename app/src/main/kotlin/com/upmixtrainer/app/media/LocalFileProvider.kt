package com.upmixtrainer.app.media

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.dsp.Loudness
import com.upmixtrainer.dsp.MaterialAnalysis
import com.upmixtrainer.language.Words
import com.upmixtrainer.language.tr
import com.upmixtrainer.media.MaterialCapability
import com.upmixtrainer.media.MaterialDifficulty
import com.upmixtrainer.media.MaterialKind
import com.upmixtrainer.media.MaterialMetadata
import com.upmixtrainer.media.MaterialProvider
import com.upmixtrainer.media.MaterialReference
import com.upmixtrainer.media.ProgramMaterial
import com.upmixtrainer.media.UnsupportedMaterialException
import com.upmixtrainer.training.AppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Audio the user picked from the device with the system document picker.
 *
 * This is the only provider that can offer arbitrary music for full A/B
 * training, because it is the only one that yields PCM.
 */
class LocalFileProvider(
    private val context: Context,
    private val decoder: AudioFileDecoder = AudioFileDecoder(context),
    private val store: ImportedTrackStore = ImportedTrackStore(context),
) : MaterialProvider {

    override val id: String = PROVIDER_ID
    override val displayName: Words = Words("Files on this device", "Dateien auf diesem Gerät")
    override val capability: MaterialCapability = MaterialCapability.FULL_DSP

    override suspend fun list(query: String?): List<MaterialReference> =
        store.all().filter { query.isNullOrBlank() || it.title.contains(query, ignoreCase = true) }

    /**
     * Registers a picked document. The caller must already have taken a
     * persistable URI permission, or the track will not survive a restart.
     */
    fun register(uri: Uri): MaterialReference {
        val title = displayNameOf(uri) ?: uri.lastPathSegment ?: tr("My song", "Mein Lied")
        val reference = MaterialReference(
            providerId = id,
            externalId = uri.toString(),
            title = title,
        )
        store.add(reference)
        return reference
    }

    fun forget(reference: MaterialReference) = store.remove(reference)

    override suspend fun load(reference: MaterialReference, targetSampleRate: Int): ProgramMaterial =
        withContext(Dispatchers.IO) {
            require(reference.providerId == id) { "Not a local file: ${reference.externalId}" }
            val uri = Uri.parse(reference.externalId)

            val decoded = try {
                decoder.decode(uri)
            } catch (e: UnsupportedAudioFileException) {
                throw UnsupportedMaterialException.unreadable(reference, e)
            } catch (e: SecurityException) {
                throw UnsupportedMaterialException(
                    Words(
                        "The app may no longer open \"${reference.title}\". Add the song again.",
                        "Die App darf „${reference.title}“ nicht mehr öffnen. Füg das Lied noch einmal hinzu.",
                    ),
                    e,
                )
            }

            // Normalising every source to the same loudness is what makes
            // switching between tracks safe for the listener's ears and fair
            // for the exercise (FR-19).
            Loudness.normaliseInPlace(decoded.samples)

            ProgramMaterial(
                metadata = MaterialMetadata(
                    id = reference.externalId,
                    title = Words.same(reference.title),
                    source = displayName.en,
                    licence = AppInfo.OWN_FILE_LICENCE,
                    kind = MaterialKind.USER_IMPORT,
                    difficulty = MaterialDifficulty.HARD,
                    durationMs = decoded.samples.size / 2 * 1000L / decoded.sampleRate,
                    sampleRate = decoded.sampleRate,
                    channelCount = decoded.sourceChannelCount,
                ),
                loop = LoopBuffer(decoded.samples, decoded.sampleRate),
                analysis = MaterialAnalysis.analyse(decoded.samples, decoded.sampleRate),
            )
        }

    private fun displayNameOf(uri: Uri): String? =
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
            }
        }.getOrNull()

    companion object {
        const val PROVIDER_ID = "local"

        /** Media types offered to the system picker (FR-18). */
        val SUPPORTED_MIME_TYPES = arrayOf(
            "audio/wav",
            "audio/x-wav",
            "audio/flac",
            "audio/mpeg",
            "audio/mp4",
            "audio/aac",
            "audio/ogg",
        )
    }
}

/** Remembers imported tracks across restarts. */
class ImportedTrackStore(context: Context) {

    private val preferences =
        context.getSharedPreferences("imported_tracks", Context.MODE_PRIVATE)

    fun all(): List<MaterialReference> =
        preferences.all.entries
            .mapNotNull { (uri, title) ->
                (title as? String)?.let {
                    MaterialReference(LocalFileProvider.PROVIDER_ID, uri, it)
                }
            }
            .sortedBy { it.title.lowercase() }

    fun add(reference: MaterialReference) {
        preferences.edit().putString(reference.externalId, reference.title).apply()
    }

    fun remove(reference: MaterialReference) {
        preferences.edit().remove(reference.externalId).apply()
    }
}


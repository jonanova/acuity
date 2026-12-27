package com.upmixtrainer.desktop.media

import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.dsp.Loudness
import com.upmixtrainer.dsp.MaterialAnalysis
import com.upmixtrainer.language.Words
import com.upmixtrainer.media.MaterialCapability
import com.upmixtrainer.media.MaterialDifficulty
import com.upmixtrainer.media.MaterialKind
import com.upmixtrainer.media.MaterialMetadata
import com.upmixtrainer.media.MaterialProvider
import com.upmixtrainer.media.MaterialReference
import com.upmixtrainer.media.ProgramMaterial
import com.upmixtrainer.media.UnsupportedMaterialException
import com.upmixtrainer.training.AppInfo
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.UnsupportedAudioFileException
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Audio files on the local disk, decoded with `javax.sound.sampled`.
 *
 * WAV and AIFF are handled by the JDK itself. MP3, OGG and FLAC work through
 * service providers on the classpath; if one is missing, [load] explains which
 * format failed rather than throwing a bare exception.
 */
class DesktopFileProvider(
    private val maxSeconds: Int = DEFAULT_MAX_SECONDS,
) : MaterialProvider {

    override val id: String = PROVIDER_ID
    override val displayName: Words = Words("Audio files", "Tondateien")
    override val capability: MaterialCapability = MaterialCapability.FULL_DSP

    private val tracks = LinkedHashMap<String, MaterialReference>()

    override suspend fun list(query: String?): List<MaterialReference> =
        tracks.values.filter { query.isNullOrBlank() || it.title.contains(query, ignoreCase = true) }

    /**
     * Adds every supported audio file in [folder] to the pool.
     *
     * @return the references added, sorted by name.
     */
    fun addFolder(folder: File): List<MaterialReference> {
        val found = folder.listFiles()
            ?.filter { it.isFile && it.extension.lowercase() in SUPPORTED_EXTENSIONS }
            ?.sortedBy { it.name.lowercase() }
            .orEmpty()
        return found.map(::add)
    }

    fun add(file: File): MaterialReference {
        val reference = MaterialReference(
            providerId = id,
            externalId = file.absolutePath,
            title = file.nameWithoutExtension,
        )
        tracks[reference.externalId] = reference
        return reference
    }

    fun remove(reference: MaterialReference) {
        tracks.remove(reference.externalId)
    }

    fun clear() = tracks.clear()

    override suspend fun load(reference: MaterialReference, targetSampleRate: Int): ProgramMaterial =
        withContext(Dispatchers.IO) {
            val file = File(reference.externalId)
            if (!file.isFile) {
                throw UnsupportedMaterialException(
                    Words(
                        "\"${reference.title}\" is no longer where it was.",
                        "„${reference.title}“ ist nicht mehr dort, wo es war.",
                    ),
                )
            }

            val decoded = decode(file)
            // Every track is brought to the same loudness so that switching
            // between them mid-session is neither a shock nor an unfair cue.
            Loudness.normaliseInPlace(decoded.samples)

            ProgramMaterial(
                metadata = MaterialMetadata(
                    id = reference.externalId,
                    title = Words.same(reference.title),
                    source = file.parent ?: displayName.en,
                    licence = AppInfo.OWN_FILE_LICENCE,
                    kind = MaterialKind.USER_IMPORT,
                    difficulty = MaterialDifficulty.HARD,
                    durationMs = decoded.frames * 1000L / decoded.sampleRate,
                    sampleRate = decoded.sampleRate,
                    channelCount = decoded.sourceChannels,
                ),
                loop = LoopBuffer(decoded.samples, decoded.sampleRate),
                // Ranking passages once here keeps the cost off the path
                // between questions, where it would be an audible gap.
                analysis = MaterialAnalysis.analyse(decoded.samples, decoded.sampleRate),
            )
        }

    private class Decoded(
        val samples: FloatArray,
        val sampleRate: Int,
        val sourceChannels: Int,
    ) {
        val frames: Int get() = samples.size / 2
    }

    private fun decode(file: File): Decoded {
        val encodedStream = try {
            AudioSystem.getAudioInputStream(file)
        } catch (e: UnsupportedAudioFileException) {
            throw UnsupportedMaterialException(
                Words(
                    "\"${file.name}\" cannot be read. The app plays WAV, AIFF, MP3, OGG and FLAC.",
                    "„${file.name}“ lässt sich nicht lesen. Die App spielt WAV, AIFF, MP3, OGG und FLAC.",
                ),
                e,
            )
        }

        encodedStream.use { source ->
            val sourceFormat = source.format
            val sourceChannels = sourceFormat.channels

            // Decode to signed 16-bit PCM at the file's own sample rate. We do
            // not resample: the render core follows the material, so the file
            // is heard as authored.
            val targetFormat = AudioFormat(
                AudioFormat.Encoding.PCM_SIGNED,
                if (sourceFormat.sampleRate > 0) sourceFormat.sampleRate else DEFAULT_SAMPLE_RATE,
                16,
                sourceChannels.coerceAtLeast(1),
                2 * sourceChannels.coerceAtLeast(1),
                if (sourceFormat.sampleRate > 0) sourceFormat.sampleRate else DEFAULT_SAMPLE_RATE,
                false,
            )

            val pcmStream = try {
                AudioSystem.getAudioInputStream(targetFormat, source)
            } catch (e: IllegalArgumentException) {
                throw UnsupportedMaterialException(
                    Words("\"${file.name}\" could not be decoded.", "„${file.name}“ konnte nicht entschlüsselt werden."),
                    e,
                )
            }

            pcmStream.use { pcm ->
                val sampleRate = pcm.format.sampleRate.toInt()
                val channels = pcm.format.channels
                val maxFrames = sampleRate * maxSeconds

                val frameBytes = channels * 2
                val bytes = readUpTo(maxFrames * frameBytes, pcm)
                val frames = bytes.size / frameBytes
                if (frames == 0) {
                    throw UnsupportedMaterialException(
                        Words("There is no sound in \"${file.name}\".", "In „${file.name}“ ist kein Ton."),
                    )
                }

                return Decoded(toStereoFloat(bytes, frames, channels), sampleRate, sourceChannels)
            }
        }
    }

    /**
     * Converts interleaved little-endian 16-bit PCM to stereo float.
     *
     * Mono is duplicated to both channels so it sits centred rather than hard
     * left. Anything wider keeps the first two channels; correct multichannel
     * mapping belongs to the surround categories and is not guessed at here.
     */
    private fun toStereoFloat(bytes: ByteArray, frames: Int, channels: Int): FloatArray {
        val out = FloatArray(frames * 2)
        val frameBytes = channels * 2

        for (frame in 0 until frames) {
            val base = frame * frameBytes
            val left = sampleAt(bytes, base)
            val right = if (channels >= 2) sampleAt(bytes, base + 2) else left
            out[frame * 2] = left
            out[frame * 2 + 1] = right
        }
        return out
    }

    private fun sampleAt(bytes: ByteArray, index: Int): Float {
        val low = bytes[index].toInt() and 0xFF
        val high = bytes[index + 1].toInt()
        return ((high shl 8) or low).toShort() / 32_768f
    }

    companion object {
        const val PROVIDER_ID = "desktop-files"
        const val DEFAULT_MAX_SECONDS = 60
        private const val DEFAULT_SAMPLE_RATE = 48_000f

        val SUPPORTED_EXTENSIONS = setOf("wav", "aiff", "aif", "au", "mp3", "ogg", "flac")
    }
}

private const val CHUNK_BYTES = 16 * 1024

/** Far more than the few empty reads a decoder needs to collect its next block. */
private const val MAX_EMPTY_READS = 1_000

/**
 * Reads [stream] to its end, but no more than [maxBytes].
 *
 * Only a negative count is the end. The Vorbis decoder returns 0 while it
 * collects its next block, which includes its very first reads. The limit on
 * those keeps a broken decoder from hanging the app.
 */
internal fun readUpTo(maxBytes: Int, stream: InputStream): ByteArray {
    val raw = ByteArrayOutputStream()
    val chunk = ByteArray(CHUNK_BYTES)
    var emptyReads = 0
    while (raw.size() < maxBytes && emptyReads < MAX_EMPTY_READS) {
        val read = stream.read(chunk, 0, min(chunk.size, maxBytes - raw.size()))
        if (read < 0) break
        if (read == 0) emptyReads += 1 else emptyReads = 0
        raw.write(chunk, 0, read)
    }
    return raw.toByteArray()
}


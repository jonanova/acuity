package com.upmixtrainer.media

import com.upmixtrainer.language.Words
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A stand-in for Spotify or YouTube Music: it can list, but never decode. */
private class FakeBrowseOnlyProvider(
    override val id: String = "fake-stream",
    override val displayName: Words = Words.same("Fake Streaming"),
) : MaterialProvider {

    override val capability: MaterialCapability = MaterialCapability.BROWSE_ONLY

    override suspend fun list(query: String?): List<MaterialReference> = listOf(
        MaterialReference(id, "track-1", "A track you cannot process"),
    )

    override suspend fun load(reference: MaterialReference, targetSampleRate: Int): ProgramMaterial =
        throw UnsupportedMaterialException(Words.same("No audio access."))
}

class MaterialCatalogTest {

    private val builtIn = BuiltInSignalProvider()
    private val streaming = FakeBrowseOnlyProvider()
    private val catalog = MaterialCatalog(listOf(builtIn, streaming))

    @Test
    fun `only full dsp providers are trainable`() {
        assertEquals(listOf(builtIn), catalog.trainableProviders)
    }

    @Test
    fun `built in signals can be trained on`() {
        val reference = BuiltInSignalProvider.SIGNALS.first()
        assertTrue(catalog.canTrainOn(reference))
        assertNull(catalog.trainingBlockedReason(reference))
    }

    @Test
    fun `streaming tracks are blocked with an explanation the user can act on`() = runBlocking {
        val reference = streaming.list().first()
        assertFalse(catalog.canTrainOn(reference))

        val reason = catalog.trainingBlockedReason(reference)
        assertNotNull(reason)
        assertTrue(
            "the reason should name the service: $reason",
            reason!!.en.contains("Fake Streaming") && reason.de.contains("Fake Streaming"),
        )
        assertTrue(
            "the reason should tell the user what to do instead: $reason",
            reason!!.en.contains("a copy of the song that you own") && reason.de.contains("die dir gehört"),
        )
    }

    @Test
    fun `an unknown provider does not crash the catalogue`() {
        val orphan = MaterialReference("gone", "x", "Orphaned track")
        assertFalse(catalog.canTrainOn(orphan))
        assertNotNull(catalog.trainingBlockedReason(orphan))
    }

    @Test
    fun `asking a browse only provider for audio fails with a user facing message`() {
        val result = runCatching {
            runBlocking { streaming.load(streaming.list().first(), 48_000) }
        }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is UnsupportedMaterialException)
    }

    @Test
    fun `resolving an unknown provider id is an error, not a silent null`() {
        assertTrue(runCatching { catalog.provider("nope") }.isFailure)
    }
}

class BuiltInSignalProviderTest {

    private val provider = BuiltInSignalProvider()

    @Test
    fun `lists the whole built in library`() = runBlocking {
        assertEquals(BuiltInSignalProvider.SIGNALS.size, provider.list().size)
        assertTrue("the library should cover several material types", provider.list().size >= 5)
    }

    @Test
    fun `filters its list by query`() = runBlocking {
        assertEquals(1, provider.list("psalm").size)
        assertEquals(1, provider.list("guitar").size)
        assertEquals(0, provider.list("harpsichord").size)
    }

    @Test
    fun `rejects signals it does not know`() {
        val result = runCatching {
            runBlocking {
                provider.load(
                    MaterialReference(BuiltInSignalProvider.PROVIDER_ID, "sine", "Sine"),
                    48_000,
                )
            }
        }
        assertTrue(result.exceptionOrNull() is UnsupportedMaterialException)
    }

    @Test
    fun `every built in signal records a licence`() = runBlocking {
        for (reference in provider.list()) {
            val material = provider.load(reference, 48_000)
            assertTrue(
                "${reference.title} has no licence recorded",
                material.metadata.licence.isNotBlank(),
            )
        }
    }
}


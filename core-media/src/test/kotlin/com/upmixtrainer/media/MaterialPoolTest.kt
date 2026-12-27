package com.upmixtrainer.media

import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.language.Words
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MaterialPoolTest {

    private fun references(count: Int) = (1..count).map {
        MaterialReference("p", "track-$it", "Track $it")
    }

    @Test
    fun `never repeats a track immediately when the pool has several`() {
        val pool = MaterialPool(references(5), Random(99))
        var previous = pool.next()
        repeat(500) {
            val next = pool.next()
            assertNotEquals("the same track was played twice in a row", previous, next)
            previous = next
        }
    }

    @Test
    fun `a single track pool keeps returning that track`() {
        val pool = MaterialPool(references(1), Random(1))
        repeat(10) {
            assertEquals("track-1", pool.next().externalId)
        }
    }

    @Test
    fun `every track is drawn over a long session`() {
        val pool = MaterialPool(references(8), Random(7))
        val seen = mutableSetOf<String>()
        repeat(400) { seen += pool.next().externalId }
        assertEquals(8, seen.size)
    }

    @Test
    fun `selection is close to uniform`() {
        val size = 6
        val pool = MaterialPool(references(size), Random(2024))
        val draws = 60_000
        val counts = mutableMapOf<String, Int>()
        repeat(draws) { counts.merge(pool.next().externalId, 1, Int::plus) }

        val expected = draws.toDouble() / size
        for ((id, count) in counts) {
            val deviation = kotlin.math.abs(count - expected) / expected
            assertTrue("$id was drawn $count times, expected about $expected", deviation < 0.1)
        }
    }

    @Test
    fun `only accepted tracks are drawn, evenly and without an immediate repeat`() {
        val accepted = setOf("track-1", "track-3", "track-6")
        val pool = MaterialPool(references(6), Random(2026))
        val draws = 30_000
        val counts = mutableMapOf<String, Int>()
        var previous: String? = null
        repeat(draws) {
            val id = pool.next { it.externalId in accepted }.externalId
            assertNotEquals("the same track was played twice in a row", previous, id)
            counts.merge(id, 1, Int::plus)
            previous = id
        }
        assertEquals(accepted, counts.keys)
        for ((id, count) in counts) assertEquals(id, draws / 3.0, count.toDouble(), draws * 0.03)
    }

    @Test
    fun `an accepted track is as likely as any other after one that is not accepted`() {
        val accepted = setOf("track-1", "track-2", "track-3")
        val pool = MaterialPool(references(6), Random(11))
        val rounds = 30_000
        val counts = mutableMapOf<String, Int>()
        repeat(rounds) {
            pool.next { it.externalId == "track-6" }
            counts.merge(pool.next { it.externalId in accepted }.externalId, 1, Int::plus)
        }
        assertEquals(accepted, counts.keys)
        for ((id, count) in counts) assertEquals(id, rounds / 3.0, count.toDouble(), rounds * 0.03)
    }

    @Test
    fun `a single accepted track is drawn every time`() {
        val pool = MaterialPool(references(4), Random(3))
        repeat(10) { assertEquals("track-2", pool.next { it.externalId == "track-2" }.externalId) }
        assertEquals("track-2", pool.current?.externalId)
    }

    @Test
    fun `a pool without an accepted track is used as a whole`() {
        val restricted = MaterialPool(references(5), Random(8))
        val open = MaterialPool(references(5), Random(8))
        repeat(200) { assertEquals(open.next(), restricted.next { false }) }
    }

    @Test
    fun `duplicate files are collapsed`() {
        val duplicated = references(3) + references(3)
        assertEquals(3, MaterialPool(duplicated).size)
    }

    @Test
    fun `an empty pool is rejected`() {
        assertTrue(runCatching { MaterialPool(emptyList()) }.isFailure)
    }

    @Test
    fun `current tracks the most recent draw`() {
        val pool = MaterialPool(references(4), Random(5))
        assertNull(pool.current)
        val drawn = pool.next()
        assertEquals(drawn, pool.current)
        pool.reset()
        assertNull(pool.current)
    }

    @Test
    fun `recommended pool size matches the brief`() {
        assertEquals(5, MaterialPool.MIN_RECOMMENDED)
        assertEquals(10, MaterialPool.MAX_RECOMMENDED)
    }
}

class ProgramMaterialCacheTest {

    private fun material(id: String) = ProgramMaterial(
        metadata = MaterialMetadata(
            id = id,
            title = Words.same(id),
            source = "test",
            licence = "test",
            kind = MaterialKind.USER_IMPORT,
            difficulty = MaterialDifficulty.MEDIUM,
            durationMs = 1000,
            sampleRate = 48_000,
            channelCount = 2,
        ),
        loop = LoopBuffer(FloatArray(2048), 48_000),
    )

    private fun reference(id: String) = MaterialReference("p", id, id)

    @Test
    fun `decoded material is reused rather than decoded again`() = runBlocking {
        val cache = ProgramMaterialCache()
        var decodes = 0
        val loader: suspend (MaterialReference) -> ProgramMaterial = {
            decodes += 1
            material(it.externalId)
        }

        val first = cache.getOrLoad(reference("a"), loader)
        val second = cache.getOrLoad(reference("a"), loader)

        assertEquals("the second request should have been served from cache", 1, decodes)
        assertSame(first, second)
    }

    @Test
    fun `the cache is bounded so decoded audio cannot grow without limit`() = runBlocking {
        val cache = ProgramMaterialCache(maxEntries = 3)
        for (id in listOf("a", "b", "c", "d")) {
            cache.getOrLoad(reference(id)) { material(id) }
        }
        assertEquals(3, cache.size)
        assertNull("the oldest entry should have been evicted", cache.get(reference("a")))
        assertTrue(cache.get(reference("d")) != null)
    }

    @Test
    fun `re-requesting an entry keeps it from being evicted`() = runBlocking {
        val cache = ProgramMaterialCache(maxEntries = 2)
        cache.getOrLoad(reference("a")) { material("a") }
        cache.getOrLoad(reference("b")) { material("b") }
        cache.getOrLoad(reference("a")) { material("a") }
        cache.getOrLoad(reference("c")) { material("c") }

        assertTrue("the recently used entry should survive", cache.get(reference("a")) != null)
        assertNull(cache.get(reference("b")))
    }
}

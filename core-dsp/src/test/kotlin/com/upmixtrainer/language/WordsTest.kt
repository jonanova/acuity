package com.upmixtrainer.language

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class WordsTest {

    @Test
    fun `figures are written the way each language writes them`() {
        assertEquals(Words("0.5 dB, 1.05:1", "0,5 dB, 1,05:1"), Words.figure("0.5 dB, 1.05:1"))
        for (whole in 0..100) assertEquals(Words.same("$whole %"), Words.percent(whole / 100.0))
        assertEquals("not yet all", "99 %", Words.percent(0.999).en)
    }

    @Test
    fun `a computer in any other language gets English`() {
        assertEquals(Language.GERMAN, Language.ofComputer(Locale("de", "AT")))
        assertEquals(Language.ENGLISH, Language.ofComputer(Locale.UK))
        assertEquals(Language.ENGLISH, Language.ofComputer(Locale.FRENCH))
    }
}

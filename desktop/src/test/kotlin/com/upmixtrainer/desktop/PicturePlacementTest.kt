package com.upmixtrainer.desktop

import org.jetbrains.skiko.SkiaLayer
import org.junit.Assert.assertEquals
import org.junit.Test
import java.awt.event.ComponentEvent
import javax.swing.JPanel

/**
 * Only that the picture is placed again. That it then sits where the mouse
 * expects it takes a real window on a Mac.
 */
class PicturePlacementTest {

    private class CountingLayer : SkiaLayer() {
        var placed = 0
        override fun doLayout() {
            placed++
        }
    }

    @Test
    fun `the picture is placed again after every resize of the window`() {
        val layer = CountingLayer()
        val window = JPanel().apply { add(JPanel().apply { add(layer) }) }
        keepPictureInPlace(window)
        layer.placed = 0

        repeat(2) { window.dispatchEvent(ComponentEvent(window, ComponentEvent.COMPONENT_RESIZED)) }

        assertEquals(2, layer.placed)
    }
}

package com.upmixtrainer.desktop

import org.jetbrains.skiko.SkiaLayer
import java.awt.Component
import java.awt.Container
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent

/**
 * Keeps the buttons where they are seen, on a Mac.
 *
 * Skiko places the picture as soon as Swing knows the new size of the window.
 * macOS resizes the window a moment later, and when it does it stretches the
 * picture by the difference once more. About every second session then showed
 * everything 146 points too high, while the mouse still hit the right places:
 * a click on the "A" that was seen went into the empty space above the real one.
 *
 * A window reports COMPONENT_RESIZED only after the system has resized it, so
 * that is the moment to place the picture again.
 */
fun keepPictureInPlace(window: Component) {
    window.addComponentListener(object : ComponentAdapter() {
        override fun componentResized(event: ComponentEvent) = placePicture(window)
    })
}

private fun placePicture(component: Component) {
    if (component is SkiaLayer) component.doLayout()
    else if (component is Container) component.components.forEach(::placePicture)
}

package com.upmixtrainer.desktop

import com.upmixtrainer.training.AppLogo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Color
import java.awt.RenderingHints
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Every icon file shows [AppLogo], the logo that the screens draw.
 *
 * After changing the logo, write the files anew on a Mac:
 * `ACUITY_WRITE_ICONS=1 gradle :desktop:test --rerun --tests '*IconFilesTest'`
 */
class IconFilesTest {
    private val folder = File("src/main/resources/icons")
    private val android = File("../app/src/main/res/drawable")

    init {
        if (System.getenv("ACUITY_WRITE_ICONS") != null) write()
    }

    @Test
    fun `the window and Windows show the logo`() {
        for (size in WINDOW_SIZES) assertShowsLogo("icon-$size.png", ImageIO.read(File(folder, "icon-$size.png")), size, size)
        val inIco = icoPictures()
        assertEquals(WINDOW_SIZES, inIco.map { it.width })
        for (picture in inIco) assertShowsLogo("Acuity.ico, ${picture.width}", picture, picture.width, picture.width)
    }

    @Test
    fun `the Mac shows the logo`() {
        val pictures = icnsPictures()
        assertTrue("${pictures.map { it.width }}", pictures.map { it.width }.containsAll(listOf(32, 64, 128, 256, 512, 1024)))
        for (picture in pictures) assertShowsLogo("Acuity.icns, ${picture.width}", picture, picture.width, macTile(picture.width))
    }

    @Test
    fun `Android shows the logo`() {
        assertEquals(androidForeground(), File(android, "ic_launcher_foreground.xml").readText().replace("\r\n", "\n"))
        assertEquals(androidBackground(), File(android, "ic_launcher_background.xml").readText().replace("\r\n", "\n"))
    }

    private fun assertShowsLogo(name: String, found: BufferedImage, size: Int, tile: Int) {
        val wanted = draw(size, tile)
        assertEquals(name, size, found.width)
        val wrong = (0 until size * size).count { i ->
            val (a, b) = found.getRGB(i % size, i / size) to wanted.getRGB(i % size, i / size)
            // The colour of a pixel nobody sees does not count.
            (a ushr 24 > 8 || b ushr 24 > 8) && (0..24 step 8).any { abs((a ushr it and 255) - (b ushr it and 255)) > 8 }
        }
        assertEquals("$name: pixels that differ from the logo", 0, wrong)
    }

    private fun write() {
        for (size in WINDOW_SIZES) File(folder, "icon-$size.png").writeBytes(png(draw(size, size)))
        val pictures = WINDOW_SIZES.map { png(draw(it, it)) }
        val ico = ByteBuffer.allocate(6 + 16 * pictures.size + pictures.sumOf { it.size }).order(ByteOrder.LITTLE_ENDIAN)
        ico.putShort(0).putShort(1).putShort(pictures.size.toShort())
        var offset = 6 + 16 * pictures.size
        for ((size, picture) in WINDOW_SIZES.zip(pictures)) {
            // A side of 0 stands for 256.
            ico.put(size.toByte()).put(size.toByte()).put(0).put(0).putShort(1).putShort(32).putInt(picture.size).putInt(offset)
            offset += picture.size
        }
        pictures.forEach(ico::put)
        File(folder, "Acuity.ico").writeBytes(ico.array())

        val set = Files.createTempDirectory("acuity").resolve("Acuity.iconset").toFile().apply { mkdirs() }
        for (size in listOf(16, 32, 128, 256, 512)) for ((scale, suffix) in listOf(1 to "", 2 to "@2x")) {
            File(set, "icon_${size}x$size$suffix.png").writeBytes(png(draw(size * scale, macTile(size * scale))))
        }
        val made = ProcessBuilder("iconutil", "-c", "icns", set.path, "-o", File(folder, "Acuity.icns").path).inheritIO().start().waitFor()
        check(made == 0) { "iconutil failed with $made" }
        set.parentFile.deleteRecursively()

        File(android, "ic_launcher_foreground.xml").writeText(androidForeground())
        File(android, "ic_launcher_background.xml").writeText(androidBackground())
    }

    /** On a Mac the square leaves a margin, as Apple's template asks. */
    private fun macTile(size: Int) = when (size) {
        16 -> 14
        32 -> 28
        else -> (size * 824 / 1024.0 / 2).roundToInt() * 2
    }

    private fun draw(size: Int, tile: Int) = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB).also { image ->
        val g = image.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        val margin = (size - tile) / 2
        g.color = Color(AppLogo.TILE_COLOUR.toInt())
        val corner = 2 * AppLogo.CORNER * tile
        g.fill(RoundRectangle2D.Double(margin.toDouble(), margin.toDouble(), tile.toDouble(), tile.toDouble(), corner, corner))
        for (step in AppLogo.steps(tile)) {
            g.color = Color(step.colour.toInt())
            g.fillRect(margin + step.x, margin + step.y, step.width, step.height)
        }
        g.dispose()
    }

    private fun png(image: BufferedImage) = ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray()

    private fun icoPictures(): List<BufferedImage> {
        val bytes = ByteBuffer.wrap(File(folder, "Acuity.ico").readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        return (0 until bytes.getShort(4)).map { i ->
            val size = bytes.getInt(6 + 16 * i + 8)
            ImageIO.read(ByteArrayInputStream(bytes.array(), bytes.getInt(6 + 16 * i + 12), size))
        }
    }

    /** All but the two smallest, which `iconutil` keeps in a format of its own. */
    private fun icnsPictures(): List<BufferedImage> = buildList {
        val file = DataInputStream(File(folder, "Acuity.icns").inputStream().buffered())
        file.use {
            it.skipBytes(4)
            var left = it.readInt() - 8
            while (left > 0) {
                it.skipBytes(4)
                val length = it.readInt()
                ImageIO.read(ByteArrayInputStream(it.readNBytes(length - 8)))?.let(::add)
                left -= length
            }
        }
    }

    /** A launcher shows the middle 72 of 108 dp, in a shape of its choice. */
    private fun androidForeground() = AppLogo.steps(ANDROID_TILE).groupBy { it.colour }.entries.joinToString("\n", ANDROID_HEAD, "\n</vector>\n") { (colour, steps) ->
        val margin = (ANDROID_SIZE - ANDROID_TILE) / 2
        val path = steps.joinToString(" ") { "M${margin + it.x},${margin + it.y} h${it.width} v${it.height} h-${it.width} z" }
        "    <path android:fillColor=\"${hex(colour)}\" android:pathData=\"$path\" />"
    }

    private fun androidBackground() =
        "$ANDROID_HEAD    <path android:fillColor=\"${hex(AppLogo.TILE_COLOUR)}\" android:pathData=\"M0,0 h$ANDROID_SIZE v$ANDROID_SIZE h-$ANDROID_SIZE z\" />\n</vector>\n"

    private fun hex(colour: Long) = "#%06X".format(colour and 0xFFFFFF)

    private companion object {
        val WINDOW_SIZES = listOf(16, 24, 32, 48, 64, 128, 256)
        const val ANDROID_SIZE = 108
        const val ANDROID_TILE = 72
        const val ANDROID_HEAD = """<?xml version="1.0" encoding="utf-8"?>
<!-- Written by IconFilesTest in desktop, from AppLogo. Change the logo there. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
"""
    }
}

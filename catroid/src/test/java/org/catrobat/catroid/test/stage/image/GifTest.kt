/*
 * Catroid: An on-device visual programming system for Android devices
 * Copyright (C) 2010-2026 The Catrobat Team
 * (<http://developer.catrobat.org/credits>)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * An additional term exception under section 7 of the GNU Affero
 * General Public License, version 3, is available at
 * http://developer.catrobat.org/license_additional_term
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package org.catrobat.catroid.test.stage.image

import android.graphics.Bitmap
import android.graphics.Color
import org.catrobat.catroid.stage.image.GifFrames
import org.catrobat.catroid.stage.image.GifPlayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.nio.ByteBuffer
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GifTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val direct = Executor { it.run() }

    private fun gif(width: Int, height: Int, colors: List<Int>, repeats: Int? = 0) =
        GifFrames.open(TestGif.write(folder.newFile(), width, height, colors, repeats = repeats))!!

    private fun GifFrames.newBuffer() = ByteBuffer.allocateDirect(byteCount)

    private fun GifFrames.play(executor: Executor = direct): GifPlayer {
        val first = newBuffer()
        assertTrue(decode(0, first))
        return GifPlayer(this, first, executor)
    }

    /** The red, green, blue and opacity of the first pixel, as the stage uses them. */
    private fun ByteBuffer.color() = List(4) { get(it).toInt() and 0xFF }

    @Test
    fun `the content tells a gif, not the name`() {
        assertTrue(GifFrames.isGif(TestGif.write(folder.newFile("picture.jpg"), 2, 2, listOf(1))))
        assertFalse(GifFrames.isGif(folder.newFile("empty.gif")))
        assertFalse(GifFrames.isGif(folder.newFile("other.gif").apply { writeText("not a picture") }))
        assertNull(GifFrames.open(folder.root.resolve("missing.gif")))
    }

    @Test
    fun `a damaged gif has no pictures`() {
        assertNull(GifFrames.open(folder.newFile().apply { writeText("GIF89a") }))
    }

    @Test
    fun `all pictures have their colors`() {
        val frames = gif(3, 2, listOf(1, 2, 3, 0))
        val buffer = frames.newBuffer()

        assertEquals(listOf(3, 2, 4), listOf(frames.width, frames.height, frames.count))
        val colors = List(4) {
            assertTrue(frames.decode(it, buffer))
            buffer.color()
        }
        assertEquals(red, colors[0])
        assertEquals(green, colors[1])
        assertEquals(blue, colors[2])
        assertEquals(0, colors[3][3])

        assertTrue(frames.decode(1, buffer))
        assertEquals(green, buffer.color())
    }

    @Test
    fun `it plays in time and starts again`() {
        val player = gif(2, 2, listOf(1, 2, 3)).play()

        assertNull(player.pixelsAt(0))
        assertNull(player.pixelsAt(99))
        assertEquals(green, player.pixelsAt(100)!!.color())
        assertNull(player.pixelsAt(150))
        assertEquals(blue, player.pixelsAt(200)!!.color())
        assertEquals(red, player.pixelsAt(300)!!.color())
        assertEquals(green, player.pixelsAt(400)!!.color())
    }

    @Test
    fun `a slow stage skips pictures instead of playing slower`() {
        val player = gif(2, 2, listOf(1, 2, 3, 1, 2, 3)).play()
        (0L..500L step 100).forEach { player.pixelsAt(it) }
        assertEquals(5, player.currentIndex)

        player.pixelsAt(740)

        assertEquals(1, player.currentIndex)
    }

    @Test
    fun `it stops at the last picture after its rounds`() {
        val player = gif(2, 2, listOf(1, 2), repeats = 1).play()

        val shown = (0L..1000L step 100).map { player.pixelsAt(it); player.currentIndex }

        assertEquals(listOf(0, 1, 0, 1, 1, 1, 1, 1, 1, 1, 1), shown)
    }

    @Test
    fun `a gif without a loop count plays once`() {
        assertEquals(1, gif(2, 2, listOf(1, 2), repeats = null).loops)
        assertEquals(0, gif(2, 2, listOf(1, 2)).loops)
    }

    @Test
    fun `it starts from the beginning when it shows again`() {
        val player = gif(2, 2, listOf(1, 2, 3)).play()
        player.pixelsAt(0)
        player.pixelsAt(100)

        assertEquals(red, player.pixelsAt(5000)!!.color())
        assertNull(player.pixelsAt(5099))
        assertEquals(green, player.pixelsAt(5100)!!.color())
    }

    @Test
    fun `the stage does not wait for the decoder`() {
        val tasks = ArrayDeque<Runnable>()
        val player = gif(2, 2, listOf(1, 2)).play { tasks.add(it) }

        player.pixelsAt(0)
        assertNull(player.pixelsAt(100))
        assertNull(player.pixelsAt(116))
        assertEquals(1, tasks.size)

        tasks.removeFirst().run()
        assertNotNull(player.pixelsAt(133))
    }

    @Test
    fun `a gif too large to keep plays too`() {
        val player = gif(800, 700, listOf(1, 2, 3, 1)).play()

        player.pixelsAt(0)
        assertEquals(green, player.pixelsAt(100)!!.color())
        player.pixelsAt(116)
        assertEquals(blue, player.pixelsAt(200)!!.color())
        player.pixelsAt(216)
        assertEquals(red, player.pixelsAt(300)!!.color())
        player.pixelsAt(316)
        assertEquals(red, player.pixelsAt(400)!!.color())
        assertEquals(0, player.currentIndex)
    }

    /** A bitmap keeps its pixels in the order of the platform, which is another one in this test than on a phone. */
    private fun pixel(color: Int) = ByteBuffer.allocateDirect(4).also {
        Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).apply { setPixel(0, 0, color) }.copyPixelsToBuffer(it)
    }.color()

    private val red = pixel(Color.RED)
    private val green = pixel(Color.GREEN)
    private val blue = pixel(Color.BLUE)
}

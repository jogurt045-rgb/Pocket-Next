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
package org.catrobat.catroid.test.ui.paint

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import org.catrobat.catroid.ui.paint.vector.SvgColors
import org.catrobat.catroid.ui.paint.vector.SvgException
import org.catrobat.catroid.ui.paint.vector.SvgImage
import org.catrobat.catroid.ui.paint.vector.SvgPath
import org.catrobat.catroid.ui.paint.vector.SvgReader
import org.catrobat.catroid.ui.paint.vector.SvgWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SvgTest {
    private fun read(content: String, attributes: String = """viewBox="0 0 100 100"""") =
        SvgReader.read(
            """<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" $attributes>$content</svg>"""
                .byteInputStream()
        )

    private fun render(image: SvgImage): Bitmap {
        val bitmap = Bitmap.createBitmap(
            image.width.toInt(), image.height.toInt(), Bitmap.Config.ARGB_8888
        )
        image.shapes.forEach { it.draw(Canvas(bitmap)) }
        return bitmap
    }

    private fun colorAt(content: String, x: Int, y: Int) = render(read(content)).getPixel(x, y)

    @Test
    fun testBasicShapes() {
        val image = read(
            """<rect x="10" y="10" width="20" height="20" fill="red"/>
            <circle cx="70" cy="20" r="10" fill="#0f0"/>
            <ellipse cx="20" cy="70" rx="15" ry="5" fill="rgb(0, 0, 255)"/>
            <polygon points="60,60 80,60 80,80 60,80"/>
            <polyline points="1 1 2 2 3 1" fill="none" stroke="black"/>
            <line x1="0" y1="50" x2="100" y2="50" stroke="#ff00ff" stroke-width="4"/>"""
        )
        assertTrue(image.isComplete)
        assertEquals(6, image.shapes.size)
        val bitmap = render(image)
        assertEquals(Color.RED, bitmap.getPixel(20, 20))
        assertEquals(Color.GREEN, bitmap.getPixel(70, 20))
        assertEquals(Color.BLUE, bitmap.getPixel(20, 70))
        assertEquals(Color.BLACK, bitmap.getPixel(70, 70))
        assertEquals(Color.MAGENTA, bitmap.getPixel(50, 50))
        assertEquals(0, bitmap.getPixel(40, 20))
    }

    @Test
    fun testPathCommands() {
        fun bounds(path: String) = SvgPath.parse(path).flatMap { it.nodes }
            .let { nodes -> listOf(nodes.minOf { it.x }, nodes.maxOf { it.x }, nodes.maxOf { it.y }) }
        assertEquals(listOf(10f, 30f, 30f), bounds("M10 10h20v20H10z"))
        assertEquals(listOf(10f, 30f, 30f), bounds("m10,10 20,0 0,20 -20,0z"))
        assertEquals(listOf(0f, 1f, 2.5f), bounds("M0 0L.5.5 1-1 1 2.5"))
        assertEquals(listOf(0f, 40f, 0f), bounds("M0 0Q10 10 20 0T40 0"))
        assertEquals(listOf(0f, 40f, 0f), bounds("M0 0C0 10 20 10 20 0S40-10 40 0"))
        assertEquals(2, SvgPath.parse("M0 0h5v5zm10 0h5v5z").size)
        assertEquals(20f, bounds("M0 0a10 10 0 0120 0")[1], 0.01f)
    }

    @Test
    fun testArcIsRound() {
        val content = """<path d="M50 20A30 30 0 1 1 49.9 20Z"/>"""
        assertEquals(Color.BLACK, colorAt(content, 50, 78))
        assertEquals(Color.BLACK, colorAt(content, 22, 50))
        assertEquals(0, colorAt(content, 25, 25))
    }

    @Test
    fun testStylesAndInheritance() {
        val content = """<style>.a{fill:#00f} #b{fill:red}</style>
            <g fill="lime" transform="translate(10 0) scale(2)">
            <rect width="10" height="10"/>
            <rect class="a" y="10" width="10" height="10"/>
            <rect class="a" id="b" y="20" width="10" height="10"/>
            <rect class="a" y="30" width="10" height="10" style="fill:yellow"/>
            <rect y="40" width="10" height="10" display="none"/></g>"""
        assertEquals(Color.GREEN, colorAt(content, 20, 10))
        assertEquals(Color.BLUE, colorAt(content, 20, 30))
        assertEquals(Color.RED, colorAt(content, 20, 50))
        assertEquals(Color.YELLOW, colorAt(content, 20, 70))
        assertEquals(0, colorAt(content, 20, 90))
        assertEquals(0, colorAt(content, 5, 10))
    }

    @Test
    fun testOpacityAndEvenOdd() {
        val half = colorAt("""<g opacity=".5"><rect width="9" height="9" fill="red"/></g>""", 4, 4)
        assertEquals(128, Color.alpha(half), 1)
        val ring = """<path fill-rule="evenodd" d="M0 0h90v90h-90zM30 30h30v30h-30z"/>"""
        assertEquals(0, colorAt(ring, 45, 45))
        assertEquals(Color.BLACK, colorAt(ring, 10, 45))
    }

    private fun assertEquals(expected: Int, actual: Int, delta: Int) =
        assertEquals(expected.toDouble(), actual.toDouble(), delta.toDouble())

    @Test
    fun testGradients() {
        val content = """<defs><linearGradient id="a"><stop offset="0" stop-color="red"/>
            <stop offset="100%" stop-color="blue"/></linearGradient>
            <radialGradient id="b" xlink:href="#a"/></defs>
            <rect width="100" height="40" fill="url(#a)"/>
            <rect y="50" width="100" height="50" fill="url(#b)"/>"""
        assertTrue(Color.red(colorAt(content, 3, 20)) > 230)
        assertTrue(Color.blue(colorAt(content, 97, 20)) > 230)
        assertTrue(Color.red(colorAt(content, 50, 75)) > 230)
        assertTrue(Color.blue(colorAt(content, 1, 75)) > 230)
    }

    @Test
    fun testUseAndSymbol() {
        val content = """<defs><rect id="r" width="10" height="10" fill="red"/>
            <symbol id="s" viewBox="0 0 1 1"><rect width="1" height="1" fill="blue"/></symbol></defs>
            <use href="#r" x="40"/><use xlink:href="#s" x="60" y="60" width="30" height="30"/>"""
        assertEquals(Color.RED, colorAt(content, 45, 5))
        assertEquals(Color.BLUE, colorAt(content, 85, 85))
        assertEquals(0, colorAt(content, 5, 5))
    }

    @Test
    fun testEndlessUseStops() {
        assertFalse(read("""<g id="a"><use href="#a"/></g>""").isComplete)
    }

    @Test
    fun testSizes() {
        val image = read("", """width="2in" height="50" viewBox="0 0 10 10"""")
        assertEquals(192f, image.width, 0f)
        assertEquals(50f, image.height, 0f)
        val scaled = read("""<rect width="10" height="10"/>""", """width="100" viewBox="0 0 10 20"""")
        assertEquals(200f, scaled.height, 0f)
        assertEquals(100f, scaled.shapes.single().bounds.width(), 0.01f)
        val fitted = scaled.fitInto(400f, 100f, 5, 1).single()
        assertEquals(5, fitted.id)
        assertEquals(175f, fitted.bounds.left, 0.01f)
        assertEquals(50f, fitted.bounds.width(), 0.01f)
    }

    @Test
    fun testUnknownPartsAreReported() {
        assertFalse(read("<text>Hi</text>").isComplete)
        assertFalse(read("""<rect width="5" height="5" filter="url(#x)"/>""").isComplete)
        assertTrue(read("<title>Hi</title><metadata/>").isComplete)
    }

    @Test
    fun testWrongFiles() {
        listOf("", "no xml", "<html/>", "<svg><g>").forEach { text ->
            assertThrows(text, SvgException::class.java) { SvgReader.read(text.byteInputStream()) }
        }
        assertEquals(1, read("""<path d="M0 0L10 10 L oops"/>""").shapes.size)
    }

    @Test
    fun testColors() {
        assertEquals(0x80112233.toInt(), SvgColors.parse("#11223380"))
        assertEquals(0xFF6495ED.toInt(), SvgColors.parse("CornflowerBlue"))
        assertEquals(Color.RED, SvgColors.parse("rgb(100%, 0%, 0%)"))
        assertEquals(0x80FF0000.toInt(), SvgColors.parse("rgba(255 0 0 / 50%)"))
        assertEquals(Color.GREEN, SvgColors.parse("hsl(120, 100%, 50%)"))
        assertNull(SvgColors.parse("nothing"))
    }

    @Test
    fun testPathDataRoundTrip() {
        val contours = SvgPath.parse("M10 10L20 10C30 10 40 20 40 30L10 30ZM5 5L6 7")
        assertEquals(contours, SvgPath.parse(SvgWriter.pathData(contours)))
    }

    @Test
    fun testStrokeAttributes() {
        val style = read(
            """<path d="M0 0L9 9" fill="none" stroke="#123456" stroke-width="3"
            stroke-linecap="round" stroke-linejoin="bevel"/>"""
        ).shapes.single().style
        assertFalse(style.hasFill)
        assertEquals(3f, style.strokeWidth, 0f)
        assertEquals(Paint.Cap.ROUND, style.cap)
        assertEquals(Paint.Join.BEVEL, style.join)
    }
}

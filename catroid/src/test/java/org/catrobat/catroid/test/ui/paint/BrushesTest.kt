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
import androidx.test.core.app.ApplicationProvider
import org.catrobat.catroid.ui.paint.brush.BrushGroup
import org.catrobat.catroid.ui.paint.brush.BrushPainter
import org.catrobat.catroid.ui.paint.brush.BrushStrokeView
import org.catrobat.catroid.ui.paint.brush.Brush
import org.catrobat.catroid.ui.paint.brush.Brushes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BrushesTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun draw(brush: Brush, size: Float, points: FloatArray): Bitmap {
        val bitmap = Bitmap.createBitmap(300, 150, Bitmap.Config.ARGB_8888)
        BrushPainter.drawStroke(Canvas(bitmap), brush, Color.BLUE, size, 5, true, points)
        return bitmap
    }

    private fun Bitmap.isEmpty() = sameAs(Bitmap.createBitmap(width, height, config!!))

    @Test
    fun testMoreThanFiftyBrushesWithOwnNames() {
        assertTrue(Brushes.all.size > 50)
        assertEquals(Brushes.all.size, Brushes.all.map { it.id }.toSet().size)
        assertEquals(
            Brushes.all.size, Brushes.all.map { context.getString(it.title) }.toSet().size
        )
        BrushGroup.values().forEach { group ->
            assertTrue(group.name, Brushes.all.any { it.group == group })
        }
    }

    @Test
    fun testEachBrushLooksDifferent() {
        val strokes = Brushes.all.map {
            it.id to draw(it, 30f, BrushStrokeView.sampleStroke(300f, 150f))
        }
        strokes.forEachIndexed { index, (id, stroke) ->
            assertFalse(id, stroke.isEmpty())
            strokes.drop(index + 1).forEach { (otherId, other) ->
                assertFalse("$id and $otherId", stroke.sameAs(other))
            }
        }
    }

    @Test
    fun testStrokeIsTheSameAgain() {
        val points = BrushStrokeView.sampleStroke(300f, 150f)
        Brushes.all.forEach {
            assertTrue(it.id, draw(it, 30f, points).sameAs(draw(it, 30f, points)))
        }
    }

    @Test
    fun testDotsAndAllSizes() {
        Brushes.all.forEach {
            assertFalse("${it.id} dot", draw(it, 30f, floatArrayOf(150f, 75f)).isEmpty())
            draw(it, 1f, BrushStrokeView.sampleStroke(300f, 150f))
            draw(it, 100f, BrushStrokeView.sampleStroke(300f, 150f))
        }
    }

    @Test
    fun testUnknownBrushIsPen() = assertEquals(Brushes.pen, Brushes.find("from a newer version"))
}

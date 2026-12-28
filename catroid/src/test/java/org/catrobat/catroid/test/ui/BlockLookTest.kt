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

package org.catrobat.catroid.test.ui

import android.animation.ValueAnimator
import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import org.catrobat.catroid.R
import org.catrobat.catroid.ui.BlockDrawable
import org.catrobat.catroid.ui.BlockDrawable.BlockShape
import org.catrobat.catroid.ui.animation.ConfettiView
import org.catrobat.catroid.ui.animation.Motion
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BlockLookTest {
    private lateinit var activity: Activity

    @Before
    fun setUp() {
        activity = Robolectric.buildActivity(Activity::class.java).setup().get()
    }

    @After
    fun tearDown() = setDurationScale(1f)

    private fun setDurationScale(scale: Float) {
        ReflectionHelpers.callStaticMethod<Unit>(
            ValueAnimator::class.java, "setDurationScale",
            ClassParameter.from(Float::class.javaPrimitiveType, scale)
        )
    }

    private fun draw(block: BlockDrawable, width: Int = 300, height: Int = 72): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        block.setBounds(0, 0, width, height)
        block.draw(Canvas(bitmap))
        return bitmap
    }

    private fun block(shape: BlockShape = BlockShape.BODY) = BlockDrawable(Color.BLUE, shape, 1f)

    @Test
    fun `the tab of a block fills the notch of the next one`() {
        val bitmap = draw(block())

        for (x in 22..52) {
            for (y in 0 until 6) {
                val notch = Color.alpha(bitmap.getPixel(x, y))
                val tab = Color.alpha(bitmap.getPixel(x, 66 + y))
                assertTrue("Gap at $x, $y: $notch + $tab", notch + tab >= 250)
                assertFalse("Overlap at $x, $y", notch == 255 && tab == 255)
            }
        }
        assertEquals(0, Color.alpha(bitmap.getPixel(37, 2)))
        assertEquals(255, Color.alpha(bitmap.getPixel(37, 69)))
    }

    @Test
    fun `all shapes draw at any size`() {
        for (shape in BlockShape.values()) {
            for (height in listOf(1, 10, 30, 72, 400)) {
                draw(block(shape), 20, height)
                draw(block(shape), 900, height)
            }
        }
    }

    @Test
    fun `block colours come from the resources`() {
        val block = ContextCompat.getDrawable(activity, R.drawable.brick_blue_1h) as BlockDrawable

        assertEquals(ContextCompat.getColor(activity, R.color.brick_color_blue), block.color)
        assertNotSame(block, block.constantState?.newDrawable())
    }

    @Test
    fun `a commented out block is grey`() {
        val block = block()
        val before = draw(block).getPixel(150, 40)

        block.colorFilter = PorterDuffColorFilter(Color.GRAY, PorterDuff.Mode.SRC_IN)
        val grey = draw(block).getPixel(150, 40)
        block.clearColorFilter()

        assertEquals(Color.red(grey), Color.blue(grey))
        assertEquals(before, draw(block).getPixel(150, 40))
    }

    @Test
    fun `light runs over a block and leaves no trace`() {
        val block = block()
        val before = draw(block).getPixel(150, 40)

        block.shine = 0.5f
        assertNotEquals(before, draw(block).getPixel(150, 40))
        block.shine = 1f
        assertEquals(before, draw(block).getPixel(150, 40))
    }

    @Test
    fun `views end in their normal state`() {
        val view = View(activity)
        activity.setContentView(FrameLayout(activity).apply { addView(view) })

        Motion.popIn(view, spin = true)
        assertEquals(0f, view.alpha)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))

        assertEquals(listOf(1f, 1f, 1f, 0f), listOf(view.alpha, view.scaleX, view.scaleY, view.rotation))
    }

    @Test
    fun `nothing moves when the user removed animations`() {
        setDurationScale(0f)
        val list = FrameLayout(activity)
        val view = View(activity)

        Motion.popIn(view)
        Motion.animateList(list)

        assertEquals(1f, view.alpha)
        assertNull(list.layoutAnimation)
        assertFalse(Motion.heartbeat(view).isStarted)
    }

    @Test
    fun `confetti removes itself`() {
        val content = activity.findViewById<FrameLayout>(android.R.id.content)

        ConfettiView.celebrate(activity)
        assertEquals(1, content.childCount)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(4))

        assertEquals(0, content.childCount)
    }
}

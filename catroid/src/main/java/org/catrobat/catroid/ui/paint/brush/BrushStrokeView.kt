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

package org.catrobat.catroid.ui.paint.brush

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import org.catrobat.catroid.R
import kotlin.math.PI
import kotlin.math.sin

/** Shows a short stroke of a brush. */
class BrushStrokeView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var brush: Brush? = null
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    private val color = ContextCompat.getColor(context, R.color.md_on_surface)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        brush?.let {
            BrushPainter.drawStroke(
                canvas, it, color, height * SIZE, SEED, true,
                sampleStroke(width.toFloat(), height.toFloat())
            )
        }
    }

    companion object {
        private const val SIZE = 0.24f
        private const val SEED = 7
        private const val POINTS = 24
        private const val MARGIN = 0.16f
        private const val WAVE = 0.16f

        /** The points of a wave that fills an area of this size. */
        fun sampleStroke(width: Float, height: Float) = FloatArray((POINTS + 1) * 2) { index ->
            val t = (index / 2) / POINTS.toFloat()
            if (index % 2 == 0) {
                width * (MARGIN + (1 - 2 * MARGIN) * t)
            } else {
                height * (0.5f - WAVE * sin(t * 2 * PI.toFloat()))
            }
        }
    }
}

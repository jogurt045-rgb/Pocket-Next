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

package org.catrobat.catroid.ui.paint.vector

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.content.withStyledAttributes
import org.catrobat.catroid.R

/** A color as a dot, or as a ring for the color of lines. Crossed out if it is transparent. */
class ColorDotView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var color = Color.TRANSPARENT
        set(value) {
            field = value
            invalidate()
        }

    private var ring = false
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val border = ContextCompat.getColor(context, R.color.md_outline)
    private val cross = ContextCompat.getColor(context, R.color.md_error)

    init {
        context.withStyledAttributes(attrs, R.styleable.ColorDotView) {
            ring = getBoolean(R.styleable.ColorDotView_ring, false)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val x = width / 2f
        val y = height / 2f
        val line = resources.displayMetrics.density
        val radius = minOf(x, y) - line
        paint.style = if (ring) Paint.Style.STROKE else Paint.Style.FILL
        paint.strokeWidth = radius * RING
        val inner = if (ring) radius * (1 - RING) else 0f
        if (Color.alpha(color) > 0) {
            paint.color = color
            canvas.drawCircle(x, y, if (ring) (radius + inner) / 2 else radius, paint)
        }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = line
        paint.color = border
        canvas.drawCircle(x, y, radius, paint)
        if (ring) {
            canvas.drawCircle(x, y, inner, paint)
        }
        if (Color.alpha(color) == 0) {
            paint.color = cross
            paint.strokeWidth = line * 2
            val end = radius * DIAGONAL
            canvas.drawLine(x - end, y + end, x + end, y - end, paint)
        }
    }

    private companion object {
        const val RING = 0.45f
        const val DIAGONAL = 0.7f
    }
}

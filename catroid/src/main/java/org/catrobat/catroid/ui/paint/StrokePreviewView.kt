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

package org.catrobat.catroid.ui.paint

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import org.catrobat.catroid.R
import org.catrobat.catroid.ui.paint.brush.Brush
import org.catrobat.catroid.ui.paint.brush.BrushPainter
import org.catrobat.catroid.ui.paint.brush.BrushStrokeView
import org.catrobat.catroid.ui.paint.brush.Brushes
import org.catrobat.paintroid.tools.ToolType
import org.catrobat.paintroid.tools.options.BrushToolOptionsView.OnBrushPreviewListener
import org.catrobat.paintroid.tools.options.BrushToolPreview

/** Shows a stroke of the selected drawing tool on a small piece of canvas. */
class StrokePreviewView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs), BrushToolPreview {

    /** The brush of the brush tool, the other tools always draw like the pen. */
    var brush: Brush = Brushes.pen
        set(value) {
            field = value
            invalidate()
        }

    private var listener: OnBrushPreviewListener? = null

    private val strokePaint = Paint()
    private val stroke = Path()
    private val piece = Path()

    private val transparentPaint = Paint().apply {
        val checkerboard =
            BitmapFactory.decodeResource(resources, R.drawable.pocketpaint_checkeredbg)
        shader = BitmapShader(checkerboard, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }
    private val erasedPaint = Paint().apply {
        color = ContextCompat.getColor(context, R.color.md_secondary)
    }

    override fun setListener(callback: OnBrushPreviewListener) {
        listener = callback
        invalidate()
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        val right = width.toFloat()
        val bottom = height.toFloat()
        val corner = bottom * CORNER

        piece.reset()
        piece.addRoundRect(0f, 0f, right, bottom, corner, corner, Path.Direction.CW)

        stroke.reset()
        stroke.moveTo(right * STROKE_MARGIN, bottom * STROKE_LOW)
        stroke.cubicTo(
            right * STROKE_BEND, bottom * -STROKE_BEND,
            right * (1 - STROKE_BEND), bottom * (1 + STROKE_BEND),
            right * (1 - STROKE_MARGIN), bottom * (1 - STROKE_LOW)
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val tool = listener ?: return
        val erases = tool.toolType == ToolType.ERASER || Color.alpha(tool.color) == 0

        strokePaint.reset()
        strokePaint.isAntiAlias = true
        strokePaint.style = Paint.Style.STROKE
        strokePaint.strokeWidth = tool.strokeWidth
        strokePaint.strokeCap = tool.strokeCap
        strokePaint.maskFilter = tool.maskFilter
        if (erases) {
            strokePaint.shader = transparentPaint.shader
        } else {
            strokePaint.color = tool.color
        }

        canvas.save()
        canvas.clipPath(piece)
        canvas.drawPaint(if (erases) erasedPaint else transparentPaint)
        if (brush == Brushes.pen || erases) {
            canvas.drawPath(stroke, strokePaint)
        } else {
            BrushPainter.drawStroke(
                canvas, brush, tool.color, tool.strokeWidth, 0, true,
                BrushStrokeView.sampleStroke(width.toFloat(), height.toFloat())
            )
        }
        canvas.restore()
    }

    private companion object {
        const val CORNER = 0.3f
        const val STROKE_MARGIN = 0.14f
        const val STROKE_LOW = 0.6f
        const val STROKE_BEND = 0.4f
    }
}

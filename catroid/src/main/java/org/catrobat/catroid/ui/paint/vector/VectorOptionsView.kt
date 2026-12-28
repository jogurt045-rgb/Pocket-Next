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
import android.graphics.Color
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.widget.TooltipCompat
import org.catrobat.catroid.R
import org.catrobat.catroid.ui.paint.NextPaint
import org.catrobat.catroid.ui.paint.vector.VectorTool.Mode
import kotlin.math.roundToInt

/** The buttons of the vector tool. */
class VectorOptionsView(context: Context) : FrameLayout(context) {

    var tool: VectorTool? = null

    private val modes = mapOf(
        R.id.next_paint_vector_select to Mode.SELECT,
        R.id.next_paint_vector_nodes to Mode.NODES,
        R.id.next_paint_vector_pen to Mode.PEN,
        R.id.next_paint_vector_pencil to Mode.PENCIL,
        R.id.next_paint_vector_line to Mode.LINE,
        R.id.next_paint_vector_rectangle to Mode.RECTANGLE,
        R.id.next_paint_vector_ellipse to Mode.ELLIPSE,
        R.id.next_paint_vector_triangle to Mode.TRIANGLE,
        R.id.next_paint_vector_star to Mode.STAR,
        R.id.next_paint_vector_heart to Mode.HEART
    )

    private val fill: ColorDotView
    private val stroke: ColorDotView
    private val width: SeekBar
    private val widthText: TextView
    private val density = resources.displayMetrics.density

    init {
        inflate(context, R.layout.dialog_next_paint_vector, this)
        fill = findViewById(R.id.next_paint_vector_fill_color)
        stroke = findViewById(R.id.next_paint_vector_stroke_color)
        width = findViewById(R.id.next_paint_vector_width)
        widthText = findViewById(R.id.next_paint_vector_width_text)

        modes.forEach { (id, mode) -> button(id) { it.mode = mode } }
        button(R.id.next_paint_vector_fill) { pickColor(forFill = true) }
        button(R.id.next_paint_vector_stroke) { pickColor(forFill = false) }
        button(R.id.next_paint_vector_finish) { it.finishPath() }
        button(R.id.next_paint_vector_corner) { it.toggleCorner() }
        button(R.id.next_paint_vector_close) { it.toggleClosed() }
        button(R.id.next_paint_vector_front) { it.toFront() }
        button(R.id.next_paint_vector_back) { it.toBack() }
        button(R.id.next_paint_vector_group) { it.toggleGroup() }
        button(R.id.next_paint_vector_duplicate) { it.duplicate() }
        button(R.id.next_paint_vector_delete) { it.delete() }
        button(R.id.next_paint_vector_import) { NextPaint.of(context)?.pickSvg() }
        button(R.id.next_paint_vector_export) { NextPaint.of(context)?.exportSvg() }
        width.setOnSeekBarChangeListener(WidthListener())
    }

    private fun button(id: Int, onClick: (VectorTool) -> Unit) {
        val view = findViewById<View>(id)
        view.contentDescription?.let { TooltipCompat.setTooltipText(view, it) }
        view.setOnClickListener { tool?.let(onClick) }
    }

    fun update() {
        val tool = tool ?: return
        modes.forEach { (id, mode) -> findViewById<View>(id).isSelected = tool.mode == mode }

        val style = tool.style
        fill.color = if (style.hasFill) style.fillGradient?.colors?.first() ?: style.fill
        else Color.TRANSPARENT
        stroke.color = if (style.hasStroke) style.strokeGradient?.colors?.first() ?: style.stroke
        else Color.TRANSPARENT
        val strokeWidth = (style.strokeWidth / density).roundToInt()
        width.progress = strokeWidth
        widthText.text = strokeWidth.toString()

        val hasSelection = tool.selection.isNotEmpty()
        val hasOne = tool.selection.size == 1
        val inNodes = tool.mode == Mode.NODES
        show(R.id.next_paint_vector_finish, tool.penShape != null)
        show(R.id.next_paint_vector_corner, inNodes && tool.selectedNode != null)
        show(R.id.next_paint_vector_close, inNodes && hasOne)
        show(R.id.next_paint_vector_front, hasSelection && !inNodes)
        show(R.id.next_paint_vector_back, hasSelection && !inNodes)
        show(R.id.next_paint_vector_group, tool.canGroup || tool.isGroup)
        show(R.id.next_paint_vector_duplicate, hasSelection && !inNodes)
        show(R.id.next_paint_vector_delete, hasSelection)

        describe(
            R.id.next_paint_vector_corner,
            if (tool.hasCorner) R.string.vector_smooth else R.string.vector_corner,
            if (tool.hasCorner) R.drawable.ic_vector_smooth else R.drawable.ic_vector_corner
        )
        describe(
            R.id.next_paint_vector_close,
            if (tool.isClosed) R.string.vector_open_path else R.string.vector_close_path,
            if (tool.isClosed) R.drawable.ic_vector_open else R.drawable.ic_vector_close
        )
        describe(
            R.id.next_paint_vector_group,
            if (tool.isGroup) R.string.vector_ungroup else R.string.vector_group,
            if (tool.isGroup) R.drawable.ic_vector_ungroup else R.drawable.ic_vector_group
        )
    }

    private fun show(id: Int, visible: Boolean) {
        findViewById<View>(id).visibility = if (visible) View.VISIBLE else View.GONE
    }

    private fun describe(id: Int, text: Int, icon: Int) {
        val button = findViewById<ImageView>(id)
        button.setImageResource(icon)
        button.contentDescription = context.getString(text)
        TooltipCompat.setTooltipText(button, button.contentDescription)
    }

    /** Asks for the color of the areas or of the lines. */
    fun pickColor(forFill: Boolean) {
        val tool = tool ?: return
        val dot = if (forFill) fill else stroke
        val color = if (Color.alpha(dot.color) == 0) Color.BLACK else dot.color
        NextPaint.of(context)?.pickColor(color) {
            if (forFill) tool.setFill(it) else tool.setStroke(it)
        }
    }

    private inner class WidthListener : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
            if (fromUser) {
                widthText.text = progress.toString()
                tool?.previewStrokeWidth(progress * density)
            }
        }

        override fun onStartTrackingTouch(seekBar: SeekBar) = Unit

        override fun onStopTrackingTouch(seekBar: SeekBar) {
            tool?.setStrokeWidth(seekBar.progress * density)
        }
    }
}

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

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PointF
import android.view.View
import androidx.test.espresso.idling.CountingIdlingResource
import org.catrobat.catroid.R
import org.catrobat.catroid.ui.paint.StrokePreviewView
import org.catrobat.paintroid.command.CommandManager
import org.catrobat.paintroid.tools.ContextCallback
import org.catrobat.paintroid.tools.Tool
import org.catrobat.paintroid.tools.ToolPaint
import org.catrobat.paintroid.tools.Workspace
import org.catrobat.paintroid.tools.implementation.BrushTool
import org.catrobat.paintroid.tools.options.BrushToolOptionsView
import org.catrobat.paintroid.tools.options.ToolOptionsViewController
import kotlin.random.Random

/** The brush tool of the paint editor library with all brushes of [Brushes]. */
class NextBrushTool(
    optionsView: BrushToolOptionsView,
    contextCallback: ContextCallback,
    optionsController: ToolOptionsViewController,
    toolPaint: ToolPaint,
    workspace: Workspace,
    idlingResource: CountingIdlingResource,
    commandManager: CommandManager
) : BrushTool(
    optionsView, contextCallback, optionsController, toolPaint, workspace, idlingResource,
    commandManager, DRAW_TIME
) {
    private val settings = BrushSettings(optionsController.toolSpecificOptionsLayout.context)
    private val options: View = optionsController.toolSpecificOptionsLayout

    var brush = settings.brush
        private set

    /** The stroke that is drawn now, until its command is done. */
    @Volatile
    private var stroke: Stroke? = null

    init {
        options.findViewById<BrushStripView>(R.id.next_paint_brushes)?.let { strip ->
            strip.visibility = View.VISIBLE
            strip.onBrushSelected = ::select
        }
        showBrush()
    }

    fun select(newBrush: Brush) {
        brush = newBrush
        settings.brush = newBrush
        showBrush()
    }

    private fun showBrush() {
        options.findViewById<BrushStripView>(R.id.next_paint_brushes)?.brush = brush
        options.findViewById<StrokePreviewView>(R.id.pocketpaint_brush_tool_preview)?.brush = brush
        // Only lines of the pen have ends that can be round or flat
        options.findViewById<View>(R.id.pocketpaint_stroke_types)?.visibility =
            if (brush == Brushes.pen) View.VISIBLE else View.GONE
    }

    override fun handleDown(coordinate: PointF?): Boolean {
        coordinate ?: return false
        stroke = null
        super.handleDown(coordinate)
        val color = drawPaint.color
        // The transparent color erases, the library does this
        if (brush != Brushes.pen && Color.alpha(color) > 0) {
            stroke = Stroke(brush, color, drawPaint.strokeWidth, drawPaint.isAntiAlias)
                .apply { add(coordinate) }
        }
        return true
    }

    override fun handleMove(coordinate: PointF?, shouldAnimate: Boolean): Boolean {
        coordinate ?: return false
        stroke?.takeUnless { it.finished }?.add(coordinate)
        return super.handleMove(coordinate, shouldAnimate)
    }

    override fun handleUp(coordinate: PointF?): Boolean {
        val current = stroke ?: return super.handleUp(coordinate)
        coordinate ?: return false
        if (current.finished) {
            return false
        }
        handleUpAnimations(coordinate)
        current.add(coordinate)
        val command = current.finish()
        pathToDraw.rewind()
        pointArray.clear()
        if (command == null || !workspace.intersectsWith(current.bounds)) {
            stroke = null
            return false
        }
        commandManager.addCommand(command)
        return true
    }

    override fun draw(canvas: Canvas) {
        val current = stroke ?: return super.draw(canvas)
        canvas.save()
        canvas.clipRect(0, 0, workspace.width, workspace.height)
        current.draw(canvas, workspace.width, workspace.height)
        canvas.restore()
    }

    override fun resetInternalState(stateChange: Tool.StateChange) {
        // Also called when an earlier command is done, this must not stop the current stroke
        val current = stroke
        if (current != null && !current.finished &&
            stateChange == Tool.StateChange.RESET_INTERNAL_STATE
        ) {
            return
        }
        stroke = null
        super.resetInternalState(stateChange)
    }

    private class Stroke(
        private val brush: Brush,
        private val color: Int,
        private val size: Float,
        private val antiAlias: Boolean
    ) {
        private val seed = Random.nextInt(MAX_SEED)
        private val painter = BrushPainter(brush, color, size, seed, antiAlias)
        private val trail = painter.createTrail()
        private val points = ArrayList<Float>()

        // Keeps the parts that do not change anymore, long strokes would be slow without
        private var drawn: Bitmap? = null
        private var drawnCanvas = Canvas()
        private var drawnSamples = 0

        @Volatile
        var finished = false
            private set

        val bounds
            get() = trail.bounds(painter.margin)

        @Synchronized
        fun add(point: PointF) {
            points.add(point.x)
            points.add(point.y)
            trail.add(point.x, point.y)
        }

        @Synchronized
        fun finish(): BrushCommand {
            finished = true
            return BrushCommand(brush.id, color, size, seed, antiAlias, points.toFloatArray())
        }

        @Synchronized
        fun draw(canvas: Canvas, width: Int, height: Int) {
            if (trail.count < 2) {
                return
            }
            if (!painter.growing) {
                painter.compose(canvas, trail) { painter.draw(it, trail, 0, false) }
                return
            }
            val bitmap = drawn ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                .also {
                    drawn = it
                    drawnCanvas = Canvas(it)
                }
            painter.draw(drawnCanvas, trail, drawnSamples, false)
            drawnSamples = trail.count
            painter.compose(canvas, trail) { it.drawBitmap(bitmap, 0f, 0f, null) }
        }
    }

    private companion object {
        const val DRAW_TIME = 30_000_000L
        const val MAX_SEED = 1 shl 20
    }
}

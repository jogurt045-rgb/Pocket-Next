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

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import android.os.Bundle
import android.view.View
import androidx.annotation.VisibleForTesting
import androidx.test.espresso.idling.CountingIdlingResource
import org.catrobat.paintroid.command.CommandManager
import org.catrobat.paintroid.tools.ContextCallback
import org.catrobat.paintroid.tools.Tool
import org.catrobat.paintroid.tools.ToolPaint
import org.catrobat.paintroid.tools.ToolType
import org.catrobat.paintroid.tools.Workspace
import org.catrobat.paintroid.tools.implementation.BaseTool
import org.catrobat.paintroid.tools.options.ToolOptionsViewController
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Draws shapes that stay editable: they can be moved, turned, resized, colored and bent at any
 * time. All shapes of a layer are drawn again after each change, so they never lose quality.
 *
 * The list of tool types of the paint editor library can not be extended. This tool uses the type
 * of the layers button, no other tool has it.
 */
class VectorTool(
    contextCallback: ContextCallback,
    optionsController: ToolOptionsViewController,
    toolPaint: ToolPaint,
    workspace: Workspace,
    idlingResource: CountingIdlingResource,
    commandManager: CommandManager
) : BaseTool(
    contextCallback, optionsController, toolPaint, workspace, idlingResource, commandManager
) {
    enum class Mode { SELECT, NODES, PEN, PENCIL, LINE, RECTANGLE, ELLIPSE, TRIANGLE, STAR, HEART }

    /** A node of the only selected shape. */
    data class NodeSelection(val contour: Int, val node: Int)

    private val optionsLayout = optionsController.toolSpecificOptionsLayout
    private val density = optionsLayout.resources.displayMetrics.density
    private val model = workspace.layerModel
    private val panel = VectorOptionsView(optionsLayout.context).also {
        optionsLayout.addView(it)
        it.tool = this
    }

    var mode = Mode.PENCIL
        set(value) {
            field = value
            penShape = null
            selectedNode = null
            if (value != Mode.SELECT && value != Mode.NODES) {
                selection = emptySet()
            } else if (value == Mode.NODES && selection.size > 1) {
                selection = emptySet()
            }
            changed()
        }

    /** The look of new shapes and of the selected ones. */
    var style = ShapeStyle(
        stroke = toolPaint.color.let { if (Color.alpha(it) == 0) Color.BLACK else it },
        strokeWidth = DEFAULT_STROKE * density
    )
        private set

    /** All shapes of the current layer, empty if it is no vector layer. */
    @Volatile
    var drawing = VectorDrawing()
        private set

    @Volatile
    var selection: Set<Int> = emptySet()
        private set

    @Volatile
    var selectedNode: NodeSelection? = null
        private set

    /** The path that gets a new node with each touch. */
    @Volatile
    var penShape: Int? = null
        private set

    /** What is shown during a touch. */
    @Volatile
    private var live: VectorDrawing? = null

    @Volatile
    private var selectionArea: RectF? = null
    private var onVectorLayer = false
    private var running: VectorCommand? = null
    private var gesture: Gesture? = null
    private var time = 0L

    private val accent = Color.rgb(ACCENT_RED, ACCENT_GREEN, ACCENT_BLUE)
    private val overlay = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        optionsController.enable()
        refresh()
    }

    // What happens between touching the canvas and letting go
    private abstract inner class Gesture(val start: PointF) {
        var moved = false
        open val slop = SLOP

        fun moveTo(point: PointF) {
            if (moved || hypot(point.x - start.x, point.y - start.y) > slop * unit) {
                moved = true
                onMove(point)
            }
        }

        abstract fun onMove(point: PointF)
        abstract fun onUp(point: PointF)
        protected fun commitLive() = live?.let { commit(it) }
    }

    /** One density-independent pixel of the screen in pixels of the image. */
    private val unit
        get() = density / workspace.scale.coerceAtLeast(MIN_SCALE)

    override val toolType: ToolType
        get() = ToolType.LAYER

    override var drawTime: Long
        get() = time
        set(value) {
            time = value
        }

    override fun toolPositionCoordinates(coordinate: PointF): PointF = coordinate

    // Touches

    override fun handleDown(coordinate: PointF?): Boolean {
        coordinate ?: return false
        if (running?.isDone == false) {
            return false
        }
        val point = PointF(coordinate.x, coordinate.y)
        gesture = when (mode) {
            Mode.SELECT -> startSelect(point)
            Mode.NODES -> startNodes(point)
            Mode.PEN -> startPen(point)
            Mode.PENCIL -> Freehand(point)
            else -> NewShape(point, mode)
        }
        return true
    }

    override fun handleMove(coordinate: PointF?, shouldAnimate: Boolean): Boolean {
        coordinate ?: return false
        super.handleMove(coordinate, shouldAnimate)
        if (shouldAnimate) {
            hidePanel()
        }
        gesture?.moveTo(PointF(coordinate.x, coordinate.y))
        return gesture != null
    }

    override fun handleUp(coordinate: PointF?): Boolean {
        coordinate ?: return false
        showPanel()
        super.handleUp(coordinate)
        val current = gesture ?: return false
        gesture = null
        current.onUp(PointF(coordinate.x, coordinate.y))
        selectionArea = null
        changed()
        return true
    }

    override fun handleDownAnimations(coordinate: PointF?) = hidePanel()

    override fun handleUpAnimations(coordinate: PointF?) {
        showPanel()
        super.handleUp(coordinate)
    }

    private fun hidePanel() {
        if (toolOptionsViewController.isVisible && panel.visibility == View.VISIBLE) {
            toolOptionsViewController.slideDown(panel, true, false)
        }
    }

    private fun showPanel() {
        if (!toolOptionsViewController.isVisible && panel.visibility == View.INVISIBLE) {
            toolOptionsViewController.slideUp(panel, false, true)
        }
    }

    private fun startSelect(point: PointF): Gesture {
        drawing.bounds(selection)?.let { bounds ->
            transformHandles(bounds).minByOrNull { it.distanceTo(point) }
                ?.takeIf { it.distanceTo(point) < TOUCH * unit }
                ?.let { return Transform(point, it, bounds) }
        }
        val shape = drawing.shapeAt(point.x, point.y, TOUCH * unit)
            ?: return SelectArea(point)
        val wasSelected = shape.id in selection
        if (!wasSelected) {
            select(groupOf(shape))
        }
        return MoveShapes(point, if (wasSelected) shape else null)
    }

    private fun groupOf(shape: VectorShape): Set<Int> =
        if (shape.group == 0) setOf(shape.id)
        else drawing.shapes.filter { it.group == shape.group }.map { it.id }.toSet()

    private fun startNodes(point: PointF): Gesture? {
        val shape = drawing.find(selection.singleOrNull())
        if (shape != null) {
            findHandle(shape, point)?.let { return it }
            val node = findNode(shape, point)
            if (node != null) {
                selectedNode = node
                return MoveNode(point, shape, node)
            }
            val place = shape.nearestPlace(point.x, point.y)
            if (place != null && place.distance < TOUCH / 2 * unit + shape.style.strokeWidth / 2) {
                return AddNode(point, shape, place)
            }
        }
        val touched = drawing.shapeAt(point.x, point.y, TOUCH * unit)
        selectedNode = null
        select(touched?.let { setOf(it.id) } ?: emptySet())
        return null
    }

    private fun findNode(shape: VectorShape, point: PointF): NodeSelection? {
        var nearest: NodeSelection? = null
        var nearestDistance = TOUCH * unit
        shape.contours.forEachIndexed { contourIndex, contour ->
            contour.nodes.forEachIndexed { nodeIndex, node ->
                val distance = hypot(node.x - point.x, node.y - point.y)
                if (distance < nearestDistance) {
                    nearest = NodeSelection(contourIndex, nodeIndex)
                    nearestDistance = distance
                }
            }
        }
        return nearest
    }

    private fun findHandle(shape: VectorShape, point: PointF): Gesture? {
        val selected = selectedNode ?: return null
        val node = shape.node(selected) ?: return null
        val toNode = hypot(node.x - point.x, node.y - point.y)
        val toIn = hypot(node.inX - point.x, node.inY - point.y)
        val toOut = hypot(node.outX - point.x, node.outY - point.y)
        val nearest = minOf(toIn, toOut)
        if (!node.hasHandles || nearest > TOUCH * unit || nearest >= toNode) {
            return null
        }
        return MoveHandle(point, shape, selected, isOut = toOut <= toIn)
    }

    private fun startPen(point: PointF): Gesture {
        val shape = drawing.find(penShape)
        val nodes = shape?.contours?.lastOrNull()?.nodes
        if (shape != null && nodes != null && nodes.size > 1 &&
            hypot(nodes[0].x - point.x, nodes[0].y - point.y) < TOUCH * unit
        ) {
            return ClosePath(point, shape)
        }
        return PenNode(point, shape)
    }

    private inner class MoveShapes(start: PointF, private val touchedAgain: VectorShape?) :
        Gesture(start) {
        private val ids = selection
        override fun onMove(point: PointF) {
            val matrix = Matrix().apply { setTranslate(point.x - start.x, point.y - start.y) }
            show(drawing.change(ids) { it.transform(matrix) })
        }

        override fun onUp(point: PointF) {
            if (moved) {
                commitLive()
            } else if (touchedAgain != null && touchedAgain.group != 0) {
                // The second touch selects one shape of a group
                select(setOf(touchedAgain.id))
            }
        }
    }

    private inner class SelectArea(start: PointF) : Gesture(start) {
        override fun onMove(point: PointF) {
            selectionArea = rectOf(start, point)
        }

        override fun onUp(point: PointF) {
            val area = selectionArea
            val touched = if (area == null) emptyList()
            else drawing.shapes.filter { area.contains(it.bounds.centerX(), it.bounds.centerY()) }
            select(touched.flatMap { groupOf(it) }.toSet())
        }
    }

    private enum class HandleType { CORNER, HORIZONTAL, VERTICAL, ROTATE }

    private class TransformHandle(
        val type: HandleType,
        val x: Float,
        val y: Float,
        val anchorX: Float,
        val anchorY: Float
    ) {
        fun distanceTo(point: PointF) = hypot(x - point.x, y - point.y)
    }

    private fun transformHandles(bounds: RectF): List<TransformHandle> {
        val margin = BOX_MARGIN * unit
        val left = bounds.left - margin
        val top = bounds.top - margin
        val right = bounds.right + margin
        val bottom = bounds.bottom + margin
        val x = bounds.centerX()
        val y = bounds.centerY()
        val handles = arrayListOf(
            TransformHandle(HandleType.ROTATE, x, top - ROTATE_DISTANCE * unit, x, y),
            TransformHandle(HandleType.CORNER, left, top, bounds.right, bounds.bottom),
            TransformHandle(HandleType.CORNER, right, top, bounds.left, bounds.bottom),
            TransformHandle(HandleType.CORNER, right, bottom, bounds.left, bounds.top),
            TransformHandle(HandleType.CORNER, left, bottom, bounds.right, bounds.top)
        )
        if (bounds.width() > MIN_SIDE * unit) {
            handles.add(TransformHandle(HandleType.VERTICAL, x, bottom, x, bounds.top))
        }
        if (bounds.height() > MIN_SIDE * unit) {
            handles.add(TransformHandle(HandleType.HORIZONTAL, left, y, bounds.right, y))
            handles.add(TransformHandle(HandleType.HORIZONTAL, right, y, bounds.left, y))
        }
        return handles
    }

    private inner class Transform(
        start: PointF,
        private val handle: TransformHandle,
        private val bounds: RectF
    ) : Gesture(start) {
        private val ids = selection
        override fun onMove(point: PointF) {
            val matrix = Matrix()
            val anchorX = handle.anchorX
            val anchorY = handle.anchorY
            when (handle.type) {
                HandleType.ROTATE -> {
                    val from = atan2(start.y - anchorY, start.x - anchorX)
                    val to = atan2(point.y - anchorY, point.x - anchorX)
                    matrix.setRotate(snapAngle((to - from) * 180 / PI.toFloat()), anchorX, anchorY)
                }
                HandleType.CORNER -> {
                    val dx = start.x - anchorX
                    val dy = start.y - anchorY
                    val along = (point.x - anchorX) * dx + (point.y - anchorY) * dy
                    val scale = (along / (dx * dx + dy * dy)).coerceAtLeast(MIN_RESIZE)
                    matrix.setScale(scale, scale, anchorX, anchorY)
                }
                HandleType.HORIZONTAL -> if (bounds.width() > 0) {
                    val scale = (point.x - anchorX) / (start.x - anchorX)
                    matrix.setScale(scale.coerceAtLeast(MIN_RESIZE), 1f, anchorX, anchorY)
                }
                HandleType.VERTICAL -> if (bounds.height() > 0) {
                    val scale = (point.y - anchorY) / (start.y - anchorY)
                    matrix.setScale(1f, scale.coerceAtLeast(MIN_RESIZE), anchorX, anchorY)
                }
            }
            show(drawing.change(ids) { it.transform(matrix) })
        }

        private fun snapAngle(angle: Float): Float {
            val snapped = (angle / SNAP_ANGLE).roundToInt() * SNAP_ANGLE
            return if (abs(angle - snapped) < SNAP_NEAR) snapped else angle
        }

        override fun onUp(point: PointF) {
            commitLive()
        }
    }

    private inner class MoveNode(
        start: PointF,
        private val shape: VectorShape,
        private val place: NodeSelection
    ) : Gesture(start) {
        override fun onMove(point: PointF) = show(
            shape.changeNode(place) { it.moveBy(point.x - start.x, point.y - start.y) }
        )

        override fun onUp(point: PointF) {
            commitLive()
        }
    }

    private inner class MoveHandle(
        start: PointF,
        private val shape: VectorShape,
        private val place: NodeSelection,
        private val isOut: Boolean
    ) : Gesture(start) {
        override fun onMove(point: PointF) = show(
            shape.changeNode(place) {
                if (isOut) it.withOut(point.x, point.y, it.isSmooth)
                else it.withIn(point.x, point.y, it.isSmooth)
            }
        )

        override fun onUp(point: PointF) {
            commitLive()
        }
    }

    private inner class AddNode(
        start: PointF,
        shape: VectorShape,
        place: VectorShape.Place
    ) : Gesture(start) {
        private val newNode = NodeSelection(place.contour, place.segment + 1)
        private val withNode = shape.copy(
            contours = shape.contours.mapIndexed { index, contour ->
                if (index == place.contour) contour.split(place.segment, place.t) else contour
            }
        )

        override fun onMove(point: PointF) = show(
            withNode.changeNode(newNode) { it.moveBy(point.x - start.x, point.y - start.y) }
        )

        override fun onUp(point: PointF) {
            selectedNode = newNode
            commit(live ?: replace(withNode))
        }
    }

    private inner class PenNode(start: PointF, shape: VectorShape?) : Gesture(start) {
        private val id = shape?.id ?: drawing.newId()
        private val before = shape?.contours?.lastOrNull()?.nodes.orEmpty()

        init {
            show(withNode(Node(start.x, start.y)))
        }

        private fun withNode(node: Node): VectorDrawing {
            val contours = listOf(Contour(before + node, false))
            return if (before.isEmpty()) {
                drawing.plus(listOf(VectorShape(id, contours, visibleStyle())))
            } else {
                drawing.change(setOf(id)) { it.copy(contours = contours) }
            }
        }

        override fun onMove(point: PointF) =
            show(withNode(Node(start.x, start.y).withOut(point.x, point.y, true)))

        override fun onUp(point: PointF) {
            penShape = id
            commitLive()
        }
    }

    private inner class ClosePath(start: PointF, private val shape: VectorShape) : Gesture(start) {
        private val nodes = shape.contours.last().nodes

        override fun onMove(point: PointF) = show(closed { it.withOut(point.x, point.y, true) })

        override fun onUp(point: PointF) {
            commit(if (moved) requireNotNull(live) else closed { it })
            penShape = null
            select(setOf(shape.id))
        }

        private fun closed(change: (Node) -> Node) = replace(
            shape.copy(
                contours = listOf(Contour(listOf(change(nodes[0])) + nodes.drop(1), true))
            )
        )
    }

    private inner class Freehand(start: PointF) : Gesture(start) {
        private val points = arrayListOf(start)
        private val id = drawing.newId()
        override val slop = 0f

        override fun onMove(point: PointF) {
            points.add(point)
            show(drawing.plus(listOf(shape(false))))
        }

        private fun shape(closed: Boolean) = VectorShape(
            id, ShapeBuilder.freehand(points, FREEHAND_TOLERANCE * unit, closed), lineStyle()
        )

        override fun onUp(point: PointF) {
            val length = points.zipWithNext { a, b -> hypot(a.x - b.x, a.y - b.y) }.sum()
            val gap = hypot(points.last().x - start.x, points.last().y - start.y)
            val closed = gap < TOUCH * unit && length > CLOSE_LENGTH * unit
            commit(drawing.plus(listOf(shape(closed))))
        }
    }

    private inner class NewShape(start: PointF, private val type: Mode) : Gesture(start) {
        private val id = drawing.newId()

        private fun withShape(to: PointF): VectorDrawing {
            val area = rectOf(start, to)
            val contours = when (type) {
                Mode.LINE -> ShapeBuilder.line(start, to)
                Mode.ELLIPSE -> ShapeBuilder.ellipse(area)
                Mode.TRIANGLE -> ShapeBuilder.triangle(area)
                Mode.STAR -> ShapeBuilder.star(area)
                Mode.HEART -> ShapeBuilder.heart(area)
                else -> ShapeBuilder.rectangle(area)
            }
            val look = if (type == Mode.LINE) lineStyle() else visibleStyle()
            return drawing.plus(listOf(VectorShape(id, contours, look)))
        }

        override fun onMove(point: PointF) = show(withShape(point))

        override fun onUp(point: PointF) {
            if (!moved) {
                // A tap makes a shape of a normal size around it
                val half = NEW_SIZE / 2 * unit
                val end = PointF(start.x + half, start.y + half)
                start.offset(-half, -half)
                commit(withShape(end))
            } else {
                commitLive()
            }
            mode = Mode.SELECT
            select(setOf(id))
        }
    }

    private fun rectOf(from: PointF, to: PointF) = RectF(
        minOf(from.x, to.x), minOf(from.y, to.y), maxOf(from.x, to.x), maxOf(from.y, to.y)
    )

    private fun visibleStyle() = when {
        style.hasFill || style.hasStroke -> style
        else -> style.copy(
            stroke = Color.BLACK, strokeWidth = style.strokeWidth.coerceAtLeast(density)
        )
    }

    /** A line has no area that could be filled. */
    private fun lineStyle() = when {
        style.hasStroke -> style.copy(fill = Color.TRANSPARENT, fillGradient = null)
        else -> visibleStyle().let {
            it.copy(
                fill = Color.TRANSPARENT,
                fillGradient = null,
                stroke = if (it.hasFill) it.fill or (0xFF shl 24) else it.stroke,
                strokeWidth = if (it.strokeWidth > 0) it.strokeWidth else DEFAULT_STROKE * density
            )
        }
    }

    private fun VectorShape.node(place: NodeSelection) =
        contours.getOrNull(place.contour)?.nodes?.getOrNull(place.node)

    private fun VectorShape.changeNode(place: NodeSelection, change: (Node) -> Node) = replace(
        withNodes(place) { nodes ->
            nodes.mapIndexed { index, node -> if (index == place.node) change(node) else node }
        }
    )

    private fun VectorShape.withNodes(place: NodeSelection, change: (List<Node>) -> List<Node>) =
        copy(
            contours = contours.mapIndexed { index, contour ->
                if (index == place.contour) contour.copy(nodes = change(contour.nodes)) else contour
            }
        )

    private fun replace(shape: VectorShape) = drawing.change(setOf(shape.id)) { shape }

    // Changes

    private fun show(newDrawing: VectorDrawing) {
        live = newDrawing
        if (onVectorLayer) {
            synchronized(model) {
                model.currentLayer?.let { VectorLayers.show(it, newDrawing) }
            }
        }
    }

    private fun commit(newDrawing: VectorDrawing) {
        val layer = model.currentLayer ?: return
        val onNewLayer = !onVectorLayer && synchronized(model) { !VectorLayers.isEmpty(layer.bitmap) }
        val command = VectorCommand(newDrawing, onNewLayer)
        running = command
        drawing = newDrawing
        if (!onVectorLayer) {
            live = newDrawing
        }
        commandManager.addCommand(command)
    }

    /** Reads the shapes of the current layer, after undo it has other ones. */
    private fun refresh() {
        if (running?.isDone == false) {
            return
        }
        running = null
        val layerDrawing = synchronized(model) { VectorLayers.drawingOf(model.currentLayer) }
        onVectorLayer = layerDrawing != null
        drawing = layerDrawing ?: VectorDrawing()
        live = null
        val ids = drawing.shapes.map { it.id }.toSet()
        if (!ids.containsAll(selection)) {
            selection = selection intersect ids
        }
        penShape = penShape?.takeIf { id ->
            drawing.find(id)?.contours?.lastOrNull()?.closed == false
        }
        selectedNode = selectedNode?.takeIf { drawing.find(selection.singleOrNull())?.node(it) != null }
        changed()
    }

    override fun resetInternalState(stateChange: Tool.StateChange) {
        if (stateChange == Tool.StateChange.RESET_INTERNAL_STATE) {
            if (gesture == null) {
                refresh()
            }
            return
        }
        cancelGesture()
        if (stateChange == Tool.StateChange.NEW_IMAGE_LOADED) {
            refresh()
        }
    }

    private fun cancelGesture() {
        if (gesture == null) {
            return
        }
        gesture = null
        selectionArea = null
        show(drawing)
        live = null
        changed()
    }

    private fun select(ids: Set<Int>) {
        selection = ids
        selectedNode = null
        drawing.shapes.lastOrNull { it.id in ids }?.let { style = it.style }
        changed()
    }

    private fun changed() {
        panel.update()
        workspace.invalidate()
    }

    private fun edit(change: (VectorDrawing) -> VectorDrawing) {
        if (running?.isDone != false && gesture == null) {
            commit(change(drawing))
            changed()
        }
    }

    // What the buttons do

    /** Selected shapes, or the path that is drawn with the pen now. */
    private val styled
        get() = selection.ifEmpty { setOfNotNull(penShape) }

    fun setFill(color: Int) = setStyle { it.copy(fill = color, fillGradient = null) }

    fun setStroke(color: Int) = setStyle {
        it.copy(
            stroke = color,
            strokeGradient = null,
            strokeWidth = if (it.strokeWidth > 0) it.strokeWidth else DEFAULT_STROKE * density
        )
    }

    private fun setStyle(change: (ShapeStyle) -> ShapeStyle) {
        style = change(style)
        if (styled.isEmpty()) {
            changed()
        } else {
            edit { it.change(styled) { shape -> shape.copy(style = change(shape.style)) } }
        }
    }

    /** Shows another width while the slider moves, [setStrokeWidth] keeps it. */
    fun previewStrokeWidth(width: Float) {
        style = style.copy(strokeWidth = width)
        if (styled.isNotEmpty() && running?.isDone != false) {
            show(
                drawing.change(styled) { it.copy(style = it.style.copy(strokeWidth = width)) }
            )
        }
        workspace.invalidate()
    }

    fun setStrokeWidth(width: Float) = setStyle { it.copy(strokeWidth = width) }

    fun toFront() = edit { it.toFront(selection) }

    fun toBack() = edit { it.toBack(selection) }

    fun duplicate() {
        val copied = drawing.shapes.filter { it.id in selection }
        val firstId = drawing.newId()
        val firstGroup = drawing.newGroup()
        val matrix = Matrix().apply { setTranslate(COPY_OFFSET * unit, COPY_OFFSET * unit) }
        val copies = copied.mapIndexed { index, shape ->
            shape.transform(matrix).copy(
                id = firstId + index, group = if (shape.group == 0) 0 else firstGroup + shape.group
            )
        }
        edit { it.plus(copies) }
        select(copies.map { it.id }.toSet())
    }

    /** Deletes the selected node, or else the selected shapes. */
    fun delete() {
        val place = selectedNode
        val shape = drawing.find(selection.singleOrNull())
        if (place != null && shape != null) {
            val smaller = shape.withNodes(place) { nodes ->
                nodes.filterIndexed { index, _ -> index != place.node }
            }
            val contours = smaller.contours.filter { it.nodes.size > 1 }
            selectedNode = null
            if (contours.isNotEmpty()) {
                edit { replace(smaller.copy(contours = contours)) }
                return
            }
        }
        val deleted = selection
        edit { it.minus(deleted) }
        select(emptySet())
    }

    val canGroup
        get() = selection.size > 1 && !isGroup
    val isGroup: Boolean
        get() {
            val groups = drawing.shapes.filter { it.id in selection }.map { it.group }.toSet()
            return selection.size > 1 && groups.size == 1 && groups.single() != 0
        }

    fun toggleGroup() {
        val group = if (isGroup) 0 else drawing.newGroup()
        edit { it.change(selection) { shape -> shape.copy(group = group) } }
    }

    val hasCorner: Boolean
        get() = selectedNode?.let { drawing.find(selection.singleOrNull())?.node(it) }
            ?.isSmooth == false

    /** Makes a corner round, or a round node to a corner. */
    fun toggleCorner() {
        val place = selectedNode ?: return
        val shape = drawing.find(selection.singleOrNull()) ?: return
        val nodes = shape.contours[place.contour].nodes
        val node = nodes[place.node]
        if (node.isSmooth) {
            edit { shape.changeNode(place) { it.corner() } }
            return
        }
        val before = nodes[(place.node + nodes.size - 1) % nodes.size]
        val after = nodes[(place.node + 1) % nodes.size]
        val directionX = after.x - before.x
        val directionY = after.y - before.y
        val length = hypot(directionX, directionY).coerceAtLeast(1f)
        val size = (hypot(node.x - before.x, node.y - before.y) +
            hypot(node.x - after.x, node.y - after.y)) / HANDLE_PART
        edit {
            shape.changeNode(place) {
                it.corner().withOut(
                    it.x + directionX / length * size, it.y + directionY / length * size, true
                )
            }
        }
    }

    val isClosed: Boolean
        get() = drawing.find(selection.singleOrNull())?.contours?.all { it.closed } == true

    fun toggleClosed() {
        val shape = drawing.find(selection.singleOrNull()) ?: return
        val close = !isClosed
        edit {
            replace(shape.copy(contours = shape.contours.map { it.copy(closed = close) }))
        }
    }

    /** The next touch of the pen starts another path. */
    fun finishPath() {
        val id = penShape ?: return
        mode = Mode.NODES
        select(setOf(id))
    }

    /** Adds the shapes of an SVG file and selects them. */
    fun insert(image: SvgImage) {
        val shapes = image.fitInto(
            workspace.width.toFloat(), workspace.height.toFloat(), drawing.newId(),
            drawing.newGroup()
        )
        mode = Mode.SELECT
        edit { it.plus(shapes) }
        select(shapes.map { it.id }.toSet())
    }

    val isBusy
        get() = running?.isDone == false || gesture != null

    override fun changePaintColor(color: Int, invalidate: Boolean) {
        super.changePaintColor(color, invalidate)
        // Also called by undo, so only new shapes get the color here
        if (selection.isEmpty() && Color.alpha(color) > 0) {
            style = if (style.hasStroke) style.copy(stroke = color) else style.copy(fill = color)
            panel.update()
        }
    }

    override fun onSaveInstanceState(bundle: Bundle?) {
        super.onSaveInstanceState(bundle)
        bundle?.putInt(MODE, mode.ordinal)
        bundle?.putIntArray(SELECTION, selection.toIntArray())
    }

    override fun onRestoreInstanceState(bundle: Bundle?) {
        super.onRestoreInstanceState(bundle)
        bundle ?: return
        mode = Mode.values()[bundle.getInt(MODE, mode.ordinal)]
        val ids = bundle.getIntArray(SELECTION)?.toSet().orEmpty()
        select(drawing.shapes.map { it.id }.filter { it in ids }.toSet())
    }

    // The canvas

    override fun draw(canvas: Canvas) {
        val shown = live ?: drawing
        if (!onVectorLayer) {
            canvas.save()
            canvas.clipRect(0, 0, workspace.width, workspace.height)
            shown.draw(canvas)
            canvas.restore()
        }
        selectionArea?.let { drawSelectionArea(canvas, it) }
        val marked = shown.shapes.filter { it.id in selection || it.id == penShape }
        if (marked.size <= MAX_MARKED) {
            line(accent, OUTLINE)
            marked.forEach { canvas.drawPath(it.path, overlay) }
        }
        if (mode == Mode.NODES || mode == Mode.PEN) {
            marked.singleOrNull()?.let { drawNodes(canvas, it) }
        } else {
            shown.bounds(selection)?.let { drawBox(canvas, it) }
        }
    }

    private fun drawSelectionArea(canvas: Canvas, area: RectF) {
        overlay.style = Paint.Style.FILL
        overlay.color = accent
        overlay.alpha = AREA_ALPHA
        canvas.drawRect(area, overlay)
        line(accent, OUTLINE)
        canvas.drawRect(area, overlay)
    }

    private fun drawBox(canvas: Canvas, bounds: RectF) {
        val margin = BOX_MARGIN * unit
        line(accent, OUTLINE)
        canvas.drawRect(
            bounds.left - margin, bounds.top - margin, bounds.right + margin, bounds.bottom + margin,
            overlay
        )
        val handles = transformHandles(bounds)
        handles.find { it.type == HandleType.ROTATE }?.let {
            canvas.drawLine(it.x, it.y, it.x, bounds.top - margin, overlay)
        }
        handles.forEach {
            val size = if (it.type == HandleType.CORNER) CORNER_SIZE else SIDE_SIZE
            drawKnob(canvas, it.x, it.y, size, it.type == HandleType.ROTATE)
        }
    }

    private fun drawNodes(canvas: Canvas, shape: VectorShape) {
        val selected = selectedNode
            ?: penShape?.let { NodeSelection(0, shape.contours[0].nodes.lastIndex) }
        selected?.let { shape.node(it) }?.takeIf { it.hasHandles }?.let {
            line(accent, OUTLINE)
            canvas.drawLine(it.inX, it.inY, it.x, it.y, overlay)
            canvas.drawLine(it.x, it.y, it.outX, it.outY, overlay)
            drawKnob(canvas, it.inX, it.inY, HANDLE_SIZE, false)
            drawKnob(canvas, it.outX, it.outY, HANDLE_SIZE, false)
        }
        shape.contours.forEachIndexed { contourIndex, contour ->
            contour.nodes.forEachIndexed { index, node ->
                val isSelected = selected == NodeSelection(contourIndex, index)
                drawKnob(canvas, node.x, node.y, NODE_SIZE, isSelected)
            }
        }
    }

    private fun drawKnob(canvas: Canvas, x: Float, y: Float, size: Float, filled: Boolean) {
        overlay.style = Paint.Style.FILL
        overlay.color = if (filled) accent else Color.WHITE
        canvas.drawCircle(x, y, size * unit, overlay)
        line(if (filled) Color.WHITE else accent, KNOB_LINE)
        canvas.drawCircle(x, y, size * unit, overlay)
    }

    private fun line(color: Int, width: Float) {
        overlay.style = Paint.Style.STROKE
        overlay.color = color
        overlay.strokeWidth = width * unit
    }

    companion object {
        private const val MODE = "vector_mode"
        private const val SELECTION = "vector_selection"

        // In density-independent pixels
        @VisibleForTesting
        const val DEFAULT_STROKE = 4f
        private const val SLOP = 6f
        private const val TOUCH = 20f
        private const val BOX_MARGIN = 8f
        private const val ROTATE_DISTANCE = 32f
        private const val MIN_SIDE = 40f
        private const val NEW_SIZE = 120f
        private const val COPY_OFFSET = 16f
        private const val FREEHAND_TOLERANCE = 1.2f
        private const val CLOSE_LENGTH = 80f
        private const val OUTLINE = 1.5f
        private const val KNOB_LINE = 2f
        private const val CORNER_SIZE = 7f
        private const val SIDE_SIZE = 6f
        private const val NODE_SIZE = 6f
        private const val HANDLE_SIZE = 5f

        // The canvas is white in the dark theme too
        private const val ACCENT_RED = 0x2F
        private const val ACCENT_GREEN = 0x62
        private const val ACCENT_BLUE = 0xF0
        private const val AREA_ALPHA = 40
        private const val HANDLE_PART = 6
        private const val MIN_RESIZE = 0.02f
        private const val SNAP_ANGLE = 45f
        private const val SNAP_NEAR = 4f
        private const val MIN_SCALE = 0.01f
        private const val MAX_MARKED = 300
    }
}

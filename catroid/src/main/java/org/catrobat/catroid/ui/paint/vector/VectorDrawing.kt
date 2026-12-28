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
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

/** A point of a path with the handles that bend the lines before and after it. */
data class Node(
    val x: Float,
    val y: Float,
    val inX: Float = x,
    val inY: Float = y,
    val outX: Float = x,
    val outY: Float = y
) {
    val hasHandles
        get() = inX != x || inY != y || outX != x || outY != y

    /** Whether both handles are on one line, so there is no corner at this node. */
    val isSmooth: Boolean
        get() {
            val inSize = hypot(inX - x, inY - y)
            val outSize = hypot(outX - x, outY - y)
            if (inSize < TINY || outSize < TINY) {
                return false
            }
            val cross = (inX - x) * (outY - y) - (inY - y) * (outX - x)
            val along = (inX - x) * (outX - x) + (inY - y) * (outY - y)
            return along < 0 && abs(cross) < inSize * outSize * STRAIGHT
        }

    fun moveBy(dx: Float, dy: Float) =
        Node(x + dx, y + dy, inX + dx, inY + dy, outX + dx, outY + dy)

    /** Moves the handle after this node, and the other one too if there should be no corner. */
    fun withOut(toX: Float, toY: Float, keepSmooth: Boolean): Node {
        if (!keepSmooth) {
            return copy(outX = toX, outY = toY)
        }
        val size = hypot(toX - x, toY - y)
        val inSize = hypot(inX - x, inY - y).let { if (it < TINY) size else it }
        val part = if (size < TINY) 0f else inSize / size
        return copy(outX = toX, outY = toY, inX = x - (toX - x) * part, inY = y - (toY - y) * part)
    }

    fun withIn(toX: Float, toY: Float, keepSmooth: Boolean): Node =
        reversed().withOut(toX, toY, keepSmooth).reversed()

    fun corner() = Node(x, y)

    fun reversed() = Node(x, y, outX, outY, inX, inY)

    fun transform(matrix: Matrix): Node {
        val points = floatArrayOf(x, y, inX, inY, outX, outY)
        matrix.mapPoints(points)
        return Node(points[0], points[1], points[2], points[3], points[4], points[5])
    }

    companion object {
        const val TINY = 0.01f
        private const val STRAIGHT = 0.05f
    }
}

/** A line through nodes. */
data class Contour(val nodes: List<Node>, val closed: Boolean) {
    /** Number of lines between the nodes. */
    val segments
        get() = if (closed) nodes.size else nodes.size - 1

    fun addTo(path: Path) {
        val first = nodes.firstOrNull() ?: return
        path.moveTo(first.x, first.y)
        if (nodes.size == 1) {
            // A line without length shows as a dot
            path.lineTo(first.x, first.y)
        }
        for (index in 0 until segments) {
            val from = nodes[index]
            val to = nodes[(index + 1) % nodes.size]
            if (from.outX == from.x && from.outY == from.y && to.inX == to.x && to.inY == to.y) {
                path.lineTo(to.x, to.y)
            } else {
                path.cubicTo(from.outX, from.outY, to.inX, to.inY, to.x, to.y)
            }
        }
        if (closed) {
            path.close()
        }
    }

    fun point(segment: Int, t: Float): PointF {
        val from = nodes[segment]
        val to = nodes[(segment + 1) % nodes.size]
        val s = 1 - t
        fun value(a: Float, b: Float, c: Float, d: Float) =
            s * s * s * a + 3 * s * s * t * b + 3 * s * t * t * c + t * t * t * d
        return PointF(
            value(from.x, from.outX, to.inX, to.x),
            value(from.y, from.outY, to.inY, to.y)
        )
    }

    /** Adds a node in the middle of a line without changing its shape. */
    fun split(segment: Int, t: Float): Contour {
        val from = nodes[segment]
        val next = (segment + 1) % nodes.size
        val to = nodes[next]
        fun mix(a: Float, b: Float) = a + (b - a) * t
        val ax = mix(from.x, from.outX)
        val ay = mix(from.y, from.outY)
        val bx = mix(from.outX, to.inX)
        val by = mix(from.outY, to.inY)
        val cx = mix(to.inX, to.x)
        val cy = mix(to.inY, to.y)
        val inX = mix(ax, bx)
        val inY = mix(ay, by)
        val outX = mix(bx, cx)
        val outY = mix(by, cy)
        val newNodes = nodes.toMutableList()
        val straight = !from.hasOut && !to.hasIn
        if (!straight) {
            newNodes[segment] = from.copy(outX = ax, outY = ay)
            newNodes[next] = newNodes[next].copy(inX = cx, inY = cy)
        }
        val middle = Node(mix(inX, outX), mix(inY, outY), inX, inY, outX, outY)
        newNodes.add(segment + 1, if (straight) middle.corner() else middle)
        return copy(nodes = newNodes)
    }

    private val Node.hasOut
        get() = outX != x || outY != y
    private val Node.hasIn
        get() = inX != x || inY != y
}

/**
 * Colors along a line or circle. [matrix] puts the line from (0, 0) to (1, 0), or the circle
 * around (0, 0) with the radius 1, on the canvas.
 */
class Gradient(
    val radial: Boolean,
    val colors: IntArray,
    val stops: FloatArray,
    val matrix: FloatArray
) {
    fun shader(): Shader {
        val shader = if (radial) {
            RadialGradient(0f, 0f, 1f, colors, stops, Shader.TileMode.CLAMP)
        } else {
            LinearGradient(0f, 0f, 1f, 0f, colors, stops, Shader.TileMode.CLAMP)
        }
        shader.setLocalMatrix(Matrix().apply { setValues(matrix) })
        return shader
    }

    fun transform(change: Matrix): Gradient {
        val newMatrix = Matrix().apply {
            setValues(matrix)
            postConcat(change)
        }
        return Gradient(
            radial, colors, stops, FloatArray(MATRIX_VALUES).also { newMatrix.getValues(it) }
        )
    }

    companion object {
        const val MATRIX_VALUES = 9
    }
}

/** What a shape looks like. A transparent color draws nothing. */
data class ShapeStyle(
    val fill: Int = Color.TRANSPARENT,
    val stroke: Int = Color.TRANSPARENT,
    val strokeWidth: Float = 0f,
    val cap: Paint.Cap = Paint.Cap.ROUND,
    val join: Paint.Join = Paint.Join.ROUND,
    val evenOdd: Boolean = false,
    val fillGradient: Gradient? = null,
    val strokeGradient: Gradient? = null
) {
    val hasFill
        get() = fillGradient != null || Color.alpha(fill) > 0
    val hasStroke
        get() = strokeWidth > 0 && (strokeGradient != null || Color.alpha(stroke) > 0)
}

/** One object of a drawing. Shapes with the same [group] are selected together, 0 is no group. */
data class VectorShape(
    val id: Int,
    val contours: List<Contour>,
    val style: ShapeStyle,
    val group: Int = 0
) {
    val path: Path by lazy {
        Path().also { path ->
            contours.forEach { it.addTo(path) }
            path.fillType =
                if (style.evenOdd) Path.FillType.EVEN_ODD else Path.FillType.WINDING
        }
    }

    /** The place of the lines, without their width. */
    val bounds: RectF by lazy {
        val bounds = RectF()
        path.computeBounds(bounds, true)
        bounds
    }

    fun draw(canvas: Canvas) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (style.hasFill) {
            paint.style = Paint.Style.FILL
            paint.color = if (style.fillGradient != null) Color.BLACK else style.fill
            paint.shader = style.fillGradient?.shader()
            canvas.drawPath(path, paint)
        }
        if (style.hasStroke) {
            paint.style = Paint.Style.STROKE
            paint.color = if (style.strokeGradient != null) Color.BLACK else style.stroke
            paint.shader = style.strokeGradient?.shader()
            paint.strokeWidth = style.strokeWidth
            paint.strokeCap = style.cap
            paint.strokeJoin = style.join
            canvas.drawPath(path, paint)
        }
    }

    fun transform(matrix: Matrix): VectorShape {
        val values = FloatArray(Gradient.MATRIX_VALUES)
        matrix.getValues(values)
        val scale = sqrt(
            abs(
                values[Matrix.MSCALE_X] * values[Matrix.MSCALE_Y] -
                    values[Matrix.MSKEW_X] * values[Matrix.MSKEW_Y]
            )
        )
        return copy(
            contours = contours.map { contour ->
                contour.copy(nodes = contour.nodes.map { it.transform(matrix) })
            },
            style = style.copy(
                strokeWidth = style.strokeWidth * scale,
                fillGradient = style.fillGradient?.transform(matrix),
                strokeGradient = style.strokeGradient?.transform(matrix)
            )
        )
    }

    /** How far a point is away from the lines, and where on them the nearest place is. */
    fun nearestPlace(x: Float, y: Float): Place? {
        var nearest: Place? = null
        contours.forEachIndexed { contourIndex, contour ->
            for (segment in 0 until contour.segments) {
                for (part in 0..SEARCH_PARTS) {
                    val t = part.toFloat() / SEARCH_PARTS
                    val point = contour.point(segment, t)
                    val distance = hypot(point.x - x, point.y - y)
                    if (nearest == null || distance < requireNotNull(nearest).distance) {
                        nearest = Place(contourIndex, segment, t, distance)
                    }
                }
            }
            if (contour.nodes.size == 1) {
                val node = contour.nodes[0]
                nearest = nearest ?: Place(contourIndex, 0, 0f, hypot(node.x - x, node.y - y))
            }
        }
        return nearest
    }

    /** Whether the point is in the area inside of the lines. */
    fun surrounds(x: Float, y: Float): Boolean {
        val touched = Path()
        touched.addCircle(x, y, 1f, Path.Direction.CW)
        return touched.op(path, Path.Op.INTERSECT) && !touched.isEmpty
    }

    class Place(val contour: Int, val segment: Int, val t: Float, val distance: Float)

    private companion object {
        const val SEARCH_PARTS = 32
    }
}

/** All shapes of a vector layer, the last one is on top. Drawings never change, edits copy. */
class VectorDrawing(val shapes: List<VectorShape> = emptyList()) {

    fun draw(canvas: Canvas) = shapes.forEach { it.draw(canvas) }

    fun find(id: Int?): VectorShape? = shapes.find { it.id == id }

    fun newId(): Int = (shapes.maxOfOrNull { it.id } ?: 0) + 1

    fun newGroup(): Int = (shapes.maxOfOrNull { it.group } ?: 0) + 1

    fun plus(newShapes: List<VectorShape>) = VectorDrawing(shapes + newShapes)

    fun minus(ids: Set<Int>) = VectorDrawing(shapes.filter { it.id !in ids })

    fun change(ids: Set<Int>, change: (VectorShape) -> VectorShape) =
        VectorDrawing(shapes.map { if (it.id in ids) change(it) else it })

    fun toFront(ids: Set<Int>) =
        VectorDrawing(shapes.filter { it.id !in ids } + shapes.filter { it.id in ids })

    fun toBack(ids: Set<Int>) =
        VectorDrawing(shapes.filter { it.id in ids } + shapes.filter { it.id !in ids })

    fun bounds(ids: Set<Int>): RectF? {
        var all: RectF? = null
        for (shape in shapes) {
            if (shape.id in ids) {
                val bounds = shape.bounds
                all = all?.apply {
                    // union() ignores lines without width
                    set(
                        minOf(left, bounds.left), minOf(top, bounds.top),
                        maxOf(right, bounds.right), maxOf(bottom, bounds.bottom)
                    )
                } ?: RectF(bounds)
            }
        }
        return all
    }

    /** The topmost shape at a point. Lines are found before the empty areas inside of them. */
    fun shapeAt(x: Float, y: Float, tolerance: Float): VectorShape? {
        val near = shapes.asReversed().filter {
            val margin = tolerance + it.style.strokeWidth / 2
            x > it.bounds.left - margin && x < it.bounds.right + margin &&
                y > it.bounds.top - margin && y < it.bounds.bottom + margin
        }
        return near.find { shape ->
            val nearLine = shape.nearestPlace(x, y)
                ?.let { it.distance < tolerance + shape.style.strokeWidth / 2 } ?: false
            nearLine || shape.style.hasFill && shape.surrounds(x, y)
        } ?: near.find { it.surrounds(x, y) }
    }
}

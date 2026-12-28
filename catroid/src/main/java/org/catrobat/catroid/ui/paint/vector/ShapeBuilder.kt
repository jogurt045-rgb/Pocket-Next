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

import android.graphics.PointF
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Makes the nodes of new shapes. */
object ShapeBuilder {
    /** Length of the handles that bend four lines to a circle with the radius 1. */
    private const val CIRCLE = 0.5522848f
    private const val STAR_INNER = 0.42f
    private const val CURVE = 1 / 6f

    fun line(from: PointF, to: PointF) =
        listOf(Contour(listOf(Node(from.x, from.y), Node(to.x, to.y)), false))

    fun rectangle(area: RectF) = polygon(
        area, listOf(0f to 0f, 1f to 0f, 1f to 1f, 0f to 1f)
    )

    fun triangle(area: RectF) = polygon(area, listOf(0.5f to 0f, 1f to 1f, 0f to 1f))

    fun star(area: RectF) = polygon(
        area,
        List(10) { index ->
            val radius = if (index % 2 == 0) 0.5f else 0.5f * STAR_INNER
            val angle = index * PI.toFloat() / 5 - PI.toFloat() / 2
            0.5f + radius * cos(angle) to 0.5f + radius * sin(angle)
        }
    )

    fun ellipse(area: RectF): List<Contour> {
        val x = area.centerX()
        val y = area.centerY()
        val handleX = area.width() / 2 * CIRCLE
        val handleY = area.height() / 2 * CIRCLE
        return listOf(
            Contour(
                listOf(
                    Node(x, area.top, x - handleX, area.top, x + handleX, area.top),
                    Node(area.right, y, area.right, y - handleY, area.right, y + handleY),
                    Node(x, area.bottom, x + handleX, area.bottom, x - handleX, area.bottom),
                    Node(area.left, y, area.left, y + handleY, area.left, y - handleY)
                ),
                true
            )
        )
    }

    fun heart(area: RectF): List<Contour> {
        fun node(vararg values: Float) = Node(
            area.left + values[0] * area.width(), area.top + values[1] * area.height(),
            area.left + values[2] * area.width(), area.top + values[3] * area.height(),
            area.left + values[4] * area.width(), area.top + values[5] * area.height()
        )
        return listOf(
            Contour(
                listOf(
                    node(0.5f, 0.24f, 0.43f, 0.06f, 0.57f, 0.06f),
                    node(1f, 0.3f, 0.98f, -0.08f, 1.02f, 0.62f),
                    node(0.5f, 1f, 0.72f, 0.84f, 0.28f, 0.84f),
                    node(0f, 0.3f, -0.02f, 0.62f, 0.02f, -0.08f)
                ),
                true
            )
        )
    }

    /** A smooth line through [points] with as few nodes as possible. */
    fun freehand(points: List<PointF>, tolerance: Float, closed: Boolean): List<Contour> {
        val important = simplify(points, tolerance).let {
            if (closed && it.size > 3) it.dropLast(1) else it
        }
        val isClosed = closed && important.size > 2
        val nodes = important.mapIndexed { index, point ->
            val before = important.getOrNull(index - 1) ?: if (isClosed) important.last() else point
            val after = important.getOrNull(index + 1) ?: if (isClosed) important.first() else point
            val directionX = after.x - before.x
            val directionY = after.y - before.y
            // Long handles at short lines would make loops
            val whole = hypot(point.x - before.x, point.y - before.y) +
                hypot(after.x - point.x, after.y - point.y)
            val inPart = if (whole == 0f) 0f
            else hypot(point.x - before.x, point.y - before.y) / whole * 2 * CURVE
            val outPart = if (whole == 0f) 0f else 2 * CURVE - inPart
            Node(
                point.x, point.y,
                point.x - directionX * inPart, point.y - directionY * inPart,
                point.x + directionX * outPart, point.y + directionY * outPart
            )
        }
        return listOf(Contour(nodes, isClosed))
    }

    /** Leaves out points that are nearly on a line with the others (Ramer, Douglas, Peucker). */
    fun simplify(points: List<PointF>, tolerance: Float): List<PointF> {
        if (points.size < 3) {
            return points
        }
        val keep = BooleanArray(points.size)
        keep[0] = true
        keep[points.lastIndex] = true
        val open = ArrayDeque(listOf(0 to points.lastIndex))
        while (open.isNotEmpty()) {
            val (from, to) = open.removeLast()
            var farthest = -1
            var farthestDistance = tolerance
            for (index in from + 1 until to) {
                val distance = distance(points[index], points[from], points[to])
                if (distance > farthestDistance) {
                    farthest = index
                    farthestDistance = distance
                }
            }
            if (farthest >= 0) {
                keep[farthest] = true
                open.addLast(from to farthest)
                open.addLast(farthest to to)
            }
        }
        return points.filterIndexed { index, _ -> keep[index] }
    }

    private fun distance(point: PointF, from: PointF, to: PointF): Float {
        val length = hypot(to.x - from.x, to.y - from.y)
        if (length == 0f) {
            return hypot(point.x - from.x, point.y - from.y)
        }
        return abs(
            (to.x - from.x) * (from.y - point.y) - (from.x - point.x) * (to.y - from.y)
        ) / length
    }

    private fun polygon(area: RectF, points: List<Pair<Float, Float>>) = listOf(
        Contour(
            points.map { (x, y) ->
                Node(area.left + x * area.width(), area.top + y * area.height())
            },
            true
        )
    )
}

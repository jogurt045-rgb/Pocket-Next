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
package org.catrobat.catroid.ui.tutorial

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import androidx.core.graphics.ColorUtils
import kotlin.math.cos
import kotlin.math.sin

/** A place in the small world of a picture. The axes are the same as in the real 3D world. */
internal data class Spot(val x: Float, val y: Float, val z: Float)

/**
 * Draws boxes and balls in perspective with nothing but a canvas. That is enough for the moving pictures of the
 * tutorial, which therefore need neither files nor the graphics chip.
 */
internal class SketchWorld(private val canvas: Canvas, private val width: Float, private val height: Float) {
    /** Where the camera stands, in degrees around the target, and how far away it is. */
    var turn = 28f
    var tilt = 24f
    var distance = 13f
    var target = Spot(0f, 1f, 0f)

    private class Shape(val depth: Float, val draw: () -> Unit)

    private val shapes = ArrayList<Shape>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    private fun toCamera(spot: Spot): Spot {
        val x = spot.x - target.x
        val y = spot.y - target.y
        val z = spot.z - target.z
        val near = x * sin(turn) + z * cos(turn)
        return Spot(x * cos(turn) - z * sin(turn), y * cos(tilt) - near * sin(tilt), y * sin(tilt) + near * cos(tilt))
    }

    private fun scaleAt(depth: Float) = height * LENS / (distance - depth).coerceAtLeast(NEAREST)

    fun project(spot: Spot): PointF {
        val seen = toCamera(spot)
        val scale = scaleAt(seen.z)
        return PointF(width / 2 + seen.x * scale, height * MIDDLE - seen.y * scale)
    }

    /** How many pixels one unit is at this place. */
    fun scaleAt(spot: Spot) = scaleAt(toCamera(spot).z)

    fun line(from: Spot, to: Spot, color: Int, thickness: Float) {
        val start = project(from)
        val end = project(to)
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = thickness
        paint.color = color
        canvas.drawLine(start.x, start.y, end.x, end.y, paint)
    }

    fun floor(size: Int, fill: Int, lines: Int, thickness: Float) {
        val edge = size.toFloat()
        polygon(listOf(Spot(-edge, 0f, -edge), Spot(edge, 0f, -edge), Spot(edge, 0f, edge), Spot(-edge, 0f, edge)), fill)
        for (index in -size..size) {
            line(Spot(index.toFloat(), 0f, -edge), Spot(index.toFloat(), 0f, edge), lines, thickness)
            line(Spot(-edge, 0f, index.toFloat()), Spot(edge, 0f, index.toFloat()), lines, thickness)
        }
    }

    fun polygon(corners: List<Spot>, color: Int) {
        path.rewind()
        corners.map(::project).forEachIndexed { index, point ->
            if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
        }
        path.close()
        paint.style = Paint.Style.FILL
        paint.color = color
        canvas.drawPath(path, paint)
    }

    /** The shadow of something round. Higher things have a smaller and weaker one. */
    fun shadow(at: Spot, radius: Float, color: Int = Color.BLACK) {
        val fade = 1 / (1 + at.y)
        val around = (0 until CORNERS).map { it * FULL / CORNERS }
            .map { Spot(at.x + cos(it) * radius, 0f, at.z + sin(it) * radius) }
        polygon(around, ColorUtils.setAlphaComponent(color, (SHADOW * fade).toInt()))
    }

    /** A box that stands on [at] and is turned around the vertical axis. */
    fun box(at: Spot, size: Spot, color: Int, turned: Float = 0f, outline: Int? = null) {
        val corners = (0 until 8).map { index ->
            val x = if (index and 1 == 0) -size.x / 2 else size.x / 2
            val z = if (index and 4 == 0) -size.z / 2 else size.z / 2
            Spot(
                at.x + x * cos(turned) + z * sin(turned), at.y + if (index and 2 == 0) 0f else size.y,
                at.z - x * sin(turned) + z * cos(turned)
            )
        }
        for ((face, light) in FACES) {
            val spots = face.map(corners::get)
            if (isSeen(spots.map(::project))) {
                val depth = spots.map { toCamera(it).z }.average().toFloat()
                shapes.add(Shape(depth) {
                    polygon(spots, shade(color, light))
                    outline?.let { frame(spots, it) }
                })
            }
        }
    }

    private fun isSeen(points: List<PointF>): Boolean {
        val (first, second, third) = points
        return (second.x - first.x) * (third.y - first.y) - (second.y - first.y) * (third.x - first.x) < 0
    }

    private fun frame(spots: List<Spot>, color: Int) = spots.indices.forEach {
        line(spots[it], spots[(it + 1) % spots.size], color, height * FRAME)
    }

    /** A ball with its middle at [at]. */
    fun ball(at: Spot, radius: Float, color: Int) {
        shapes.add(Shape(toCamera(at).z) {
            val middle = project(at)
            val size = radius * scaleAt(at)
            paint.style = Paint.Style.FILL
            paint.color = shade(color, DARK)
            canvas.drawCircle(middle.x, middle.y, size, paint)
            paint.color = color
            canvas.drawCircle(middle.x - size * SHINE_MOVED, middle.y - size * SHINE_MOVED, size * LIT, paint)
            paint.color = ColorUtils.setAlphaComponent(Color.WHITE, SHINE)
            canvas.drawCircle(middle.x - size * SHINE_AT, middle.y - size * SHINE_AT, size * SHINE_SIZE, paint)
        })
    }

    /** Draws all boxes and balls, the nearest ones last. */
    fun finish() {
        shapes.sortedBy { it.depth }.forEach { it.draw() }
        shapes.clear()
    }

    companion object {
        private const val LENS = 1.35f
        private const val MIDDLE = 0.56f
        private const val NEAREST = 0.5f
        private const val CORNERS = 24
        private const val FULL = 360f
        private const val SHADOW = 80
        private const val FRAME = 0.008f
        private const val DARK = 0.72f
        private const val LIT = 0.86f
        private const val SHINE = 120
        private const val SHINE_MOVED = 0.1f
        private const val SHINE_AT = 0.38f
        private const val SHINE_SIZE = 0.2f

        /** The corners of each side, seen from outside, and how bright it is. */
        private val FACES = listOf(
            listOf(2, 6, 7, 3) to 1.12f, listOf(0, 1, 5, 4) to 0.5f,
            listOf(4, 5, 7, 6) to 0.94f, listOf(1, 0, 2, 3) to 0.7f,
            listOf(5, 1, 3, 7) to 0.78f, listOf(0, 4, 6, 2) to 0.84f
        )

        private fun sin(degrees: Float) = sin(Math.toRadians(degrees.toDouble())).toFloat()

        private fun cos(degrees: Float) = cos(Math.toRadians(degrees.toDouble())).toFloat()

        fun shade(color: Int, light: Float): Int = if (light > 1f) {
            ColorUtils.blendARGB(color, Color.WHITE, (light - 1f) * 2)
        } else {
            ColorUtils.blendARGB(Color.BLACK, color, light)
        }
    }
}

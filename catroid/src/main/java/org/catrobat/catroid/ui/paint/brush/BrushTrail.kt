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

import android.graphics.RectF
import kotlin.math.ceil
import kotlin.math.hypot

/**
 * The way a finger went over the canvas: a smooth curve through the touched points, divided into
 * samples with the same distance to each other. Brushes put their dabs and strands on the samples.
 */
class BrushTrail(val step: Float) {

    var count = 0
        private set
    val length: Float
        get() = (count - 1).coerceAtLeast(0) * step

    private var samples = FloatArray(VALUES * INITIAL_CAPACITY)
    private val bounds = RectF()

    private var penX = 0f
    private var penY = 0f
    private var middleX = 0f
    private var middleY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var directionX = 1f
    private var directionY = 0f
    private var speed = 0f
    private var untilNextSample = 0f

    fun x(index: Int) = samples[index * VALUES]
    fun y(index: Int) = samples[index * VALUES + 1]
    fun directionX(index: Int) = samples[index * VALUES + 2]
    fun directionY(index: Int) = samples[index * VALUES + 3]

    /** From 0 for a resting finger to 1 for a fast one. */
    fun speed(index: Int) = samples[index * VALUES + 4]

    fun bounds(margin: Float) = RectF(bounds).apply { inset(-margin, -margin) }

    fun add(x: Float, y: Float) {
        if (count == 0) {
            penX = x
            penY = y
            middleX = x
            middleY = y
            bounds.set(x, y, x, y)
            addSample(x, y)
        } else {
            val distance = hypot(x - lastX, y - lastY)
            speed += ((distance / FAST).coerceAtMost(1f) - speed) * SPEED_CHANGE
            val newMiddleX = (lastX + x) / 2
            val newMiddleY = (lastY + y) / 2
            curveTo(lastX, lastY, newMiddleX, newMiddleY)
            middleX = newMiddleX
            middleY = newMiddleY
        }
        lastX = x
        lastY = y
    }

    /** Adds the rest of the way to the last point, and makes a tap [minLength] long. */
    fun finish(minLength: Float) {
        lineTo(lastX, lastY)
        if (length < minLength) {
            lineTo(penX + directionX * (minLength - length + step), penY + directionY * minLength)
        }
    }

    private fun curveTo(controlX: Float, controlY: Float, x: Float, y: Float) {
        val fromX = middleX
        val fromY = middleY
        val parts = ceil(
            (hypot(controlX - fromX, controlY - fromY) + hypot(x - controlX, y - controlY)) /
                CURVE_PART
        ).toInt().coerceAtLeast(1)
        for (part in 1..parts) {
            val t = part.toFloat() / parts
            val s = 1 - t
            lineTo(
                s * s * fromX + 2 * s * t * controlX + t * t * x,
                s * s * fromY + 2 * s * t * controlY + t * t * y
            )
        }
    }

    private fun lineTo(x: Float, y: Float) {
        val distance = hypot(x - penX, y - penY)
        if (distance == 0f) {
            return
        }
        turnTo((x - penX) / distance, (y - penY) / distance, distance)
        var position = untilNextSample
        while (position <= distance) {
            val t = position / distance
            addSample(penX + (x - penX) * t, penY + (y - penY) * t)
            position += step
        }
        untilNextSample = position - distance
        penX = x
        penY = y
    }

    /** Turns smoothly, the points of a slow finger go in few directions only. */
    private fun turnTo(x: Float, y: Float, distance: Float) {
        val change = if (count <= 1) 1f else (distance / TURN_DISTANCE).coerceAtMost(1f)
        val newX = directionX + (x - directionX) * change
        val newY = directionY + (y - directionY) * change
        val size = hypot(newX, newY)
        directionX = if (size < MIN_DIRECTION) x else newX / size
        directionY = if (size < MIN_DIRECTION) y else newY / size
    }

    private fun addSample(x: Float, y: Float) {
        if (count == 1) {
            samples[2] = directionX
            samples[3] = directionY
        }
        val index = count * VALUES
        if (index == samples.size) {
            samples = samples.copyOf(samples.size * 2)
        }
        samples[index] = x
        samples[index + 1] = y
        samples[index + 2] = directionX
        samples[index + 3] = directionY
        samples[index + 4] = speed
        bounds.union(x, y)
        count++
        if (count == 1) {
            untilNextSample = step
        }
    }

    private companion object {
        const val VALUES = 5
        const val INITIAL_CAPACITY = 256
        const val CURVE_PART = 4f
        const val FAST = 48f
        const val SPEED_CHANGE = 0.25f
        const val TURN_DISTANCE = 12f
        const val MIN_DIRECTION = 0.05f
    }
}

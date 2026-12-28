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
import android.graphics.Matrix
import android.graphics.Path
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

/** Random numbers that are the same each time a stroke is drawn, for example after undo. */
internal object Noise {
    /** From 0 to 1. */
    fun at(a: Int, b: Int, c: Int = 0): Float {
        var hash = a * 374761393 + b * 668265263 + c * 2147483629
        hash = (hash xor (hash ushr 13)) * 1274126177
        hash = (hash xor (hash ushr 16)) * 668265263
        return ((hash xor (hash ushr 15)) and 0xFFFFFF) / 16777216f
    }

    /** From -1 to 1. */
    fun around(a: Int, b: Int, c: Int = 0) = at(a, b, c) * 2 - 1

    /** Changes slowly with [x]. */
    fun line(x: Float, salt: Int): Float {
        val start = floor(x).toInt()
        val t = smooth(x - start)
        return at(start, salt) * (1 - t) + at(start + 1, salt) * t
    }

    /** Changes slowly with [x] and [y] and repeats after [period]. */
    fun plane(x: Float, y: Float, period: Int, salt: Int): Float {
        val left = floor(x).toInt()
        val top = floor(y).toInt()
        val tx = smooth(x - left)
        val ty = smooth(y - top)
        fun value(column: Int, row: Int) =
            at(Math.floorMod(column, period), Math.floorMod(row, period), salt)
        return (value(left, top) * (1 - tx) + value(left + 1, top) * tx) * (1 - ty) +
            (value(left, top + 1) * (1 - tx) + value(left + 1, top + 1) * tx) * ty
    }

    /** A cloud with big and small parts. */
    fun cloud(x: Float, y: Float, cells: Int, salt: Int): Float =
        plane(x * cells, y * cells, cells, salt) * 0.5f +
            plane(x * cells * 2, y * cells * 2, cells * 2, salt + 1) * 0.3f +
            plane(x * cells * 4, y * cells * 4, cells * 4, salt + 2) * 0.2f

    private fun smooth(t: Float) = t * t * (3 - 2 * t)
}

/** What a brush leaves on the canvas in one place. */
sealed class BrushTip

/** A shape around the origin, one unit large. With a [line] it is an outline of that width. */
class ShapeTip(val line: Float = 0f, build: Path.() -> Unit) : BrushTip() {
    val path: Path by lazy { Path().apply(build) }
}

/** A soft or rough spot. [alpha] gets a place between -1 and 1. */
class SpotTip(alpha: (Float, Float) -> Float) : BrushTip() {
    val bitmap: Bitmap by lazy {
        alphaBitmap(SIZE) { x, y ->
            val alphaOfPlace = alpha((x + 0.5f) / SIZE * 2 - 1, (y + 0.5f) / SIZE * 2 - 1)
            // Nothing touches the edge, turned spots would show it
            if (x == 0 || y == 0 || x == SIZE - 1 || y == SIZE - 1) 0f else alphaOfPlace
        }
    }

    companion object {
        const val SIZE = 96
    }
}

/** The structure of the paper, it stays in place below all strokes. */
class Grain(private val alpha: () -> (Int, Int) -> Float) {
    val bitmap: Bitmap by lazy { alphaBitmap(SIZE, alpha()) }

    companion object {
        const val SIZE = 256
    }
}

/** Round grains without a direction, from about 0 to 1. They repeat after [Grain.SIZE]. */
private class RoundNoise(radius: Int, salt: Int) {
    private val values: FloatArray

    init {
        val from = FloatArray(Grain.SIZE * Grain.SIZE) { Noise.around(it, salt) }
        val to = FloatArray(from.size)
        // Three averages after another are nearly round
        repeat(if (radius > 0) 3 else 0) {
            average(from, to, 1, Grain.SIZE, radius)
            average(to, from, Grain.SIZE, 1, radius)
        }
        val contrast = 1 / kotlin.math.sqrt(from.sumOf { it.toDouble() * it } / from.size).toFloat()
        for (index in from.indices) {
            to[index] = 0.5f + from[index] * contrast * DEVIATION
        }
        values = to
    }

    private fun average(from: FloatArray, to: FloatArray, step: Int, line: Int, radius: Int) {
        val mask = Grain.SIZE - 1
        for (row in 0 until Grain.SIZE) {
            var sum = 0f
            for (offset in -radius..radius) {
                sum += from[row * line + (offset and mask) * step]
            }
            for (index in 0 until Grain.SIZE) {
                to[row * line + index * step] = sum / (2 * radius + 1)
                sum += from[row * line + (index + radius + 1 and mask) * step] -
                    from[row * line + (index - radius and mask) * step]
            }
        }
    }

    operator fun get(x: Int, y: Int) = values[y * Grain.SIZE + x]

    private companion object {
        const val DEVIATION = 0.22f
    }
}

private fun alphaBitmap(size: Int, alpha: (Int, Int) -> Float): Bitmap {
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ALPHA_8)
    val pixels = ByteArray(bitmap.rowBytes * size)
    for (y in 0 until size) {
        for (x in 0 until size) {
            pixels[y * bitmap.rowBytes + x] = (alpha(x, y).coerceIn(0f, 1f) * 255).toInt().toByte()
        }
    }
    bitmap.copyPixelsFromBuffer(ByteBuffer.wrap(pixels))
    return bitmap
}

internal object Tips {
    val round = ShapeTip { addCircle(0f, 0f, 0.5f, Path.Direction.CW) }
    val square = ShapeTip { addRoundRect(-0.5f, -0.5f, 0.5f, 0.5f, 0.12f, 0.12f, Path.Direction.CW) }
    val pixel = ShapeTip { addRect(-0.5f, -0.5f, 0.5f, 0.5f, Path.Direction.CW) }
    val ring = ShapeTip(line = 0.08f) { addCircle(0f, 0f, 0.44f, Path.Direction.CW) }
    val bubble = ShapeTip(line = 0.06f) {
        addCircle(0f, 0f, 0.45f, Path.Direction.CW)
        addArc(-0.28f, -0.28f, 0.28f, 0.28f, 190f, 60f)
    }
    val link = ShapeTip(line = 0.17f) {
        addRoundRect(-0.5f, -0.24f, 0.5f, 0.24f, 0.24f, 0.24f, Path.Direction.CW)
    }
    val star = ShapeTip { star(5, 0.5f, 0.22f) }
    val spark = ShapeTip {
        moveTo(0f, -0.5f)
        for (side in 0 until 4) {
            val angle = side * PI.toFloat() / 2
            quadTo(0f, 0f, 0.5f * cos(angle), 0.5f * sin(angle))
        }
        close()
    }
    val heart = ShapeTip {
        moveTo(0f, 0.45f)
        cubicTo(-0.75f, -0.05f, -0.4f, -0.62f, 0f, -0.25f)
        cubicTo(0.4f, -0.62f, 0.75f, -0.05f, 0f, 0.45f)
        close()
    }
    val leaf = ShapeTip {
        moveTo(-0.5f, 0f)
        cubicTo(-0.2f, -0.34f, 0.2f, -0.3f, 0.5f, 0f)
        cubicTo(0.2f, 0.3f, -0.2f, 0.34f, -0.5f, 0f)
        close()
        moveTo(-0.42f, 0f)
        lineTo(0.34f, 0.015f)
        lineTo(0.34f, -0.015f)
        close()
        fillType = Path.FillType.EVEN_ODD
    }
    val flower = ShapeTip {
        val petal = Path().apply { addOval(-0.15f, -0.5f, 0.15f, -0.1f, Path.Direction.CW) }
        for (index in 0 until 5) {
            addPath(petal, Matrix().apply { setRotate(index * 72f) })
        }
    }
    val petal = ShapeTip {
        moveTo(-0.5f, 0f)
        cubicTo(-0.3f, -0.35f, 0.3f, -0.45f, 0.5f, -0.08f)
        quadTo(0.36f, 0f, 0.48f, 0.12f)
        cubicTo(0.2f, 0.4f, -0.3f, 0.3f, -0.5f, 0f)
        close()
    }
    val snowflake = ShapeTip(line = 0.07f) {
        for (index in 0 until 6) {
            val angle = index * PI.toFloat() / 3
            fun point(distance: Float, turn: Float) =
                floatArrayOf(distance * cos(angle + turn), distance * sin(angle + turn))
            moveTo(0f, 0f)
            val end = point(0.46f, 0f)
            lineTo(end[0], end[1])
            for (turn in listOf(-0.32f, 0.32f)) {
                val branch = point(0.26f, 0f)
                val branchEnd = point(0.42f, turn)
                moveTo(branch[0], branch[1])
                lineTo(branchEnd[0], branchEnd[1])
            }
        }
    }
    val drop = ShapeTip {
        moveTo(0.5f, 0f)
        cubicTo(0f, -0.1f, -0.3f, -0.18f, -0.42f, -0.1f)
        cubicTo(-0.52f, -0.03f, -0.52f, 0.03f, -0.42f, 0.1f)
        cubicTo(-0.3f, 0.18f, 0f, 0.1f, 0.5f, 0f)
        close()
    }
    /** Grows from the origin to the right. */
    val blade = ShapeTip {
        moveTo(0f, -0.045f)
        quadTo(0.6f, -0.09f, 1f, 0.12f)
        quadTo(0.6f, 0f, 0f, 0.045f)
        close()
    }
    val hair = ShapeTip {
        moveTo(0f, -0.018f)
        quadTo(0.5f, -0.02f, 1f, 0f)
        quadTo(0.5f, 0.02f, 0f, 0.018f)
        close()
    }
    val paw = ShapeTip {
        addOval(-0.42f, -0.24f, 0.12f, 0.24f, Path.Direction.CW)
        addOval(-0.06f, -0.48f, 0.2f, -0.26f, Path.Direction.CW)
        addOval(0.18f, -0.26f, 0.46f, -0.04f, Path.Direction.CW)
        addOval(0.18f, 0.04f, 0.46f, 0.26f, Path.Direction.CW)
        addOval(-0.06f, 0.26f, 0.2f, 0.48f, Path.Direction.CW)
    }
    val note = ShapeTip {
        addOval(-0.42f, 0.18f, -0.08f, 0.44f, Path.Direction.CW)
        addOval(0.14f, 0.08f, 0.48f, 0.34f, Path.Direction.CW)
        moveTo(-0.16f, 0.3f)
        lineTo(-0.16f, -0.36f)
        lineTo(0.48f, -0.48f)
        lineTo(0.48f, 0.2f)
        lineTo(0.4f, 0.2f)
        lineTo(0.4f, -0.26f)
        lineTo(-0.08f, -0.17f)
        lineTo(-0.08f, 0.3f)
        close()
    }
    val arrow = ShapeTip {
        moveTo(-0.42f, -0.42f)
        lineTo(-0.1f, -0.42f)
        lineTo(0.42f, 0f)
        lineTo(-0.1f, 0.42f)
        lineTo(-0.42f, 0.42f)
        lineTo(0.08f, 0f)
        close()
    }
    val triangle = ShapeTip {
        moveTo(0f, -0.48f)
        lineTo(0.46f, 0.34f)
        lineTo(-0.46f, 0.34f)
        close()
    }
    val butterfly = ShapeTip {
        for (side in listOf(-1f, 1f)) {
            moveTo(0f, 0f)
            cubicTo(side * 0.1f, -0.42f, side * 0.5f, -0.5f, side * 0.48f, -0.2f)
            cubicTo(side * 0.46f, 0.02f, side * 0.2f, 0.06f, 0f, 0f)
            cubicTo(side * 0.24f, 0.04f, side * 0.4f, 0.2f, side * 0.28f, 0.38f)
            cubicTo(side * 0.14f, 0.48f, side * 0.04f, 0.24f, 0f, 0f)
            close()
        }
        addOval(-0.035f, -0.26f, 0.035f, 0.3f, Path.Direction.CW)
    }

    val soft = SpotTip { x, y -> fade(hypot(x, y), 0f) }
    val softer = SpotTip { x, y ->
        val near = (1 - hypot(x, y)).coerceAtLeast(0f)
        near * near
    }
    val hard = SpotTip { x, y -> fade(hypot(x, y), 0.7f) }
    val dust = SpotTip { x, y ->
        val chance = fade(hypot(x, y), 0.1f) * 0.45f
        if (Noise.at(cell(x, 48), cell(y, 48), 11) < chance) 1f else 0f
    }
    val drops = SpotTip { x, y ->
        var alpha = 0f
        for (index in 0 until 26) {
            val angle = Noise.at(index, 1, 5) * 2 * PI.toFloat()
            val distance = Noise.at(index, 2, 5) * 0.86f
            val radius = 0.02f + 0.1f * Noise.at(index, 3, 5) * (1.1f - distance)
            val place = hypot(x - distance * cos(angle), y - distance * sin(angle))
            alpha = maxOf(alpha, (radius - place) * SpotTip.SIZE / 2)
        }
        alpha
    }
    val cloud = SpotTip { x, y ->
        val cloud = Noise.cloud(x / 2 + 0.5f, y / 2 + 0.5f, 4, 21)
        fade(hypot(x, y), 0.1f) * ((cloud - 0.32f) * 2.6f).coerceIn(0f, 1f)
    }
    val sponge = SpotTip { x, y ->
        val holes = Noise.cloud(x / 2 + 0.5f, y / 2 + 0.5f, 9, 31)
        fade(hypot(x, y) * (0.85f + holes * 0.4f), 0.75f) * ((holes - 0.42f) * 9).coerceIn(0f, 1f)
    }
    val rough = SpotTip { x, y ->
        val edge = Noise.cloud(x / 2 + 0.5f, y / 2 + 0.5f, 6, 41)
        fade(hypot(x, y) + (edge - 0.5f) * 0.55f, 0.72f)
    }
    val stick = SpotTip { x, y ->
        val edge = Noise.cloud(x / 2 + 0.5f, y / 2 + 0.5f, 10, 51)
        fade(maxOf(abs(x), abs(y)) + (edge - 0.5f) * 0.4f, 0.8f)
    }

    private fun cell(place: Float, cells: Int) = ((place + 1) / 2 * cells).toInt()

    /** 1 up to [full] of the way to the edge, then less and less. */
    private fun fade(distance: Float, full: Float): Float {
        val t = ((1 - distance) / (1 - full)).coerceIn(0f, 1f)
        return t * t * (3 - 2 * t)
    }

    private fun Path.star(points: Int, outer: Float, inner: Float) {
        for (index in 0 until points * 2) {
            val radius = if (index % 2 == 0) outer else inner
            val angle = index * PI.toFloat() / points - PI.toFloat() / 2
            if (index == 0) moveTo(radius * cos(angle), radius * sin(angle))
            else lineTo(radius * cos(angle), radius * sin(angle))
        }
        close()
    }
}

internal object Grains {
    private fun mix(
        fine: Int,
        coarse: Int,
        salt: Int,
        part: Float,
        change: (Float) -> Float
    ) = Grain {
        val small = RoundNoise(fine, salt)
        val large = RoundNoise(coarse, salt + 1);
        { x, y -> change(small[x, y] * part + large[x, y] * (1 - part)) }
    }

    /** Paper for pencils: many small holes. */
    val paper = mix(0, 2, 61, 0.45f) { (it - 0.28f) * 3f }

    /** Rough paper for chalk and charcoal. */
    val rough = mix(1, 4, 71, 0.6f) { (it - 0.36f) * 5f }

    /** Paper that wax and pastel fill nearly completely. */
    val wax = mix(1, 3, 81, 0.7f) { (it - 0.2f) * 3.2f }

    /** Thick paint with some lighter places. */
    val paint = mix(1, 6, 86, 0.5f) { 0.55f + it * 0.75f }

    /** Spots of pigment in water. */
    val wash = Grain {
        { x, y ->
            0.3f + Noise.cloud(x / Grain.SIZE.toFloat(), y / Grain.SIZE.toFloat(), 7, 91) * 0.85f
        }
    }
}

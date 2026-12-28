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

import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** How the color of a brush changes along its stroke, everything in parts of 1. */
class Tint(
    /** Random other hues, 1 for all. */
    val hue: Float = 0f,
    /** Random lighter and darker colors. */
    val light: Float = 0f,
    /** Length of a whole rainbow in stroke widths. */
    val rainbow: Float = 0f,
    /** Part of white in the color. */
    val white: Float = 0f,
    /** Random colors that replace the selected one. */
    val palette: IntArray? = null
)

/** One of the layers that make up the stroke of a brush. All lengths are in stroke widths. */
sealed class BrushPass(val tint: Tint, val alpha: Float)

/** Prints a tip again and again. */
class Dabs(
    val tip: BrushTip,
    val spacing: Float,
    val scale: Float = 1f,
    /** Height of the tip compared to its width. */
    val aspect: Float = 1f,
    val angle: Float = 0f,
    /** Turns the tip with the stroke. */
    val follow: Boolean = false,
    val turn: Float = 0f,
    val scaleChange: Float = 0f,
    val scatter: Float = 0f,
    val amount: Int = 1,
    val alphaChange: Float = 0f,
    /** How much thinner a fast stroke is. */
    val fastThin: Float = 0f,
    val taperIn: Float = 0f,
    val taperOut: Float = 0f,
    /** Puts the tips to both sides in turn. */
    val alternate: Float = 0f,
    alpha: Float = 1f,
    tint: Tint = Tint()
) : BrushPass(tint, alpha)

enum class Wave { NONE, SINE, ZIGZAG, JAGGED, LOOP }

/** Draws lines next to each other. */
class Strands(
    val amount: Int,
    val spread: Float,
    val width: Float,
    val widthChange: Float = 0f,
    val wave: Wave = Wave.NONE,
    val waveHeight: Float = 0f,
    val waveLength: Float = 1f,
    /** Part of the line that is missing, and the length of the gaps. */
    val gaps: Float = 0f,
    val gapLength: Float = 1f,
    /** Puts gaps in all lines at the same places. */
    val even: Boolean = false,
    val fastThin: Float = 0f,
    val taperIn: Float = 0f,
    val taperOut: Float = 0f,
    val cap: Paint.Cap = Paint.Cap.ROUND,
    alpha: Float = 1f,
    tint: Tint = Tint()
) : BrushPass(tint, alpha)

/** Draws the stroke of a [brush] along a trail. */
class BrushPainter(
    private val brush: Brush,
    private val color: Int,
    private val size: Float,
    private val seed: Int,
    antiAlias: Boolean
) {
    private val fill = Paint().apply {
        isAntiAlias = antiAlias
        isFilterBitmap = true
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val line = Paint().apply {
        isAntiAlias = antiAlias
        style = Paint.Style.STROKE
    }
    private val matrix = Matrix()
    private val hsv = FloatArray(3)

    /** Whether new parts of the stroke can be added to the parts that are already drawn. */
    val growing = brush.passes.size == 1

    val margin = brush.reach * size + 2

    fun createTrail() = BrushTrail((size * SAMPLE).coerceIn(MIN_SAMPLE, MAX_SAMPLE))

    fun finish(trail: BrushTrail) =
        trail.finish(if (brush.passes.any { it is Strands }) size * DOT else 0f)

    /** Draws the samples from [from] up to the end. */
    fun draw(canvas: Canvas, trail: BrushTrail, from: Int, finished: Boolean) {
        brush.passes.forEachIndexed { index, pass ->
            when (pass) {
                is Dabs -> drawDabs(canvas, trail, pass, index, from, finished)
                is Strands -> drawStrands(canvas, trail, pass, index, from, finished)
            }
        }
    }

    /** Puts what [content] draws on the canvas, with the transparency and paper of the brush. */
    fun compose(canvas: Canvas, trail: BrushTrail, content: (Canvas) -> Unit) {
        val bounds = trail.bounds(margin)
        val alpha = (Color.alpha(color) * brush.opacity).roundToInt()
        canvas.saveLayerAlpha(bounds, alpha)
        content(canvas)
        brush.grain?.let { grain ->
            val paper = Paint()
            paper.shader =
                BitmapShader(grain.bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            paper.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            canvas.drawRect(bounds, paper)
        }
        canvas.restore()
    }

    private fun drawDabs(
        canvas: Canvas,
        trail: BrushTrail,
        dabs: Dabs,
        salt: Int,
        from: Int,
        finished: Boolean
    ) {
        val stride = (dabs.spacing * size / trail.step).roundToInt().coerceAtLeast(1)
        var sample = (from + stride - 1) / stride * stride
        while (sample < trail.count) {
            val index = sample / stride
            for (copy in 0 until dabs.amount) {
                drawDab(canvas, trail, dabs, sample, index, salt * AMOUNT_SALT + copy, finished)
            }
            sample += stride
        }
    }

    private fun drawDab(
        canvas: Canvas,
        trail: BrushTrail,
        dabs: Dabs,
        sample: Int,
        index: Int,
        salt: Int,
        finished: Boolean
    ) {
        val place = seed + index
        var scale = size * dabs.scale * (1 - dabs.scaleChange * Noise.at(place, salt, 1))
        scale *= 1 - dabs.fastThin * trail.speed(sample)
        scale *= taper(trail, sample, dabs.taperIn, dabs.taperOut, finished)
        if (scale < MIN_SCALE) {
            return
        }

        val directionX = trail.directionX(sample)
        val directionY = trail.directionY(sample)
        var x = trail.x(sample)
        var y = trail.y(sample)
        if (dabs.scatter > 0) {
            val angle = Noise.at(place, salt, 2) * 2 * PI.toFloat()
            // The root spreads the tips evenly over the area
            val distance = kotlin.math.sqrt(Noise.at(place, salt, 3)) * dabs.scatter * size
            x += cos(angle) * distance
            y += sin(angle) * distance
        }
        if (dabs.alternate != 0f) {
            val side = (if (index % 2 == 0) 1 else -1) * dabs.alternate * size
            x -= directionY * side
            y += directionX * side
        }

        var angle = dabs.angle + dabs.turn * Noise.around(place, salt, 4)
        if (dabs.follow) {
            angle += atan2(directionY, directionX) * DEGREES
        }
        fill.color = tint(dabs.tint, sample * trail.step, place, salt)
        fill.alpha = (dabs.alpha * (1 - dabs.alphaChange * Noise.at(place, salt, 5)) * 255)
            .roundToInt()

        when (val tip = dabs.tip) {
            is ShapeTip -> {
                canvas.save()
                canvas.translate(x, y)
                canvas.rotate(angle)
                canvas.scale(scale, scale * dabs.aspect)
                fill.style = if (tip.line > 0) Paint.Style.STROKE else Paint.Style.FILL
                fill.strokeWidth = tip.line
                canvas.drawPath(tip.path, fill)
                canvas.restore()
            }
            is SpotTip -> {
                val half = SpotTip.SIZE / 2f
                matrix.setTranslate(-half, -half)
                matrix.postScale(scale / SpotTip.SIZE, scale * dabs.aspect / SpotTip.SIZE)
                matrix.postRotate(angle)
                matrix.postTranslate(x, y)
                canvas.drawBitmap(tip.bitmap, matrix, fill)
            }
        }
    }

    private fun drawStrands(
        canvas: Canvas,
        trail: BrushTrail,
        strands: Strands,
        salt: Int,
        from: Int,
        finished: Boolean
    ) {
        val part = if (strands.wave == Wave.NONE) STRAND_PART else WAVE_PART
        val stride = (part / trail.step).roundToInt().coerceAtLeast(1)
        line.strokeCap = strands.cap
        for (strand in 0 until strands.amount) {
            val strandSalt = salt * AMOUNT_SALT + strand
            val width = size * strands.width *
                (1 - strands.widthChange * Noise.at(seed, strandSalt, 1))
            line.color = tint(strands.tint, 0f, seed, strandSalt)
            line.alpha = (strands.alpha * 255).roundToInt()

            var sample = ((from + stride - 1) / stride * stride).coerceAtLeast(stride)
            while (sample < trail.count) {
                val distance = sample * trail.step
                if (!isGap(strands, distance, strandSalt)) {
                    if (strands.tint.rainbow > 0) {
                        line.color = tint(strands.tint, distance, seed, strandSalt)
                        line.alpha = (strands.alpha * 255).roundToInt()
                    }
                    line.strokeWidth = width * (1 - strands.fastThin * trail.speed(sample)) *
                        taper(trail, sample, strands.taperIn, strands.taperOut, finished)
                    if (line.strokeWidth >= MIN_LINE) {
                        drawStrandPart(canvas, trail, strands, strand, sample - stride, sample)
                    }
                }
                sample += stride
            }
        }
    }

    private fun drawStrandPart(
        canvas: Canvas,
        trail: BrushTrail,
        strands: Strands,
        strand: Int,
        from: Int,
        to: Int
    ) {
        val fromAcross = across(strands, strand, from * trail.step)
        val overlap = if (strands.cap == Paint.Cap.BUTT) OVERLAP else 0f
        val fromAlong = along(strands, from * trail.step) - overlap
        val toAcross = across(strands, strand, to * trail.step)
        val toAlong = along(strands, to * trail.step)
        canvas.drawLine(
            trail.x(from) - trail.directionY(from) * fromAcross + trail.directionX(from) * fromAlong,
            trail.y(from) + trail.directionX(from) * fromAcross + trail.directionY(from) * fromAlong,
            trail.x(to) - trail.directionY(to) * toAcross + trail.directionX(to) * toAlong,
            trail.y(to) + trail.directionX(to) * toAcross + trail.directionY(to) * toAlong,
            line
        )
    }

    private fun across(strands: Strands, strand: Int, distance: Float): Float {
        val place = if (strands.amount == 1) 0f else strand / (strands.amount - 1f) - 0.5f
        val phase = distance / size / strands.waveLength + strand.toFloat() / strands.amount
        val wave = when (strands.wave) {
            Wave.NONE -> 0f
            Wave.SINE, Wave.LOOP -> sin(phase * 2 * PI.toFloat())
            Wave.ZIGZAG -> 1 - 4 * abs(phase - kotlin.math.floor(phase) - 0.5f)
            Wave.JAGGED -> {
                val start = kotlin.math.floor(phase).toInt()
                val t = phase - start
                Noise.around(start, seed, strand) * (1 - t) +
                    Noise.around(start + 1, seed, strand) * t
            }
        }
        return (place * strands.spread + wave * strands.waveHeight) * size
    }

    private fun along(strands: Strands, distance: Float) =
        if (strands.wave == Wave.LOOP) {
            cos(distance / size / strands.waveLength * 2 * PI.toFloat()) * strands.waveHeight * size
        } else 0f

    private fun isGap(strands: Strands, distance: Float, salt: Int): Boolean {
        if (strands.gaps == 0f) {
            return false
        }
        val position = distance / size / strands.gapLength
        return if (strands.even) {
            position - kotlin.math.floor(position) > 1 - strands.gaps
        } else {
            Noise.line(position, seed + salt) < strands.gaps
        }
    }

    /** Makes the ends of a stroke thin, on short strokes the thin ends are short too. */
    private fun taper(
        trail: BrushTrail,
        sample: Int,
        taperIn: Float,
        taperOut: Float,
        finished: Boolean
    ): Float {
        if (trail.length < size * DOT) {
            return 1f
        }
        val distance = sample * trail.step
        var part = 1f
        if (taperIn > 0) {
            part = distance / (taperIn * size).coerceAtMost(maxOf(trail.length / 2, size))
        }
        if (taperOut > 0 && finished) {
            val rest = trail.length - distance
            part = minOf(part, rest / (taperOut * size).coerceAtMost(trail.length / 2))
        }
        val t = part.coerceIn(0f, 1f)
        return MIN_TAPER + (1 - MIN_TAPER) * t * (2 - t)
    }

    private fun tint(tint: Tint, distance: Float, place: Int, salt: Int): Int {
        val base = tint.palette?.let {
            it[(Noise.at(place, salt, 6) * it.size).toInt()]
        } ?: color
        if (tint.hue == 0f && tint.light == 0f && tint.rainbow == 0f && tint.white == 0f) {
            return base or OPAQUE
        }
        Color.colorToHSV(base, hsv)
        if (tint.hue > 0 || tint.rainbow > 0) {
            // Black and gray have no hue
            hsv[1] = hsv[1].coerceAtLeast(MIN_SATURATION)
            hsv[2] = hsv[2].coerceAtLeast(MIN_VALUE)
            var hue = hsv[0] + Noise.around(place, salt, 7) * tint.hue * HALF_CIRCLE
            if (tint.rainbow > 0) {
                hue += distance / size / tint.rainbow * 2 * HALF_CIRCLE
            }
            hsv[0] = (hue % (2 * HALF_CIRCLE) + 2 * HALF_CIRCLE) % (2 * HALF_CIRCLE)
        }
        if (tint.light > 0) {
            val change = Noise.around(place, salt, 8) * tint.light
            if (change > 0) {
                hsv[1] *= 1 - change
            }
            hsv[2] = (hsv[2] + change).coerceIn(0f, 1f)
        }
        val tinted = Color.HSVToColor(hsv)
        fun mix(part: Int) = (part + (255 - part) * tint.white).roundToInt()
        return Color.rgb(mix(Color.red(tinted)), mix(Color.green(tinted)), mix(Color.blue(tinted)))
    }

    companion object {
        /** Draws a whole stroke through [points], x and y in turn. */
        fun drawStroke(
            canvas: Canvas,
            brush: Brush,
            color: Int,
            size: Float,
            seed: Int,
            antiAlias: Boolean,
            points: FloatArray
        ) {
            val painter = BrushPainter(brush, color, size, seed, antiAlias)
            val trail = painter.createTrail()
            for (index in 0 until points.size / 2) {
                trail.add(points[index * 2], points[index * 2 + 1])
            }
            painter.finish(trail)
            painter.compose(canvas, trail) { painter.draw(it, trail, 0, true) }
        }

        private const val SAMPLE = 0.04f
        private const val MIN_SAMPLE = 0.75f
        private const val MAX_SAMPLE = 3f
        private const val STRAND_PART = 2.5f
        private const val WAVE_PART = 1.2f

        /** Hides the seams between the parts of lines without round ends. */
        private const val OVERLAP = 0.75f
        private const val DOT = 0.5f
        private const val MIN_SCALE = 0.3f
        private const val MIN_LINE = 0.2f
        private const val MIN_TAPER = 0.06f
        private const val MIN_SATURATION = 0.75f
        private const val MIN_VALUE = 0.85f
        private const val HALF_CIRCLE = 180f
        private const val AMOUNT_SALT = 1000
        private const val OPAQUE = 0xFF shl 24
        private val DEGREES = (180 / PI).toFloat()
    }
}

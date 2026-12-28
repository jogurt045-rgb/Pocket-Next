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
package org.catrobat.catroid.ui.animation

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import androidx.annotation.ColorInt
import androidx.core.animation.doOnEnd
import androidx.core.content.ContextCompat
import androidx.core.graphics.withSave
import org.catrobat.catroid.R
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Throws confetti in the colours of the blocks over a screen once, and then removes itself. */
class ConfettiView(context: Context) : View(context) {
    private class Piece(
        val isLeft: Boolean,
        val angle: Double,
        val speed: Float,
        val spin: Float,
        val size: Float,
        val isRound: Boolean,
        @ColorInt val color: Int
    )

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pieces: List<Piece>
    private var time = 0f

    init {
        isClickable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        val colors = COLORS.map { ContextCompat.getColor(context, it) }
        val density = resources.displayMetrics.density
        pieces = List(PIECES) {
            Piece(
                isLeft = it % 2 == 0,
                angle = Math.toRadians(Random.nextDouble(MIN_ANGLE, MAX_ANGLE)),
                speed = 0.5f + Random.nextFloat() * 0.75f,
                spin = Random.nextFloat() * MAX_SPIN - MAX_SPIN / 2,
                size = (5 + Random.nextFloat() * 6) * density,
                isRound = it % 3 == 0,
                color = colors[it % colors.size]
            )
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val fade = ((1f - time) / FADE).coerceIn(0f, 1f)
        for (piece in pieces) {
            val sideways = (cos(piece.angle) * piece.speed * time * width).toFloat()
            val x = if (piece.isLeft) sideways else width - sideways
            val up = sin(piece.angle).toFloat() * piece.speed * time * LIFT
            val y = height * (START_HEIGHT - up + GRAVITY * time * time)
            paint.color = piece.color
            paint.alpha = (fade * 255).toInt()
            canvas.withSave {
                translate(x, y)
                rotate(piece.spin * time)
                // Turning around its own length makes a piece look like paper.
                scale(1f, 0.25f + 0.75f * abs(cos(piece.spin * time / 40)))
                if (piece.isRound) {
                    drawCircle(0f, 0f, piece.size / 2, paint)
                } else {
                    drawRect(-piece.size / 2, -piece.size, piece.size / 2, piece.size, paint)
                }
            }
        }
    }

    private fun start() {
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = DURATION
            interpolator = LinearInterpolator()
            addUpdateListener {
                time = it.animatedValue as Float
                invalidate()
            }
            doOnEnd { (parent as? ViewGroup)?.removeView(this@ConfettiView) }
            start()
        }
    }

    companion object {
        private const val PIECES = 110
        private const val DURATION = 2600L
        private const val MIN_ANGLE = 25.0
        private const val MAX_ANGLE = 85.0
        private const val MAX_SPIN = 1800f
        private const val LIFT = 1.9f
        private const val GRAVITY = 1.6f
        private const val START_HEIGHT = 0.75f
        private const val FADE = 0.25f
        private val COLORS = listOf(
            R.color.brick_color_blue, R.color.brick_color_lightorange, R.color.brick_color_green,
            R.color.brick_color_violet, R.color.brick_color_red, R.color.brick_color_cyan,
            R.color.brick_color_yellow
        )

        @JvmStatic
        fun celebrate(activity: Activity) {
            if (!Motion.isEnabled) {
                return
            }
            val view = ConfettiView(activity)
            activity.addContentView(
                view,
                ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            )
            view.start()
        }
    }
}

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
package org.catrobat.catroid.stage.ui

import com.badlogic.gdx.graphics.Color
import org.catrobat.catroid.stage.joystick.JoystickPictureFile
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Where a switch or a slider keeps what the player has chosen. */
interface UiVariable {
    var value: Double
}

/**
 * Something on the screen that the player can read or tap. Its center is at [x], [y] of the screen,
 * wherever the camera is. The values are read again for each frame, so that they follow variables.
 */
class UiElement(val id: String, val kind: UiKind) {
    var x = 0f
    var y = 0f
    var width = 0f
    var height = 0f
    var readValue: () -> Double = { 0.0 }
    var readMax: () -> Double = { DEFAULT_MAX }
    var readText: () -> String = { "" }
    var variable: UiVariable? = null
    var least = 0.0
    var icon = UiIcon.HEART
    var numbers = UiNumbers.NONE
    var picture: JoystickPictureFile? = null
    var style = UiStyle.ROUND
    val colors = HashMap<UiPart, Color>()
    var animation = UiAnimation.NONE
        set(value) {
            field = value
            animationTime = 0f
        }

    var value = 0.0
        private set
    var max = DEFAULT_MAX
        private set
    var text = ""
        private set

    /** The filled part from 0 to 1 that follows [value] smoothly. */
    var shownShare = 0f
        private set

    /** Follows [shownShare] later, so that one sees how much was lost. */
    var lostShare = 0f
        private set

    /** The finger on it, or `null`. */
    var pointer: Int? = null
    var isVisible = true
        private set
    private var fade = 0f

    /** The rest of the time in seconds for a timer. */
    var seconds = 0f
    private var isNew = true
    private var animationTime = 0f
    private var pressed = 0f
    private var glide: Glide? = null

    private class Glide(val startX: Float, val startY: Float, val endX: Float, val endY: Float, val seconds: Float) {
        var time = 0f
    }

    /** It was hidden and has faded out. */
    val isGone: Boolean
        get() = !isVisible && fade <= 0f

    val isGliding: Boolean
        get() = glide != null

    /** From 0 for invisible to 1. */
    val opacity: Float
        get() = fade * if (animation == UiAnimation.BLINK) BLINK_MIDDLE + BLINK_MIDDLE * wave(BLINK_SPEED) else 1f

    val scale: Float
        get() = (START_SIZE + (1 - START_SIZE) * fade) * (1f - PRESSED_SHRINK * pressed) *
            if (animation == UiAnimation.PULSE) 1f + PULSE_SIZE * wave(PULSE_SPEED) else 1f

    val offsetX: Float
        get() = if (animation == UiAnimation.SHAKE) height * SHAKE_SIZE * wave(SHAKE_SPEED) else 0f

    val offsetY: Float
        get() = if (animation == UiAnimation.JUMP) height * JUMP_SIZE * abs(wave(JUMP_SPEED)) else 0f

    /** In degrees. */
    val rotation: Float
        get() = if (animation == UiAnimation.SWING) SWING_DEGREES * wave(SWING_SPEED) else 0f

    val canBeTapped: Boolean
        get() = kind == UiKind.BUTTON || kind == UiKind.SWITCH || kind == UiKind.SLIDER || kind == UiKind.PICTURE

    private fun wave(speed: Float) = sin(animationTime * speed * 2 * PI).toFloat()

    fun setVisible(visible: Boolean) {
        isVisible = visible
        if (!visible) {
            pointer = null
        }
    }

    /** Stays where it is on the screen if it already was there with this ID. */
    fun appearsLike(old: UiElement) {
        fade = old.fade
        if (old.kind == kind) {
            shownShare = old.shownShare
            lostShare = old.lostShare
            isNew = old.isNew
            style = old.style
            colors.putAll(old.colors)
            animation = old.animation
            pointer = old.pointer
        }
    }

    fun glideTo(x: Float, y: Float, seconds: Float) {
        if (seconds > 0f) {
            glide = Glide(this.x, this.y, x, y, seconds)
        } else {
            glide = null
            this.x = x
            this.y = y
        }
    }

    /** Returns true if the time of a timer is over now. */
    fun update(delta: Float): Boolean {
        animationTime += delta
        fade = approach(fade, if (isVisible) 1f else 0f, delta / FADE_SECONDS)
        pressed = approach(pressed, if (pointer != null && kind != UiKind.SLIDER) 1f else 0f, delta / PRESS_SECONDS)
        glide?.let { move(it, delta) }
        readValues()
        val share = shareOf(value)
        if (isNew) {
            isNew = false
            shownShare = share
            lostShare = share
        } else {
            shownShare += (share - shownShare) * (1 - exp(-delta * FOLLOW_SPEED))
            lostShare = max(shownShare, lostShare - delta * LOST_SPEED)
        }
        if (kind == UiKind.TIMER && seconds > 0f) {
            seconds = max(0f, seconds - delta)
            return seconds == 0f
        }
        return false
    }

    private fun readValues() {
        value = variable?.value ?: readValue()
        max = readMax()
        text = readText()
    }

    private fun move(glide: Glide, delta: Float) {
        glide.time += delta
        val share = min(1f, glide.time / glide.seconds)
        val smooth = share * share * (3 - 2 * share)
        x = glide.startX + (glide.endX - glide.startX) * smooth
        y = glide.startY + (glide.endY - glide.startY) * smooth
        if (share >= 1f) {
            this.glide = null
        }
    }

    private fun approach(from: Float, to: Float, step: Float): Float =
        if (from < to) min(to, from + step) else max(to, from - step)

    private fun shareOf(value: Double): Float {
        if (kind == UiKind.SWITCH) {
            return if (value != 0.0) 1f else 0f
        }
        val range = max - least
        val share = (value - least) / range
        return if (range <= 0.0 || share.isNaN()) 0f else share.coerceIn(0.0, 1.0).toFloat()
    }

    /** The text next to or in the element. */
    fun label(): String = when (kind) {
        UiKind.BAR, UiKind.RING -> when (numbers) {
            UiNumbers.NONE -> ""
            UiNumbers.VALUE -> numberText(value)
            UiNumbers.VALUE_AND_MAX -> "${numberText(value)}/${numberText(max)}"
            UiNumbers.PERCENT -> "${numberText(Math.round(shareOf(value) * PERCENT).toDouble())}%"
        }
        UiKind.TIMER -> timeText(ceil(seconds.toDouble()).toLong())
        UiKind.TEXT, UiKind.BUTTON, UiKind.COUNTER -> text
        else -> ""
    }

    fun isHitBy(touchX: Float, touchY: Float, leastSize: Float): Boolean =
        abs(touchX - x) <= max(width, leastSize) / 2 && abs(touchY - y) <= max(height, leastSize) / 2

    /** The value of a slider if a finger is at [touchX]. Sliders over a wide range only have whole numbers. */
    fun sliderValueAt(touchX: Float): Double {
        val length = max(1f, width - height)
        val share = ((touchX - x) / length + HALF).coerceIn(0f, 1f)
        val value = least + (max - least) * share
        return if (max - least >= WHOLE_NUMBERS_RANGE) Math.round(value).toDouble() else Math.round(value * PERCENT) / PERCENT
    }

    companion object {
        private const val DEFAULT_MAX = 100.0
        private const val PERCENT = 100.0
        private const val HALF = 0.5f
        private const val WHOLE_NUMBERS_RANGE = 10
        private const val SECONDS_PER_MINUTE = 60
        private const val FADE_SECONDS = 0.2f
        private const val PRESS_SECONDS = 0.07f
        private const val START_SIZE = 0.7f
        private const val PRESSED_SHRINK = 0.08f
        private const val FOLLOW_SPEED = 12f
        private const val LOST_SPEED = 0.35f
        private const val PULSE_SIZE = 0.07f
        private const val PULSE_SPEED = 1.2f
        private const val SHAKE_SIZE = 0.12f
        private const val SHAKE_SPEED = 8f
        private const val JUMP_SIZE = 0.35f
        private const val JUMP_SPEED = 0.8f
        private const val BLINK_MIDDLE = 0.5f
        private const val BLINK_SPEED = 1.5f
        private const val SWING_DEGREES = 7f
        private const val SWING_SPEED = 0.9f

        /** Whole numbers have no decimal places, and others at most two. */
        fun numberText(value: Double): String {
            val rounded = Math.round(value * PERCENT) / PERCENT
            return if (rounded == Math.rint(rounded) && abs(rounded) < Long.MAX_VALUE) rounded.toLong().toString() else rounded.toString()
        }

        fun timeText(seconds: Long): String =
            "${seconds / SECONDS_PER_MINUTE}:${(seconds % SECONDS_PER_MINUTE).toString().padStart(2, '0')}"
    }
}

/** A text that appears for a few seconds. */
class UiMessage(val text: String, val place: UiPlace, private val seconds: Float) {
    private var time = 0f

    val isOver: Boolean
        get() = time >= seconds + 2 * MOVE_SECONDS

    /** From 0 for outside of the screen to 1 for its place. */
    val share: Float
        get() {
            val share = (min(time, seconds + 2 * MOVE_SECONDS - time) / MOVE_SECONDS).coerceIn(0f, 1f)
            return 1 - (1 - share) * (1 - share) * (1 - share)
        }

    fun update(delta: Float) {
        time += delta
    }

    /** Disappears now if it does not already. */
    fun leave() {
        time = max(time, seconds + MOVE_SECONDS)
    }

    private companion object {
        const val MOVE_SECONDS = 0.25f
    }
}

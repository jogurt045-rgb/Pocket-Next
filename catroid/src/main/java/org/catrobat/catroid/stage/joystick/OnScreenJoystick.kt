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

package org.catrobat.catroid.stage.joystick

import com.badlogic.gdx.graphics.Color
import org.catrobat.catroid.gamepad.GamepadStick
import org.catrobat.catroid.gamepad.GamepadStickPosition
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/**
 * A joystick that the project shows on the stage. All coordinates are in units of the virtual
 * screen, relative to its center, so that the joystick stays in place when the camera moves.
 */
class OnScreenJoystick(val stick: GamepadStick) {
    var isVisible = false

    /** Where the joystick is now. A floating joystick leaves its [homeX], [homeY] while it is held. */
    var centerX = 0f
        private set
    var centerY = 0f
        private set
    var homeX = 0f
        private set
    var homeY = 0f
        private set
    var radius = 0f
        private set

    /** The offset of the knob from the center. */
    var knobX = 0f
        private set
    var knobY = 0f
        private set

    /** The finger that holds the joystick, or `null`. */
    var pointer: Int? = null
        private set

    /** The share of its normal size. */
    var size = 1f

    /** From 0 for invisible to 1. */
    var opacity = 1f
    var color: Color? = null
    var knobColor: Color? = null
    var style = JoystickStyle.ARROWS

    /** The pictures of the project. The other parts are drawn in the colors of the joystick. */
    val pictures = mutableMapOf<JoystickPart, JoystickPictureFile>()

    val knobPicture: JoystickPictureFile?
        get() = pictures[JoystickPart.TOUCHED_KNOB].takeIf { pointer != null } ?: pictures[JoystickPart.KNOB]

    /** The share of the way to the edge in which the knob has no effect yet. */
    var deadZone = DEFAULT_DEAD_ZONE

    /** How strongly the joystick reacts: 2 reaches the full deflection after half the way. */
    var sensitivity = 1f
    var directions = JoystickDirections.ALL
    var placement = JoystickPlacement.FIXED
    var isEnabled = true
    var vibrates = false
    var returnsToCenter = true

    val isDeflected: Boolean
        get() = knobX != 0f || knobY != 0f

    fun place(x: Float, y: Float, radius: Float) {
        homeX = x
        homeY = y
        centerX = x
        centerY = y
        resize(radius)
    }

    /** Changes the size and keeps the deflection of the knob. */
    fun resize(newRadius: Float) {
        if (radius > 0f) {
            knobX *= newRadius / radius
            knobY *= newRadius / radius
        }
        radius = newRadius
    }

    private val canBeTouched: Boolean
        get() = isVisible && isEnabled && pointer == null

    /** Fingers rarely hit the exact spot, so the area around the joystick belongs to it as well. */
    fun isHitBy(x: Float, y: Float): Boolean =
        canBeTouched && hypot(x - centerX, y - centerY) <= radius * TOUCH_AREA_FACTOR

    /** Whether a finger at [x] makes the joystick jump there. */
    fun jumpsTo(x: Float): Boolean =
        canBeTouched && placement != JoystickPlacement.FIXED && (x < 0f) == (homeX < 0f)

    fun hold(pointer: Int, x: Float, y: Float) {
        this.pointer = pointer
        if (placement != JoystickPlacement.FIXED) {
            centerX = x
            centerY = y
        }
        drag(x, y)
    }

    fun drag(x: Float, y: Float) {
        if (placement == JoystickPlacement.FOLLOWING) {
            follow(x, y)
        }
        moveKnob(x - centerX, y - centerY)
    }

    private fun follow(x: Float, y: Float) {
        val distance = hypot(x - centerX, y - centerY)
        if (distance > radius) {
            val way = (distance - radius) / distance
            centerX += (x - centerX) * way
            centerY += (y - centerY) * way
        }
    }

    private fun moveKnob(offsetX: Float, offsetY: Float) {
        val (x, y) = allowed(offsetX, offsetY)
        val distance = hypot(x, y)
        val scale = if (distance > radius) radius / distance else 1f
        knobX = x * scale
        knobY = y * scale
    }

    private fun allowed(x: Float, y: Float): Pair<Float, Float> = when (directions) {
        JoystickDirections.ALL -> x to y
        JoystickDirections.HORIZONTAL -> x to 0f
        JoystickDirections.VERTICAL -> 0f to y
        JoystickDirections.FOUR -> alongNearestAxis(x, y)
        JoystickDirections.EIGHT -> {
            val eighth = (atan2(y, x) / EIGHTH_TURN).roundToInt()
            if (eighth % 2 == 0) {
                alongNearestAxis(x, y)
            } else {
                val distance = hypot(x, y)
                distance * cos(eighth * EIGHTH_TURN) to distance * sin(eighth * EIGHTH_TURN)
            }
        }
    }

    private fun alongNearestAxis(x: Float, y: Float): Pair<Float, Float> {
        val distance = hypot(x, y)
        return if (abs(x) >= abs(y)) distance * sign(x) to 0f else 0f to distance * sign(y)
    }

    /** Lets go of the joystick. The knob stays where it is if the project wants that. */
    fun release() {
        pointer = null
        centerX = homeX
        centerY = homeY
        if (returnsToCenter) {
            center()
        }
    }

    fun center() {
        knobX = 0f
        knobY = 0f
    }

    /**
     * Moves the knob without a finger, so that [position] reports [x] and [y] from -100 to 100, if
     * the sensitivity lets it get that far.
     */
    fun deflect(x: Float, y: Float) {
        val (allowedX, allowedY) = allowed(x, y)
        val strength = hypot(allowedX, allowedY) / MAX
        if (strength <= 0f || sensitivity <= 0f) {
            center()
            return
        }
        val deflection = deadZone + strength.coerceAtMost(1f) / sensitivity * (1f - deadZone)
        val scale = radius * deflection.coerceAtMost(1f) / (strength * MAX)
        knobX = allowedX * scale
        knobY = allowedY * scale
    }

    /** The deflection from -100 to 100 on each axis, without the small dead zone in the middle. */
    fun position(): GamepadStickPosition {
        val deflection = if (radius > 0f) hypot(knobX, knobY) / radius else 0f
        if (deflection <= deadZone) {
            return GamepadStickPosition.CENTER
        }
        val strength = ((deflection - deadZone) / (1f - deadZone) * sensitivity).coerceIn(0f, 1f)
        val percent = GamepadStickPosition.MAX_DEFLECTION / radius * strength / deflection
        return GamepadStickPosition.limited(knobX * percent, knobY * percent)
    }

    companion object {
        const val DEFAULT_DEAD_ZONE = 0.1f
        private const val TOUCH_AREA_FACTOR = 1.4f
        private const val MAX = GamepadStickPosition.MAX_DEFLECTION.toFloat()
        private const val EIGHTH_TURN = (PI / 4).toFloat()
    }
}

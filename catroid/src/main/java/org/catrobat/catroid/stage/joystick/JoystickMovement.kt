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

import org.catrobat.catroid.content.Look
import org.catrobat.catroid.gamepad.GamepadStick
import org.catrobat.catroid.gamepad.GamepadStickPosition
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** The way an object moves with a joystick from one frame to the next. */
sealed class JoystickMovement(val stick: GamepadStick) {
    /** The speed in steps per second at the full deflection. */
    abstract var speed: Float

    /** Moves [look] by the time [seconds] with the joystick at [position]. */
    abstract fun move(look: Look, position: GamepadStickPosition, seconds: Float, edge: StageEdge)

    /** Goes in the direction of the joystick, on all [axes] or only on one. */
    class Direct(
        stick: GamepadStick,
        override var speed: Float,
        private val turns: Boolean,
        private val axes: JoystickDirections = JoystickDirections.ALL
    ) : JoystickMovement(stick) {
        override fun move(look: Look, position: GamepadStickPosition, seconds: Float, edge: StageEdge) {
            val x = if (axes == JoystickDirections.VERTICAL) 0f else position.x.toFloat() / MAX
            val y = if (axes == JoystickDirections.HORIZONTAL) 0f else position.y.toFloat() / MAX
            if (x == 0f && y == 0f) {
                return
            }
            if (turns) {
                look.pointTo(x, y)
            }
            edge.moveBy(look, x * speed * seconds, y * speed * seconds)
        }
    }

    /** Speeds up and slows down gently, like on ice. */
    class Gliding(
        stick: GamepadStick,
        override var speed: Float,
        private val acceleration: Float,
        private val turns: Boolean
    ) : JoystickMovement(stick) {
        private var velocityX = 0f
        private var velocityY = 0f

        override fun move(look: Look, position: GamepadStickPosition, seconds: Float, edge: StageEdge) {
            val missingX = position.x.toFloat() / MAX * speed - velocityX
            val missingY = position.y.toFloat() / MAX * speed - velocityY
            val missing = hypot(missingX, missingY)
            val change = acceleration.coerceAtLeast(0f) * seconds
            val share = if (missing <= change) 1f else change / missing
            velocityX += missingX * share
            velocityY += missingY * share
            if (velocityX == 0f && velocityY == 0f) {
                return
            }
            if (turns && position != GamepadStickPosition.CENTER) {
                look.pointTo(velocityX, velocityY)
            }
            val (movedX, movedY) = edge.moveBy(look, velocityX * seconds, velocityY * seconds)
            if (!movedX) velocityX = 0f
            if (!movedY) velocityY = 0f
        }
    }

    /** Up and down drive forwards and backwards, left and right turn, like a car or a ship. */
    class Driving(
        stick: GamepadStick,
        override var speed: Float,
        private val degreesPerSecond: Float
    ) : JoystickMovement(stick) {
        override fun move(look: Look, position: GamepadStickPosition, seconds: Float, edge: StageEdge) {
            if (position == GamepadStickPosition.CENTER) {
                return
            }
            look.changeDirectionInUserInterfaceDimensionUnit(
                position.x.toFloat() / MAX * degreesPerSecond * seconds
            )
            val steps = position.y.toFloat() / MAX * speed * seconds
            if (steps != 0f) {
                val angle = Math.toRadians(look.motionDirectionInUserInterfaceDimensionUnit.toDouble())
                edge.moveBy(look, (steps * sin(angle)).toFloat(), (steps * cos(angle)).toFloat())
            }
        }
    }

    /** Only points in the direction of the joystick, for example to aim. */
    class Pointing(stick: GamepadStick) : JoystickMovement(stick) {
        override var speed = 0f

        override fun move(look: Look, position: GamepadStickPosition, seconds: Float, edge: StageEdge) {
            if (position != GamepadStickPosition.CENTER) {
                look.pointTo(position.x.toFloat(), position.y.toFloat())
            }
        }
    }

    protected companion object {
        const val MAX = GamepadStickPosition.MAX_DEFLECTION.toFloat()

        /** Up is 0 degrees and right is 90 degrees. */
        fun Look.pointTo(x: Float, y: Float) = setMotionDirectionInUserInterfaceDimensionUnit(
            Math.toDegrees(atan2(x, y).toDouble()).toFloat()
        )
    }
}

/** Moves objects and applies [behaviour] at the edge of the stage. */
class StageEdge(
    private val behaviour: JoystickEdge,
    private val screenWidth: Float,
    private val screenHeight: Float
) {
    /** Returns for each axis whether the edge did not stop the object. */
    fun moveBy(look: Look, x: Float, y: Float): Pair<Boolean, Boolean> {
        val targetX = look.xInUserInterfaceDimensionUnit + x
        val targetY = look.yInUserInterfaceDimensionUnit + y
        val newX = limit(targetX, screenWidth, look.widthInUserInterfaceDimensionUnit)
        val newY = limit(targetY, screenHeight, look.heightInUserInterfaceDimensionUnit)
        look.setPositionInUserInterfaceDimensionUnit(newX, newY)
        val stops = behaviour == JoystickEdge.STOP
        return !(stops && newX != targetX) to !(stops && newY != targetY)
    }

    private fun limit(target: Float, screen: Float, size: Float): Float = when (behaviour) {
        JoystickEdge.LEAVE -> target
        JoystickEdge.STOP -> {
            val limit = ((screen - size) / 2).coerceAtLeast(0f)
            target.coerceIn(-limit, limit)
        }
        JoystickEdge.WRAP -> {
            val limit = (screen + size) / 2
            if (abs(target) <= limit) target else if (target > 0) -limit else limit
        }
    }
}

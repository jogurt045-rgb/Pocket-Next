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

import org.catrobat.catroid.gamepad.GamepadStick
import org.catrobat.catroid.gamepad.GamepadStickPosition
import kotlin.math.hypot

/**
 * A joystick that the project shows on the stage. All coordinates are in units of the virtual
 * screen, relative to its center, so that the joystick stays in place when the camera moves.
 */
class OnScreenJoystick(val stick: GamepadStick) {
    var isVisible = false
    var centerX = 0f
        private set
    var centerY = 0f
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

    fun place(x: Float, y: Float, radius: Float) {
        centerX = x
        centerY = y
        this.radius = radius
    }

    /** Fingers rarely hit the exact spot, so the area around the joystick belongs to it as well. */
    fun isHitBy(x: Float, y: Float): Boolean =
        isVisible && pointer == null && hypot(x - centerX, y - centerY) <= radius * TOUCH_AREA_FACTOR

    fun hold(pointer: Int, x: Float, y: Float) {
        this.pointer = pointer
        drag(x, y)
    }

    fun drag(x: Float, y: Float) {
        val offsetX = x - centerX
        val offsetY = y - centerY
        val distance = hypot(offsetX, offsetY)
        val scale = if (distance > radius) radius / distance else 1f
        knobX = offsetX * scale
        knobY = offsetY * scale
    }

    fun release() {
        pointer = null
        knobX = 0f
        knobY = 0f
    }

    /** The deflection from -100 to 100 on each axis, without the small dead zone in the middle. */
    fun position(): GamepadStickPosition {
        val deflection = if (radius > 0f) hypot(knobX, knobY) / radius else 0f
        if (deflection <= DEAD_ZONE) {
            return GamepadStickPosition.CENTER
        }
        val strength = (deflection - DEAD_ZONE) / (1f - DEAD_ZONE) / deflection
        val percent = GamepadStickPosition.MAX_DEFLECTION / radius * strength
        return GamepadStickPosition.limited(knobX * percent, knobY * percent)
    }

    private companion object {
        const val TOUCH_AREA_FACTOR = 1.4f
        const val DEAD_ZONE = 0.1f
    }
}

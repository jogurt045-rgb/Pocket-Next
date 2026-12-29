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

/*
 * What the joystick blocks can choose. The names are stable IDs stored in projects, so they must
 * not change. An unknown ID counts as the first entry.
 */

/** The directions in which the knob can move. */
enum class JoystickDirections { ALL, EIGHT, FOUR, HORIZONTAL, VERTICAL }

/** What the joystick does when a finger touches the stage. */
enum class JoystickPlacement {
    /** It stays where the project placed it. */
    FIXED,

    /** It jumps to the finger when the finger touches its half of the stage. */
    FLOATING,

    /** Like [FLOATING], and it follows the finger that leaves it. */
    FOLLOWING
}

/** Which parts of the joystick are drawn. */
enum class JoystickStyle { ARROWS, PLAIN, RING, KNOB }

/** The parts of a joystick that can have a picture of the project. */
enum class JoystickPart {
    KNOB,
    BASE,

    /** The knob while a finger holds it. Without a picture of its own it looks like [KNOB]. */
    TOUCHED_KNOB
}

/** What happens to an object that a joystick moves over the edge of the stage. */
enum class JoystickEdge { LEAVE, STOP, WRAP }

/** What a block can wait for. */
enum class JoystickState { TOUCHED, MOVED, RELEASED }

/** What a block can store in a variable. */
enum class JoystickValue { X, Y, DIRECTION, STRENGTH }

internal inline fun <reified T : Enum<T>> optionOf(id: String?): T =
    enumValues<T>().firstOrNull { it.name == id } ?: enumValues<T>().first()

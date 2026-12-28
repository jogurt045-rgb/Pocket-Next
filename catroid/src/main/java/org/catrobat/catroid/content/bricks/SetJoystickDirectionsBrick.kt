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

package org.catrobat.catroid.content.bricks

import android.content.Context
import android.view.View
import org.catrobat.catroid.R
import org.catrobat.catroid.content.Sprite
import org.catrobat.catroid.content.actions.ScriptSequenceAction
import org.catrobat.catroid.content.bricks.brickspinner.joystickOptions
import org.catrobat.catroid.content.bricks.brickspinner.setUpIdSpinner
import org.catrobat.catroid.gamepad.GamepadStick
import org.catrobat.catroid.stage.joystick.JoystickDirections
import org.catrobat.catroid.stage.joystick.optionOf

/** Sets the directions in which an on-screen joystick can move. */
class SetJoystickDirectionsBrick @JvmOverloads constructor(
    var stick: String = GamepadStick.LEFT.name,
    var directions: String = JoystickDirections.ALL.name
) : BrickBaseType() {

    override fun getViewResource(): Int = R.layout.brick_set_joystick_directions

    override fun getView(context: Context): View {
        super.getView(context)
        setUpIdSpinner(R.id.brick_set_joystick_directions_spinner, view, joystickOptions(context), stick) { stick = it }
        val directionsOptions = linkedMapOf(
            JoystickDirections.ALL.name to context.getString(R.string.joystick_directions_all),
            JoystickDirections.EIGHT.name to context.getString(R.string.joystick_directions_eight),
            JoystickDirections.FOUR.name to context.getString(R.string.joystick_directions_four),
            JoystickDirections.HORIZONTAL.name to context.getString(R.string.joystick_directions_horizontal),
            JoystickDirections.VERTICAL.name to context.getString(R.string.joystick_directions_vertical)
        )
        setUpIdSpinner(R.id.brick_set_joystick_directions_spinner_directions, view, directionsOptions, directions) {
            directions = it
        }
        return view
    }

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        sequence.addAction(sprite.actionFactory.createJoystickCommandAction(sprite, sequence, stick) {
            controller.setDirections(stick, optionOf(directions))
        })
    }

    companion object {
        private const val serialVersionUID = 1L
    }
}

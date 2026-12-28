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

/** Sets whether the device vibrates when a finger touches an on-screen joystick. */
class SetJoystickVibrationBrick @JvmOverloads constructor(
    var stick: String = GamepadStick.LEFT.name,
    var state: String = ON
) : BrickBaseType() {

    override fun getViewResource(): Int = R.layout.brick_set_joystick_vibration

    override fun getView(context: Context): View {
        super.getView(context)
        setUpIdSpinner(R.id.brick_set_joystick_vibration_spinner, view, joystickOptions(context), stick) { stick = it }
        val stateOptions = linkedMapOf(
            ON to context.getString(R.string.brick_flash_on),
            OFF to context.getString(R.string.brick_flash_off)
        )
        setUpIdSpinner(R.id.brick_set_joystick_vibration_spinner_state, view, stateOptions, state) { state = it }
        return view
    }

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        sequence.addAction(sprite.actionFactory.createJoystickCommandAction(sprite, sequence, stick) {
            controller.setVibrates(stick, state != OFF)
        })
    }

    override fun addRequiredResources(requiredResourcesSet: Brick.ResourcesSet) {
        requiredResourcesSet.add(Brick.VIBRATION)
        super.addRequiredResources(requiredResourcesSet)
    }

    companion object {
        private const val serialVersionUID = 1L

        /** Stable IDs that projects store. */
        const val ON = "ON"
        const val OFF = "OFF"
    }
}

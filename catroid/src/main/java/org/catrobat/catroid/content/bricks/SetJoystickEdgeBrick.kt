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
import org.catrobat.catroid.content.bricks.brickspinner.setUpIdSpinner
import org.catrobat.catroid.gamepad.GamepadStick
import org.catrobat.catroid.stage.joystick.JoystickEdge
import org.catrobat.catroid.stage.joystick.optionOf

/** Sets what happens when a joystick moves the object to the edge of the stage. */
class SetJoystickEdgeBrick @JvmOverloads constructor(
    var edge: String = JoystickEdge.STOP.name
) : BrickBaseType() {

    override fun getViewResource(): Int = R.layout.brick_set_joystick_edge

    override fun getView(context: Context): View {
        super.getView(context)
        val edgeOptions = linkedMapOf(
            JoystickEdge.STOP.name to context.getString(R.string.joystick_edge_stop),
            JoystickEdge.WRAP.name to context.getString(R.string.joystick_edge_wrap),
            JoystickEdge.LEAVE.name to context.getString(R.string.joystick_edge_leave)
        )
        setUpIdSpinner(R.id.brick_set_joystick_edge_spinner_edge, view, edgeOptions, edge) { edge = it }
        return view
    }

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        sequence.addAction(sprite.actionFactory.createJoystickCommandAction(sprite, sequence, GamepadStick.LEFT.name) {
            controller.setEdge(sprite, optionOf(edge))
        })
    }

    companion object {
        private const val serialVersionUID = 1L
    }
}

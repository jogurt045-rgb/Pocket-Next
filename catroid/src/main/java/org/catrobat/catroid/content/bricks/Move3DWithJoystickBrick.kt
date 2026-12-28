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
import org.catrobat.catroid.content.bricks.Brick.BrickField
import org.catrobat.catroid.content.bricks.brickspinner.joystickOptions
import org.catrobat.catroid.content.bricks.brickspinner.setUpIdSpinner
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.gamepad.GamepadStick
import org.catrobat.catroid.stage.three.DEFAULT_OBJECT_3D_ID

/** Shows an on-screen joystick and lets a 3D object walk with it, seen from the camera. */
class Move3DWithJoystickBrick @JvmOverloads constructor(
    id: Formula = Formula(DEFAULT_OBJECT_3D_ID),
    speed: Formula = Formula(DEFAULT_SPEED),
    var stick: String = GamepadStick.LEFT.name
) : FormulaBrick() {

    init {
        addAllowedBrickField(BrickField.OBJECT_3D_ID, R.id.brick_move_three_with_joystick_edit_text_id)
        setFormulaWithBrickField(BrickField.OBJECT_3D_ID, id)
        addAllowedBrickField(BrickField.SPEED, R.id.brick_move_three_with_joystick_edit_text_speed)
        setFormulaWithBrickField(BrickField.SPEED, speed)
    }

    override fun getViewResource(): Int = R.layout.brick_move_three_with_joystick

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.OBJECT_3D_ID

    override fun getView(context: Context): View {
        super.getView(context)
        setUpIdSpinner(R.id.brick_move_three_with_joystick_spinner, view, joystickOptions(context), stick) { stick = it }
        return view
    }

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val id = getFormulaWithBrickField(BrickField.OBJECT_3D_ID)
        val speed = getFormulaWithBrickField(BrickField.SPEED)
        sequence.addAction(sprite.actionFactory.createWorldCommandAction(sprite, sequence) {
            walkWithJoystick(id, stick, number(speed))
        })
    }

    companion object {
        private const val serialVersionUID = 1L
        private const val DEFAULT_SPEED = 4
    }
}

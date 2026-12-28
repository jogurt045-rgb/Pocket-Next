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

/** Moves the knob of an on-screen joystick without a finger. */
class MoveJoystickKnobBrick @JvmOverloads constructor(
    var stick: String = GamepadStick.LEFT.name,
    x: Formula = Formula(DEFAULT_X),
    y: Formula = Formula(0)
) : FormulaBrick() {

    init {
        addAllowedBrickField(BrickField.X_POSITION, R.id.brick_move_joystick_knob_edit_text_x)
        setFormulaWithBrickField(BrickField.X_POSITION, x)
        addAllowedBrickField(BrickField.Y_POSITION, R.id.brick_move_joystick_knob_edit_text_y)
        setFormulaWithBrickField(BrickField.Y_POSITION, y)
    }

    override fun getViewResource(): Int = R.layout.brick_move_joystick_knob

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.X_POSITION

    override fun getView(context: Context): View {
        super.getView(context)
        setUpIdSpinner(R.id.brick_move_joystick_knob_spinner, view, joystickOptions(context), stick) { stick = it }
        return view
    }

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val x = getFormulaWithBrickField(BrickField.X_POSITION)
        val y = getFormulaWithBrickField(BrickField.Y_POSITION)
        sequence.addAction(sprite.actionFactory.createJoystickCommandAction(sprite, sequence, stick) {
            controller.moveKnob(stick, number(x), number(y))
        })
    }

    companion object {
        private const val serialVersionUID = 1L
        private const val DEFAULT_X = 100
    }
}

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
import org.catrobat.catroid.stage.joystick.JoystickMovement

/** Shows an on-screen joystick and lets the object speed up and slow down gently with it. */
class GlideWithJoystickBrick @JvmOverloads constructor(
    var stick: String = GamepadStick.LEFT.name,
    speed: Formula = Formula(DEFAULT_SPEED),
    acceleration: Formula = Formula(DEFAULT_ACCELERATION),
    var direction: String = TURN
) : FormulaBrick() {

    init {
        addAllowedBrickField(BrickField.STEPS, R.id.brick_glide_with_joystick_edit_text_speed)
        setFormulaWithBrickField(BrickField.STEPS, speed)
        addAllowedBrickField(BrickField.SPEED, R.id.brick_glide_with_joystick_edit_text_acceleration)
        setFormulaWithBrickField(BrickField.SPEED, acceleration)
    }

    override fun getViewResource(): Int = R.layout.brick_glide_with_joystick

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.STEPS

    override fun getView(context: Context): View {
        super.getView(context)
        setUpIdSpinner(R.id.brick_glide_with_joystick_spinner, view, joystickOptions(context), stick) { stick = it }
        val directionOptions = linkedMapOf(
            TURN to context.getString(R.string.brick_move_with_joystick_turn),
            KEEP to context.getString(R.string.brick_move_with_joystick_keep)
        )
        setUpIdSpinner(R.id.brick_glide_with_joystick_spinner_direction, view, directionOptions, direction) {
            direction = it
        }
        return view
    }

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val speed = getFormulaWithBrickField(BrickField.STEPS)
        val acceleration = getFormulaWithBrickField(BrickField.SPEED)
        sequence.addAction(sprite.actionFactory.createJoystickCommandAction(sprite, sequence, stick) {
            controller.startMoving(
                sprite, JoystickMovement.Gliding(stick, number(speed), number(acceleration), direction == TURN)
            )
        })
    }

    companion object {
        private const val serialVersionUID = 1L
        private const val DEFAULT_SPEED = 500
        private const val DEFAULT_ACCELERATION = 600

        /** Stable IDs that projects store. */
        const val TURN = "TURN"
        const val KEEP = "KEEP"
    }
}

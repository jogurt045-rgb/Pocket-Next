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

import org.catrobat.catroid.R
import org.catrobat.catroid.content.Sprite
import org.catrobat.catroid.content.actions.ScriptSequenceAction
import org.catrobat.catroid.content.bricks.Brick.BrickField
import org.catrobat.catroid.formulaeditor.Formula

/** Turns the 3D camera around what it looks at. */
class Turn3DCameraBrick @JvmOverloads constructor(
    right: Formula = Formula(DEFAULT_ANGLE),
    up: Formula = Formula(0)
) : FormulaBrick() {

    init {
        addAllowedBrickField(BrickField.TURN_RIGHT_DEGREES, R.id.brick_turn_three_camera_edit_text_right)
        setFormulaWithBrickField(BrickField.TURN_RIGHT_DEGREES, right)
        addAllowedBrickField(BrickField.TURN_UP_DEGREES, R.id.brick_turn_three_camera_edit_text_up)
        setFormulaWithBrickField(BrickField.TURN_UP_DEGREES, up)
    }

    override fun getViewResource(): Int = R.layout.brick_turn_three_camera

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.TURN_RIGHT_DEGREES

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val right = getFormulaWithBrickField(BrickField.TURN_RIGHT_DEGREES)
        val up = getFormulaWithBrickField(BrickField.TURN_UP_DEGREES)
        sequence.addAction(sprite.actionFactory.createWorldCommandAction(sprite, sequence) {
            world.camera.turn(number(right), number(up))
        })
    }

    companion object {
        private const val serialVersionUID = 1L
        private const val DEFAULT_ANGLE = 15
    }
}

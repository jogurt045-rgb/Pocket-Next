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

import com.badlogic.gdx.math.Vector3
import org.catrobat.catroid.R
import org.catrobat.catroid.content.Sprite
import org.catrobat.catroid.content.actions.ScriptSequenceAction
import org.catrobat.catroid.content.bricks.Brick.BrickField
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.stage.three.DEFAULT_OBJECT_3D_ID

/** Moves a 3D object in the direction in which it looks. */
class Move3DForwardBrick @JvmOverloads constructor(
    id: Formula = Formula(DEFAULT_OBJECT_3D_ID),
    steps: Formula = Formula(1)
) : FormulaBrick() {

    init {
        addAllowedBrickField(BrickField.OBJECT_3D_ID, R.id.brick_move_three_forward_edit_text_id)
        setFormulaWithBrickField(BrickField.OBJECT_3D_ID, id)
        addAllowedBrickField(BrickField.STEPS, R.id.brick_move_three_forward_edit_text_steps)
        setFormulaWithBrickField(BrickField.STEPS, steps)
    }

    override fun getViewResource(): Int = R.layout.brick_move_three_forward

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.OBJECT_3D_ID

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val id = getFormulaWithBrickField(BrickField.OBJECT_3D_ID)
        val steps = getFormulaWithBrickField(BrickField.STEPS)
        sequence.addAction(sprite.actionFactory.createWorldCommandAction(sprite, sequence) {
            item(id)?.let { world.physics.move(it, it.forward(Vector3()).scl(number(steps))) }
        })
    }

    companion object {
        private const val serialVersionUID = 1L
    }
}

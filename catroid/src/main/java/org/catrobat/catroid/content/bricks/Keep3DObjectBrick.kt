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
import org.catrobat.catroid.stage.three.DEFAULT_OBJECT_3D_ID

/**
 * Puts a 3D object to a position again for every picture, for example an energy bar above a player that moves. The
 * formulas are calculated each time. [Place3DObjectBrick] ends it.
 */
class Keep3DObjectBrick @JvmOverloads constructor(
    id: Formula = Formula(DEFAULT_OBJECT_3D_ID),
    x: Formula = Formula(0),
    y: Formula = Formula(0),
    z: Formula = Formula(0)
) : FormulaBrick() {

    init {
        addAllowedBrickField(BrickField.OBJECT_3D_ID, R.id.brick_keep_three_object_edit_text_id)
        setFormulaWithBrickField(BrickField.OBJECT_3D_ID, id)
        addAllowedBrickField(BrickField.X_POSITION, R.id.brick_keep_three_object_edit_text_x)
        setFormulaWithBrickField(BrickField.X_POSITION, x)
        addAllowedBrickField(BrickField.Y_POSITION, R.id.brick_keep_three_object_edit_text_y)
        setFormulaWithBrickField(BrickField.Y_POSITION, y)
        addAllowedBrickField(BrickField.Z_POSITION, R.id.brick_keep_three_object_edit_text_z)
        setFormulaWithBrickField(BrickField.Z_POSITION, z)
    }

    override fun getViewResource(): Int = R.layout.brick_keep_three_object

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.OBJECT_3D_ID

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val id = getFormulaWithBrickField(BrickField.OBJECT_3D_ID)
        val x = getFormulaWithBrickField(BrickField.X_POSITION)
        val y = getFormulaWithBrickField(BrickField.Y_POSITION)
        val z = getFormulaWithBrickField(BrickField.Z_POSITION)
        sequence.addAction(sprite.actionFactory.createWorldCommandAction(sprite, sequence) {
            keep(id, x, y, z)
        })
    }

    companion object {
        private const val serialVersionUID = 1L
    }
}

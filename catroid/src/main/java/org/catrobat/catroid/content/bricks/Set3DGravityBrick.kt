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

/** Sets how strongly 3D objects fall and where the ground is. */
class Set3DGravityBrick @JvmOverloads constructor(
    gravity: Formula = Formula(DEFAULT_GRAVITY),
    height: Formula = Formula(0)
) : FormulaBrick() {

    init {
        addAllowedBrickField(BrickField.GRAVITY_3D, R.id.brick_set_three_gravity_edit_text_gravity)
        setFormulaWithBrickField(BrickField.GRAVITY_3D, gravity)
        addAllowedBrickField(BrickField.HEIGHT_3D, R.id.brick_set_three_gravity_edit_text_height)
        setFormulaWithBrickField(BrickField.HEIGHT_3D, height)
    }

    override fun getViewResource(): Int = R.layout.brick_set_three_gravity

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.GRAVITY_3D

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val gravity = getFormulaWithBrickField(BrickField.GRAVITY_3D)
        val height = getFormulaWithBrickField(BrickField.HEIGHT_3D)
        sequence.addAction(sprite.actionFactory.createWorldCommandAction(sprite, sequence) {
            world.setGravity(number(gravity), number(height))
        })
    }

    companion object {
        private const val serialVersionUID = 1L
        private const val DEFAULT_GRAVITY = 20
    }
}

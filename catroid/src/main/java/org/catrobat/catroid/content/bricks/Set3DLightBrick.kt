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

/** Sets how bright the 3D world is and where its light comes from. */
class Set3DLightBrick @JvmOverloads constructor(
    brightness: Formula = Formula(DEFAULT_BRIGHTNESS),
    direction: Formula = Formula(DEFAULT_DIRECTION)
) : FormulaBrick() {

    init {
        addAllowedBrickField(BrickField.BRIGHTNESS, R.id.brick_set_three_light_edit_text_brightness)
        setFormulaWithBrickField(BrickField.BRIGHTNESS, brightness)
        addAllowedBrickField(BrickField.DEGREES, R.id.brick_set_three_light_edit_text_direction)
        setFormulaWithBrickField(BrickField.DEGREES, direction)
    }

    override fun getViewResource(): Int = R.layout.brick_set_three_light

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.BRIGHTNESS

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val brightness = getFormulaWithBrickField(BrickField.BRIGHTNESS)
        val direction = getFormulaWithBrickField(BrickField.DEGREES)
        sequence.addAction(sprite.actionFactory.createWorldCommandAction(sprite, sequence) {
            world.setLight(number(brightness), number(direction))
        })
    }

    companion object {
        private const val serialVersionUID = 1L
        private const val DEFAULT_BRIGHTNESS = 100
        private const val DEFAULT_DIRECTION = 40
    }
}

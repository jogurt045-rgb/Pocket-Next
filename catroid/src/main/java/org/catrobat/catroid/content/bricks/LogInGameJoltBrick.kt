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
import org.catrobat.catroid.gamejolt.StageGameJolt

class LogInGameJoltBrick @JvmOverloads constructor(
    name: Formula = Formula(""),
    token: Formula = Formula("")
) : FormulaBrick() {

    init {
        addAllowedBrickField(BrickField.PLAYER_NAME, R.id.brick_log_in_game_jolt_edit_text_name)
        addAllowedBrickField(BrickField.PLAYER_TOKEN, R.id.brick_log_in_game_jolt_edit_text_token)
        setFormulaWithBrickField(BrickField.PLAYER_NAME, name)
        setFormulaWithBrickField(BrickField.PLAYER_TOKEN, token)
    }

    override fun getViewResource(): Int = R.layout.brick_log_in_game_jolt

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.PLAYER_NAME

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val name = getFormulaWithBrickField(BrickField.PLAYER_NAME)
        val token = getFormulaWithBrickField(BrickField.PLAYER_TOKEN)
        sequence.addAction(sprite.actionFactory.createStageTaskAction(sprite, sequence) {
            StageGameJolt.service.logIn(text(name), text(token))
        })
    }

    companion object {
        private const val serialVersionUID = 1L
    }
}

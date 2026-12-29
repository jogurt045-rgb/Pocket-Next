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
import org.catrobat.catroid.gamejolt.GameJoltActivity
import org.catrobat.catroid.stage.StageWindows

class ShowLeaderboardBrick @JvmOverloads constructor(
    tableId: Formula = Formula(0)
) : FormulaBrick() {

    init {
        addAllowedBrickField(BrickField.LEADERBOARD_ID, R.id.brick_show_leaderboard_edit_text_table_id)
        setFormulaWithBrickField(BrickField.LEADERBOARD_ID, tableId)
    }

    override fun getViewResource(): Int = R.layout.brick_show_leaderboard

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.LEADERBOARD_ID

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val tableId = getFormulaWithBrickField(BrickField.LEADERBOARD_ID)
        sequence.addAction(sprite.actionFactory.createStageTaskAction(sprite, sequence) {
            val table = text(tableId)
            StageWindows.open { GameJoltActivity.createIntent(it, GameJoltActivity.Page.SCORES, table) }
        })
    }

    companion object {
        private const val serialVersionUID = 1L
    }
}

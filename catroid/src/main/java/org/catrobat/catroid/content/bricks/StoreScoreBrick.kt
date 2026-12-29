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
import org.catrobat.catroid.content.bricks.brickspinner.setUpIdSpinner
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.gamejolt.StageGameJolt

class StoreScoreBrick @JvmOverloads constructor(
    place: Formula = Formula(1),
    tableId: Formula = Formula(0),
    var part: String = SCORE
) : UserVariableBrickWithFormula() {

    init {
        addAllowedBrickField(BrickField.PLACE, R.id.brick_store_score_edit_text_place)
        addAllowedBrickField(BrickField.LEADERBOARD_ID, R.id.brick_store_score_edit_text_table_id)
        setFormulaWithBrickField(BrickField.PLACE, place)
        setFormulaWithBrickField(BrickField.LEADERBOARD_ID, tableId)
    }

    override fun getViewResource(): Int = R.layout.brick_store_score

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.PLACE

    override fun getSpinnerId(): Int = R.id.brick_store_score_spinner_variable

    override fun getView(context: Context): View {
        super.getView(context)
        val partOptions = linkedMapOf(
            SCORE to context.getString(R.string.game_jolt_score),
            PLAYER to context.getString(R.string.game_jolt_player)
        )
        setUpIdSpinner(R.id.brick_store_score_spinner_part, view, partOptions, part) { part = it }
        return view
    }

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val place = getFormulaWithBrickField(BrickField.PLACE)
        val tableId = getFormulaWithBrickField(BrickField.LEADERBOARD_ID)
        val variable = userVariable
        val part = part
        sequence.addAction(sprite.actionFactory.createStageTaskAction(sprite, sequence) {
            StageGameJolt.service.scoreAt(number(place).toInt(), text(tableId)) {
                variable?.value = if (part == PLAYER) it.player else it.text.toDoubleOrNull() ?: it.text
            }
        })
    }

    companion object {
        private const val serialVersionUID = 1L

        /** Stable IDs that projects store. */
        const val SCORE = "SCORE"
        const val PLAYER = "PLAYER"
    }
}

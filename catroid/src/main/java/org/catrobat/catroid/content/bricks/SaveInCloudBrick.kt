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

class SaveInCloudBrick @JvmOverloads constructor(
    value: Formula = Formula(0),
    key: Formula = Formula("level"),
    var owner: String = PLAYER
) : FormulaBrick() {

    init {
        addAllowedBrickField(BrickField.CLOUD_VALUE, R.id.brick_save_in_cloud_edit_text_value)
        addAllowedBrickField(BrickField.CLOUD_KEY, R.id.brick_save_in_cloud_edit_text_key)
        setFormulaWithBrickField(BrickField.CLOUD_VALUE, value)
        setFormulaWithBrickField(BrickField.CLOUD_KEY, key)
    }

    override fun getViewResource(): Int = R.layout.brick_save_in_cloud

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.CLOUD_VALUE

    override fun getView(context: Context): View {
        super.getView(context)
        val ownerOptions = linkedMapOf(
            PLAYER to context.getString(R.string.game_jolt_own_data),
            EVERYONE to context.getString(R.string.game_jolt_shared_data)
        )
        setUpIdSpinner(R.id.brick_save_in_cloud_spinner_owner, view, ownerOptions, owner) { owner = it }
        return view
    }

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val value = getFormulaWithBrickField(BrickField.CLOUD_VALUE)
        val key = getFormulaWithBrickField(BrickField.CLOUD_KEY)
        val owner = owner
        sequence.addAction(sprite.actionFactory.createStageTaskAction(sprite, sequence) {
            StageGameJolt.service.save(text(key), text(value), isShared = owner == EVERYONE)
            null
        })
    }

    companion object {
        private const val serialVersionUID = 1L

        /** Stable IDs that projects store. */
        const val PLAYER = "PLAYER"
        const val EVERYONE = "EVERYONE"
    }
}

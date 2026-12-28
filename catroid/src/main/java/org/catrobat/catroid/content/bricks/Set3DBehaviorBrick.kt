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
import org.catrobat.catroid.stage.three.DEFAULT_OBJECT_3D_ID
import org.catrobat.catroid.three.Behavior

/** Sets whether a 3D object is solid or falls. */
class Set3DBehaviorBrick @JvmOverloads constructor(
    id: Formula = Formula(DEFAULT_OBJECT_3D_ID),
    var behavior: String = Behavior.SOLID.name
) : FormulaBrick() {

    init {
        addAllowedBrickField(BrickField.OBJECT_3D_ID, R.id.brick_set_three_behavior_edit_text_id)
        setFormulaWithBrickField(BrickField.OBJECT_3D_ID, id)
    }

    override fun getViewResource(): Int = R.layout.brick_set_three_behavior

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.OBJECT_3D_ID

    override fun getView(context: Context): View {
        super.getView(context)
        val behaviorOptions = linkedMapOf(
            Behavior.SOLID.name to context.getString(R.string.three_behavior_solid),
            Behavior.FALLING.name to context.getString(R.string.three_behavior_falling),
            Behavior.NONE.name to context.getString(R.string.three_behavior_none)
        )
        setUpIdSpinner(R.id.brick_set_three_behavior_spinner_behavior, view, behaviorOptions, behavior) {
            behavior = it
        }
        return view
    }

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val id = getFormulaWithBrickField(BrickField.OBJECT_3D_ID)
        sequence.addAction(sprite.actionFactory.createWorldCommandAction(sprite, sequence) {
            item(id)?.behavior = Behavior.valueOf(behavior)
        })
    }

    companion object {
        private const val serialVersionUID = 1L
    }
}

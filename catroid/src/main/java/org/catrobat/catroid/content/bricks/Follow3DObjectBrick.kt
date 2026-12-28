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
import org.catrobat.catroid.three.FollowMode

/** Lets the 3D camera follow a 3D object. */
class Follow3DObjectBrick @JvmOverloads constructor(
    id: Formula = Formula(DEFAULT_OBJECT_3D_ID),
    distance: Formula = Formula(DEFAULT_DISTANCE),
    height: Formula = Formula(DEFAULT_HEIGHT),
    var mode: String = FollowMode.BEHIND.name
) : FormulaBrick() {

    init {
        addAllowedBrickField(BrickField.OBJECT_3D_ID, R.id.brick_follow_three_object_edit_text_id)
        setFormulaWithBrickField(BrickField.OBJECT_3D_ID, id)
        addAllowedBrickField(BrickField.DISTANCE_3D, R.id.brick_follow_three_object_edit_text_distance)
        setFormulaWithBrickField(BrickField.DISTANCE_3D, distance)
        addAllowedBrickField(BrickField.HEIGHT_3D, R.id.brick_follow_three_object_edit_text_height)
        setFormulaWithBrickField(BrickField.HEIGHT_3D, height)
    }

    override fun getViewResource(): Int = R.layout.brick_follow_three_object

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.OBJECT_3D_ID

    override fun getView(context: Context): View {
        super.getView(context)
        val modeOptions = linkedMapOf(
            FollowMode.BEHIND.name to context.getString(R.string.three_follow_behind),
            FollowMode.SAME_SIDE.name to context.getString(R.string.three_follow_same_side),
            FollowMode.EYES.name to context.getString(R.string.three_follow_eyes)
        )
        setUpIdSpinner(R.id.brick_follow_three_object_spinner_mode, view, modeOptions, mode) {
            mode = it
        }
        return view
    }

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val id = getFormulaWithBrickField(BrickField.OBJECT_3D_ID)
        val distance = getFormulaWithBrickField(BrickField.DISTANCE_3D)
        val height = getFormulaWithBrickField(BrickField.HEIGHT_3D)
        sequence.addAction(sprite.actionFactory.createWorldCommandAction(sprite, sequence) {
            item(id)?.let { world.camera.follow(it, number(distance), number(height), FollowMode.valueOf(mode)) }
        })
    }

    companion object {
        private const val serialVersionUID = 1L
        private const val DEFAULT_DISTANCE = 6
        private const val DEFAULT_HEIGHT = 3
    }
}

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
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.R
import org.catrobat.catroid.content.Sprite
import org.catrobat.catroid.content.actions.ScriptSequenceAction
import org.catrobat.catroid.content.bricks.Brick.BrickField
import org.catrobat.catroid.content.bricks.brickspinner.setUpIdSpinner
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.stage.three.DEFAULT_OBJECT_3D_ID
import org.catrobat.catroid.ui.UiUtils
import org.catrobat.catroid.ui.fragment.FormulaEditorFragment
import org.catrobat.catroid.ui.recyclerview.fragment.ScriptFragment
import org.catrobat.catroid.ui.world.AnimationPicker
import org.catrobat.catroid.ui.world.animationsOf

/** Plays an animation of the file of a 3D object. It is found by its name or number. */
class Play3DAnimationBrick @JvmOverloads constructor(
    id: Formula = Formula(DEFAULT_OBJECT_3D_ID),
    animation: Formula = Formula(1),
    var repeats: String = FOREVER
) : FormulaBrick() {

    init {
        addAllowedBrickField(BrickField.OBJECT_3D_ID, R.id.brick_play_three_animation_edit_text_id)
        setFormulaWithBrickField(BrickField.OBJECT_3D_ID, id)
        addAllowedBrickField(BrickField.ANIMATION_3D, R.id.brick_play_three_animation_edit_text_animation)
        setFormulaWithBrickField(BrickField.ANIMATION_3D, animation)
    }

    override fun getViewResource(): Int = R.layout.brick_play_three_animation

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.OBJECT_3D_ID

    override fun getView(context: Context): View {
        super.getView(context)
        val repeatsOptions = linkedMapOf(
            FOREVER to context.getString(R.string.brick_forever),
            ONCE to context.getString(R.string.once)
        )
        setUpIdSpinner(R.id.brick_play_three_animation_spinner_repeats, view, repeatsOptions, repeats) {
            repeats = it
        }
        return view
    }

    /** Shows the animations of the model instead of asking for a name. */
    override fun showFormulaEditorToEditFormula(view: View) {
        val fragment = UiUtils.getActivityFromView(view)?.supportFragmentManager?.findFragmentById(R.id.fragment_container)
        val isInEditor = fragment is FormulaEditorFragment
        val picksAnimation = view.id == R.id.brick_play_three_animation_edit_text_animation
        if (isInEditor || !picksAnimation) {
            super.showFormulaEditorToEditFormula(view)
        }
        val scene = ProjectManager.getInstance().currentlyEditedScene
        if (!picksAnimation || fragment == null || scene == null) {
            return
        }
        val object3D = textOf(BrickField.OBJECT_3D_ID)
        AnimationPicker(fragment, textOf(BrickField.ANIMATION_3D)).show({ animationsOf(scene, object3D) }, {
            if (!isInEditor) super.showFormulaEditorToEditFormula(view)
        }) { name ->
            setFormulaWithBrickField(BrickField.ANIMATION_3D, Formula(name))
            (fragment as? FormulaEditorFragment)?.updateFragmentAfterVisualPlacement()
            (fragment as? ScriptFragment)?.notifyDataSetChanged()
        }
    }

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val id = getFormulaWithBrickField(BrickField.OBJECT_3D_ID)
        val animation = getFormulaWithBrickField(BrickField.ANIMATION_3D)
        sequence.addAction(sprite.actionFactory.createWorldCommandAction(sprite, sequence) {
            item(id)?.play(text(animation), repeats != ONCE)
        })
    }

    companion object {
        private const val serialVersionUID = 1L

        /** Stable IDs that projects store. */
        const val FOREVER = "FOREVER"
        const val ONCE = "ONCE"
    }
}

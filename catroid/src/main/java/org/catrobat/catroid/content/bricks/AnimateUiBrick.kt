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
import org.catrobat.catroid.stage.ui.UiAnimation
import org.catrobat.catroid.stage.ui.uiOption

/** Lets an element move all the time so that the player notices it. */
class AnimateUiBrick @JvmOverloads constructor(
    id: Formula = Formula("button"),
    var animation: String = UiAnimation.PULSE.name
) : FormulaBrick() {

    init {
        addAllowedBrickField(BrickField.UI_ID, R.id.brick_animate_ui_edit_text_id)
        setFormulaWithBrickField(BrickField.UI_ID, id)
    }

    override fun getViewResource(): Int = R.layout.brick_animate_ui

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.UI_ID

    override fun getView(context: Context): View {
        super.getView(context)
        val options = linkedMapOf(
            UiAnimation.PULSE.name to context.getString(R.string.ui_animation_pulse),
            UiAnimation.SHAKE.name to context.getString(R.string.ui_animation_shake),
            UiAnimation.JUMP.name to context.getString(R.string.ui_animation_jump),
            UiAnimation.BLINK.name to context.getString(R.string.ui_animation_blink),
            UiAnimation.SWING.name to context.getString(R.string.ui_animation_swing),
            UiAnimation.NONE.name to context.getString(R.string.three_no_animation)
        )
        setUpIdSpinner(R.id.brick_animate_ui_spinner_animation, view, options, animation) { animation = it }
        return view
    }

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val id = getFormulaWithBrickField(BrickField.UI_ID)
        val chosen = animation
        sequence.addAction(sprite.actionFactory.createUiCommandAction(sprite, sequence) {
            item(id)?.animation = uiOption(chosen)
        })
    }

    companion object {
        private const val serialVersionUID = 1L
    }
}

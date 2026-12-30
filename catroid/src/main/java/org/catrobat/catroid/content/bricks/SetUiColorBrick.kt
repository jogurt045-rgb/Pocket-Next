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
import org.catrobat.catroid.stage.ui.UiPart
import org.catrobat.catroid.stage.ui.uiOption

/** Changes a color of an element. */
class SetUiColorBrick @JvmOverloads constructor(
    id: Formula = Formula("bar"),
    color: Formula = Formula("#FF3D71"),
    var part: String = UiPart.MAIN.name
) : FormulaBrick() {

    init {
        addAllowedBrickField(BrickField.UI_ID, R.id.brick_set_ui_color_edit_text_id)
        setFormulaWithBrickField(BrickField.UI_ID, id)
        addAllowedBrickField(BrickField.COLOR, R.id.brick_set_ui_color_edit_text_color)
        setFormulaWithBrickField(BrickField.COLOR, color)
    }

    override fun getViewResource(): Int = R.layout.brick_set_ui_color

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.UI_ID

    override fun getView(context: Context): View {
        super.getView(context)
        val options = linkedMapOf(
            UiPart.MAIN.name to context.getString(R.string.ui_part_main),
            UiPart.BACKGROUND.name to context.getString(R.string.joystick_part_base),
            UiPart.TEXT.name to context.getString(R.string.ui_label),
            UiPart.BORDER.name to context.getString(R.string.ui_part_border)
        )
        setUpIdSpinner(R.id.brick_set_ui_color_spinner_part, view, options, part) { part = it }
        return view
    }

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val id = getFormulaWithBrickField(BrickField.UI_ID)
        val color = getFormulaWithBrickField(BrickField.COLOR)
        val chosen = part
        sequence.addAction(sprite.actionFactory.createUiCommandAction(sprite, sequence) {
            color(color)?.let { ui.setColor(text(id), uiOption(chosen), it) }
        })
    }

    companion object {
        private const val serialVersionUID = 1L
    }
}

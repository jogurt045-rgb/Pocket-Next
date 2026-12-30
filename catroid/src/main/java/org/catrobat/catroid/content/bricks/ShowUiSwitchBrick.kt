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
import org.catrobat.catroid.content.actions.ProjectUiVariable
import org.catrobat.catroid.content.actions.ScriptSequenceAction
import org.catrobat.catroid.content.bricks.Brick.BrickField
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.stage.ui.UiKind

/** Shows a switch that sets a variable to 1 or 0. */
class ShowUiSwitchBrick @JvmOverloads constructor(
    id: Formula = Formula("switch"),
    x: Formula = Formula(0),
    y: Formula = Formula(0)
) : UserVariableBrickWithVisualPlacement() {

    init {
        addAllowedBrickField(BrickField.UI_ID, R.id.brick_show_ui_switch_edit_text_id)
        setFormulaWithBrickField(BrickField.UI_ID, id)
        addAllowedBrickField(BrickField.X_POSITION, R.id.brick_show_ui_switch_edit_text_x)
        setFormulaWithBrickField(BrickField.X_POSITION, x)
        addAllowedBrickField(BrickField.Y_POSITION, R.id.brick_show_ui_switch_edit_text_y)
        setFormulaWithBrickField(BrickField.Y_POSITION, y)
    }

    override fun getViewResource(): Int = R.layout.brick_show_ui_switch

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.UI_ID

    override fun getSpinnerId(): Int = R.id.brick_show_ui_switch_spinner_variable

    override fun getXBrickField() = BrickField.X_POSITION

    override fun getYBrickField() = BrickField.Y_POSITION

    override fun getXEditTextId(): Int = R.id.brick_show_ui_switch_edit_text_x

    override fun getYEditTextId(): Int = R.id.brick_show_ui_switch_edit_text_y

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val id = getFormulaWithBrickField(BrickField.UI_ID)
        val x = getFormulaWithBrickField(BrickField.X_POSITION)
        val y = getFormulaWithBrickField(BrickField.Y_POSITION)
        val variable = userVariable
        sequence.addAction(sprite.actionFactory.createUiCommandAction(sprite, sequence) {
            ui.show(text(id), UiKind.SWITCH, number(x), number(y)) { this.variable = variable?.let(::ProjectUiVariable) }
        })
    }

    companion object {
        private const val serialVersionUID = 1L
    }
}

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
import org.catrobat.catroid.stage.ui.UiIcon
import org.catrobat.catroid.stage.ui.UiKind
import org.catrobat.catroid.stage.ui.uiOption

/** Shows as many hearts or other icons as the maximum, and fills those that are left. */
class ShowUiIconsBrick @JvmOverloads constructor(
    id: Formula = Formula("lives"),
    value: Formula = Formula(3),
    max: Formula = Formula(5),
    x: Formula = Formula(0),
    y: Formula = Formula(0),
    var icon: String = UiIcon.HEART.name
) : VisualPlacementBrick() {

    init {
        addAllowedBrickField(BrickField.UI_ID, R.id.brick_show_ui_icons_edit_text_id)
        setFormulaWithBrickField(BrickField.UI_ID, id)
        addAllowedBrickField(BrickField.UI_VALUE, R.id.brick_show_ui_icons_edit_text_value)
        setFormulaWithBrickField(BrickField.UI_VALUE, value)
        addAllowedBrickField(BrickField.UI_MAX, R.id.brick_show_ui_icons_edit_text_max)
        setFormulaWithBrickField(BrickField.UI_MAX, max)
        addAllowedBrickField(BrickField.X_POSITION, R.id.brick_show_ui_icons_edit_text_x)
        setFormulaWithBrickField(BrickField.X_POSITION, x)
        addAllowedBrickField(BrickField.Y_POSITION, R.id.brick_show_ui_icons_edit_text_y)
        setFormulaWithBrickField(BrickField.Y_POSITION, y)
    }

    override fun getViewResource(): Int = R.layout.brick_show_ui_icons

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.UI_ID

    override fun getXBrickField() = BrickField.X_POSITION

    override fun getYBrickField() = BrickField.Y_POSITION

    override fun getXEditTextId(): Int = R.id.brick_show_ui_icons_edit_text_x

    override fun getYEditTextId(): Int = R.id.brick_show_ui_icons_edit_text_y

    override fun getView(context: Context): View {
        super.getView(context)
        val options = linkedMapOf(
            UiIcon.HEART.name to context.getString(R.string.ui_hearts),
            UiIcon.STAR.name to context.getString(R.string.ui_stars),
            UiIcon.COIN.name to context.getString(R.string.ui_coins),
            UiIcon.LIGHTNING.name to context.getString(R.string.ui_lightning),
            UiIcon.GEM.name to context.getString(R.string.ui_gems),
            UiIcon.SHIELD.name to context.getString(R.string.ui_shields)
        )
        setUpIdSpinner(R.id.brick_show_ui_icons_spinner_icon, view, options, icon) { icon = it }
        return view
    }

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val id = getFormulaWithBrickField(BrickField.UI_ID)
        val value = getFormulaWithBrickField(BrickField.UI_VALUE)
        val max = getFormulaWithBrickField(BrickField.UI_MAX)
        val x = getFormulaWithBrickField(BrickField.X_POSITION)
        val y = getFormulaWithBrickField(BrickField.Y_POSITION)
        val chosen = icon
        sequence.addAction(sprite.actionFactory.createUiCommandAction(sprite, sequence) {
            ui.show(text(id), UiKind.ICONS, number(x), number(y)) {
                readValue = liveNumber(value)
                readMax = liveNumber(max)
                icon = uiOption(chosen)
            }
        })
    }

    companion object {
        private const val serialVersionUID = 1L
    }
}

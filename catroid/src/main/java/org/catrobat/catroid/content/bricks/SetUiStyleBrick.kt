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
import org.catrobat.catroid.stage.ui.UiStyle
import org.catrobat.catroid.stage.ui.uiOption

/** Changes the shape of an element. */
class SetUiStyleBrick @JvmOverloads constructor(
    id: Formula = Formula("bar"),
    var style: String = UiStyle.ROUND.name
) : FormulaBrick() {

    init {
        addAllowedBrickField(BrickField.UI_ID, R.id.brick_set_ui_style_edit_text_id)
        setFormulaWithBrickField(BrickField.UI_ID, id)
    }

    override fun getViewResource(): Int = R.layout.brick_set_ui_style

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.UI_ID

    override fun getView(context: Context): View {
        super.getView(context)
        val options = linkedMapOf(
            UiStyle.ROUND.name to context.getString(R.string.ui_style_round),
            UiStyle.FLAT.name to context.getString(R.string.ui_style_flat),
            UiStyle.GAME.name to context.getString(R.string.ui_style_game),
            UiStyle.PARTS.name to context.getString(R.string.ui_style_parts),
            UiStyle.OUTLINE.name to context.getString(R.string.ui_style_outline)
        )
        setUpIdSpinner(R.id.brick_set_ui_style_spinner_style, view, options, style) { style = it }
        return view
    }

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val id = getFormulaWithBrickField(BrickField.UI_ID)
        val chosen = style
        sequence.addAction(sprite.actionFactory.createUiCommandAction(sprite, sequence) {
            item(id)?.style = uiOption(chosen)
        })
    }

    companion object {
        private const val serialVersionUID = 1L
    }
}

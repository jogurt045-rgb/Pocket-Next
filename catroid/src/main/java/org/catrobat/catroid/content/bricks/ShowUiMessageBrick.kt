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
import org.catrobat.catroid.stage.ui.UiPlace
import org.catrobat.catroid.stage.ui.uiOption

/** Shows a message that disappears by itself. The script goes on at once. */
class ShowUiMessageBrick @JvmOverloads constructor(
    text: Formula = Formula("Hello!"),
    seconds: Formula = Formula(2),
    var place: String = UiPlace.TOP.name
) : FormulaBrick() {

    init {
        addAllowedBrickField(BrickField.UI_TEXT, R.id.brick_show_ui_message_edit_text_text)
        setFormulaWithBrickField(BrickField.UI_TEXT, text)
        addAllowedBrickField(BrickField.DURATION_IN_SECONDS, R.id.brick_show_ui_message_edit_text_seconds)
        setFormulaWithBrickField(BrickField.DURATION_IN_SECONDS, seconds)
    }

    override fun getViewResource(): Int = R.layout.brick_show_ui_message

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.UI_TEXT

    override fun getView(context: Context): View {
        super.getView(context)
        val options = linkedMapOf(
            UiPlace.TOP.name to context.getString(R.string.ad_top),
            UiPlace.MIDDLE.name to context.getString(R.string.ui_middle),
            UiPlace.BOTTOM.name to context.getString(R.string.ad_bottom)
        )
        setUpIdSpinner(R.id.brick_show_ui_message_spinner_place, view, options, place) { place = it }
        return view
    }

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val text = getFormulaWithBrickField(BrickField.UI_TEXT)
        val seconds = getFormulaWithBrickField(BrickField.DURATION_IN_SECONDS)
        val chosen = place
        sequence.addAction(sprite.actionFactory.createUiCommandAction(sprite, sequence) {
            ui.showMessage(text(text), number(seconds), uiOption(chosen))
        })
    }

    companion object {
        private const val serialVersionUID = 1L
    }
}

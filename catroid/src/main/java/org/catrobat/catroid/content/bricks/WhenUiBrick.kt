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
import org.catrobat.catroid.content.WhenUiScript
import org.catrobat.catroid.content.actions.ScriptSequenceAction
import org.catrobat.catroid.content.bricks.brickspinner.setUpIdSpinner
import org.catrobat.catroid.stage.ui.UiEvent

/** Starts its script when the player uses a button or another element, or when a countdown is over. */
class WhenUiBrick(private var script: WhenUiScript) : FormulaBrick(), ScriptBrick {

    constructor() : this(WhenUiScript())

    init {
        addAllowedBrickField(Brick.BrickField.UI_ID, R.id.brick_when_ui_edit_text_id)
        script.scriptBrick = this
        commentedOut = script.isCommentedOut
        formulaMap = script.formulaMap
    }

    override fun getScript(): WhenUiScript = script

    override fun clone(): Brick {
        val clone = super.clone() as WhenUiBrick
        clone.script = script.clone() as WhenUiScript
        clone.script.scriptBrick = clone
        clone.formulaMap = clone.script.formulaMap
        return clone
    }

    override fun getViewResource(): Int = R.layout.brick_when_ui

    override fun getDefaultBrickField(): Brick.FormulaField = Brick.BrickField.UI_ID

    override fun getView(context: Context): View {
        super.getView(context)
        val options = linkedMapOf(
            UiEvent.TAPPED.name to context.getString(R.string.ui_event_tapped),
            UiEvent.PRESSED.name to context.getString(R.string.ui_event_pressed),
            UiEvent.RELEASED.name to context.getString(R.string.ui_event_released),
            UiEvent.CHANGED.name to context.getString(R.string.ui_event_changed),
            UiEvent.TIME_OVER.name to context.getString(R.string.ui_event_time_over)
        )
        setUpIdSpinner(R.id.brick_when_ui_spinner_event, view, options, script.event) { script.event = it }
        return view
    }

    override fun getPositionInScript(): Int = -1

    override fun addToFlatList(bricks: MutableList<Brick>) {
        super.addToFlatList(bricks)
        script.brickList.forEach { it.addToFlatList(bricks) }
    }

    override fun getDragAndDropTargetList(): MutableList<Brick> = script.brickList

    override fun getPositionInDragAndDropTargetList(): Int = -1

    override fun setCommentedOut(commentedOut: Boolean) {
        super.setCommentedOut(commentedOut)
        script.isCommentedOut = commentedOut
    }

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) = Unit

    companion object {
        private const val serialVersionUID = 1L
    }
}

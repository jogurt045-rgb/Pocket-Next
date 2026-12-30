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
package org.catrobat.catroid.content

import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.content.bricks.Brick
import org.catrobat.catroid.content.bricks.Brick.BrickField
import org.catrobat.catroid.content.bricks.ConcurrentFormulaHashMap
import org.catrobat.catroid.content.bricks.ScriptBrick
import org.catrobat.catroid.content.bricks.WhenUiBrick
import org.catrobat.catroid.content.eventids.EventId
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.formulaeditor.InterpretationException
import org.catrobat.catroid.stage.ui.UiEvent
import org.catrobat.catroid.stage.ui.UiEventId

/** Starts when the player uses the element of the user interface with an ID. */
class WhenUiScript @JvmOverloads constructor(
    id: Formula = Formula(DEFAULT_ID),
    var event: String = UiEvent.TAPPED.name
) : Script() {
    var formulaMap = ConcurrentFormulaHashMap().apply { putIfAbsent(BrickField.UI_ID, id) }
        private set

    override fun clone(): Script {
        val clone = super.clone() as WhenUiScript
        clone.formulaMap = formulaMap.clone()
        return clone
    }

    /** Returns the linked brick. A new brick links itself to this script when it is created. */
    override fun getScriptBrick(): ScriptBrick = scriptBrick ?: WhenUiBrick(this)

    override fun addRequiredResources(resourcesSet: Brick.ResourcesSet) {
        formulaMap.values.forEach { it.addRequiredResources(resourcesSet) }
        super.addRequiredResources(resourcesSet)
    }

    override fun createEventId(sprite: Sprite): EventId {
        val scope = Scope(ProjectManager.getInstance().currentProject, sprite, null)
        val id = try {
            formulaMap[BrickField.UI_ID]?.interpretString(scope).orEmpty().trim()
        } catch (exception: InterpretationException) {
            ""
        }
        return UiEventId(UiEvent.entries.firstOrNull { it.name == event }, id)
    }

    companion object {
        private const val serialVersionUID = 1L
        const val DEFAULT_ID = "button"
    }
}

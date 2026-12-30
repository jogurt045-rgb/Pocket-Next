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
package org.catrobat.catroid.content.actions

import android.util.Log
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Action
import org.catrobat.catroid.content.Scope
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.formulaeditor.InterpretationException
import org.catrobat.catroid.formulaeditor.UserVariable
import org.catrobat.catroid.stage.StageActivity
import org.catrobat.catroid.stage.ui.UiController
import org.catrobat.catroid.stage.ui.UiElement
import org.catrobat.catroid.stage.ui.UiVariable
import org.catrobat.catroid.utils.ShowTextUtils

/** What a block for the user interface does. */
fun interface UiCommand {
    fun UiCall.run()
}

/** Gives a [UiCommand] the results of its formulas. */
class UiCall(val ui: UiController, private val scope: Scope?) {
    /** The script goes on when this returns true. */
    var isOver: () -> Boolean = { true }

    fun number(formula: Formula): Float = formula.interpretFloat(scope)

    fun text(formula: Formula): String = formula.interpretString(scope).orEmpty().trim()

    fun item(id: Formula): UiElement? = ui.find(text(id))

    /** The color that [formula] names like "#FF0000", or `null` if it names none. */
    fun color(formula: Formula): Color? = formula.interpretString(scope)
        ?.takeIf { ShowTextUtils.isValidColorString(it) }
        ?.let { Color.valueOf(it) }

    /** Reads [formula] whenever it is called. It keeps the last number while there is none. */
    fun liveNumber(formula: Formula): () -> Double {
        var last = 0.0
        return {
            last = read(last) { formula.interpretDouble(scope) }
            last
        }
    }

    fun liveText(formula: Formula): () -> String {
        var last = ""
        return {
            last = read(last) { formula.interpretString(scope).orEmpty() }
            last
        }
    }

    private inline fun <T> read(last: T, read: () -> T): T = try {
        read()
    } catch (exception: InterpretationException) {
        Log.d(javaClass.simpleName, "Formula interpretation for the user interface failed.", exception)
        last
    }
}

/** Lets a switch or a slider use the variable of a project. */
class ProjectUiVariable(private val variable: UserVariable) : UiVariable {
    override var value: Double
        get() = when (val value = variable.value) {
            is Number -> value.toDouble()
            is Boolean -> if (value) 1.0 else 0.0
            else -> value?.toString()?.toDoubleOrNull() ?: 0.0
        }
        set(value) {
            variable.value = value
        }
}

class UiCommandAction : Action() {
    var scope: Scope? = null
    var command: UiCommand? = null
    private var call: UiCall? = null

    override fun act(delta: Float): Boolean {
        val current = call ?: start()?.also { call = it } ?: return true
        return current.isOver()
    }

    private fun start(): UiCall? {
        val controller = StageActivity.stageListener?.uiController ?: return null
        return try {
            UiCall(controller, scope).also { call -> command?.run { call.run() } }
        } catch (exception: InterpretationException) {
            Log.d(javaClass.simpleName, "Formula interpretation for the user interface failed.", exception)
            null
        }
    }

    override fun restart() {
        call = null
    }

    override fun reset() {
        super.reset()
        call = null
    }
}

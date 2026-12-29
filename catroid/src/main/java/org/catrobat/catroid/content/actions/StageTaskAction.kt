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
import com.badlogic.gdx.scenes.scene2d.Action
import org.catrobat.catroid.content.Scope
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.formulaeditor.InterpretationException

/** Something outside of the script that it can wait for, such as a window or an answer from the internet. */
interface StageWait {
    val isOver: Boolean

    /** Runs once in the script when the wait is over. */
    fun finish() = Unit
}

/** What a brick starts. It returns what the script has to wait for, or `null` to go on at once. */
fun interface StageTask {
    fun StageTaskCall.start(): StageWait?
}

/** What a [StageTask] works with when its brick runs. */
class StageTaskCall(private val scope: Scope?) {
    fun number(formula: Formula): Double = formula.interpretDouble(scope)

    fun text(formula: Formula): String = formula.interpretString(scope).orEmpty().trim()
}

/** Runs the task of a brick and goes on when it is over. */
class StageTaskAction : Action() {
    var scope: Scope? = null
    var task: StageTask? = null
    private var wait: StageWait? = null

    override fun act(delta: Float): Boolean {
        val current = wait ?: start() ?: return true
        wait = current
        if (!current.isOver) {
            return false
        }
        wait = null
        current.finish()
        return true
    }

    private fun start(): StageWait? = try {
        task?.run { StageTaskCall(scope).start() }
    } catch (exception: InterpretationException) {
        Log.d(javaClass.simpleName, "Formula interpretation failed.", exception)
        null
    }

    override fun restart() {
        wait = null
    }

    override fun reset() {
        super.reset()
        wait = null
    }
}

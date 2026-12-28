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
import com.badlogic.gdx.scenes.scene2d.actions.TemporalAction
import org.catrobat.catroid.content.Scope
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.formulaeditor.InterpretationException
import org.catrobat.catroid.gamepad.GamepadStick
import org.catrobat.catroid.stage.StageActivity
import org.catrobat.catroid.stage.joystick.JoystickController
import org.catrobat.catroid.stage.joystick.JoystickState
import org.catrobat.catroid.utils.ShowTextUtils

/** An action on the on-screen joystick whose stable ID is [stick], see [GamepadStick.fromId]. */
abstract class JoystickAction : TemporalAction() {
    var scope: Scope? = null
    var stick: String? = null

    override fun update(percent: Float) {
        val gamepadStick = GamepadStick.fromId(stick) ?: return
        val controller = StageActivity.stageListener?.joystickController ?: return
        try {
            run(controller, gamepadStick)
        } catch (exception: InterpretationException) {
            Log.d(javaClass.simpleName, "Formula interpretation for a joystick failed.", exception)
        }
    }

    protected abstract fun run(controller: JoystickController, gamepadStick: GamepadStick)

    protected fun interpret(formula: Formula?): Float = formula?.interpretFloat(scope) ?: 0f
}

class ShowJoystickAction : JoystickAction() {
    override fun run(controller: JoystickController, gamepadStick: GamepadStick) =
        controller.show(gamepadStick)
}

class HideJoystickAction : JoystickAction() {
    override fun run(controller: JoystickController, gamepadStick: GamepadStick) =
        controller.hide(gamepadStick)
}

class PlaceJoystickAction : JoystickAction() {
    var x: Formula? = null
    var y: Formula? = null
    var size: Formula? = null

    override fun run(controller: JoystickController, gamepadStick: GamepadStick) =
        controller.place(gamepadStick, interpret(x), interpret(y), interpret(size))
}

class MoveWithJoystickAction : JoystickAction() {
    var speed: Formula? = null
    var turns = true

    override fun run(controller: JoystickController, gamepadStick: GamepadStick) {
        val sprite = scope?.sprite ?: return
        controller.startMoving(sprite, gamepadStick, interpret(speed), turns)
    }
}

class StopMovingWithJoystickAction : TemporalAction() {
    var scope: Scope? = null

    override fun update(percent: Float) {
        val sprite = scope?.sprite ?: return
        StageActivity.stageListener?.joystickController?.stopMoving(sprite)
    }
}

/** What a joystick brick does. */
fun interface JoystickCommand {
    fun JoystickCall.run()
}

/** What a [JoystickCommand] works with when its brick runs. */
class JoystickCall(val controller: JoystickController, val stick: GamepadStick, private val scope: Scope?) {
    fun number(formula: Formula): Float = formula.interpretFloat(scope)

    /** The color that [formula] names like "#FF0000", or `null` if it names none. */
    fun color(formula: Formula): Color? = formula.interpretString(scope)
        ?.takeIf { ShowTextUtils.isValidColorString(it) }
        ?.let { Color.valueOf(it) }
}

/** Runs the command of a joystick brick. */
class JoystickCommandAction : JoystickAction() {
    var command: JoystickCommand? = null

    override fun run(controller: JoystickController, gamepadStick: GamepadStick) {
        command?.run { JoystickCall(controller, gamepadStick, scope).run() }
    }
}

class WaitUntilJoystickAction : Action() {
    var stick: String? = null
    var state = JoystickState.TOUCHED

    override fun act(delta: Float): Boolean {
        val gamepadStick = GamepadStick.fromId(stick) ?: return true
        val controller = StageActivity.stageListener?.joystickController ?: return true
        return controller.isIn(gamepadStick, state)
    }
}

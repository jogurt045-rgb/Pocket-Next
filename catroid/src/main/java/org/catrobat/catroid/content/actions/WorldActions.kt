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
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.scenes.scene2d.actions.TemporalAction
import org.catrobat.catroid.content.Scope
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.formulaeditor.InterpretationException
import org.catrobat.catroid.gamepad.GamepadStick
import org.catrobat.catroid.stage.StageActivity
import org.catrobat.catroid.stage.three.WorldController
import org.catrobat.catroid.three.Object3D
import org.catrobat.catroid.three.StickTurn
import org.catrobat.catroid.three.World3D
import org.catrobat.catroid.utils.ShowTextUtils

/** What a brick for the 3D world does. */
fun interface WorldCommand {
    fun WorldCall.run()
}

/** What a [WorldCommand] works with when its brick runs. */
class WorldCall(private val controller: WorldController, private val scope: Scope?) {
    val world: World3D get() = controller.world

    fun number(formula: Formula): Float = formula.interpretFloat(scope)

    fun text(formula: Formula): String = formula.interpretString(scope).orEmpty().trim()

    fun item(id: Formula): Object3D? = world.find(text(id))

    /** The color that [formula] names like "#FF0000", or `null` if it names none. */
    fun color(formula: Formula): Color? = formula.interpretString(scope)
        ?.takeIf { ShowTextUtils.isValidColorString(it) }
        ?.let { Color.valueOf(it) }

    /** The object stays where the formulas say, also when their results change. */
    fun keep(id: Formula, x: Formula, y: Formula, z: Formula) {
        val item = item(id) ?: return
        world.keep(item) { position ->
            try {
                position.set(number(x), number(y), number(z))
            } catch (exception: InterpretationException) {
                Log.d(javaClass.simpleName, "Formula interpretation for the 3D world failed.", exception)
            }
        }
    }

    fun walkWithJoystick(id: Formula, stick: String, speed: Float) {
        val gamepadStick = GamepadStick.fromId(stick) ?: return
        item(id)?.let { controller.walkWithJoystick(it, gamepadStick, speed) }
    }

    fun turnWithJoystick(id: Formula, stick: String, speed: Float, way: StickTurn) {
        val gamepadStick = GamepadStick.fromId(stick) ?: return
        item(id)?.let { controller.turnWithJoystick(it, gamepadStick, speed, way) }
    }

    fun turnCameraWithJoystick(stick: String, speed: Float) {
        GamepadStick.fromId(stick)?.let { controller.turnCameraWithJoystick(it, speed) }
    }

    fun resetWorld() = controller.resetWorld()
}

/** Runs the command of a brick for the 3D world. */
class WorldCommandAction : TemporalAction() {
    var scope: Scope? = null
    var command: WorldCommand? = null

    override fun update(percent: Float) {
        val controller = StageActivity.stageListener?.worldController ?: return
        try {
            command?.run { WorldCall(controller, scope).run() }
        } catch (exception: InterpretationException) {
            Log.d(javaClass.simpleName, "Formula interpretation for the 3D world failed.", exception)
        }
    }
}

/** Moves a 3D object to a position in some seconds. */
class Glide3DAction : TemporalAction() {
    var scope: Scope? = null
    var id: Formula? = null
    var seconds: Formula? = null
    var target: List<Formula> = emptyList()
    private var item: Object3D? = null
    private val start = Vector3()
    private val end = Vector3()

    override fun begin() {
        item = null
        try {
            val name = id?.interpretString(scope).orEmpty().trim()
            val found = StageActivity.stageListener?.worldController?.world?.find(name)
            duration = if (found == null) 0f else seconds?.interpretFloat(scope) ?: 0f
            val (x, y, z) = target.map { it.interpretFloat(scope) }
            end.set(x, y, z)
            found?.let { start.set(it.position) }
            item = found
        } catch (exception: InterpretationException) {
            duration = 0f
            Log.d(javaClass.simpleName, "Formula interpretation for the 3D world failed.", exception)
        }
    }

    override fun update(percent: Float) {
        item?.position?.set(start)?.lerp(end, percent)
    }
}

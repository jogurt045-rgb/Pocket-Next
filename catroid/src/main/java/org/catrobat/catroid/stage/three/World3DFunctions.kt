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
package org.catrobat.catroid.stage.three

import androidx.annotation.StringRes
import org.catrobat.catroid.R
import org.catrobat.catroid.formulaeditor.Functions
import org.catrobat.catroid.stage.StageActivity
import org.catrobat.catroid.three.Object3D
import java.util.EnumMap

/** The functions of the formula editor that ask for something about a 3D object. They find it by its ID. */
object World3DFunctions {
    @JvmStatic
    val RESOURCES: Map<Functions, Int> = EnumMap(
        mapOf(
            Functions.THREE_X to R.string.three_function_x,
            Functions.THREE_Y to R.string.three_function_y,
            Functions.THREE_Z to R.string.three_function_z,
            Functions.THREE_DIRECTION to R.string.three_function_direction,
            Functions.THREE_DISTANCE to R.string.three_function_distance,
            Functions.THREE_TOUCHES to R.string.three_function_touches,
            Functions.THREE_ON_GROUND to R.string.three_function_on_ground,
            Functions.THREE_TOUCHED_BY_FINGER to R.string.three_function_touched_by_finger
        )
    )

    /** What the list of the formula editor shows behind the name of each function. */
    @StringRes
    @JvmStatic
    fun parametersOf(function: Functions): Int =
        if (hasTwoObjects(function)) R.string.three_function_two_ids else R.string.three_function_id

    @JvmStatic
    fun find(@StringRes resource: Int): Functions? = RESOURCES.entries.firstOrNull { it.value == resource }?.key

    @JvmStatic
    fun hasTwoObjects(function: Functions): Boolean =
        function == Functions.THREE_DISTANCE || function == Functions.THREE_TOUCHES

    @JvmStatic
    fun interpret(function: Functions, arguments: List<Any?>): Any {
        val controller = StageActivity.stageListener?.worldController ?: return 0.0
        return interpret(controller, function, arguments)
    }

    internal fun interpret(controller: WorldController, function: Functions, arguments: List<Any?>): Double {
        if (!controller.isUsed) {
            return 0.0
        }
        val world = controller.world
        val item = world.find(idOf(arguments.getOrNull(0))) ?: return 0.0
        if (hasTwoObjects(function)) {
            val other = world.find(idOf(arguments.getOrNull(1))) ?: return 0.0
            return if (function == Functions.THREE_DISTANCE) {
                world.distance(item, other).toDouble()
            } else {
                truth(world.physics.touches(item, other))
            }
        }
        return valueOf(controller, function, item)
    }

    private fun valueOf(controller: WorldController, function: Functions, item: Object3D): Double = when (function) {
        Functions.THREE_X -> item.position.x.toDouble()
        Functions.THREE_Y -> item.position.y.toDouble()
        Functions.THREE_Z -> item.position.z.toDouble()
        Functions.THREE_DIRECTION -> item.rotation.y.toDouble()
        Functions.THREE_ON_GROUND -> truth(item.isOnGround)
        Functions.THREE_TOUCHED_BY_FINGER -> truth(controller.isTouched(item))
        else -> 0.0
    }

    /** An ID can be a number, which formulas write with decimals. */
    private fun idOf(value: Any?): String = when {
        value is Double && value % 1 == 0.0 -> value.toLong().toString()
        else -> value?.toString().orEmpty().trim()
    }

    private fun truth(value: Boolean) = if (value) 1.0 else 0.0
}

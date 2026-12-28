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
package org.catrobat.catroid.three.editor

import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector3
import org.catrobat.catroid.three.Camera3D

/** A camera that is turned around the point it looks at with a finger. */
class EditorCamera(private val camera: Camera3D) {
    private val target = Vector3()
    private var distance = 1f
    private var turn = 0f
    private var height = 0f

    fun set(position: Vector3, target: Vector3) {
        this.target.set(target)
        val offset = Vector3(position).sub(target)
        distance = offset.len().coerceIn(MIN_DISTANCE, MAX_DISTANCE)
        height = MathUtils.asin((offset.y / distance).coerceIn(-1f, 1f)) * MathUtils.radiansToDegrees
        turn = MathUtils.atan2(offset.x, offset.z) * MathUtils.radiansToDegrees
        apply()
    }

    /** The distances are parts of the height of the screen. */
    fun orbit(x: Float, y: Float) {
        turn -= x * TURN_SPEED
        height = (height + y * TURN_SPEED).coerceIn(-MAX_HEIGHT, MAX_HEIGHT)
        apply()
    }

    fun pan(x: Float, y: Float) {
        val lens = camera.camera
        val scale = 2 * distance * MathUtils.sinDeg(lens.fieldOfView / 2) / MathUtils.cosDeg(lens.fieldOfView / 2)
        target.mulAdd(Vector3(lens.direction).crs(lens.up).nor(), -x * scale).mulAdd(lens.up, y * scale)
        apply()
    }

    fun zoom(factor: Float) {
        distance = (distance / factor).coerceIn(MIN_DISTANCE, MAX_DISTANCE)
        apply()
    }

    fun show(point: Vector3, size: Float) {
        target.set(point)
        distance = (size * SPACE).coerceIn(MIN_DISTANCE, MAX_DISTANCE)
        apply()
    }

    fun target(): Vector3 = Vector3(target)

    private fun apply() {
        camera.target.set(target)
        camera.position.set(
            MathUtils.sinDeg(turn) * MathUtils.cosDeg(height), MathUtils.sinDeg(height), MathUtils.cosDeg(turn) * MathUtils.cosDeg(height)
        ).scl(distance).add(target)
    }

    private companion object {
        const val MIN_DISTANCE = 0.3f
        const val MAX_DISTANCE = 200f
        const val MAX_HEIGHT = 89f
        const val TURN_SPEED = 180f
        const val SPACE = 3f
    }
}

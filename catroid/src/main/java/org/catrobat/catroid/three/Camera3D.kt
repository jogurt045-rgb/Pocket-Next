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
package org.catrobat.catroid.three

import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.math.Vector3
import kotlin.math.exp
import kotlin.math.max

enum class FollowMode {
    /** Behind the object, wherever it turns. */
    BEHIND,

    /** Always from the same side. */
    SAME_SIDE,

    /** With the eyes of the object. */
    EYES
}

/** The camera of the world, which can follow an object. */
class Camera3D {
    val camera = PerspectiveCamera(DEFAULT_ANGLE, 1f, 1f).apply {
        near = NEAR
        far = FAR
    }
    val position = Vector3(SceneContent.DEFAULT_CAMERA)
    val target = Vector3(SceneContent.DEFAULT_TARGET)
    var angle = DEFAULT_ANGLE
        set(value) {
            field = value.coerceIn(MIN_ANGLE, MAX_ANGLE)
        }

    /** The object that the camera follows. */
    var followed: Object3D? = null
        private set
    private var mode = FollowMode.BEHIND
    private var distance = 0f
    private var height = 0f
    private var isFirst = true
    private val wanted = Vector3()
    private val wantedTarget = Vector3()
    private val direction = Vector3()

    fun place(x: Float, y: Float, z: Float) {
        followed = null
        position.set(x, y, z)
    }

    fun lookAt(x: Float, y: Float, z: Float) {
        followed = null
        target.set(x, y, z)
    }

    fun follow(item: Object3D, distance: Float, height: Float, mode: FollowMode) {
        isFirst = followed == null
        followed = item
        this.distance = distance
        this.height = height
        this.mode = mode
    }

    fun stopFollowing() {
        followed = null
    }

    /** [clear] returns how far one can see from a point into a direction, at most a certain distance. */
    fun update(delta: Float, clear: (Vector3, Vector3, Float) -> Float) {
        followed?.let { follow(it, delta, clear) }
        camera.fieldOfView = angle
        camera.position.set(position)
        direction.set(target).sub(position)
        if (direction.isZero(TINY)) {
            direction.set(0f, 0f, -1f)
        }
        camera.direction.set(direction.nor())
        // Straight up or down there is no direction that is up.
        camera.up.set(if (Math.abs(direction.y) > STRAIGHT) Vector3.Z else Vector3.Y)
        camera.up.crs(direction).crs(direction).scl(-1f).nor()
        camera.update()
    }

    private fun follow(item: Object3D, delta: Float, clear: (Vector3, Vector3, Float) -> Float) {
        item.forward(direction)
        if (mode == FollowMode.EYES) {
            position.set(item.position).add(0f, item.height * EYES, 0f).mulAdd(direction, item.moveRadius)
            target.set(position).add(direction)
            return
        }
        wantedTarget.set(item.position).add(0f, item.height * TARGET_HEIGHT, 0f)
        if (mode == FollowMode.BEHIND) {
            direction.y = 0f
            direction.nor()
        } else {
            direction.set(0f, 0f, -1f)
        }
        wanted.set(item.position).mulAdd(direction, -distance).add(0f, height, 0f)
        direction.set(wanted).sub(wantedTarget)
        val length = max(direction.len(), TINY)
        direction.scl(1f / length)
        val free = clear(wantedTarget, direction, length)
        if (free < length) {
            wanted.set(wantedTarget).mulAdd(direction, max(free * BEFORE_WALL, NEAR))
        }
        val share = if (isFirst) 1f else 1f - exp(-SPEED * delta)
        position.lerp(wanted, share)
        target.lerp(wantedTarget, if (isFirst) 1f else 1f - exp(-TARGET_SPEED * delta))
        isFirst = false
    }

    companion object {
        const val DEFAULT_ANGLE = 60f
        private const val MIN_ANGLE = 5f
        private const val MAX_ANGLE = 150f
        private const val NEAR = 0.1f
        private const val FAR = 400f
        private const val TINY = 0.0001f
        private const val STRAIGHT = 0.9999f
        private const val EYES = 0.9f
        private const val TARGET_HEIGHT = 0.7f
        private const val BEFORE_WALL = 0.9f
        private const val SPEED = 5f
        private const val TARGET_SPEED = 15f
    }
}

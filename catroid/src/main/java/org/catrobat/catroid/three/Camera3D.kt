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
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector3
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

enum class FollowMode {
    /** Behind the object, wherever it turns. */
    BEHIND,

    /** Always from the same side. */
    SAME_SIDE,

    /** With the eyes of the object. */
    EYES,

    /** From above, see [Camera3D.lookDown]. */
    TOP_DOWN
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

    /** Where the user turned the camera to while it follows an object: around the vertical axis and up. */
    private var heading: Float? = null
    private var pitch = 0f
    private val wanted = Vector3()
    private val wantedTarget = Vector3()
    private val direction = Vector3()

    /** The horizontal direction that is up in the picture when the camera looks straight down. */
    private val ahead = Vector3(Vector3.Z)
    private val topDown = TopDownView()
    private val shown = TopDownView()
    private var turnsWithObject = false

    fun place(x: Float, y: Float, z: Float) {
        followed = null
        position.set(x, y, z)
    }

    fun lookAt(x: Float, y: Float, z: Float) {
        followed = null
        target.set(x, y, z)
    }

    fun follow(item: Object3D, distance: Float, height: Float, mode: FollowMode) {
        isFirst = followed == null || this.mode == FollowMode.TOP_DOWN
        if (followed !== item || this.mode != mode) {
            heading = null
        }
        followed = item
        this.distance = distance
        this.height = height
        this.mode = mode
    }

    /**
     * Shows an object from above, for example for games with a top view.
     *
     * @param tilt is 0 to look straight down. The camera sees more from the side the larger it is.
     * @param turns whether the front of the object is always up in the picture
     */
    fun lookDown(item: Object3D, distance: Float, tilt: Float, turns: Boolean) {
        if (distance.isNaN() || tilt.isNaN()) {
            return
        }
        if (followed !== item || mode != FollowMode.TOP_DOWN) {
            isFirst = true
            heading = null
        }
        followed = item
        mode = FollowMode.TOP_DOWN
        turnsWithObject = turns
        topDown.distance = max(distance, NEAR)
        topDown.pitch = tilt.coerceIn(0f, STEEPEST) - RIGHT_ANGLE
    }

    /** Finds the horizontal direction that the player sees as forward. */
    fun forward(result: Vector3): Vector3 {
        if (followed != null && mode == FollowMode.TOP_DOWN) {
            return result.set(ahead)
        }
        result.set(target).sub(position)
        result.y = 0f
        return if (result.isZero(LEVEL)) result.set(0f, 0f, -1f) else result.nor()
    }

    fun stopFollowing() {
        followed = null
    }

    /**
     * Turns the view to the right and up, in degrees. The camera moves around what it looks at, or looks around if
     * one sees with the eyes of an object. A camera that follows an object then stays on the side it was turned to.
     */
    fun turn(right: Float, up: Float) {
        if (right == 0f && up == 0f) {
            return
        }
        val item = followed
        if (item != null && mode == FollowMode.TOP_DOWN) {
            if (heading == null) {
                pitch = topDown.pitch
            }
            heading = (heading ?: headingFromAbove(item)) - right
            pitch = (pitch + up).coerceIn(-RIGHT_ANGLE, STEEPEST - RIGHT_ANGLE)
            return
        }
        if (item != null) {
            val old = heading ?: startTurning(item)
            heading = old - right
            pitch = turnedUp(pitch, up)
        }
        if (item == null || mode != FollowMode.EYES) {
            direction.set(target).sub(position)
            val length = direction.len()
            if (length > TINY) {
                look(direction, headingOf(direction) - right, turnedUp(pitchOf(direction), up))
                position.set(target).mulAdd(direction, -length)
            }
        }
    }

    private fun startTurning(item: Object3D): Float {
        if (mode == FollowMode.EYES) {
            item.forward(direction)
        } else {
            findPlace(item)
            direction.set(wantedTarget).sub(wanted)
        }
        pitch = pitchOf(direction)
        return headingOf(direction)
    }

    private fun turnedUp(pitch: Float, up: Float) = (pitch + up).coerceIn(-STEEPEST, STEEPEST)

    // The tables of MathUtils are not exact enough for many small turns.

    private fun headingOf(direction: Vector3) = degrees(atan2(direction.x, direction.z))

    private fun pitchOf(direction: Vector3) = degrees(atan2(direction.y, hypot(direction.x, direction.z)))

    private fun degrees(radians: Float) = radians * MathUtils.radiansToDegrees

    private fun look(result: Vector3, heading: Float, pitch: Float): Vector3 {
        val around = heading * MathUtils.degreesToRadians
        val up = pitch * MathUtils.degreesToRadians
        return result.set(sin(around) * cos(up), sin(up), cos(around) * cos(up))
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
        camera.up.set(if (Math.abs(direction.y) > STRAIGHT) ahead else Vector3.Y)
        camera.up.crs(direction).crs(direction).scl(-1f).nor()
        camera.update()
    }

    private fun follow(item: Object3D, delta: Float, clear: (Vector3, Vector3, Float) -> Float) {
        val turned = heading
        if (mode == FollowMode.TOP_DOWN) {
            lookDown(item, delta)
            return
        }
        if (mode == FollowMode.EYES) {
            if (turned == null) item.forward(direction) else look(direction, turned, 0f)
            position.set(item.position).add(0f, item.height * EYES, 0f).mulAdd(direction, item.moveRadius)
            target.set(position).add(if (turned == null) direction else look(direction, turned, pitch))
            return
        }
        findPlace(item)
        if (turned != null) {
            val length = wanted.dst(wantedTarget)
            wanted.set(wantedTarget).mulAdd(look(direction, turned, pitch), -length)
        }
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

    private fun lookDown(item: Object3D, delta: Float) {
        val turned = heading
        topDown.heading = turned ?: headingFromAbove(item)
        wantedTarget.set(item.position).add(0f, item.height * TARGET_HEIGHT, 0f)
        target.lerp(wantedTarget, if (isFirst) 1f else 1f - exp(-TARGET_SPEED * delta))
        val share = if (isFirst) 1f else 1f - exp(-SPEED * delta)
        shown.approach(topDown, if (turned == null) topDown.pitch else pitch, share, isTurned = turned != null)
        // Only what the camera looks at lags behind, so the picture does not sway while the object moves.
        position.set(target).mulAdd(look(direction, shown.heading, shown.pitch), -shown.distance)
        look(ahead, shown.heading, 0f)
        isFirst = false
    }

    private fun headingFromAbove(item: Object3D): Float {
        if (!turnsWithObject) {
            return HALF_TURN
        }
        item.forward(direction)
        // An object that points straight up has no front from above.
        return if (hypot(direction.x, direction.z) < LEVEL) shown.heading else headingOf(direction)
    }

    /** Where a camera above an object is. */
    private class TopDownView {
        var distance = 1f
        var heading = HALF_TURN
        var pitch = -RIGHT_ANGLE

        /** The camera turns at once with the hand of the player, everything else is smooth. */
        fun approach(wanted: TopDownView, wantedPitch: Float, share: Float, isTurned: Boolean) {
            val turnShare = if (isTurned) 1f else share
            distance += (wanted.distance - distance) * share
            heading = MathUtils.lerpAngleDeg(heading, wanted.heading, turnShare)
            pitch += (wantedPitch - pitch) * turnShare
        }
    }

    /** Finds out from where the camera looks at the object as long as nobody turns the camera. */
    private fun findPlace(item: Object3D) {
        item.forward(direction)
        wantedTarget.set(item.position).add(0f, item.height * TARGET_HEIGHT, 0f)
        if (mode == FollowMode.BEHIND) {
            direction.y = 0f
            direction.nor()
        } else {
            direction.set(0f, 0f, -1f)
        }
        wanted.set(item.position).mulAdd(direction, -distance).add(0f, height, 0f)
    }

    companion object {
        const val DEFAULT_ANGLE = 60f
        private const val MIN_ANGLE = 5f
        private const val MAX_ANGLE = 150f
        private const val NEAR = 0.1f
        private const val FAR = 400f
        private const val TINY = 0.0001f
        private const val STRAIGHT = 0.9999f
        private const val RIGHT_ANGLE = 90f
        private const val HALF_TURN = 180f
        private const val LEVEL = 0.05f
        private const val EYES = 0.9f
        private const val STEEPEST = 85f
        private const val TARGET_HEIGHT = 0.7f
        private const val BEFORE_WALL = 0.9f
        private const val SPEED = 5f
        private const val TARGET_SPEED = 15f
    }
}

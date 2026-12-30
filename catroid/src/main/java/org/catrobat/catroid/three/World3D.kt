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

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.math.collision.Ray
import org.catrobat.catroid.three.model.LoadedModel
import kotlin.math.abs

/** Where the models of the objects come from. It returns null if there is none, and tells the user why. */
fun interface ModelSource {
    fun get(appearance: Appearance): LoadedModel?
}

/** The position of a joystick from -1 to 1. Up is a positive [y]. */
fun interface Stick {
    fun read(result: com.badlogic.gdx.math.Vector2)
}

/** How a stick turns an object. The names are stored in projects. */
enum class StickTurn {
    /** Like something that one holds in the hand: its surface moves to where the stick points. */
    FREE,
    LEFT_RIGHT,
    UP_DOWN,

    /** It looks to where the stick points, seen from the camera. */
    POINT
}

/** The 3D objects of a scene with their camera and their light. Objects are found by their ID. */
class World3D(private val models: ModelSource) {
    private val all = LinkedHashMap<String, Object3D>()
    private val walkers = HashMap<Object3D, Walker>()
    val objects: Collection<Object3D> get() = all.values
    val camera = Camera3D()
    val physics = Physics(all.values)

    /** Without a sky one sees what is behind the world. */
    var sky: Color? = null

    /** 1 is a sunny day. */
    var brightness = 1f

    /** The direction from which the light comes, in degrees around the vertical axis. */
    var lightDirection = DEFAULT_LIGHT_DIRECTION
    var hasShadows = true
    var graphics = Graphics3D.CARTOON

    /** Nothing falls or walks while the world is edited. */
    var isRunning = true

    /** How much a finger on the screen turns the camera. It does nothing at 0. */
    var fingerSpeed = 0f
    private var cameraTurner: Walker? = null

    private val turners = LinkedHashMap<Object3D, Turner>()
    private val keepers = LinkedHashMap<Object3D, (Vector3) -> Unit>()

    private class Turner(val stick: Stick, val speed: Float, val way: StickTurn) {
        /** Where the stick pointed to last, and how long that still counts after the stick was released. */
        var aim = 0f
        var rest = 0f
    }

    private class Walker(val stick: Stick, val speed: Float)

    private val input = com.badlogic.gdx.math.Vector2()
    private val forward = Vector3()
    private val side = Vector3()

    fun find(id: String): Object3D? = all[id]

    /** An object that has the same ID already is replaced. */
    fun add(id: String, appearance: Appearance): Object3D? {
        val model = models.get(appearance) ?: return null
        remove(id)
        val item = Object3D(id, appearance, model)
        if (appearance.shape == org.catrobat.catroid.three.model.Shape.GROUND) {
            item.behavior = Behavior.SOLID
        }
        all[id] = item
        return item
    }

    fun add(placement: Placement): Object3D? = add(placement.id, placement.appearance)?.apply {
        position.set(placement.position)
        rotation.set(placement.rotation)
        size = placement.size
        color.set(placement.color)
        behavior = placement.behavior
        if (placement.animation.isNotEmpty()) {
            play(placement.animation, true)
        }
    }

    fun copy(id: String, newId: String): Object3D? {
        val original = find(id) ?: return null
        return if (id == newId) original else add(original.toPlacement().copy(id = newId))
    }

    fun rename(id: String, newId: String): Object3D? {
        if (id == newId || newId in all) {
            return null
        }
        val content = objects.map { it.toPlacement() }
        clear()
        content.forEach { add(if (it.id == id) it.copy(id = newId) else it) }
        return find(newId)
    }

    fun remove(id: String) {
        val item = all.remove(id) ?: return
        walkers.remove(item)
        turners.remove(item)
        keepers.remove(item)
        if (camera.followed === item) {
            camera.stopFollowing()
        }
    }

    fun clear() {
        all.clear()
        walkers.clear()
        turners.clear()
        keepers.clear()
        camera.stopFollowing()
    }

    /** Shows what was placed in the editor. */
    fun show(content: SceneContent) {
        clear()
        content.objects.forEach(::add)
        camera.position.set(content.camera)
        camera.target.set(content.target)
        camera.angle = Camera3D.DEFAULT_ANGLE
        fingerSpeed = 0f
        cameraTurner = null
        sky = content.sky?.cpy()
        brightness = 1f
        lightDirection = DEFAULT_LIGHT_DIRECTION
        hasShadows = true
        graphics = Graphics3D.CARTOON
        physics.gravity = Physics.DEFAULT_GRAVITY
        physics.ground = 0f
    }

    /** Turns an object around the vertical axis so that it looks at another one. */
    fun pointTo(id: String, otherId: String) {
        val item = find(id) ?: return
        val other = find(otherId) ?: return
        item.lookTowards(other.position.x - item.position.x, other.position.z - item.position.z)
    }

    /** The brightness is in percent, the direction in degrees around the vertical axis. */
    fun setLight(percent: Float, direction: Float) {
        brightness = percent.coerceIn(0f, MAX_BRIGHTNESS) / 100
        lightDirection = direction
    }

    fun setGravity(gravity: Float, ground: Float) {
        physics.gravity = gravity
        physics.ground = ground
    }

    /** The object walks where the stick points to, seen from the camera. */
    fun walk(item: Object3D, stick: Stick, speed: Float) {
        if (speed == 0f) {
            walkers.remove(item)
        } else {
            walkers[item] = Walker(stick, speed)
        }
    }

    /** The stick turns the object by up to [speed] degrees per second. The other way round if it is negative. */
    fun turn(item: Object3D, stick: Stick, speed: Float, way: StickTurn) {
        if (speed == 0f) {
            turners.remove(item)
        } else {
            val old = turners[item]
            turners[item] = Turner(stick, speed, way).apply {
                aim = old?.aim ?: 0f
                rest = old?.rest ?: 0f
            }
        }
    }

    /** The camera turns to where the stick points to. The speed is in degrees per second. */
    fun turnCamera(stick: Stick, speed: Float) {
        cameraTurner = Walker(stick, speed).takeIf { speed != 0f }
    }

    /** A finger was moved on the screen. The distances are parts of the shorter side of the screen. */
    fun dragCamera(right: Float, up: Float) = camera.turn(right * HALF_TURN * fingerSpeed, up * HALF_TURN * fingerSpeed)

    /** [place] sets the position of the object for each picture, after everything else has moved. */
    fun keep(item: Object3D, place: (Vector3) -> Unit) {
        keepers[item] = place
        place(item.position)
    }

    fun stopKeeping(item: Object3D) {
        keepers.remove(item)
    }

    fun jump(item: Object3D, height: Float) {
        if (item.isOnGround) {
            item.velocity.y = Physics.jumpSpeed(height, physics.gravity)
            item.isOnGround = false
        }
    }

    fun update(delta: Float) {
        val time = delta.coerceIn(0f, LONGEST_STEP)
        if (isRunning && time > 0f) {
            walkers.forEach { (item, walker) -> walk(item, walker, time) }
            turners.forEach { (item, turner) -> turn(item, turner, time) }
            physics.update(time)
            keepers.forEach { (item, place) -> place(item.position) }
        }
        for (item in objects) {
            item.update(time)
        }
        cameraTurner?.let { turner ->
            turner.stick.read(input.setZero())
            if (input.len() > STICK_REST) {
                camera.turn(input.x * turner.speed * time, input.y * turner.speed * time)
            }
        }
        camera.update(time, ::clearDistance)
    }

    private fun walk(item: Object3D, walker: Walker, delta: Float) {
        val isAiming = isTurnedByStick(item)
        walker.stick.read(input.setZero())
        val strength = input.len().coerceAtMost(1f)
        val speed = strength * walker.speed
        if (strength > STICK_REST) {
            camera.forward(forward)
            side.set(forward).crs(Vector3.Y)
            forward.scl(input.y).mulAdd(side, input.x).nor()
            val wanted = MathUtils.atan2(forward.x, forward.z) * MathUtils.radiansToDegrees
            // One stick can walk while another one aims.
            if (!isAiming) {
                item.rotation.y =
                    MathUtils.lerpAngleDeg(item.rotation.y, wanted, (TURN_SPEED * delta).coerceAtMost(1f))
            }
            item.velocity.x = forward.x * speed
            item.velocity.z = forward.z * speed
        } else {
            item.velocity.x = 0f
            item.velocity.z = 0f
        }
        item.showWalking(speed)
    }

    private fun isTurnedByStick(item: Object3D): Boolean {
        val turner = turners[item] ?: return false
        turner.stick.read(input.setZero())
        return input.len() > STICK_REST || turner.rest > 0f || turner.way == StickTurn.POINT && item.playsOnce
    }

    private fun turn(item: Object3D, turner: Turner, delta: Float) {
        turner.stick.read(input.setZero())
        input.limit(1f)
        val degrees = turner.speed * delta
        if (input.len() <= STICK_REST) {
            // An attack that starts when the stick is released goes to where the player aimed.
            if (turner.rest > 0f) {
                turner.rest = if (item.playsOnce) AIM_TIME else turner.rest - delta
                turnTowards(item, turner.aim, degrees)
            }
            return
        }
        val lens = camera.camera
        when (turner.way) {
            StickTurn.FREE -> {
                side.set(lens.direction).crs(lens.up).scl(-input.y).mulAdd(lens.up, input.x)
                item.turnAround(side.nor(), input.len() * degrees)
            }
            StickTurn.LEFT_RIGHT -> item.rotation.y += input.x * degrees
            StickTurn.UP_DOWN -> item.turnAround(side.set(lens.direction).crs(lens.up).nor(), -input.y * degrees)
            StickTurn.POINT -> {
                camera.forward(forward)
                side.set(forward).crs(Vector3.Y)
                forward.scl(input.y).mulAdd(side, input.x)
                turner.aim = MathUtils.atan2(forward.x, forward.z) * MathUtils.radiansToDegrees
                turner.rest = AIM_TIME
                turnTowards(item, turner.aim, degrees)
            }
        }
    }

    private fun turnTowards(item: Object3D, wanted: Float, degrees: Float) {
        val way = (wanted - item.rotation.y).mod(HALF_TURN * 2).let { if (it > HALF_TURN) it - HALF_TURN * 2 else it }
        item.rotation.y += way.coerceIn(-abs(degrees), abs(degrees))
    }

    private fun clearDistance(from: Vector3, direction: Vector3, limit: Float): Float {
        val ray = Ray(from, direction)
        return objects.filter { it.behavior == Behavior.SOLID && it.isVisible }
            .map { it.cast(ray) }.filter { it >= 0f }.minOrNull()?.coerceAtMost(limit) ?: limit
    }

    /** Finds the first object in the direction of [ray]. */
    fun pick(ray: Ray): Object3D? = objects.filter { it.isVisible }.map { it to it.cast(ray) }
        .filter { it.second >= 0f }.minByOrNull { it.second }?.first

    /** The ray through a point of the picture. The middle is at 0, the edges are at -1 and 1. */
    fun ray(x: Float, y: Float): Ray {
        val lens = camera.camera
        val near = Vector3(x, y, -1f).prj(lens.invProjectionView)
        val far = Vector3(x, y, 1f).prj(lens.invProjectionView)
        return Ray(near, far.sub(near).nor())
    }

    fun distance(first: Object3D, second: Object3D): Float =
        first.center(Vector3()).dst(second.center(Vector3()))

    private companion object {
        const val DEFAULT_LIGHT_DIRECTION = 40f
        const val MAX_BRIGHTNESS = 1000f
        const val LONGEST_STEP = 0.05f
        const val STICK_REST = 0.05f
        const val TURN_SPEED = 12f

        /** Seconds in which a script can start an animation after the stick was released. */
        const val AIM_TIME = 0.15f
        const val HALF_TURN = 180f
    }
}

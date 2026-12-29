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
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Quaternion
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.math.collision.BoundingBox
import com.badlogic.gdx.math.collision.Ray
import net.mgsx.gltf.scene3d.attributes.PBRColorAttribute
import net.mgsx.gltf.scene3d.scene.Scene
import org.catrobat.catroid.three.model.LoadedModel
import kotlin.math.atan2
import kotlin.math.hypot

/** The animation with a certain name, or the one with a certain number starting from 1. */
fun findAnimation(animations: List<String>, name: String): String? = animations.firstOrNull { it == name }
    ?: animations.firstOrNull { it.equals(name, ignoreCase = true) }
    ?: name.toDoubleOrNull()?.let { animations.getOrNull(it.toInt() - 1) }
    ?: animations.firstOrNull { it.contains(name, ignoreCase = true) }

/** An object in the world. Its size is in percent, its turns are in degrees. */
class Object3D(val id: String, val appearance: Appearance, val loaded: LoadedModel) {
    val scene = Scene(loaded.model)
    val position = Vector3()
    val rotation = Vector3()
    val velocity = Vector3()
    val color = Color(Color.WHITE)
    var size = 100f
        set(value) {
            field = value.coerceIn(MIN_SIZE, MAX_SIZE)
        }
    var isVisible = true
    var behavior = Behavior.NONE
    var isOnGround = false
        internal set

    /** The name of the animation that was chosen, or an empty text. */
    var animation = ""
        private set
    private var playing = ""

    /** Whether an animation that was chosen is shown that does not start again. */
    internal val playsOnce: Boolean
        get() = animation.isNotEmpty() && scene.animationController?.current?.let { it.loopCount >= 0 && it.time < it.duration } == true

    private val originals = loaded.model.materials.associateBy { it.id }
    private val shownColor = Color(Color.WHITE)
    private val transform = Matrix4()
    private val inverse = Matrix4()
    private val quaternion = Quaternion()

    val scale get() = size / 100f

    /** Without the change that brings the model to its size. */
    fun placement(): Matrix4 = transform.set(position, turn(), SCALE.set(scale, scale, scale))

    private fun turn() = quaternion.setEulerAngles(rotation.y, rotation.x, rotation.z)

    /** Turns the object around a direction of the world, no matter how it is turned already. */
    fun turnAround(axis: Vector3, degrees: Float) {
        val turned = Quaternion(axis, degrees).mul(turn()).nor()
        val front = Vector3(Vector3.Z).mul(turned)
        val level = hypot(front.x, front.z)
        // The front of an object that looks straight up or down does not tell where it is turned to.
        if (level > STRAIGHT) {
            rotation.y = MathUtils.radiansToDegrees * atan2(front.x, front.z)
        }
        rotation.x = MathUtils.radiansToDegrees * atan2(-front.y, level)
        val upright = Quaternion().setEulerAngles(rotation.y, rotation.x, 0f).conjugate()
        val left = Vector3(Vector3.X).mul(turned).mul(upright)
        rotation.z = MathUtils.radiansToDegrees * atan2(left.y, left.x)
    }

    /** The direction in which the object looks. */
    fun forward(result: Vector3): Vector3 = result.set(Vector3.Z).mul(turn())

    fun center(result: Vector3): Vector3 = loaded.bounds.getCenter(result).mul(placement())

    val radius get() = loaded.bounds.getDimensions(DIMENSIONS).len() / 2 * scale

    /** Half of the width of the object when it moves, which does not depend on where it looks. */
    val moveRadius: Float
        get() = minOf(loaded.bounds.width, loaded.bounds.depth, loaded.bounds.height).coerceAtLeast(MIN_WIDTH) / 2 * scale
    val height get() = loaded.bounds.max.y.coerceAtLeast(MIN_WIDTH) * scale

    fun worldBounds(result: BoundingBox): BoundingBox = result.set(loaded.bounds).mul(placement())

    /** Returns how far away the object is in the direction of [ray], or a negative number. */
    fun cast(ray: Ray): Float {
        inverse.set(placement()).inv()
        val local = Ray(Vector3(ray.origin).mul(inverse), Vector3(ray.direction).rot(inverse).nor())
        val distance = loaded.triangles.cast(local)
        return if (distance < 0f) -1f else distance * scale
    }

    /** Finds the point of the surface nearest to [center], see [org.catrobat.catroid.three.model.Triangles.nearest]. */
    fun nearest(center: Vector3, radius: Float, result: Vector3): Float {
        inverse.set(placement()).inv()
        val distance = loaded.triangles.nearest(LOCAL.set(center).mul(inverse), radius / scale, result) * scale
        result.mul(transform)
        return distance
    }

    fun contains(point: Vector3): Boolean {
        inverse.set(placement()).inv()
        return loaded.triangles.contains(LOCAL.set(point).mul(inverse))
    }

    // Animations

    /** Plays the animation with a certain name, or the one with a certain number starting from 1. */
    fun play(name: String, loop: Boolean) {
        val found = findAnimation(loaded.animations, name) ?: return
        animation = found
        start(found, loop, true)
    }

    private fun start(name: String, loop: Boolean, again: Boolean) {
        if (name == playing && !again) {
            return
        }
        playing = name
        scene.animationController?.apply {
            paused = false
            val started = animate(name, if (loop) -1 else 1, 1f, null, if (current == null) 0f else TRANSITION)
            if (!loop) {
                // The library goes on where an animation is if the same one is shown already.
                started?.time = 0f
            }
        }
    }

    fun stopAnimation() {
        animation = ""
        playing = ""
        scene.animationController?.paused = true
    }

    /** Characters that walk use the fitting animations of their file, unless one was chosen. */
    internal fun showWalking(speed: Float) {
        if (animation.isNotEmpty() || loaded.animations.isEmpty()) {
            return
        }
        val names = when {
            !isOnGround -> JUMPING
            speed < STANDING -> IDLE
            speed < RUNNING_SPEED -> WALKING
            else -> RUNNING
        }
        val name = names.firstNotNullOfOrNull { wanted -> loaded.animations.firstOrNull { it.contains(wanted, ignoreCase = true) } }
        if (name != null) {
            start(name, true, false)
        } else if (speed < STANDING && playing.isNotEmpty() && isOnGround) {
            playing = ""
            scene.animationController?.paused = true
        }
    }

    // Showing

    /** Prepares the model for the next picture. */
    internal fun update(delta: Float) {
        if (isVisible && playing.isNotEmpty()) {
            scene.animationController?.update(delta)
        }
        scene.modelInstance.transform.set(placement()).mul(loaded.toUnits)
        if (shownColor != color) {
            shownColor.set(color)
            scene.modelInstance.materials.forEach { showColor(it, originals[it.id]) }
        }
    }

    private fun showColor(material: Material, original: Material?) {
        val base = original?.get(PBRColorAttribute.BaseColorFactor) as? ColorAttribute
        val shown = Color(base?.color ?: Color.WHITE).mul(linear(color.r), linear(color.g), linear(color.b), 1f)
        material.set(PBRColorAttribute.createBaseColorFactor(shown))
        val blending = original?.get(BlendingAttribute.Type) as? BlendingAttribute
        when {
            color.a < 1f -> material.set(
                BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA, color.a * (blending?.opacity ?: 1f))
            )
            blending != null -> material.set(blending.copy())
            else -> material.remove(BlendingAttribute.Type)
        }
    }

    /** Light is calculated with other numbers than those with which a screen shows colors. */
    private fun linear(value: Float) = Math.pow(value.toDouble(), GAMMA).toFloat()

    fun toPlacement() = Placement(
        id, appearance, Vector3(position), Vector3(rotation), size, Color(color), behavior, animation
    )

    /** Changes the color but not how transparent the object is. */
    fun setTint(tint: Color) {
        color.set(tint.r, tint.g, tint.b, color.a)
    }

    fun setTransparency(percent: Float) {
        color.a = 1f - percent.coerceIn(0f, 100f) / 100
    }

    /** Turns to the direction of [x] and [z]. */
    fun lookTowards(x: Float, z: Float) {
        rotation.y = MathUtils.atan2(x, z) * MathUtils.radiansToDegrees
    }

    private companion object {
        const val STRAIGHT = 0.001f
        const val MIN_SIZE = 0.1f
        const val MAX_SIZE = 100000f
        const val MIN_WIDTH = 0.02f
        const val GAMMA = 2.2
        const val TRANSITION = 0.2f
        const val STANDING = 0.1f
        const val RUNNING_SPEED = 6f
        val IDLE = listOf("idle", "stand", "survey")
        val WALKING = listOf("walk", "run", "move")
        val RUNNING = listOf("run", "sprint", "walk", "move")
        val JUMPING = listOf("jump", "fall", "idle")
        val SCALE = Vector3()
        val DIMENSIONS = Vector3()
        val LOCAL = Vector3()
    }
}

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

import com.badlogic.gdx.math.Vector3
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sqrt

/** Lets objects fall and keeps them from going through solid ones. */
class Physics(private val objects: Collection<Object3D>) {
    /** In units per second, each second. */
    var gravity = DEFAULT_GRAVITY

    /** Nothing falls below the ground. */
    var ground = 0f

    private val center = Vector3()
    private val nearest = Vector3()
    private val normal = Vector3()
    private val deepest = Vector3()
    private val step = Vector3()

    fun update(delta: Float) {
        for (item in objects) {
            if (item.behavior == Behavior.FALLING) {
                item.velocity.y -= gravity * delta
                item.isOnGround = false
                move(item, step.set(item.velocity).scl(delta))
                if (item.isOnGround) {
                    val friction = maxOf(0f, 1f - FRICTION * delta)
                    item.velocity.x *= friction
                    item.velocity.z *= friction
                }
            } else if (!item.velocity.isZero) {
                item.position.mulAdd(item.velocity, delta)
            }
        }
    }

    /** Moves an object in small steps, so that it does not jump over a thin wall. */
    fun move(item: Object3D, distance: Vector3) {
        if (item.behavior != Behavior.FALLING) {
            item.position.add(distance)
            return
        }
        val steps = ceil(distance.len() / (item.moveRadius * STEP)).toInt().coerceIn(1, MAX_STEPS)
        val part = Vector3(distance).scl(1f / steps)
        repeat(steps) {
            item.position.add(part)
            separate(item)
        }
    }

    private fun separate(item: Object3D) {
        for (round in 0 until ROUNDS) {
            if (!pushOut(item)) {
                break
            }
        }
        for (other in objects) {
            if (other !== item && other.behavior == Behavior.FALLING) {
                pushApart(item, other)
            }
        }
        if (item.position.y < ground) {
            item.position.y = ground
            land(item)
        }
    }

    private fun land(item: Object3D) {
        item.velocity.y = maxOf(0f, item.velocity.y)
        item.isOnGround = true
    }

    /** Moves the object out of the solid object in which it is the deepest. Returns false if there is none. */
    private fun pushOut(item: Object3D): Boolean {
        val radius = item.moveRadius
        var depth = TOLERANCE
        for (other in objects) {
            if (other === item || other.behavior != Behavior.SOLID || !isNear(item, other)) {
                continue
            }
            forEachBall(item) {
                val distance = other.nearest(center, radius, nearest)
                if (radius - distance > depth) {
                    depth = radius - distance
                    deepest.set(center).sub(nearest)
                }
            }
        }
        if (depth <= TOLERANCE) {
            return false
        }
        normal.set(deepest)
        if (normal.isZero) {
            normal.set(Vector3.Y)
        } else {
            normal.nor()
        }
        if (normal.y > STANDING_SLOPE) {
            // Pushing it up only lets it stand on a slope without gliding down.
            item.position.y += depth / normal.y
            land(item)
        } else {
            item.position.mulAdd(normal, depth)
            val speed = item.velocity.dot(normal)
            if (speed < 0f) {
                item.velocity.mulAdd(normal, -speed)
            }
        }
        return true
    }

    private fun isNear(item: Object3D, other: Object3D): Boolean {
        val distance = item.center(center).dst(other.center(nearest))
        return distance <= item.radius + other.radius
    }

    /** An object that moves is like a stack of balls. */
    private inline fun forEachBall(item: Object3D, action: () -> Unit) {
        val radius = item.moveRadius
        val length = maxOf(0f, item.height - 2 * radius)
        val balls = (ceil(length / radius).toInt() + 1).coerceAtMost(MAX_BALLS)
        for (ball in 0 until balls) {
            val height = radius + if (balls == 1) 0f else length * ball / (balls - 1)
            center.set(item.position).add(0f, height, 0f)
            action()
        }
    }

    /** Two objects that fall are like cylinders for each other, so that one can stand on the other. */
    private fun pushApart(item: Object3D, other: Object3D) {
        val x = item.position.x - other.position.x
        val z = item.position.z - other.position.z
        val distance = sqrt(x * x + z * z)
        val sideways = item.moveRadius + other.moveRadius - distance
        val above = other.position.y + other.height - item.position.y
        val below = item.position.y + item.height - other.position.y
        if (sideways <= 0f || above <= 0f || below <= 0f) {
            return
        }
        if (above < sideways && above < other.height / 2) {
            item.position.y += above
            land(item)
        } else if (below >= sideways) {
            val share = if (distance < TOLERANCE) 0f else sideways / 2 / distance
            item.position.add(x * share, 0f, z * share)
            other.position.sub(x * share, 0f, z * share)
        }
    }

    fun touches(first: Object3D, second: Object3D): Boolean =
        first !== second && isNear(first, second) && (surfaceTouches(first, second) || surfaceTouches(second, first))

    private fun surfaceTouches(item: Object3D, other: Object3D): Boolean {
        val radius = item.moveRadius + TOUCH_DISTANCE
        var touches = false
        forEachBall(item) {
            touches = touches || other.nearest(center, radius, nearest) < radius
        }
        return touches || other.contains(item.center(center))
    }

    companion object {
        const val DEFAULT_GRAVITY = 20f
        private const val FRICTION = 8f
        private const val STEP = 0.5f
        private const val MAX_STEPS = 24
        private const val ROUNDS = 5
        private const val MAX_BALLS = 8
        private const val TOLERANCE = 0.0005f
        private const val STANDING_SLOPE = 0.6f
        private const val TOUCH_DISTANCE = 0.03f

        /** The speed with which something reaches the height [height]. */
        fun jumpSpeed(height: Float, gravity: Float) = sqrt(2 * abs(gravity) * abs(height))
    }
}

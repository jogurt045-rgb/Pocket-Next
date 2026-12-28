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
package org.catrobat.catroid.three.model

import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.math.collision.BoundingBox
import com.badlogic.gdx.math.collision.Ray

/** The triangles of a model in a tree of boxes, to quickly find what something touches. */
class Triangles(private val corners: FloatArray) {
    private val count = corners.size / FLOATS
    private val order = Array(count) { it }
    private val boxes = ArrayList<Box>()

    /** A box has either two boxes in it or the triangles from [start] to [end]. */
    private class Box(val start: Int, val end: Int) {
        val min = Vector3(Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE)
        val max = Vector3(-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE)
        var left = -1
        var right = -1
    }

    init {
        if (count > 0) {
            build(0, count)
        }
    }

    private fun build(start: Int, end: Int): Int {
        val box = Box(start, end)
        val number = boxes.size
        boxes.add(box)
        for (index in start until end) {
            val first = order[index] * FLOATS
            for (corner in first until first + FLOATS step 3) {
                box.min.set(minOf(box.min.x, corners[corner]), minOf(box.min.y, corners[corner + 1]), minOf(box.min.z, corners[corner + 2]))
                box.max.set(maxOf(box.max.x, corners[corner]), maxOf(box.max.y, corners[corner + 1]), maxOf(box.max.z, corners[corner + 2]))
            }
        }
        if (end - start > PER_BOX) {
            val x = box.max.x - box.min.x
            val y = box.max.y - box.min.y
            val z = box.max.z - box.min.z
            val axis = if (x >= y && x >= z) 0 else if (y >= z) 1 else 2
            order.sortWith(compareBy { triangle ->
                val first = triangle * FLOATS + axis
                corners[first] + corners[first + 3] + corners[first + 6]
            }, start, end)
            val middle = (start + end) / 2
            box.left = build(start, middle)
            box.right = build(middle, end)
        }
        return number
    }

    private val a = Vector3()
    private val b = Vector3()
    private val c = Vector3()
    private val closest = Vector3()
    private val hit = Vector3()
    private val stack = IntArray(MAX_DEPTH)

    private fun load(triangle: Int) {
        val first = triangle * FLOATS
        a.set(corners[first], corners[first + 1], corners[first + 2])
        b.set(corners[first + 3], corners[first + 4], corners[first + 5])
        c.set(corners[first + 6], corners[first + 7], corners[first + 8])
    }

    /**
     * Finds the point nearest to [center] on the triangles and stores it in [result]. Returns its distance,
     * or [radius] if there is none nearer than that.
     */
    fun nearest(center: Vector3, radius: Float, result: Vector3): Float {
        var best = radius
        visit({ distance(it, center) < best }) { triangle ->
            load(triangle)
            closestPoint(center, a, b, c, closest)
            val distance = closest.dst(center)
            if (distance < best) {
                best = distance
                result.set(closest)
            }
        }
        return best
    }

    /** Returns how far away the first triangle on the way of [ray] is, or a negative number. */
    fun cast(ray: Ray): Float {
        var best = Float.MAX_VALUE
        visit({ crosses(it, ray, best) }) { triangle ->
            load(triangle)
            if (intersect(ray)) {
                best = minOf(best, hit.dst(ray.origin))
            }
        }
        return if (best == Float.MAX_VALUE) -1f else best
    }

    /** A point is inside of a closed surface if a line from it leaves the surface once more than it enters it. */
    fun contains(point: Vector3): Boolean {
        val ray = Ray(point, SOMEWHERE)
        var crossings = 0
        visit({ crosses(it, ray, Float.MAX_VALUE) }) { triangle ->
            load(triangle)
            if (intersect(ray)) {
                crossings++
            }
        }
        return crossings % 2 == 1
    }

    private inline fun visit(isUseful: (Box) -> Boolean, action: (Int) -> Unit) {
        if (boxes.isEmpty()) {
            return
        }
        var size = 1
        stack[0] = 0
        while (size > 0) {
            val box = boxes[stack[--size]]
            if (!isUseful(box)) {
                continue
            }
            if (box.left < 0) {
                for (index in box.start until box.end) {
                    action(order[index])
                }
            } else {
                stack[size++] = box.left
                stack[size++] = box.right
            }
        }
    }

    private fun distance(box: Box, point: Vector3): Float {
        val x = maxOf(box.min.x - point.x, 0f, point.x - box.max.x)
        val y = maxOf(box.min.y - point.y, 0f, point.y - box.max.y)
        val z = maxOf(box.min.z - point.z, 0f, point.z - box.max.z)
        return Math.sqrt((x * x + y * y + z * z).toDouble()).toFloat()
    }

    private fun crosses(box: Box, ray: Ray, limit: Float): Boolean {
        var near = 0f
        var far = limit
        for (axis in 0..2) {
            val origin = ray.origin.axis(axis)
            val direction = ray.direction.axis(axis)
            val min = box.min.axis(axis) - EPSILON
            val max = box.max.axis(axis) + EPSILON
            if (Math.abs(direction) < EPSILON) {
                if (origin < min || origin > max) {
                    return false
                }
            } else {
                val first = (min - origin) / direction
                val second = (max - origin) / direction
                near = maxOf(near, minOf(first, second))
                far = minOf(far, maxOf(first, second))
            }
        }
        return near <= far
    }

    private fun Vector3.axis(axis: Int) = when (axis) {
        0 -> x
        1 -> y
        else -> z
    }

    private val edge1 = Vector3()
    private val edge2 = Vector3()
    private val cross = Vector3()
    private val distance = Vector3()

    private fun intersect(ray: Ray): Boolean {
        edge1.set(b).sub(a)
        edge2.set(c).sub(a)
        cross.set(ray.direction).crs(edge2)
        val determinant = edge1.dot(cross)
        if (Math.abs(determinant) < 1e-12f) {
            return false
        }
        distance.set(ray.origin).sub(a)
        val u = distance.dot(cross) / determinant
        if (u < 0f || u > 1f) {
            return false
        }
        distance.crs(edge1)
        val v = ray.direction.dot(distance) / determinant
        val length = edge2.dot(distance) / determinant
        if (v < 0f || u + v > 1f || length <= 0f) {
            return false
        }
        ray.getEndPoint(hit, length)
        return true
    }

    companion object {
        private const val FLOATS = 9
        private const val PER_BOX = 4
        private const val MAX_DEPTH = 128
        private const val EPSILON = 1e-6f

        /** Not along an axis, because the edges of models often are. */
        private val SOMEWHERE = Vector3(0.217f, 0.913f, 0.345f).nor()

        private val ab = Vector3()
        private val ac = Vector3()
        private val ap = Vector3()

        fun boundsOf(corners: FloatArray): BoundingBox = BoundingBox().inf().apply {
            for (index in corners.indices step 3) {
                ext(corners[index], corners[index + 1], corners[index + 2])
            }
        }

        /** See "Real-Time Collision Detection" by Christer Ericson, chapter 5.1.5. */
        private fun closestPoint(p: Vector3, a: Vector3, b: Vector3, c: Vector3, result: Vector3) {
            ab.set(b).sub(a)
            ac.set(c).sub(a)
            ap.set(p).sub(a)
            val d1 = ab.dot(ap)
            val d2 = ac.dot(ap)
            if (d1 <= 0f && d2 <= 0f) {
                result.set(a)
                return
            }
            ap.set(p).sub(b)
            val d3 = ab.dot(ap)
            val d4 = ac.dot(ap)
            if (d3 >= 0f && d4 <= d3) {
                result.set(b)
                return
            }
            val vc = d1 * d4 - d3 * d2
            if (vc <= 0f && d1 >= 0f && d3 <= 0f) {
                result.set(a).mulAdd(ab, d1 / (d1 - d3))
                return
            }
            ap.set(p).sub(c)
            val d5 = ab.dot(ap)
            val d6 = ac.dot(ap)
            if (d6 >= 0f && d5 <= d6) {
                result.set(c)
                return
            }
            val vb = d5 * d2 - d1 * d6
            if (vb <= 0f && d2 >= 0f && d6 <= 0f) {
                result.set(a).mulAdd(ac, d2 / (d2 - d6))
                return
            }
            val va = d3 * d6 - d5 * d4
            if (va <= 0f && d4 - d3 >= 0f && d5 - d6 >= 0f) {
                val share = (d4 - d3) / (d4 - d3 + (d5 - d6))
                result.set(b).lerp(c, share)
                return
            }
            val sum = va + vb + vc
            if (sum == 0f) {
                result.set(a)
                return
            }
            result.set(a).mulAdd(ab, vb / sum).mulAdd(ac, vc / sum)
        }
    }
}

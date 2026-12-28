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

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.g3d.model.MeshPart
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.FloatArray as Floats
import com.badlogic.gdx.utils.ShortArray as Shorts

/** The corner of a triangle. Everything but the index of its point can be missing. */
class Corner(val point: Int, val normal: Vector3?, val u: Float, val v: Float, val color: Color?)

/**
 * Makes meshes out of the triangles of a model file. Equal corners are stored once, and a surface with
 * too many corners for the index of a mesh becomes several meshes.
 */
class SurfaceBuilder(private val points: kotlin.FloatArray, private val weights: PointWeights? = null) {
    private val surfaces = LinkedHashMap<Int, ArrayList<Corner>>()
    private var hasColors = false

    fun triangle(material: Int, a: Corner, b: Corner, c: Corner) {
        surfaces.getOrPut(material) { ArrayList() }.apply {
            add(a)
            add(b)
            add(c)
        }
        hasColors = hasColors || a.color != null
    }

    /** Returns the meshes with the number of their material. */
    fun build(): List<Pair<Int, MeshPart>> {
        val normals = if (surfaces.values.any { corners -> corners.any { it.normal == null } }) smoothNormals() else emptyMap()
        return surfaces.flatMap { (material, corners) -> build(corners, normals).map { material to it } }
    }

    private fun build(corners: List<Corner>, normals: Map<Corner, Vector3>): List<MeshPart> {
        val parts = ArrayList<MeshPart>()
        val vertices = Floats()
        val indices = Shorts()
        val known = HashMap<List<Any?>, Short>()
        for (triangle in 0 until corners.size / 3) {
            if (known.size > MAX_VERTICES - 3) {
                parts.add(createPart(vertices, indices))
                vertices.clear()
                indices.clear()
                known.clear()
            }
            for (index in 3 * triangle until 3 * triangle + 3) {
                val corner = corners[index]
                val normal = corner.normal ?: normals[corner] ?: Vector3.Y
                val key = listOf(corner.point, normal, corner.u, corner.v, corner.color)
                indices.add(known.getOrPut(key) {
                    write(vertices, corner, normal)
                    known.size.toShort()
                })
            }
        }
        if (indices.size > 0) {
            parts.add(createPart(vertices, indices))
        }
        return parts
    }

    private fun write(vertices: Floats, corner: Corner, normal: Vector3) {
        vertices.addAll(points, 3 * corner.point, 3)
        vertices.add(normal.x, normal.y, normal.z)
        vertices.add(corner.u, corner.v)
        if (hasColors) {
            vertices.add((corner.color ?: Color.WHITE).toFloatBits())
        }
        weights?.write(corner.point, vertices)
    }

    private fun createPart(vertices: Floats, indices: Shorts): MeshPart {
        val attributes = arrayListOf(
            VertexAttribute.Position(), VertexAttribute.Normal(), VertexAttribute.TexCoords(0)
        )
        if (hasColors) {
            attributes.add(VertexAttribute.ColorPacked())
        }
        if (weights != null) {
            (0 until PointWeights.PER_POINT).mapTo(attributes) { VertexAttribute.BoneWeight(it) }
        }
        val mesh = Mesh(true, vertices.size * 4 / attributes.sumOf { it.sizeInBytes }, indices.size, *attributes.toTypedArray())
        mesh.setVertices(vertices.items, 0, vertices.size)
        mesh.setIndices(indices.items, 0, indices.size)
        return MeshPart("part", mesh, 0, indices.size, GL20.GL_TRIANGLES)
    }

    /** Files without normals get round surfaces that keep their sharp edges. */
    private fun smoothNormals(): Map<Corner, Vector3> {
        val facesOfPoint = HashMap<Int, ArrayList<Vector3>>()
        val faces = ArrayList<Pair<Vector3, List<Corner>>>()
        for (corners in surfaces.values) {
            for (index in corners.indices step 3) {
                val triangle = corners.subList(index, index + 3)
                val (a, b, c) = triangle.map { point(it.point) }
                val normal = b.sub(a).crs(c.sub(a))
                faces.add(normal to triangle)
                triangle.forEach { facesOfPoint.getOrPut(it.point) { ArrayList() }.add(normal) }
            }
        }
        val normals = HashMap<Corner, Vector3>()
        for ((face, corners) in faces) {
            for (corner in corners) {
                val sum = Vector3()
                for (other in facesOfPoint.getValue(corner.point)) {
                    if (face.dot(other) >= SHARP_EDGE * face.len() * other.len()) {
                        sum.add(other)
                    }
                }
                normals[corner] = if (sum.isZero) Vector3(Vector3.Y) else sum.nor()
            }
        }
        return normals
    }

    private fun point(index: Int) = Vector3(points[3 * index], points[3 * index + 1], points[3 * index + 2])

    companion object {
        private const val MAX_VERTICES = 32767

        /** The cosine of the angle from which on an edge is sharp. */
        private const val SHARP_EDGE = 0.6f
    }
}

/** How much each point follows the bones of a skeleton. Only the strongest bones count. */
class PointWeights(points: Int) {
    private val bones = kotlin.FloatArray(points * PER_POINT)
    private val values = kotlin.FloatArray(points * PER_POINT)

    fun add(point: Int, bone: Int, weight: Float) {
        val start = point * PER_POINT
        if (start < 0 || start >= values.size) {
            return
        }
        val weakest = (start until start + PER_POINT).minByOrNull { values[it] }!!
        if (weight > values[weakest]) {
            values[weakest] = weight
            bones[weakest] = bone.toFloat()
        }
    }

    fun write(point: Int, vertices: Floats) {
        val start = point * PER_POINT
        val sum = (start until start + PER_POINT).sumOf { values[it].toDouble() }.toFloat()
        for (index in start until start + PER_POINT) {
            // A point without a bone would disappear, so it follows the first one.
            val weight = if (sum > 0f) values[index] / sum else if (index == start) 1f else 0f
            vertices.add(bones[index], weight)
        }
    }

    companion object {
        const val PER_POINT = 4
    }
}

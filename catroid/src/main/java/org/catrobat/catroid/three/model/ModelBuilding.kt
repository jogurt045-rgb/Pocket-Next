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

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute
import com.badlogic.gdx.graphics.g3d.attributes.IntAttribute
import com.badlogic.gdx.graphics.g3d.model.MeshPart
import com.badlogic.gdx.graphics.g3d.model.Node
import com.badlogic.gdx.graphics.g3d.model.NodePart
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.utils.ArrayMap
import com.badlogic.gdx.utils.GdxRuntimeException
import net.mgsx.gltf.scene3d.attributes.PBRColorAttribute
import net.mgsx.gltf.scene3d.attributes.PBRFloatAttribute
import net.mgsx.gltf.scene3d.attributes.PBRTextureAttribute
import net.mgsx.gltf.scene3d.model.NodePartPlus

/** The look of a surface in a file that is not glTF. */
internal class Surface(
    val color: Color = Color(Color.WHITE),
    val roughness: Float = DEFAULT_ROUGHNESS,
    val metallic: Float = 0f,
    val emission: Color? = null,
    val texture: Texture? = null,
    val hasTransparentTexture: Boolean = false,
    val emissionTexture: Texture? = null
) {
    fun toMaterial(name: String) = Material(name).apply {
        set(PBRColorAttribute.createBaseColorFactor(color))
        set(PBRFloatAttribute.createMetallic(metallic), PBRFloatAttribute.createRoughness(roughness))
        // Many of these files have surfaces that are turned inside out.
        set(IntAttribute.createCullFace(GL20.GL_NONE))
        texture?.let { set(PBRTextureAttribute.createBaseColorTexture(it)) }
        emissionTexture?.let { set(PBRTextureAttribute.createEmissiveTexture(it)) }
        emission?.let { set(com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute.createEmissive(it)) }
        if (color.a < 1f) {
            set(BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA, color.a))
        } else if (hasTransparentTexture) {
            set(com.badlogic.gdx.graphics.g3d.attributes.FloatAttribute.createAlphaTest(ALPHA_TEST))
        }
    }

    companion object {
        const val DEFAULT_ROUGHNESS = 0.7f
        private const val ALPHA_TEST = 0.5f

        /** The older way to describe a shiny surface, from 0 to about 1000, as a roughness. */
        fun roughnessOf(shininess: Float): Float =
            Math.pow(2.0 / (shininess.coerceAtLeast(0f) + 2.0), SHININESS_POWER).toFloat().coerceIn(0.1f, 1f)

        private const val SHININESS_POWER = 0.25
    }
}

/** Loads the images of a model once and gives them to [model], which frees them. */
internal class ModelTextures(private val model: Model) {
    class Loaded(val texture: Texture, val isTransparent: Boolean)

    private val textures = HashMap<String, Loaded?>()

    fun get(name: String, read: () -> ByteArray?): Loaded? = textures.getOrPut(name) {
        val bytes = read() ?: return@getOrPut null
        try {
            load(Pixmap(bytes, 0, bytes.size))
        } catch (exception: GdxRuntimeException) {
            Gdx.app.error(TAG, "Cannot read the image $name", exception)
            null
        }
    }

    private fun load(original: Pixmap): Loaded {
        val pixmap = shrink(original)
        val isTransparent = pixmap.format == Pixmap.Format.RGBA8888 && hasTransparentPixel(pixmap)
        val texture = Texture(pixmap, true)
        texture.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear)
        texture.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat)
        pixmap.dispose()
        model.manageDisposable(texture)
        return Loaded(texture, isTransparent)
    }

    private fun hasTransparentPixel(pixmap: Pixmap): Boolean {
        val pixels = pixmap.pixels
        return (3 until pixels.capacity() step 4 * PIXEL_STEP).any { pixels.get(it) in 0..OPAQUE_ENOUGH }
    }

    private fun shrink(pixmap: Pixmap): Pixmap {
        val scale = MAX_SIZE.toFloat() / maxOf(pixmap.width, pixmap.height)
        if (scale >= 1f) {
            return pixmap
        }
        val small = Pixmap(
            (pixmap.width * scale).toInt().coerceAtLeast(1), (pixmap.height * scale).toInt().coerceAtLeast(1), pixmap.format
        )
        small.blending = Pixmap.Blending.None
        small.drawPixmap(pixmap, 0, 0, pixmap.width, pixmap.height, 0, 0, small.width, small.height)
        pixmap.dispose()
        return small
    }

    private companion object {
        const val TAG = "ModelTextures"
        const val MAX_SIZE = 2048
        const val PIXEL_STEP = 7
        const val OPAQUE_ENOUGH = 100
    }
}

internal fun Model.addPart(node: Node, part: MeshPart, material: Material, bones: ArrayMap<Node, Matrix4>? = null) {
    part.id = "part${meshParts.size}"
    meshes.add(part.mesh)
    meshParts.add(part)
    manageDisposable(part.mesh)
    val nodePart = NodePart(part, material)
    bones?.let(nodePart::setBones)
    node.parts.add(nodePart)
}

/** The library for glTF leaves out the types of its lists of bones, which libGDX needs. */
internal fun Node.repairBones() {
    parts.forEach { part ->
        part.invBoneBindTransforms?.let { bones ->
            val typed = ArrayMap<Node, Matrix4>(true, bones.size, Node::class.java, Matrix4::class.java)
            for (index in 0 until bones.size) {
                typed.put(bones.getKeyAt(index), bones.getValueAt(index))
            }
            part.setBones(typed)
        }
    }
    children.forEach { it.repairBones() }
}

private fun NodePart.setBones(bones: ArrayMap<Node, Matrix4>) {
    invBoneBindTransforms = bones
    this.bones = Array(bones.size) { Matrix4() }
}

/**
 * Phones pass only some bones at once to the graphics chip. Parts of a model with more bones are divided
 * into parts with at most [maxBones] of them.
 */
internal class BoneLimiter(private val model: Model, private val maxBones: Int) {
    fun apply() = model.nodes.forEach(::apply)

    private fun apply(node: Node) {
        val parts = node.parts.toList()
        if (parts.any { (it.invBoneBindTransforms?.size ?: 0) > maxBones }) {
            node.parts.clear()
            parts.forEach { part ->
                if ((part.invBoneBindTransforms?.size ?: 0) > maxBones && part.meshPart.primitiveType == GL20.GL_TRIANGLES) {
                    split(part).forEach(node.parts::add)
                } else {
                    node.parts.add(part)
                }
            }
        }
        node.children.forEach(::apply)
    }

    private fun split(part: NodePart): List<NodePart> {
        val mesh = part.meshPart.mesh
        val stride = mesh.vertexSize / 4
        val boneOffsets = mesh.vertexAttributes
            .filter { it.usage == com.badlogic.gdx.graphics.VertexAttributes.Usage.BoneWeight }.map { it.offset / 4 }
        val vertices = kotlin.FloatArray(mesh.numVertices * stride).also { mesh.getVertices(it) }
        val indices = part.meshPart.indices()

        class Group {
            val bones = LinkedHashMap<Int, Int>()
            val vertices = com.badlogic.gdx.utils.FloatArray()
            val indices = com.badlogic.gdx.utils.ShortArray()
            val known = HashMap<Int, Short>()
        }

        val groups = ArrayList<Group>()
        for (triangle in indices.indices step 3) {
            val corners = (triangle until triangle + 3).map { indices[it] }
            val used = corners.flatMap { corner ->
                boneOffsets.map { corner * stride + it }.filter { vertices[it + 1] > 0f }.map { vertices[it].toInt() }
            }.toSet()
            val group = groups.firstOrNull { group ->
                group.known.size < MAX_VERTICES - 3 && group.bones.size + used.count { it !in group.bones } <= maxBones
            } ?: Group().also(groups::add)
            used.forEach { bone -> group.bones.getOrPut(bone) { group.bones.size } }
            for (corner in corners) {
                group.indices.add(group.known.getOrPut(corner) {
                    val start = group.vertices.size
                    group.vertices.addAll(vertices, corner * stride, stride)
                    for (offset in boneOffsets) {
                        val bone = group.vertices.items[start + offset].toInt()
                        group.vertices.items[start + offset] = (group.bones[bone] ?: 0).toFloat()
                    }
                    group.known.size.toShort()
                })
            }
        }
        val bones = part.invBoneBindTransforms
        return groups.map { group ->
            val newMesh = com.badlogic.gdx.graphics.Mesh(
                true, group.vertices.size / stride, group.indices.size, mesh.vertexAttributes
            )
            newMesh.setVertices(group.vertices.items, 0, group.vertices.size)
            newMesh.setIndices(group.indices.items, 0, group.indices.size)
            model.meshes.add(newMesh)
            model.manageDisposable(newMesh)
            val newPart = if (part is NodePartPlus) NodePartPlus().also { it.morphTargets = part.morphTargets } else NodePart()
            newPart.meshPart = MeshPart(part.meshPart.id, newMesh, 0, group.indices.size, GL20.GL_TRIANGLES)
            newPart.material = part.material
            newPart.setBones(
                ArrayMap<Node, Matrix4>(true, group.bones.size, Node::class.java, Matrix4::class.java).also { map ->
                    group.bones.keys.forEach { map.put(bones.getKeyAt(it), bones.getValueAt(it)) }
                }
            )
            newPart
        }
    }

    private companion object {
        const val MAX_VERTICES = 32767
    }
}

/** The numbers of the corners that a part of a mesh connects. */
internal fun MeshPart.indices(): IntArray {
    if (mesh.numIndices == 0) {
        return IntArray(size) { offset + it }
    }
    val buffer = mesh.indicesBuffer
    return IntArray(size) { buffer.get(offset + it).toInt() and 0xFFFF }
}

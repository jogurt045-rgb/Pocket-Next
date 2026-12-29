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
import com.badlogic.gdx.graphics.VertexAttributes.Usage
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.model.Node
import com.badlogic.gdx.graphics.g3d.model.NodePart
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.ConeShapeBuilder
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.CylinderShapeBuilder
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.SphereShapeBuilder
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.math.collision.BoundingBox
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.utils.JsonReader
import com.badlogic.gdx.utils.FloatArray as Floats
import net.mgsx.gltf.loaders.glb.GLBLoader
import net.mgsx.gltf.loaders.gltf.GLTFLoader
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Simple objects that need no file. */
enum class Shape(val key: String) {
    CUBE("cube"), SPHERE("sphere"), CYLINDER("cylinder"), CONE("cone"), GROUND("ground");

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key }
    }
}

/**
 * A model that is ready to be shown. Files use all kinds of units, so [toUnits] makes every model
 * [Models.SIZE] units big and puts the middle of its bottom to the origin.
 */
class LoadedModel(
    val model: Model, private val corners: FloatArray, size: Float, val missingImages: Set<String>, private val owner: Disposable,
    height: Float = 0f
) : Disposable {
    val toUnits = Matrix4()
    val bounds: BoundingBox

    init {
        val original = Triangles.boundsOf(corners)
        val scale = size / maxOf(original.width, original.height, original.depth, TINY)
        toUnits.scale(scale, scale, scale).translate(-original.centerX, -original.min.y, -original.centerZ).trn(0f, height, 0f)
        Matrix4.mulVec(toUnits.`val`, corners, 0, corners.size / 3, 3)
        bounds = Triangles.boundsOf(corners)
    }

    val triangles by lazy(LazyThreadSafetyMode.NONE) { Triangles(corners) }
    val animations: List<String> = model.animations.map { it.id.orEmpty() }

    override fun dispose() = owner.dispose()

    private companion object {
        const val TINY = 1e-9f
    }
}

object Models {
    const val SIZE = 2f
    private const val GROUND_SIZE = 20f

    /** Throws a [ModelException] if the file cannot be shown. [maxBones] is what the graphics chip can do. */
    fun load(file: ModelFile, maxBones: Int): LoadedModel = reading(file) {
        when (ModelFormats.extensionOf(file.name())) {
            "glb" -> GLBLoader().load(file).let { asset -> finish(file, asset.scene.model, asset, maxBones) }
            "gltf" -> GLTFLoader().load(file).let { asset -> finish(file, asset.scene.model, asset, maxBones) }
            "fbx" -> FbxModel(file).load().let { finish(file, it, it, maxBones) }
            "obj" -> ObjModel(file).load().let { finish(file, it, it, maxBones) }
            else -> throw ModelException(ModelException.Problem.UNREADABLE, file.name())
        }
    }

    /** The names of the animations that [load] would find. No graphics chip is needed to read them. */
    fun animationNames(file: ModelFile): List<String> = reading(file) {
        when (ModelFormats.extensionOf(file.name())) {
            "glb", "gltf" -> uniqueNames(gltfAnimations(file))
            "fbx" -> uniqueNames(FbxModel(file).animationNames())
            else -> emptyList()
        }
    }

    /** Animations without a name are called like the library calls them. */
    private fun gltfAnimations(file: ModelFile): List<String?> {
        val bytes = file.readBytes()
        val json = if (ModelFormats.extensionOf(file.name()) == "glb") {
            // The first part of the file is a text in the format JSON. Its length is in front of it.
            val length = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).getInt(GLB_LENGTH)
            String(bytes, GLB_TEXT, length, Charsets.UTF_8)
        } else {
            String(bytes, Charsets.UTF_8)
        }
        return JsonReader().parse(json).get("animations")?.mapIndexed { index, animation ->
            animation.getString("name", null) ?: "animation$index"
        }.orEmpty()
    }

    /** Whatever goes wrong with a damaged file is thrown as a [ModelException]. */
    private inline fun <T> reading(file: ModelFile, action: () -> T): T {
        try {
            return action()
        } catch (exception: ModelException) {
            throw exception
        } catch (exception: RuntimeException) {
            // The library reports damaged files with many kinds of exceptions.
            throw generateSequence<Throwable>(exception) { it.cause }.firstNotNullOfOrNull { it as? ModelException }
                ?: ModelException(ModelException.Problem.UNREADABLE, file.name(), exception)
        } catch (error: OutOfMemoryError) {
            throw ModelException(ModelException.Problem.UNREADABLE, file.name(), error)
        }
    }

    private fun finish(file: ModelFile, model: Model, owner: Disposable, maxBones: Int): LoadedModel {
        model.nodes.forEach { it.repairBones() }
        model.calculateTransforms()
        val corners = cornersOf(model)
        if (corners.isEmpty()) {
            owner.dispose()
            throw ModelException(ModelException.Problem.UNREADABLE, file.name())
        }
        BoneLimiter(model, maxBones).apply()
        nameAnimations(model)
        return LoadedModel(model, corners, SIZE, file.missingImages, owner)
    }

    /** Animations are played by their name, so each one needs its own. */
    private fun nameAnimations(model: Model) {
        val names = uniqueNames(model.animations.map { it.id })
        model.animations.forEachIndexed { index, animation -> animation.id = names[index] }
    }

    private fun uniqueNames(names: List<String?>): List<String> {
        val used = HashSet<String>()
        return names.mapIndexed { index, given ->
            val name = given?.ifBlank { null } ?: "animation ${index + 1}"
            generateSequence(1) { it + 1 }.map { if (it == 1) name else "$name $it" }.first(used::add)
        }
    }

    fun create(shape: Shape): LoadedModel {
        val material = Surface(Color.WHITE.cpy(), SHAPE_ROUGHNESS).toMaterial("shape")
        material.set(com.badlogic.gdx.graphics.g3d.attributes.IntAttribute.createCullFace(GL20.GL_BACK))
        val attributes = (Usage.Position or Usage.Normal or Usage.TextureCoordinates).toLong()
        val model = ModelBuilder().run {
            begin()
            val part: MeshPartBuilder = part("part", GL20.GL_TRIANGLES, attributes, material)
            when (shape) {
                Shape.CUBE -> BoxShapeBuilder.build(part, SIZE, SIZE, SIZE)
                Shape.SPHERE -> SphereShapeBuilder.build(part, SIZE, SIZE, SIZE, DIVISIONS, DIVISIONS / 2)
                Shape.CYLINDER -> CylinderShapeBuilder.build(part, SIZE, SIZE, SIZE, DIVISIONS)
                Shape.CONE -> ConeShapeBuilder.build(part, SIZE, SIZE, SIZE, DIVISIONS)
                Shape.GROUND -> BoxShapeBuilder.build(part, 0f, -GROUND_THICKNESS / 2, 0f, GROUND_SIZE, GROUND_THICKNESS, GROUND_SIZE)
            }
            end()
        }
        val corners = cornersOf(model)
        // One stands on top of the ground.
        return if (shape == Shape.GROUND) {
            LoadedModel(model, corners, GROUND_SIZE, emptySet(), model, -GROUND_THICKNESS)
        } else {
            LoadedModel(model, corners, SIZE, emptySet(), model)
        }
    }

    /** All triangles the way they are shown before an animation starts. */
    private fun cornersOf(model: Model): FloatArray {
        val result = Floats()
        fun visit(node: Node) {
            node.parts.forEach { part ->
                if (part.meshPart.primitiveType == GL20.GL_TRIANGLES) {
                    addCorners(node, part, result)
                }
            }
            node.children.forEach(::visit)
        }
        model.nodes.forEach(::visit)
        return result.toArray()
    }

    private fun addCorners(node: Node, part: NodePart, result: Floats) {
        val mesh = part.meshPart.mesh
        val stride = mesh.vertexSize / 4
        val vertices = FloatArray(mesh.numVertices * stride).also { mesh.getVertices(it) }
        val position = mesh.getVertexAttribute(Usage.Position).offset / 4
        val weights = mesh.vertexAttributes.filter { it.usage == Usage.BoneWeight }.map { it.offset / 4 }
        val bones = part.invBoneBindTransforms?.map { Matrix4(it.key.globalTransform).mul(it.value) }
        val point = Vector3()
        val moved = Vector3()
        for (index in part.meshPart.indices()) {
            val start = index * stride
            point.set(vertices[start + position], vertices[start + position + 1], vertices[start + position + 2])
            if (bones.isNullOrEmpty() || weights.isEmpty()) {
                moved.set(point).mul(node.globalTransform)
            } else {
                moved.setZero()
                for (offset in weights) {
                    val weight = vertices[start + offset + 1]
                    if (weight > 0f) {
                        bones.getOrNull(vertices[start + offset].toInt())?.let { moved.mulAdd(Vector3(point).mul(it), weight) }
                    }
                }
            }
            result.add(moved.x, moved.y, moved.z)
        }
    }

    private const val GLB_LENGTH = 12
    private const val GLB_TEXT = 20
    private const val DIVISIONS = 40
    private const val SHAPE_ROUGHNESS = 0.6f
    private const val GROUND_THICKNESS = 0.5f
}

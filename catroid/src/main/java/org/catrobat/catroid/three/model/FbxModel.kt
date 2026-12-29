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
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.model.Animation
import com.badlogic.gdx.graphics.g3d.model.Node
import com.badlogic.gdx.graphics.g3d.model.NodeKeyframe
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Quaternion
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.ArrayMap
import com.badlogic.gdx.utils.Array as GdxArray
import net.mgsx.gltf.loaders.shared.animation.Interpolation
import net.mgsx.gltf.scene3d.animation.NodeAnimationHack

/** Reads models in the format FBX from version 7 on: surfaces, materials, skeletons and animations. */
internal class FbxModel(private val file: ModelFile) {
    /** An object can belong to another one as a whole or only to one of its [property]s. */
    private class Connection(val id: Long, val property: String?)

    private val document = FbxDocument.read(file.readBytes(), file.name())
    private val objects = document.child("Objects")!!.children.mapNotNull { node -> node.id()?.let { it to node } }.toMap()
    private val children = HashMap<Long, ArrayList<Connection>>()
    private val parents = HashMap<Long, ArrayList<Connection>>()
    private val model = Model()
    private val textures = ModelTextures(model)
    private val nodes = LinkedHashMap<Long, Node>()
    private val transforms = HashMap<Long, FbxTransform>()
    private val materials = HashMap<Long, Material>()
    private val defaultMaterial by lazy { Surface().toMaterial("").also(model.materials::add) }

    /** The animations that [load] finds, without the surfaces. */
    fun animationNames(): List<String?> {
        checkVersion()
        readConnections()
        createNodes()
        addAnimations()
        return model.animations.map { it.id }
    }

    private fun checkVersion() {
        val version = document.child("FBXHeaderExtension")?.child("FBXVersion")?.id() ?: document.id() ?: 0
        if (version < OLDEST_VERSION) {
            throw ModelException(ModelException.Problem.UNREADABLE, file.name())
        }
    }

    fun load(): Model {
        checkVersion()
        readConnections()
        try {
            createNodes()
            nodes.forEach { (id, node) -> addMeshes(id, node) }
            addAnimations()
        } catch (exception: RuntimeException) {
            model.dispose()
            throw exception
        }
        if (model.meshParts.size == 0) {
            model.dispose()
            throw ModelException(ModelException.Problem.UNREADABLE, file.name())
        }
        model.calculateTransforms()
        return model
    }

    private fun readConnections() {
        for (connection in document.child("Connections")?.children.orEmpty()) {
            val child = connection.id(1) ?: continue
            val parent = connection.id(2) ?: continue
            val property = connection.text(3)
            children.getOrPut(parent) { ArrayList() }.add(Connection(child, property))
            parents.getOrPut(child) { ArrayList() }.add(Connection(parent, property))
        }
    }

    private fun childrenOf(id: Long, type: String, kind: String? = null): List<Pair<Long, FbxNode>> =
        children[id].orEmpty().mapNotNull { connection ->
            objects[connection.id]?.takeIf { it.name == type && (kind == null || it.text(2) == kind) }?.let { connection.id to it }
        }

    // Nodes

    private fun createNodes() {
        for ((id, node) in objects) {
            if (node.name == "Model") {
                val transform = FbxTransform(FbxProperties(node))
                transforms[id] = transform
                nodes[id] = Node().apply {
                    this.id = "${nameOf(node)}#$id"
                    setTransform(transform.local())
                }
            }
        }
        val root = Node().apply {
            id = "root"
            rotation.set(upwards())
        }
        for ((id, node) in nodes) {
            val parent = parents[id]?.firstNotNullOfOrNull { connection ->
                nodes[connection.id]?.takeIf { !isInside(it, node) }
            }
            (parent ?: root).addChild(node)
        }
        model.nodes.add(root)
        root.calculateTransforms(true)
    }

    private fun isInside(node: Node, other: Node) = generateSequence(node) { it.parent }.any { it === other }

    /** Programs do not agree which axis points up. */
    private fun upwards(): Quaternion {
        val settings = document.child("GlobalSettings")?.let { FbxProperties(it) }
        val sign = settings?.number("UpAxisSign") ?: 1f
        return when (settings?.number("UpAxis")?.toInt()) {
            0 -> Quaternion(Vector3.Z, 90f * sign)
            2 -> Quaternion(Vector3.X, -90f * sign)
            else -> if (sign < 0f) Quaternion(Vector3.X, 180f) else Quaternion()
        }
    }

    // Surfaces

    private fun addMeshes(id: Long, node: Node) {
        val materialIds = childrenOf(id, "Material").map { it.first }
        for ((geometryId, geometry) in childrenOf(id, "Geometry", "Mesh")) {
            val points = geometry.child("Vertices")?.numbers() ?: continue
            val corners = geometry.child("PolygonVertexIndex")?.longs() ?: continue
            val offset = FbxTransform(FbxProperties(objects.getValue(id))).geometric()
            val skin = readSkin(geometryId, points.size / 3, offset, node)
            val moved = moved(points, offset)
            val builder = SurfaceBuilder(moved, skin?.weights)
            FbxSurface(geometry, corners, points.size / 3, offset).addTo(builder)
            for ((index, part) in builder.build()) {
                val material = (materialIds.getOrNull(index) ?: materialIds.firstOrNull())?.let(::materialOf) ?: defaultMaterial
                model.addPart(node, part, material, skin?.bones)
            }
        }
    }

    private fun moved(points: DoubleArray, offset: Matrix4): FloatArray {
        val result = FloatArray(points.size) { points[it].toFloat() }
        Matrix4.mulVec(offset.`val`, result, 0, result.size / 3, 3)
        return result
    }

    private class Skin(val weights: PointWeights, val bones: ArrayMap<Node, Matrix4>)

    private fun readSkin(geometry: Long, points: Int, offset: Matrix4, node: Node): Skin? {
        val clusters = childrenOf(geometry, "Deformer", "Skin").flatMap { childrenOf(it.first, "Deformer", "Cluster") }
        val bones = ArrayMap<Node, Matrix4>(true, clusters.size, Node::class.java, Matrix4::class.java)
        val weights = PointWeights(points)
        for ((id, cluster) in clusters) {
            val bone = childrenOf(id, "Model").firstNotNullOfOrNull { nodes[it.first] } ?: continue
            val matrix = cluster.child("Transform")?.numbers()?.takeIf { it.size == 16 } ?: continue
            // The points were already moved by the offset.
            val bind = Matrix4(FloatArray(16) { matrix[it].toFloat() })
            var index = bones.indexOfKey(bone)
            if (index < 0) {
                index = bones.size
                bones.put(bone, bind)
            }
            val indexes = cluster.child("Indexes")?.longs() ?: continue
            val values = cluster.child("Weights")?.numbers() ?: continue
            for (entry in 0 until minOf(indexes.size, values.size)) {
                weights.add(indexes[entry].toInt(), index, values[entry].toFloat())
            }
        }
        return if (bones.size == 0) null else Skin(weights, bones)
    }

    // Materials

    private fun materialOf(id: Long): Material = materials.getOrPut(id) {
        val node = objects.getValue(id)
        val properties = FbxProperties(node)
        fun color(name: String) = properties.vector(name)?.let { Color(it.x, it.y, it.z, 1f) }
        val texture = textureOf(id, "DiffuseColor", "Maya|baseColor", "Maya|TEX_color_map", "3dsMax|Parameters|base_color_map")
        val emissionTexture = textureOf(id, "EmissiveColor", "Maya|emissionColor", "Maya|TEX_emissive_map")

        val color = color("DiffuseColor") ?: color("Diffuse") ?: color("Maya|baseColor") ?: Color(Color.WHITE)
        properties.number("DiffuseFactor")?.let { color.mul(it, it, it, 1f) }
        if (texture != null) {
            // The texture takes the place of the color.
            color.set(Color.WHITE)
        }
        color.a = opacityOf(properties)
        val emission = color("EmissiveColor")?.apply {
            val factor = properties.number("EmissiveFactor") ?: 1f
            mul(factor, factor, factor, 1f)
        }?.takeIf { it.r + it.g + it.b > 0f }
        val shininess = properties.number("ShininessExponent") ?: properties.number("Shininess")
        Surface(
            color, shininess?.let(Surface::roughnessOf) ?: Surface.DEFAULT_ROUGHNESS, 0f,
            if (emissionTexture == null) emission else Color(Color.WHITE),
            texture?.texture, texture?.isTransparent == true, emissionTexture?.texture
        ).toMaterial(nameOf(node)).also(model.materials::add)
    }

    /** Some programs write the opposite of what the names say, so invisible materials are not believed. */
    private fun opacityOf(properties: FbxProperties): Float {
        val opacity = properties.number("Opacity")
            ?: (1f - (properties.vector("TransparentColor")?.x ?: 0f) * (properties.number("TransparencyFactor") ?: 0f))
        return if (opacity > 0.01f) opacity.coerceAtMost(1f) else 1f
    }

    private fun textureOf(material: Long, vararg properties: String): ModelTextures.Loaded? {
        val id = children[material].orEmpty().firstOrNull { it.property in properties }?.id ?: return null
        val direct = objects[id] ?: return null
        val (textureId, texture) = if (direct.name == "LayeredTexture") {
            childrenOf(id, "Texture").firstOrNull() ?: return null
        } else {
            id to direct
        }
        val video = childrenOf(textureId, "Video").firstOrNull()?.second
        val path = listOf(texture, video).firstNotNullOfOrNull { node ->
            node?.child("RelativeFilename")?.text()?.ifEmpty { null } ?: node?.child("FileName")?.text()?.ifEmpty { null }
        }
        val name = path?.let(ModelFormats::nameOf) ?: "texture $textureId"
        return textures.get(name) {
            FbxDocument.embedded(video?.child("Content")) ?: path?.let {
                if (ModelFormats.isImage(name)) file.find(name).readBytes() else null
            }
        }
    }

    // Animations

    private fun addAnimations() {
        for ((id, stack) in objects.filterValues { it.name == "AnimationStack" }) {
            val curveNodes = childrenOf(id, "AnimationLayer").flatMap { childrenOf(it.first, "AnimationCurveNode") }
            val moved = LinkedHashMap<Long, ArrayList<FbxCurves>>()
            for ((curveId, curve) in curveNodes) {
                val target = parents[curveId].orEmpty().firstOrNull { it.id in nodes && it.property != null } ?: continue
                moved.getOrPut(target.id) { ArrayList() }.add(FbxCurves(target.property!!, curve, curvesOf(curveId)))
            }
            val times = moved.values.flatten().flatMap { it.curves.values }.filter { it.times.isNotEmpty() }
            if (times.isEmpty()) {
                continue
            }
            val start = times.minOf { it.times.first() }
            val end = times.maxOf { it.times.last() }
            val animation = Animation().apply {
                this.id = nameOf(stack).substringAfterLast('|')
                duration = (end - start).toFloat().coerceAtLeast(SHORTEST_ANIMATION)
            }
            moved.forEach { (node, curves) -> animation.nodeAnimations.add(animate(node, curves, start, end)) }
            model.animations.add(animation)
        }
    }

    private fun curvesOf(curveNode: Long): Map<Char, FbxCurve> = children[curveNode].orEmpty().mapNotNull { connection ->
        val curve = objects[connection.id]?.takeIf { it.name == "AnimationCurve" } ?: return@mapNotNull null
        val axis = connection.property?.lastOrNull() ?: return@mapNotNull null
        axis to FbxCurve(curve)
    }.toMap()

    private fun animate(id: Long, curves: List<FbxCurves>, start: Double, end: Double): NodeAnimationHack {
        val transform = transforms.getValue(id)
        val times = curves.flatMap { it.curves.values }.flatMap { it.times.toList() }.toSortedSet()
        // Turns are only right with short distances between the pictures.
        val steps = ((end - start) * PICTURES_PER_SECOND).toInt().coerceIn(1, MAX_PICTURES)
        val all = if (times.size > MAX_PICTURES) sortedSetOf() else times
        (0..steps).mapTo(all) { start + (end - start) * it / steps }

        val animation = NodeAnimationHack().apply {
            node = nodes.getValue(id)
            translation = GdxArray()
            rotation = GdxArray()
            scaling = GdxArray()
            translationMode = Interpolation.LINEAR
            rotationMode = Interpolation.LINEAR
            scalingMode = Interpolation.LINEAR
        }
        val copy = Node()
        var last: Quaternion? = null
        for (time in all) {
            copy.setTransform(transform.local(
                curves.vector("Lcl Translation", time, transform.translation),
                curves.vector("Lcl Rotation", time, transform.rotation),
                curves.vector("Lcl Scaling", time, transform.scaling)
            ))
            val seconds = (time - start).toFloat()
            val rotation = Quaternion(copy.rotation)
            last?.let { if (it.dot(rotation) < 0f) rotation.mul(-1f) }
            last = rotation
            animation.translation.add(NodeKeyframe(seconds, Vector3(copy.translation)))
            animation.rotation.add(NodeKeyframe(seconds, rotation))
            animation.scaling.add(NodeKeyframe(seconds, Vector3(copy.scale)))
        }
        return animation
    }

    private fun List<FbxCurves>.vector(property: String, time: Double, default: Vector3): Vector3 {
        val curves = firstOrNull { it.property == property } ?: return default
        return Vector3(
            curves.valueAt('X', time, default.x), curves.valueAt('Y', time, default.y), curves.valueAt('Z', time, default.z)
        )
    }

    /** Names are stored together with the kind of the object, in one of two orders. */
    private fun nameOf(node: FbxNode): String =
        node.text(1).orEmpty().substringBefore('\u0000').substringAfter("::").ifEmpty { node.name }

    private companion object {
        const val OLDEST_VERSION = 7000
        const val PICTURES_PER_SECOND = 30
        const val MAX_PICTURES = 1800
        const val SHORTEST_ANIMATION = 0.01f
    }
}

/** Takes over a matrix. A node that is mirrored keeps this in its size. */
private fun Node.setTransform(matrix: Matrix4) {
    matrix.getTranslation(translation)
    val copy = Matrix4(matrix)
    val isMirrored = matrix.det3x3() < 0f
    if (isMirrored) {
        copy.scale(-1f, 1f, 1f)
    }
    copy.getRotation(rotation, true)
    copy.getScale(scale)
    if (isMirrored) {
        scale.x = -scale.x
    }
}

/** The settings of an object in an FBX file. */
internal class FbxProperties(node: FbxNode) {
    private val values = node.child("Properties70")?.children.orEmpty().filter { it.name == "P" }.associateBy { it.text().orEmpty() }

    fun number(name: String): Float? = values[name]?.number(VALUE)?.toFloat()

    fun vector(name: String): Vector3? {
        val node = values[name] ?: return null
        return Vector3(
            node.number(VALUE)?.toFloat() ?: return null, node.number(VALUE + 1)?.toFloat() ?: return null,
            node.number(VALUE + 2)?.toFloat() ?: return null
        )
    }

    private companion object {
        /** Name, type, label and flags come first. */
        const val VALUE = 4
    }
}

/** The place of a node in an FBX file, which has points to turn and to scale around. */
internal class FbxTransform(private val properties: FbxProperties) {
    val translation = vector("Lcl Translation")
    val rotation = vector("Lcl Rotation")
    val scaling = properties.vector("Lcl Scaling") ?: Vector3(1f, 1f, 1f)
    private val order = properties.number("RotationOrder")?.toInt() ?: 0
    private val before = Matrix4().translate(vector("RotationOffset")).translate(vector("RotationPivot"))
        .mul(rotationOf(vector("PreRotation"), 0))
    private val after = rotationOf(vector("PostRotation"), 0).inv()
        .translate(vector("RotationPivot").scl(-1f)).translate(vector("ScalingOffset")).translate(vector("ScalingPivot"))
    private val last = Matrix4().translate(vector("ScalingPivot").scl(-1f))

    private fun vector(name: String) = properties.vector(name) ?: Vector3()

    fun local(translation: Vector3 = this.translation, rotation: Vector3 = this.rotation, scaling: Vector3 = this.scaling): Matrix4 =
        Matrix4().translate(translation).mul(before).mul(rotationOf(rotation, order)).mul(after)
            .scale(notZero(scaling.x), notZero(scaling.y), notZero(scaling.z)).mul(last)

    /** Moves only the surface of this node and not the nodes in it. */
    fun geometric(): Matrix4 = Matrix4().translate(vector("GeometricTranslation"))
        .mul(rotationOf(vector("GeometricRotation"), 0))
        .apply { properties.vector("GeometricScaling")?.let { scale(notZero(it.x), notZero(it.y), notZero(it.z)) } }

    private fun notZero(value: Float) = if (Math.abs(value) < TINY) TINY else value

    private fun rotationOf(angles: Vector3, order: Int): Matrix4 {
        val matrix = Matrix4()
        // The last axis of the order is the first one to multiply.
        for (axis in ORDERS.getOrElse(order) { ORDERS[0] }.reversed()) {
            when (axis) {
                'X' -> matrix.rotate(Vector3.X, angles.x)
                'Y' -> matrix.rotate(Vector3.Y, angles.y)
                'Z' -> matrix.rotate(Vector3.Z, angles.z)
            }
        }
        return matrix
    }

    private companion object {
        val ORDERS = listOf("XYZ", "XZY", "YZX", "YXZ", "ZXY", "ZYX")
        const val TINY = 1e-5f
    }
}

/** The values of a number over the time. */
internal class FbxCurve(node: FbxNode) {
    val times: DoubleArray
    private val values: DoubleArray

    init {
        val keys = node.child("KeyTime")?.longs() ?: LongArray(0)
        val numbers = node.child("KeyValueFloat")?.numbers() ?: DoubleArray(0)
        val count = minOf(keys.size, numbers.size)
        times = DoubleArray(count) { keys[it] / TICKS_PER_SECOND }
        values = numbers.copyOf(count)
    }

    fun valueAt(time: Double): Float? {
        if (times.isEmpty()) {
            return null
        }
        val index = times.binarySearch(time)
        if (index >= 0) {
            return values[index].toFloat()
        }
        val next = -index - 1
        return when (next) {
            0 -> values.first()
            times.size -> values.last()
            else -> {
                val share = (time - times[next - 1]) / (times[next] - times[next - 1])
                values[next - 1] + (values[next] - values[next - 1]) * share
            }
        }.toFloat()
    }

    private companion object {
        const val TICKS_PER_SECOND = 46186158000.0
    }
}

/** The curves for the three axes of a [property] of a node. */
internal class FbxCurves(val property: String, node: FbxNode, val curves: Map<Char, FbxCurve>) {
    private val defaults = FbxProperties(node)

    fun valueAt(axis: Char, time: Double, default: Float): Float =
        curves[axis]?.valueAt(time) ?: defaults.number("d|$axis") ?: default
}

/** The polygons of a surface in an FBX file with everything that belongs to their corners. */
internal class FbxSurface(
    geometry: FbxNode, private val corners: LongArray, private val points: Int, offset: Matrix4
) {
    private val normals = Layer(geometry.child("LayerElementNormal"), "Normals", "NormalsIndex", 3)
    private val uvs = Layer(geometry.child("LayerElementUV"), "UV", "UVIndex", 2)
    private val colors = Layer(geometry.child("LayerElementColor"), "Colors", "ColorIndex", 4)
    private val materials = geometry.child("LayerElementMaterial")
    private val materialNumbers = materials?.child("Materials")?.longs()
    private val hasOneMaterial = materials?.child("MappingInformationType")?.text() == "AllSame"
    private val normalMatrix = Matrix4(offset).setTranslation(0f, 0f, 0f).inv().tra()

    fun addTo(builder: SurfaceBuilder) {
        var start = 0
        var polygon = 0
        for (index in corners.indices) {
            if (corners[index] >= 0) {
                continue
            }
            // The last corner of a polygon is marked by a negative number.
            val material = materialNumbers?.getOrNull(if (hasOneMaterial) 0 else polygon)?.toInt()?.coerceAtLeast(0) ?: 0
            val polygonCorners = (start..index).map { corner(it, polygon) }
            if (polygonCorners.all { it.point in 0 until points }) {
                for (corner in 1 until polygonCorners.size - 1) {
                    builder.triangle(material, polygonCorners[0], polygonCorners[corner], polygonCorners[corner + 1])
                }
            }
            start = index + 1
            polygon++
        }
    }

    private fun corner(index: Int, polygon: Int): Corner {
        val stored = corners[index]
        val point = (if (stored < 0) stored.inv() else stored).toInt()
        val normal = normals.at(index, point, polygon)?.let {
            Vector3(it[0], it[1], it[2]).mul(normalMatrix).nor().takeIf { vector -> !vector.isZero }
        }
        val uv = uvs.at(index, point, polygon)
        val color = colors.at(index, point, polygon)?.let { Color(it[0], it[1], it[2], it[3]) }
        return Corner(point, normal, uv?.get(0) ?: 0f, 1f - (uv?.get(1) ?: 0f), color)
    }

    private class Layer(node: FbxNode?, valuesName: String, indexName: String, private val size: Int) {
        private val mapping = node?.child("MappingInformationType")?.text()
        private val values = node?.child(valuesName)?.numbers()
        private val indices = node?.child(indexName)?.longs()
            ?.takeIf { node.child("ReferenceInformationType")?.text() != "Direct" }

        fun at(corner: Int, point: Int, polygon: Int): FloatArray? {
            val values = values ?: return null
            val position = when (mapping) {
                "ByPolygonVertex" -> corner
                "ByVertice", "ByVertex" -> point
                "ByPolygon" -> polygon
                "AllSame" -> 0
                else -> return null
            }
            val index = if (indices == null) position else indices.getOrNull(position)?.toInt() ?: return null
            if (index < 0 || (index + 1) * size > values.size) {
                return null
            }
            return FloatArray(size) { values[index * size + it].toFloat() }
        }
    }
}

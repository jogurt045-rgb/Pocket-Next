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
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.model.Node
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.FloatArray as Floats

/** Reads models in the format of Wavefront OBJ with their MTL files. */
internal class ObjModel(private val file: ModelFile) {
    private val points = Floats()
    private val colors = HashMap<Int, Color>()
    private val normals = Floats()
    private val textureCoordinates = Floats()
    private val materialNames = arrayListOf("")
    private val libraries = LinkedHashSet<String>()
    private val faces = ArrayList<Face>()

    /** Three numbers for each corner: point, texture coordinates and normal, or -1. */
    private class Face(val material: Int, val corners: IntArray)

    fun load(): Model {
        file.reader(BUFFER, "UTF-8").useLines { lines ->
            var start = ""
            for (line in lines) {
                if (line.endsWith("\\")) {
                    start += line.dropLast(1) + " "
                } else {
                    read((start + line).trim())
                    start = ""
                }
            }
        }
        if (faces.isEmpty()) {
            throw ModelException(ModelException.Problem.UNREADABLE, file.name())
        }
        return build()
    }

    private fun read(line: String) {
        if (line.isEmpty() || line[0] == '#') {
            return
        }
        val words = line.split(' ', '\t').filter { it.isNotEmpty() }
        val rest = line.substringAfter(words[0]).trim()
        when (words[0]) {
            "v" -> {
                repeat(3) { points.add(words.number(it + 1)) }
                if (words.size >= 7) {
                    colors[points.size / 3 - 1] = Color(words.number(4), words.number(5), words.number(6), 1f)
                }
            }
            "vn" -> repeat(3) { normals.add(words.number(it + 1)) }
            "vt" -> repeat(2) { textureCoordinates.add(words.number(it + 1)) }
            "f" -> readFace(words)
            "usemtl" -> materialNames.add(rest)
            "mtllib" -> libraries.add(rest)
        }
    }

    private fun List<String>.number(index: Int) = getOrNull(index)?.toFloatOrNull() ?: 0f

    private fun readFace(words: List<String>) {
        val corners = IntArray(3 * (words.size - 1))
        for (index in 1 until words.size) {
            val numbers = words[index].split('/')
            val point = resolve(numbers[0], points.size / 3)
            if (point < 0) {
                return
            }
            corners[3 * index - 3] = point
            corners[3 * index - 2] = resolve(numbers.getOrNull(1), textureCoordinates.size / 2)
            corners[3 * index - 1] = resolve(numbers.getOrNull(2), normals.size / 3)
        }
        faces.add(Face(materialNames.lastIndex, corners))
    }

    /** Numbers count from 1, or from the end if they are negative. */
    private fun resolve(text: String?, count: Int): Int {
        val number = text?.toIntOrNull() ?: return -1
        val index = if (number < 0) count + number else number - 1
        return if (index in 0 until count) index else -1
    }

    private fun build(): Model {
        val model = Model()
        val surfaces = readMaterials(ModelTextures(model))
        val names = materialNames.withIndex().associate { it.index to it.value }
        val materials = names.values.distinct().associateWith { name -> (surfaces[name] ?: Surface()).toMaterial(name) }
        materials.values.forEach(model.materials::add)

        val builder = SurfaceBuilder(points.toArray())
        for (face in faces) {
            val corners = (face.corners.indices step 3).map { corner(face.corners, it) }
            for (index in 1 until corners.size - 1) {
                builder.triangle(face.material, corners[0], corners[index], corners[index + 1])
            }
        }
        val node = Node().apply { id = "model" }
        for ((material, part) in builder.build()) {
            model.addPart(node, part, materials.getValue(names.getValue(material)))
        }
        model.nodes.add(node)
        model.calculateTransforms()
        return model
    }

    private fun corner(numbers: IntArray, start: Int): Corner {
        val texture = numbers[start + 1]
        val normal = numbers[start + 2]
        return Corner(
            numbers[start],
            if (normal < 0) null else Vector3(normals[3 * normal], normals[3 * normal + 1], normals[3 * normal + 2]).nor(),
            if (texture < 0) 0f else textureCoordinates[2 * texture],
            if (texture < 0) 0f else 1f - textureCoordinates[2 * texture + 1],
            colors[numbers[start]]
        )
    }

    /** The model is shown without its colors if the file with them was not added. */
    private fun readMaterials(textures: ModelTextures): Map<String, Surface> {
        val materials = HashMap<String, Surface>()
        for (library in libraries) {
            val text = try {
                file.find(library).readString("UTF-8")
            } catch (exception: ModelException) {
                file.missingImages.add(exception.detail)
                continue
            }
            var name: String? = null
            var values = HashMap<String, String>()
            fun finish() = name?.let { materials[it] = createSurface(values, textures) }
            for (line in text.lines().map { it.trim() }.filter { it.isNotEmpty() && it[0] != '#' }) {
                val key = line.substringBefore(' ').substringBefore('\t')
                if (key == "newmtl") {
                    finish()
                    name = line.removePrefix(key).trim()
                    values = HashMap()
                } else {
                    values[key.lowercase()] = line.removePrefix(key).trim()
                }
            }
            finish()
        }
        return materials
    }

    private fun createSurface(values: Map<String, String>, textures: ModelTextures): Surface {
        fun numbers(key: String) = values[key]?.split(' ', '\t')?.mapNotNull { it.toFloatOrNull() }.orEmpty()
        fun color(key: String) = numbers(key).let { if (it.size >= 3) Color(it[0], it[1], it[2], 1f) else null }
        fun texture(key: String) = values[key]?.let { value ->
            val name = textureName(value)
            textures.get(name) { file.find(name).readBytes() }
        }

        val texture = texture("map_kd")
        val color = color("kd") ?: Color(Color.WHITE)
        if (texture != null && color.r + color.g + color.b == 0f) {
            color.set(Color.WHITE)
        }
        color.a = numbers("d").firstOrNull() ?: numbers("tr").firstOrNull()?.let { 1f - it } ?: 1f
        return Surface(
            color,
            numbers("pr").firstOrNull() ?: numbers("ns").firstOrNull()?.let(Surface::roughnessOf) ?: Surface.DEFAULT_ROUGHNESS,
            numbers("pm").firstOrNull() ?: 0f, color("ke")?.takeIf { it.r + it.g + it.b > 0f },
            texture?.texture, texture?.isTransparent == true, texture("map_ke")?.texture
        )
    }

    /** There can be options such as "-s 1 1 1" in front of the name, which can have spaces. */
    private fun textureName(value: String): String {
        val words = value.split(' ')
        var index = 0
        while (index < words.size && words[index].startsWith("-")) {
            index++
            while (index < words.size - 1 && (words[index].toFloatOrNull() != null || words[index] in SWITCHES)) {
                index++
            }
        }
        return words.drop(index).joinToString(" ")
    }

    private companion object {
        const val BUFFER = 65536
        val SWITCHES = setOf("on", "off")
    }
}

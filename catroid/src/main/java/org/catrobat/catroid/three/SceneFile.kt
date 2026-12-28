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
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.JsonReader
import com.badlogic.gdx.utils.JsonValue
import com.badlogic.gdx.utils.JsonWriter
import com.badlogic.gdx.utils.SerializationException
import org.catrobat.catroid.three.model.Shape
import java.io.File
import java.io.StringWriter

/** What an object looks like: one of the simple shapes or the project file with the ID [file]. */
data class Appearance(val shape: Shape?, val file: String?) {
    constructor(shape: Shape) : this(shape, null)
    constructor(file: String) : this(null, file)
}

enum class Behavior(val key: String) {
    /** Others go through it. */
    NONE("none"),

    /** Others stand on it and are stopped by it. */
    SOLID("solid"),

    /** It falls, and solid objects stop it. */
    FALLING("falling");

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key } ?: NONE
    }
}

/** An object the way it was placed in the editor. */
data class Placement(
    val id: String,
    val appearance: Appearance,
    val position: Vector3 = Vector3(),
    /** The turns around the axes in degrees. */
    val rotation: Vector3 = Vector3(),
    /** In percent. */
    val size: Float = 100f,
    val color: Color = Color(Color.WHITE),
    val behavior: Behavior = Behavior.NONE,
    val animation: String = ""
)

/** Everything that was placed in a scene, and where the camera is at the start. */
data class SceneContent(
    val objects: List<Placement> = emptyList(),
    val camera: Vector3 = Vector3(DEFAULT_CAMERA),
    val target: Vector3 = Vector3(DEFAULT_TARGET),
    /** Without a sky one sees the background of the scene. */
    val sky: Color? = null
) {
    companion object {
        val DEFAULT_CAMERA = Vector3(0f, 3f, 8f)
        val DEFAULT_TARGET = Vector3(0f, 1f, 0f)
    }
}

/** The file of a scene of a project with its 3D objects. */
class SceneFile(directory: File) {
    private val file = File(directory, NAME)

    fun exists() = file.exists()

    fun load(): SceneContent {
        if (!file.exists()) {
            return SceneContent()
        }
        return try {
            JsonReader().parse(file.readText())?.let(::read) ?: SceneContent()
        } catch (exception: SerializationException) {
            SceneContent()
        } catch (exception: IllegalArgumentException) {
            SceneContent()
        } catch (exception: IllegalStateException) {
            SceneContent()
        }
    }

    fun save(content: SceneContent) {
        val text = write(content)
        val temporary = File(file.path + ".tmp")
        temporary.writeText(text)
        if (!temporary.renameTo(file)) {
            file.writeText(text)
            temporary.delete()
        }
    }

    private fun read(json: JsonValue) = SceneContent(
        json.get("objects")?.mapNotNull(::readObject).orEmpty(),
        json.vector("camera", SceneContent.DEFAULT_CAMERA), json.vector("target", SceneContent.DEFAULT_TARGET),
        json.color("sky")
    )

    private fun readObject(json: JsonValue): Placement? {
        val id = json.getString("id", null) ?: return null
        val appearance = Shape.of(json.getString("shape", null))?.let { Appearance(it) }
            ?: json.getString("file", null)?.let { Appearance(it) } ?: return null
        return Placement(
            id, appearance, json.vector("position", Vector3.Zero), json.vector("rotation", Vector3.Zero),
            json.getFloat("size", 100f), json.color("color") ?: Color(Color.WHITE),
            Behavior.of(json.getString("behavior", null)), json.getString("animation", "")
        )
    }

    private fun JsonValue.vector(name: String, default: Vector3): Vector3 =
        get(name)?.asFloatArray()?.takeIf { it.size == 3 }?.let { Vector3(it) } ?: Vector3(default)

    private fun JsonValue.color(name: String): Color? = getString(name, null)?.let { Color.valueOf(it) }

    private fun write(content: SceneContent): String {
        val text = StringWriter()
        val writer = JsonWriter(text)
        writer.setOutputType(JsonWriter.OutputType.json)
        writer.`object`()
        writer.vector("camera", content.camera)
        writer.vector("target", content.target)
        content.sky?.let { writer.set("sky", it.toString()) }
        writer.array("objects")
        for (item in content.objects) {
            writer.`object`()
            writer.set("id", item.id)
            item.appearance.shape?.let { writer.set("shape", it.key) } ?: writer.set("file", item.appearance.file)
            writer.vector("position", item.position)
            writer.vector("rotation", item.rotation)
            writer.set("size", item.size)
            writer.set("color", item.color.toString())
            writer.set("behavior", item.behavior.key)
            writer.set("animation", item.animation)
            writer.pop()
        }
        writer.close()
        return text.toString()
    }

    private fun JsonWriter.vector(name: String, vector: Vector3) {
        array(name).value(vector.x).value(vector.y).value(vector.z).pop()
    }

    companion object {
        const val NAME = "world3d.json"
    }
}

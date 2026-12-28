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

import com.badlogic.gdx.files.FileHandle
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipException
import java.util.zip.ZipFile

/** Why a 3D model cannot be shown. The names of the files that are missing are in [detail]. */
class ModelException(val problem: Problem, val detail: String, cause: Throwable? = null) : IOException(detail, cause) {
    enum class Problem { MISSING, MISSING_PART, UNREADABLE }
}

/** A model can have more files, such as textures. It names them the way they were named when it was made. */
fun interface ModelFiles {
    /** Returns null if there is no file with the name [name]. */
    fun read(name: String): ByteArray?
}

/** The file formats of models. */
object ModelFormats {
    private const val ZIP = "zip"
    private val MODELS = listOf("glb", "gltf", "fbx", "obj")
    private val IMAGES = setOf("png", "jpg", "jpeg", "bmp")

    fun extensionOf(name: String) = name.substringAfterLast('.', "").lowercase()

    /** The last part of a path of any operating system. */
    fun nameOf(path: String) = path.replace('\\', '/').substringAfterLast('/')

    fun isImage(name: String) = extensionOf(name) in IMAGES

    fun isModelName(name: String) = extensionOf(name) in MODELS

    /** An archive is a model too if there is one in it, because models are often shared like that. */
    fun isModel(name: String, file: File): Boolean = when (extensionOf(name)) {
        in MODELS -> true
        ZIP -> try {
            ZipFile(file).use { findModel(it) != null }
        } catch (exception: IOException) {
            false
        }
        else -> false
    }

    internal fun findModel(archive: ZipFile): String? = archive.entries().asSequence()
        .filter { !it.isDirectory && !it.name.contains("__MACOSX") && extensionOf(it.name) in MODELS }
        .minWithOrNull(compareBy({ MODELS.indexOf(extensionOf(it.name)) }, { -it.size }))?.name

    /** The model in [file], whose other files are in [siblings] or in the same archive. */
    fun open(name: String, file: File, siblings: ModelFiles): ModelFile {
        if (extensionOf(name) != ZIP) {
            return ModelFile(name, siblings) { file.readBytes() }
        }
        try {
            val model = ZipFile(file).use(::findModel) ?: throw ModelException(ModelException.Problem.UNREADABLE, name)
            val files = ModelFiles { wanted -> readFromArchive(file, wanted) ?: siblings.read(wanted) }
            return ModelFile(nameOf(model), files) {
                ZipFile(file).use { archive -> archive.getInputStream(archive.getEntry(model)).use(InputStream::readBytes) }
            }
        } catch (exception: ZipException) {
            throw ModelException(ModelException.Problem.UNREADABLE, name, exception)
        }
    }

    private fun readFromArchive(file: File, name: String): ByteArray? = ZipFile(file).use { archive ->
        archive.entries().asSequence().firstOrNull { !it.isDirectory && nameOf(it.name).equals(name, ignoreCase = true) }
            ?.let { entry -> archive.getInputStream(entry).use(InputStream::readBytes) }
    }
}

/** A file of a model for the classes of libGDX, no matter where its content comes from. */
class ModelFile(name: String, private val files: ModelFiles, private val content: () -> ByteArray) : FileHandle(name) {
    /** Images that the model names and that are not there. The model is shown without them. */
    val missingImages = LinkedHashSet<String>()

    private val bytes by lazy(content)

    override fun read(): InputStream = ByteArrayInputStream(bytes)
    override fun readBytes(): ByteArray = bytes
    override fun length() = bytes.size.toLong()
    override fun exists() = true
    override fun parent(): FileHandle = Folder()
    override fun sibling(name: String): FileHandle = find(name)

    fun find(path: String): ModelFile {
        val name = ModelFormats.nameOf(path)
        val found = files.read(name)
        return when {
            found != null -> ModelFile(name, files) { found }
            ModelFormats.isImage(name) -> {
                missingImages.add(name)
                ModelFile(name, files) { WHITE_PIXEL }
            }
            else -> throw ModelException(ModelException.Problem.MISSING_PART, name)
        }
    }

    private inner class Folder : FileHandle(".") {
        override fun child(name: String): FileHandle = find(name)
    }

    private companion object {
        /** A PNG file with one white pixel. */
        val WHITE_PIXEL = (
            "89504e470d0a1a0a0000000d4948445200000001000000010802000000907753de" +
                "0000000c4944415478da63f8ffff3f0005fe02fe0def46b80000000049454e44ae426082"
            ).chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    }
}

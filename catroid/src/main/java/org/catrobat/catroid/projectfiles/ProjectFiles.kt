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

package org.catrobat.catroid.projectfiles

import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.google.gson.reflect.TypeToken
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.common.Constants
import org.catrobat.catroid.three.model.ModelFormats
import java.io.File
import java.io.IOException
import java.io.InputStream

/** A file of a project that blocks find by its [id]. */
data class ProjectFile(val id: String, val name: String, val file: File) {
    val isVideo: Boolean
        get() = file.extension.lowercase() in VIDEO_EXTENSIONS

    val isModel: Boolean
        get() = ModelFormats.isModel(file.name, file)

    private companion object {
        val VIDEO_EXTENSIONS = setOf("mp4", "m4v", "webm", "mkv", "3gp", "3g2", "mov", "ts")
    }
}

/**
 * The files that the user added to a project, such as videos. They are in a folder of the project,
 * together with an index that gives each file its ID, so they are copied, exported and imported
 * with the project.
 */
class ProjectFiles(projectDirectory: File) {
    private class Entry(val id: String?, val name: String?, val file: String?)

    private val directory = File(projectDirectory, DIRECTORY_NAME)
    private val index = File(directory, INDEX_NAME)

    /** The files whose content is there, in the order in which they were added. */
    fun list(): List<ProjectFile> = synchronized(LOCK) { read() }

    /** Returns the file with the ID [id]. Upper and lower case only matter if two IDs differ in it. */
    fun find(id: String): ProjectFile? {
        val files = list()
        return files.firstOrNull { it.id == id } ?: files.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }

    /** Returns an unused ID that is similar to the file name [name]. */
    fun suggestId(name: String): String {
        val base = name.substringBeforeLast('.').trim().ifEmpty { DEFAULT_ID }
        return unusedId(base)
    }

    private fun unusedId(base: String): String {
        val ids = list().map { it.id.lowercase() }
        return (sequenceOf(base) + generateSequence(2) { it + 1 }.map { "$base $it" })
            .first { it.lowercase() !in ids }
    }

    /** Adds a file with the content of [content], or replaces the content of the file with this ID. */
    @Throws(IOException::class)
    fun put(id: String, name: String, content: InputStream): ProjectFile {
        directory.mkdirs()
        File(directory, Constants.NO_MEDIA_FILE).createNewFile()
        val file = newFile(name)
        try {
            content.use { input -> file.outputStream().use { output -> input.copyTo(output) } }
            return synchronized(LOCK) {
                val added = ProjectFile(id, name, file)
                val files = read()
                val old = files.firstOrNull { it.id == id }
                write(if (old == null) files + added else files.map { if (it === old) added else it })
                old?.file?.delete()
                added
            }
        } catch (exception: IOException) {
            file.delete()
            throw exception
        }
    }

    @Throws(IOException::class)
    fun changeId(oldId: String, newId: String) = synchronized(LOCK) {
        write(read().map { if (it.id == oldId) it.copy(id = newId) else it })
    }

    @Throws(IOException::class)
    fun remove(id: String) = synchronized(LOCK) {
        val (removed, kept) = read().partition { it.id == id }
        write(kept)
        removed.forEach { it.file.delete() }
    }

    /** Copies the files of [other] whose IDs are not used here yet, for an object from that project. */
    @Throws(IOException::class)
    fun addMissingFrom(other: ProjectFiles) {
        val ids = list().map { it.id }
        other.list().filter { it.id !in ids }.forEach { put(it.id, it.name, it.file.inputStream()) }
    }

    private fun newFile(name: String): File = synchronized(LOCK) {
        val extension = name.substringAfterLast('.', "").filter { it.isLetterOrDigit() }.lowercase()
        val suffix = if (extension.isEmpty()) "" else ".$extension"
        generateSequence(1) { it + 1 }.map { File(directory, "file$it$suffix") }.first { it.createNewFile() }
    }

    private fun read(): List<ProjectFile> {
        val entries: List<Entry?> = try {
            if (!index.isFile) return emptyList()
            Gson().fromJson(index.readText(), object : TypeToken<List<Entry?>>() {}.type) ?: emptyList()
        } catch (exception: IOException) {
            Log.e(TAG, "Cannot read the project files", exception)
            emptyList()
        } catch (exception: JsonParseException) {
            Log.e(TAG, "The index of the project files is damaged", exception)
            emptyList()
        }
        return entries.mapNotNull(::toProjectFile)
    }

    /** The project may come from somebody else, so its index must not lead out of the folder. */
    private fun toProjectFile(entry: Entry?): ProjectFile? {
        val id = entry?.id ?: return null
        val fileName = entry.file?.takeIf { it == File(it).name } ?: return null
        val file = File(directory, fileName).takeIf { it.isFile } ?: return null
        return ProjectFile(id, entry.name ?: fileName, file)
    }

    private fun write(files: List<ProjectFile>) {
        val temporary = File(directory, "$INDEX_NAME.tmp")
        temporary.writeText(Gson().toJson(files.map { Entry(it.id, it.name, it.file.name) }))
        if (!temporary.renameTo(index)) {
            temporary.delete()
            throw IOException("Cannot save the index of the project files")
        }
    }

    companion object {
        const val DIRECTORY_NAME = "files"
        private const val INDEX_NAME = "index.json"
        private const val DEFAULT_ID = "file"
        private val TAG = ProjectFiles::class.java.simpleName
        private val LOCK = Any()

        /** The files of the open project, or `null` if none is open. */
        @JvmStatic
        fun ofCurrentProject(): ProjectFiles? =
            ProjectManager.getInstance()?.currentProject?.directory?.let(::ProjectFiles)
    }
}

/** The ID of new video blocks as long as the project has no video. */
const val DEFAULT_VIDEO_ID = "video"

/** The ID that video blocks from the block menu start with: the first video of the open project. */
fun defaultVideoId(): String =
    ProjectFiles.ofCurrentProject()?.list()?.firstOrNull { it.isVideo }?.id ?: DEFAULT_VIDEO_ID

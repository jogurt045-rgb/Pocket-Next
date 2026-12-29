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
package org.catrobat.catroid.stage.three

import android.util.Log
import com.badlogic.gdx.utils.Disposable
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.projectfiles.ProjectFile
import org.catrobat.catroid.projectfiles.ProjectFiles
import org.catrobat.catroid.three.Appearance
import org.catrobat.catroid.three.ModelSource
import org.catrobat.catroid.three.Renderer3D
import org.catrobat.catroid.three.SceneFile
import org.catrobat.catroid.three.model.LoadedModel
import org.catrobat.catroid.three.model.ModelException
import org.catrobat.catroid.three.model.ModelFile
import org.catrobat.catroid.three.model.ModelFiles
import org.catrobat.catroid.three.model.ModelFormats
import org.catrobat.catroid.three.model.Models

/** Why a 3D object does not look like it should. */
fun interface ModelProblems {
    fun report(id: String, problem: ModelException.Problem?, detail: String)
}

/** Loads each model of the project files once. A problem with a file is reported once too. */
class ModelLibrary(private val files: ProjectFiles?, private val problems: ModelProblems) : ModelSource, Disposable {
    private val models = HashMap<Appearance, LoadedModel?>()

    override fun get(appearance: Appearance): LoadedModel? = models.getOrPut(appearance) {
        appearance.shape?.let(Models::create) ?: appearance.file?.let(::load)
    }

    /** Files that could not be loaded are tried again, because the project files can be different now. */
    fun retry() {
        models.values.removeAll { it == null }
    }

    private fun load(id: String): LoadedModel? {
        val file = files?.find(id)
        if (file == null) {
            problems.report(id, ModelException.Problem.MISSING, id)
            return null
        }
        return try {
            val model = Models.load(open(files, file), Renderer3D.maxBones())
            if (model.missingImages.isNotEmpty()) {
                problems.report(id, null, model.missingImages.joinToString(", "))
            }
            model
        } catch (exception: ModelException) {
            Log.e(TAG, "Cannot load the 3D file $id", exception)
            problems.report(id, exception.problem, exception.detail)
            null
        } catch (exception: java.io.IOException) {
            Log.e(TAG, "Cannot read the 3D file $id", exception)
            problems.report(id, ModelException.Problem.UNREADABLE, file.name)
            null
        }
    }

    override fun dispose() {
        models.values.forEach { it?.dispose() }
        models.clear()
    }

    companion object {
        private val TAG: String = ModelLibrary::class.java.simpleName

        /** Opens the model in [file], which can need other project files. */
        fun open(files: ProjectFiles, file: ProjectFile): ModelFile = ModelFormats.open(nameOf(file), file.file, siblings(files))

        /** The name can lack the extension that the stored file has. */
        private fun nameOf(file: ProjectFile) =
            if (ModelFormats.extensionOf(file.name) == file.file.extension) file.name else file.file.name

        private fun siblings(files: ProjectFiles) = ModelFiles { name ->
            files.list().firstOrNull { it.name.equals(name, ignoreCase = true) }?.file?.readBytes()
        }
    }
}

/** The IDs of new bricks as long as the project has nothing for them. */
const val DEFAULT_OBJECT_3D_ID = "object"
const val DEFAULT_FILE_3D_ID = "model"

/** The first 3D object that was placed in the open scene. */
fun defaultObject3DId(): String {
    val directory = ProjectManager.getInstance()?.currentlyEditedScene?.directory ?: return DEFAULT_OBJECT_3D_ID
    val objects = SceneFile(directory).load().objects
    return (objects.firstOrNull { it.appearance.shape == null } ?: objects.firstOrNull())?.id ?: DEFAULT_OBJECT_3D_ID
}

/** The first 3D file of the open project. */
fun defaultFile3DId(): String =
    ProjectFiles.ofCurrentProject()?.list()?.firstOrNull { it.isModel }?.id ?: DEFAULT_FILE_3D_ID

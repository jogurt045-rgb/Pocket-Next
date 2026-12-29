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
package org.catrobat.catroid.ui.world

import android.util.Log
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.catrobat.catroid.R
import org.catrobat.catroid.content.Scene
import org.catrobat.catroid.content.bricks.appearancesOf
import org.catrobat.catroid.projectfiles.ProjectFile
import org.catrobat.catroid.projectfiles.ProjectFiles
import org.catrobat.catroid.stage.three.ModelLibrary
import org.catrobat.catroid.stage.three.messageOf
import org.catrobat.catroid.three.findAnimation
import org.catrobat.catroid.three.model.ModelException
import org.catrobat.catroid.three.model.Models
import org.catrobat.catroid.utils.ToastUtil
import java.io.IOException

/** The animations that were found, and what is wrong with the files that could not be read. */
class FoundAnimations(val names: List<String>, val problem: ModelException? = null)

/** What was read is remembered, because big models take a moment. */
private val known = HashMap<Triple<String, Long, Long>, List<String>>()

@Throws(IOException::class)
private fun animationsIn(files: ProjectFiles, file: ProjectFile): List<String> {
    val key = Triple(file.file.path, file.file.lastModified(), file.file.length())
    synchronized(known) { known[key] }?.let { return it }
    return Models.animationNames(ModelLibrary.open(files, file)).also { synchronized(known) { known[key] = it } }
}

/**
 * The animations of the object with the ID [id]. If nobody knows yet what the object looks like, because a
 * formula decides it, these are the animations of all models of the project.
 */
fun animationsOf(scene: Scene, id: String, files: ProjectFiles? = ProjectFiles.ofCurrentProject()): FoundAnimations {
    files ?: return FoundAnimations(emptyList())
    val appearances = appearancesOf(scene, id)
    val names = LinkedHashSet<String>()
    var problem: ModelException? = null
    fun read(name: String, file: ProjectFile?) = try {
        names.addAll(animationsIn(files, file ?: throw ModelException(ModelException.Problem.MISSING, name)))
    } catch (exception: ModelException) {
        problem = exception
    } catch (exception: IOException) {
        problem = ModelException(ModelException.Problem.UNREADABLE, name, exception)
    }
    if (appearances.isEmpty()) {
        files.list().filter { it.isModel }.forEach { read(it.name, it) }
    } else {
        appearances.mapNotNull { it.file }.forEach { read(it, files.find(it)) }
    }
    return FoundAnimations(names.toList(), problem)
}

/** A list from which the user chooses an animation. The one that is [current] now is marked. */
class AnimationPicker(private val fragment: Fragment, private val current: String) {
    private val context = fragment.requireContext()

    fun show(find: () -> FoundAnimations, onEditFormula: () -> Unit, onPicked: (String) -> Unit) {
        if (running?.isActive == true) {
            return
        }
        running = fragment.viewLifecycleOwner.lifecycleScope.launch {
            var progress: AlertDialog? = null
            val waiting = launch {
                delay(PATIENCE)
                progress = MaterialAlertDialogBuilder(context).setTitle(R.string.three_animation)
                    .setView(R.layout.dialog_progress_3d).setCancelable(false).show()
            }
            try {
                val found = withContext(Dispatchers.IO) { find() }
                waiting.cancel()
                choose(found, onEditFormula, onPicked)
            } finally {
                progress?.dismiss()
            }
        }
    }

    private fun choose(found: FoundAnimations, onEditFormula: () -> Unit, onPicked: (String) -> Unit) {
        found.problem?.let {
            Log.e(AnimationPicker::class.java.simpleName, "Cannot read the animations", it)
            ToastUtil.showError(context, messageOf(context, it.problem, it.detail))
        }
        val names = found.names
        val dialog = MaterialAlertDialogBuilder(context).setTitle(R.string.three_animation)
            .setPositiveButton(R.string.brick_context_dialog_formula_edit_brick) { _, _ -> onEditFormula() }
            .setNegativeButton(R.string.cancel, null)
        if (names.isEmpty()) {
            dialog.setMessage(R.string.three_no_animation)
        } else {
            dialog.setSingleChoiceItems(names.toTypedArray(), names.indexOf(findAnimation(names, current))) { shown, index ->
                shown.dismiss()
                onPicked(names[index])
            }
        }
        dialog.show()
    }

    private companion object {
        /** Nothing flickers if the list is there sooner than this many milliseconds. */
        const val PATIENCE = 300L
        var running: Job? = null
    }
}

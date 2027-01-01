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

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration
import com.badlogic.gdx.backends.android.AndroidFragmentApplication
import com.badlogic.gdx.graphics.Color
import org.catrobat.catroid.projectfiles.ProjectFiles
import org.catrobat.catroid.stage.three.DepthBuffer
import org.catrobat.catroid.stage.three.ModelLibrary
import org.catrobat.catroid.stage.three.ModelProblems
import org.catrobat.catroid.three.Placement
import org.catrobat.catroid.three.SceneContent
import org.catrobat.catroid.three.editor.Editor3D
import org.catrobat.catroid.three.editor.EditorLook
import org.catrobat.catroid.three.editor.EditorState

/** The part of the 3D editor that is drawn by the graphics chip. */
class WorldEditorFragment : AndroidFragmentApplication() {
    /** The activity that shows the editor. Problems and changes are reported on the thread that draws. */
    interface Host : Callbacks {
        val startContent: SceneContent
        val editorBackground: Color

        /** The only object that can be moved, if not everything can be edited. */
        val pinned: Placement? get() = null
        fun onEditorChanged(state: EditorState, content: SceneContent)
        fun onEditorLook(look: EditorLook) = Unit
        fun onProblem(problem: org.catrobat.catroid.three.model.ModelException.Problem?, detail: String)
    }

    private var editor: Editor3D? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val configuration = AndroidApplicationConfiguration().apply {
            r = CHANNEL_BITS
            g = CHANNEL_BITS
            b = CHANNEL_BITS
            a = CHANNEL_BITS
            depth = DepthBuffer.bits
            useAccelerometer = false
            useCompass = false
            disableAudio = true
        }
        return initializeForView(Listener(requireActivity() as Host), configuration)
    }

    /** Changes the scene on the thread that draws. */
    fun edit(action: (Editor3D) -> Unit) = postRunnable { editor?.let(action) }

    private inner class Listener(private val host: Host) : ApplicationAdapter() {
        private var library: ModelLibrary? = null

        override fun create() {
            val problems = ModelProblems { _, problem, detail -> host.onProblem(problem, detail) }
            val models = ModelLibrary(ProjectFiles.ofCurrentProject(), problems).also { library = it }
            editor = Editor3D(models, host.startContent, host.editorBackground, host::onEditorLook) { state ->
                editor?.let { host.onEditorChanged(state, it.content()) }
            }.also {
                Gdx.input.inputProcessor = it
                host.pinned?.let(it::pin) ?: it.select(null)
            }
        }

        override fun resize(width: Int, height: Int) {
            editor?.resize(width, height)
        }

        /** The project files can have been changed in the meantime. */
        override fun resume() {
            library?.retry()
            editor?.showHidden()
        }

        override fun render() {
            editor?.render(Gdx.graphics.deltaTime)
        }

        override fun dispose() {
            editor?.dispose()
            editor = null
            library?.dispose()
        }
    }

    private companion object {
        const val CHANNEL_BITS = 8
    }
}

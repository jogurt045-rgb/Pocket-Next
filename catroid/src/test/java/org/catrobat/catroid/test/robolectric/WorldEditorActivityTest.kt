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
package org.catrobat.catroid.test.robolectric

import android.os.Looper
import android.view.View
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import com.badlogic.gdx.graphics.Color
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.R
import org.catrobat.catroid.content.Project
import org.catrobat.catroid.three.Appearance
import org.catrobat.catroid.three.Placement
import org.catrobat.catroid.three.SceneContent
import org.catrobat.catroid.three.SceneFile
import org.catrobat.catroid.three.editor.EditorState
import org.catrobat.catroid.three.model.Shape
import org.catrobat.catroid.ui.world.Object3DDialog
import org.catrobat.catroid.ui.world.WorldEditorActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.koin.java.KoinJavaComponent
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

/** The editor without the part that needs a graphics chip. */
class WorldEditorActivityWithoutGraphics : WorldEditorActivity() {
    override fun showEditor() = Unit
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WorldEditorActivityTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val projectManager: ProjectManager = KoinJavaComponent.get(ProjectManager::class.java)
    private lateinit var controller: ActivityController<WorldEditorActivityWithoutGraphics>
    private val activity get() = controller.get()
    private val cube = Placement("cube", Appearance(Shape.CUBE))

    @Before
    fun setUp() {
        controller = Robolectric.buildActivity(WorldEditorActivityWithoutGraphics::class.java)
        val project = Project(activity, "test").apply { directory = folder.root }
        projectManager.currentProject = project
        projectManager.currentlyEditedScene = project.defaultScene
        project.defaultScene.directory.mkdirs()
        controller.setup()
    }

    @After
    fun tearDown() {
        projectManager.currentProject = null
    }

    private fun report(state: EditorState, content: SceneContent) {
        activity.onEditorChanged(state, content)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private val file get() = SceneFile(projectManager.currentlyEditedScene.directory)

    @Test
    fun `opening the editor alone changes nothing`() {
        report(EditorState(), SceneContent())
        controller.pause()
        assertFalse(file.exists())
    }

    @Test
    fun `changes are saved when the editor is left`() {
        report(EditorState(), SceneContent())
        val content = SceneContent(listOf(cube), sky = Color(1f, 0f, 0f, 1f))
        report(EditorState(listOf("cube"), cube), content)
        controller.pause()
        assertEquals(content, file.load())
    }

    @Test
    fun `buttons for an object need a selection`() {
        val buttons = listOf(R.id.delete_object, R.id.duplicate_object, R.id.drop_object, R.id.edit_object)
        buttons.forEach { assertFalse(activity.findViewById<View>(it).isEnabled) }
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.world_hint).visibility)
        report(EditorState(listOf("cube"), cube), SceneContent(listOf(cube)))
        buttons.forEach { assertTrue(activity.findViewById<View>(it).isEnabled) }
        assertEquals(View.GONE, activity.findViewById<View>(R.id.world_hint).visibility)
    }

    @Test
    fun `exact values are entered and used IDs are refused`() {
        var saved: Placement? = null
        val dialog = Object3DDialog(activity, cube, emptyList(), listOf("other")) { saved = it }.show()
        shadowOf(Looper.getMainLooper()).idle()
        val id = dialog.findViewById<EditText>(R.id.object_id)!!
        id.setText("other")
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        assertNotNull(id.error)
        assertTrue(dialog.isShowing)

        id.setText("tower")
        dialog.findViewById<EditText>(R.id.position_y)!!.setText("1,5")
        dialog.findViewById<EditText>(R.id.object_size)!!.setText("")
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(dialog.isShowing)
        assertEquals("tower", saved?.id)
        assertEquals(1.5f, saved!!.position.y, 0f)
        assertEquals(cube.size, saved!!.size, 0f)
    }
}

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

package org.catrobat.catroid.test.projectfiles

import android.app.Activity
import android.app.Dialog
import android.content.DialogInterface.BUTTON_POSITIVE
import android.content.Intent
import android.net.Uri
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider
import com.google.android.material.textfield.TextInputLayout
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.R
import org.catrobat.catroid.content.Project
import org.catrobat.catroid.projectfiles.ProjectFiles
import org.catrobat.catroid.projectfiles.defaultVideoId
import org.catrobat.catroid.ui.ProjectFilesActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
import org.robolectric.annotation.Config
import org.robolectric.fakes.RoboMenuItem
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowPopupMenu

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProjectFilesActivityTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val managers = listOfNotNull(
        ProjectManager.getInstance(), KoinJavaComponent.get(ProjectManager::class.java)
    ).distinct()
    private lateinit var files: ProjectFiles
    private lateinit var activity: ProjectFilesActivity

    @Before
    fun setUp() {
        val project = Project(ApplicationProvider.getApplicationContext(), "game")
        project.directory = folder.root
        managers.forEach { it.currentProject = project }
        files = ProjectFiles(folder.root)
    }

    @After
    fun tearDown() = managers.forEach { it.currentProject = null }

    private fun open() {
        activity = Robolectric.buildActivity(ProjectFilesActivity::class.java).setup().get()
        idle()
    }

    @Test
    fun `picked file gets the ID that the user enters`() {
        open()
        assertEquals(View.VISIBLE, view(R.id.project_files_hint).visibility)

        pick(view(R.id.add_file)::performClick)
        val input = latestDialog().findViewById<TextInputLayout>(R.id.input)!!.editText!!
        assertEquals("film", input.text.toString())
        input.setText("intro")
        latestDialog().confirm()
        waitFor { files.find("intro") != null && shownIds() == listOf("intro") }

        assertEquals("content", files.find("intro")?.file?.readText())
        assertEquals(View.GONE, view(R.id.project_files_hint).visibility)
        assertEquals("intro", defaultVideoId())
    }

    @Test
    fun `ID must be unique and not empty`() {
        files.put("intro", "a.mp4", "a".byteInputStream())
        open()
        pick(view(R.id.add_file)::performClick)
        val dialog = latestDialog()
        val input = dialog.findViewById<TextInputLayout>(R.id.input)!!.editText!!
        for ((text, isAllowed) in listOf("INTRO" to false, " " to false, "outro" to true)) {
            input.setText(text)
            assertEquals(text, isAllowed, dialog.getButton(BUTTON_POSITIVE).isEnabled)
        }
    }

    @Test
    fun `menu changes, replaces and deletes`() {
        files.put("intro", "a.mp4", "a".byteInputStream())
        open()

        choose(R.id.project_file_change_id)
        latestDialog().findViewById<TextInputLayout>(R.id.input)!!.editText!!.setText("outro")
        latestDialog().confirm()
        assertEquals(listOf("outro"), shownIds())

        pick { choose(R.id.project_file_replace) }
        waitFor { files.find("outro")?.name == "film.mp4" }

        choose(R.id.project_file_delete)
        latestDialog().confirm()
        assertNull(files.find("outro"))
        assertTrue(shownIds().isEmpty())
    }

    @Test
    fun `closes without a project`() {
        managers.forEach { it.currentProject = null }
        assertTrue(Robolectric.buildActivity(ProjectFilesActivity::class.java).create().get().isFinishing)
    }

    @Test
    fun `cancelled picker changes nothing`() {
        open()
        view(R.id.add_file).performClick()
        val request = shadowOf(activity).nextStartedActivityForResult
        shadowOf(activity).receiveResult(request.intent, Activity.RESULT_CANCELED, null)
        idle()
        assertFalse(ShadowDialog.getLatestDialog()?.isShowing ?: false)
    }

    private fun pick(start: () -> Unit) {
        val uri = Uri.parse("content://videos/film.mp4")
        shadowOf(activity.contentResolver).registerInputStream(uri, "content".byteInputStream())
        start()
        val request = shadowOf(activity).nextStartedActivityForResult
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, request.intent.action)
        shadowOf(activity).receiveResult(request.intent, Activity.RESULT_OK, Intent().setData(uri))
        idle()
    }

    private fun choose(item: Int) {
        list().measure(0, 0)
        list().layout(0, 0, 500, 1000)
        list().getChildAt(0).performClick()
        shadowOf(ShadowPopupMenu.getLatestPopupMenu()).onMenuItemClickListener.onMenuItemClick(RoboMenuItem(item))
        idle()
    }

    private fun list(): RecyclerView = activity.findViewById(R.id.recycler_view)

    private fun shownIds(): List<String> {
        list().measure(0, 0)
        list().layout(0, 0, 500, 1000)
        return (0 until list().childCount).map {
            list().getChildAt(it).findViewById<TextView>(R.id.title_view).text.toString()
        }
    }

    private fun view(id: Int): View = activity.findViewById(id)

    private fun latestDialog(): AlertDialog = ShadowDialog.getLatestDialog() as AlertDialog

    private fun Dialog.confirm() {
        (this as AlertDialog).getButton(BUTTON_POSITIVE).performClick()
        idle()
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun waitFor(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + TIMEOUT
        while (!condition()) {
            assertTrue("Timeout", System.currentTimeMillis() < end)
            Thread.sleep(10)
            idle()
        }
    }

    private companion object {
        const val TIMEOUT = 5000L
    }
}

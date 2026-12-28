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
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButtonToggleGroup
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.R
import org.catrobat.catroid.common.Constants
import org.catrobat.catroid.content.Project
import org.catrobat.catroid.io.XstreamSerializer
import org.catrobat.catroid.ui.ProjectActivity
import org.catrobat.catroid.ui.fragment.ProjectOptionsFragment
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProjectOrientationTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val projectManager: ProjectManager = KoinJavaComponent.get(ProjectManager::class.java)
    private lateinit var activity: AppCompatActivity
    private lateinit var project: Project

    @Before
    fun setUp() {
        val controller = Robolectric.buildActivity(ProjectActivity::class.java)
        activity = controller.get()
        project = Project(activity, "test").apply {
            directory = folder.root
            xmlHeader.virtualScreenWidth = WIDTH
            xmlHeader.virtualScreenHeight = HEIGHT
        }
        projectManager.currentProject = project
        projectManager.currentlyEditedScene = project.defaultScene
        controller.setup()
    }

    @After
    fun tearDown() {
        projectManager.currentProject = null
    }

    private fun showOptions(): MaterialButtonToggleGroup {
        activity.supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, ProjectOptionsFragment()).commitNow()
        shadowOf(Looper.getMainLooper()).idle()
        return activity.findViewById(R.id.project_options_orientation)
    }

    private fun assertScreen(width: Int, height: Int, isLandscape: Boolean) {
        val header = project.xmlHeader
        assertEquals(listOf(width, height, isLandscape), listOf(header.virtualScreenWidth, header.virtualScreenHeight, header.islandscapeMode()))
    }

    @Test
    fun `the buttons turn the project and turn it back`() {
        val buttons = showOptions()
        assertEquals(R.id.project_options_portrait, buttons.checkedButtonId)
        assertScreen(WIDTH, HEIGHT, false)
        activity.findViewById<View>(R.id.project_options_landscape).performClick()
        assertScreen(HEIGHT, WIDTH, true)
        activity.findViewById<View>(R.id.project_options_landscape).performClick()
        assertScreen(HEIGHT, WIDTH, true)
        activity.findViewById<View>(R.id.project_options_portrait).performClick()
        assertScreen(WIDTH, HEIGHT, false)
    }

    @Test
    fun `the new orientation is shown and saved`() {
        project.changeOrientation(true)
        assertEquals(R.id.project_options_landscape, showOptions().checkedButtonId)
        assertTrue(XstreamSerializer.getInstance().saveProject(project))
        val saved = File(folder.root, Constants.CODE_XML_FILE_NAME).readText()
        assertTrue(saved, "<landscapeMode>true</landscapeMode>" in saved)
        assertTrue(saved, "<screenWidth>$HEIGHT</screenWidth>" in saved)
    }

    @Test
    fun `projects for a TV cannot be turned`() {
        project.xmlHeader.setIsCastProject(true)
        assertFalse(showOptions().visibility == View.VISIBLE)
    }

    private companion object {
        const val WIDTH = 1080
        const val HEIGHT = 1920
    }
}

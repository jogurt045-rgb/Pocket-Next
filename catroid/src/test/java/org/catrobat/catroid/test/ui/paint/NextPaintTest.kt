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

package org.catrobat.catroid.test.ui.paint

import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.R
import org.catrobat.catroid.content.Project
import org.catrobat.catroid.ui.ImportFromPocketPaintLauncher
import org.catrobat.catroid.ui.ProjectActivity
import org.catrobat.paintroid.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/**
 * The paint editor is a prebuilt library that looks up views, shapes and theme attributes of the
 * app and of the Material library. It crashes when one of them is missing, so open all of it.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [28, 34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NextPaintTest(private val qualifiers: String) {

    private fun openByDraw(): MainActivity {
        RuntimeEnvironment.setQualifiers(qualifiers)
        val projectActivity = Robolectric.buildActivity(ProjectActivity::class.java).get()
        ProjectManager.getInstance().currentProject = Project(projectActivity, "Next Paint")
        ImportFromPocketPaintLauncher(projectActivity).startActivityForResult(1)
        val intent: Intent = shadowOf(projectActivity).nextStartedActivityForResult.intent
        assertEquals(MainActivity::class.java.name, intent.component?.className)
        val activity = Robolectric.buildActivity(MainActivity::class.java, intent).setup().get()
        shadowOf(Looper.getMainLooper()).idle()
        return activity
    }

    private fun MainActivity.tap(id: Int) {
        findViewById<View>(id).performClick()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun testColorItemShowsColorOnItsIcon() {
        val item = openByDraw().findViewById<View>(R.id.action_color_picker)
        assertNotNull(item.findViewById<ImageView>(R.id.icon).colorFilter)
    }

    @Test
    fun testAllToolsOpenTheirOptions() {
        val activity = openByDraw()
        TOOLS.forEach { tool ->
            activity.tap(R.id.action_tools)
            assertEquals(
                View.VISIBLE,
                activity.findViewById<View>(R.id.pocketpaint_main_bottom_bar).visibility
            )
            activity.tap(tool)
            activity.tap(R.id.action_current_tool)
        }
    }

    @Test
    fun testColorPickerOpens() {
        openByDraw().tap(R.id.action_color_picker)
        val dialog = ShadowDialog.getLatestDialog()
        assertTrue(dialog.isShowing)
        assertNotNull(dialog.findViewById<View>(R.id.color_picker_view))
    }

    @Test
    fun testLayersOpen() {
        val activity = openByDraw()
        activity.tap(R.id.action_layers)
        activity.tap(R.id.pocketpaint_layer_side_nav_button_add)
        val layers = activity.findViewById<ViewGroup>(R.id.pocketpaint_layer_side_nav_list)
        assertTrue(layers.childCount > 0)
    }

    companion object {
        private val TOOLS = listOf(
            R.id.pocketpaint_tools_brush,
            R.id.pocketpaint_tools_hand,
            R.id.pocketpaint_tools_eraser,
            R.id.pocketpaint_tools_line,
            R.id.pocketpaint_tools_rectangle,
            R.id.pocketpaint_tools_fill,
            R.id.pocketpaint_tools_spray_can,
            R.id.pocketpaint_tools_cursor,
            R.id.pocketpaint_tools_text,
            R.id.pocketpaint_tools_stamp,
            R.id.pocketpaint_tools_transform,
            R.id.pocketpaint_tools_import,
            R.id.pocketpaint_tools_pipette,
            R.id.pocketpaint_tools_watercolor,
            R.id.pocketpaint_tools_smudge,
            R.id.pocketpaint_tools_clipping
        )

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun data() = listOf(
            arrayOf("w400dp-h860dp-port-notnight"),
            arrayOf("w400dp-h860dp-port-night"),
            arrayOf("w860dp-h400dp-land-notnight")
        )
    }
}

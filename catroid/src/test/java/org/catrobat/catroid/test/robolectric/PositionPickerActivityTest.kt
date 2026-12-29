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

import android.app.Activity
import android.content.Intent
import android.os.Looper
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.R
import org.catrobat.catroid.content.Project
import org.catrobat.catroid.content.Sprite
import org.catrobat.catroid.content.StartScript
import org.catrobat.catroid.content.bricks.Add3DFileBrick
import org.catrobat.catroid.content.bricks.Add3DShapeBrick
import org.catrobat.catroid.content.bricks.ForeverBrick
import org.catrobat.catroid.content.bricks.Place3DCameraBrick
import org.catrobat.catroid.content.bricks.Place3DObjectBrick
import org.catrobat.catroid.content.bricks.Visual3DPlacementBrick
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.three.Appearance
import org.catrobat.catroid.three.Placement
import org.catrobat.catroid.three.SceneContent
import org.catrobat.catroid.three.SceneFile
import org.catrobat.catroid.three.editor.EditorState
import org.catrobat.catroid.three.model.Shape
import org.catrobat.catroid.ui.ProjectActivity
import org.catrobat.catroid.ui.SpriteActivity
import org.catrobat.catroid.ui.world.PositionPickerActivity
import org.junit.After
import org.junit.Assert.assertArrayEquals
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
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

class PositionPickerWithoutGraphics : PositionPickerActivity() {
    override fun showEditor() = Unit
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PositionPickerActivityTest {
    @get:Rule
    val folder = TemporaryFolder()

    /** Other tests can have started Koin again, so that activities and bricks know different managers. */
    private val projectManagers: List<ProjectManager> =
        listOf(KoinJavaComponent.get(ProjectManager::class.java), ProjectManager.getInstance())
    private lateinit var context: AppCompatActivity
    private lateinit var project: Project
    private val script = StartScript()

    @Before
    fun setUp() {
        context = Robolectric.buildActivity(ProjectActivity::class.java).get()
        project = Project(context, "test").apply { directory = folder.root }
        project.defaultScene.directory.mkdirs()
        project.defaultScene.addSprite(Sprite("sprite").apply { addScript(script) })
        projectManagers.forEach {
            it.currentProject = project
            it.currentlyEditedScene = project.defaultScene
            it.currentSprite = project.defaultScene.spriteList.last()
        }
    }

    @After
    fun tearDown() {
        projectManagers.forEach { it.currentProject = null }
    }

    private fun open(brick: Visual3DPlacementBrick): ActivityController<PositionPickerWithoutGraphics> {
        val intent = brick.placementIntent(context, project.defaultScene)
        return Robolectric.buildActivity(PositionPickerWithoutGraphics::class.java, Intent(intent)).setup()
    }

    private fun placeBrick(x: Int = 1) = Place3DObjectBrick(Formula("hero"), Formula(x), Formula(2), Formula(-3))

    @Test
    fun `the chosen position is returned for the brick`() {
        val brick = placeBrick()
        val activity = open(brick).get()
        assertEquals("x: 1   y: 2   z: -3", activity.findViewById<TextView>(R.id.position).text.toString())
        val moved = activity.pinned.copy(position = com.badlogic.gdx.math.Vector3(0.5f, 0f, 4f))
        activity.onEditorChanged(EditorState(listOf("hero"), moved), SceneContent())
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("x: 0.5   y: 0   z: 4", activity.findViewById<TextView>(R.id.position).text.toString())
        shadowOf(activity).clickMenuItem(R.id.confirm)
        assertTrue(activity.isFinishing)
        assertEquals(Activity.RESULT_OK, shadowOf(activity).resultCode)
        val result = shadowOf(activity).resultIntent
        assertEquals(brick.hashCode(), result.getIntExtra(SpriteActivity.EXTRA_BRICK_HASH, 0))
        assertArrayEquals(floatArrayOf(0.5f, 0f, 4f), result.getFloatArrayExtra(PositionPickerActivity.EXTRA_POSITION), 0f)
    }

    @Test
    fun `leaving without a change returns nothing`() {
        val activity = open(placeBrick()).get()
        activity.onBackPressedDispatcher.onBackPressed()
        assertTrue(activity.isFinishing)
        assertEquals(Activity.RESULT_CANCELED, shadowOf(activity).resultCode)
    }

    @Test
    fun `the object looks like in the game`() {
        assertEquals(Appearance(Shape.CUBE), open(placeBrick()).get().pinned.appearance)

        val placed = Placement("hero", Appearance(Shape.CONE), size = 70f)
        SceneFile(project.defaultScene.directory).save(SceneContent(listOf(placed)))
        val pinned = open(placeBrick()).get().pinned
        assertEquals(placed.appearance, pinned.appearance)
        assertEquals(70f, pinned.size, 0f)

        val loop = ForeverBrick().apply { addBrick(Add3DFileBrick(Formula("hero"), Formula("robot"))) }
        script.addBrick(loop)
        assertEquals(Appearance("robot"), open(placeBrick()).get().pinned.appearance)
        val shape = Add3DShapeBrick(Formula("hero"), shape = Shape.SPHERE.name)
        assertEquals(Appearance(Shape.SPHERE), open(shape).get().pinned.appearance)
        assertEquals(Appearance(Shape.SPHERE), open(Place3DCameraBrick()).get().pinned.appearance)
        assertFalse(open(Place3DCameraBrick()).get().pinned.id.isEmpty())
    }
}

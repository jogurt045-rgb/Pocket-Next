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
import androidx.appcompat.app.AlertDialog
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.R
import org.catrobat.catroid.content.Project
import org.catrobat.catroid.content.Sprite
import org.catrobat.catroid.content.StartScript
import org.catrobat.catroid.content.bricks.Add3DFileBrick
import org.catrobat.catroid.content.bricks.Add3DShapeBrick
import org.catrobat.catroid.content.bricks.Brick.BrickField
import org.catrobat.catroid.content.bricks.Copy3DObjectBrick
import org.catrobat.catroid.content.bricks.Play3DAnimationBrick
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.projectfiles.ProjectFiles
import org.catrobat.catroid.test.three.Samples
import org.catrobat.catroid.three.Appearance
import org.catrobat.catroid.three.Placement
import org.catrobat.catroid.three.SceneContent
import org.catrobat.catroid.three.SceneFile
import org.catrobat.catroid.three.model.ModelException
import org.catrobat.catroid.ui.SpriteActivity
import org.catrobat.catroid.ui.fragment.FormulaEditorFragment
import org.catrobat.catroid.ui.world.animationsOf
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
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AnimationPickerTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val projectManagers: List<ProjectManager> =
        listOf(KoinJavaComponent.get(ProjectManager::class.java), ProjectManager.getInstance())
    private lateinit var controller: ActivityController<SpriteActivity>
    private lateinit var project: Project
    private lateinit var files: ProjectFiles
    private val script = StartScript()
    private val brick = Play3DAnimationBrick(Formula("hero"))
    private val scene get() = project.defaultScene

    @Before
    fun setUp() {
        controller = Robolectric.buildActivity(SpriteActivity::class.java)
        project = Project(controller.get(), "test").apply { directory = folder.root }
        scene.directory.mkdirs()
        val sprite = Sprite("sprite").apply { addScript(script) }
        scene.addSprite(sprite)
        script.addBrick(brick)
        projectManagers.forEach {
            it.currentProject = project
            it.currentlyEditedScene = scene
            it.currentSprite = sprite
        }
        files = ProjectFiles(folder.root)
        files.put("arm", "arm.glb", Samples.file("arm.glb").inputStream())
        files.put("house", "house.glb", Samples.file("house.glb").inputStream())
    }

    @After
    fun tearDown() {
        projectManagers.forEach { it.currentProject = null }
    }

    private fun names(id: String) = animationsOf(scene, id, files).names

    @Test
    fun `the animations come from the model of the object`() {
        script.addBrick(Add3DFileBrick(Formula("hero"), Formula("arm")))
        script.addBrick(Copy3DObjectBrick(Formula("hero"), Formula("copy")))
        script.addBrick(Copy3DObjectBrick(Formula("copy"), Formula("hero")))
        script.addBrick(Add3DFileBrick(Formula("home"), Formula("house")))
        script.addBrick(Add3DShapeBrick(Formula("box")))
        assertEquals(listOf("Bend"), names("hero"))
        assertEquals(listOf("Bend"), names("copy"))
        assertTrue(names("home").isEmpty())
        assertTrue(names("box").isEmpty())
    }

    @Test
    fun `objects of the editor are known and unknown ones show all animations`() {
        SceneFile(scene.directory).save(SceneContent(listOf(Placement("home", Appearance("house")), Placement("lost", Appearance("x")))))
        assertTrue(names("home").isEmpty())
        assertEquals(listOf("Bend"), names("somebody"))
        assertEquals(ModelException.Problem.MISSING, animationsOf(scene, "lost", files).problem?.problem)
        assertNull(animationsOf(scene, "home", files).problem)
    }

    private fun tapAnimation(): AlertDialog {
        controller.setup()
        shadowOf(Looper.getMainLooper()).idle()
        val view = brick.getView(controller.get()).findViewById<View>(R.id.brick_play_three_animation_edit_text_animation)
        val field = View(controller.get()).apply { id = view.id }
        brick.onClick(field)
        repeat(WAITS) {
            shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.MILLISECONDS)
            (ShadowDialog.getLatestDialog() as? AlertDialog)?.takeIf { it.isShowing }?.let { return it }
            Thread.sleep(10)
        }
        throw AssertionError("No list is shown")
    }

    @Test
    fun `the animation that is tapped in the list is used`() {
        script.addBrick(Add3DFileBrick(Formula("hero"), Formula("arm")))
        val list = tapAnimation().listView
        assertEquals("Bend", list.adapter.getItem(0))
        assertEquals(0, list.checkedItemPosition)
        list.performItemClick(null, 0, 0)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("Bend", brick.getFormulaWithBrickField(BrickField.ANIMATION_3D).getTrimmedFormulaString(controller.get()).trim(' ', '\''))
    }

    @Test
    fun `a formula can still be entered`() {
        script.addBrick(Add3DFileBrick(Formula("hero"), Formula("house")))
        val dialog = tapAnimation()
        assertFalse(dialog.listView?.isShown == true)
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(controller.get().supportFragmentManager.fragments.any { it is FormulaEditorFragment })
    }

    private companion object {
        const val WAITS = 500
    }
}

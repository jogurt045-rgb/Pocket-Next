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
package org.catrobat.catroid.test.robolectric.tutorial

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.viewpager2.widget.ViewPager2
import com.badlogic.gdx.math.Vector3
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.R
import org.catrobat.catroid.content.Project
import org.catrobat.catroid.test.robolectric.WorldEditorActivityWithoutGraphics
import org.catrobat.catroid.three.Appearance
import org.catrobat.catroid.three.Behavior
import org.catrobat.catroid.three.Placement
import org.catrobat.catroid.three.SceneContent
import org.catrobat.catroid.three.SceneFile
import org.catrobat.catroid.three.editor.EditorLook
import org.catrobat.catroid.three.editor.EditorState
import org.catrobat.catroid.three.model.Shape
import org.catrobat.catroid.ui.BrickLayout
import org.catrobat.catroid.ui.settingsfragments.SettingsFragment
import org.catrobat.catroid.ui.tutorial.LESSONS
import org.catrobat.catroid.ui.tutorial.LessonActivity
import org.catrobat.catroid.ui.tutorial.TutorialActivity
import org.catrobat.catroid.ui.tutorial.TutorialProgress
import org.catrobat.catroid.ui.world.WorldEditorActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.koin.java.KoinJavaComponent
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [34])
class TutorialTest(private val language: String) {
    @get:Rule
    val folder = TemporaryFolder()
    private val projectManager: ProjectManager = KoinJavaComponent.get(ProjectManager::class.java)

    @After
    fun tearDown() {
        projectManager.currentProject = null
    }

    private fun blocksIn(view: View): List<BrickLayout> = when (view) {
        is BrickLayout -> listOf(view)
        is ViewGroup -> (0 until view.childCount).flatMap { blocksIn(view.getChildAt(it)) }
        else -> emptyList()
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun textsIn(view: View): List<String> = when (view) {
        is ViewGroup -> (0 until view.childCount).flatMap { textsIn(view.getChildAt(it)) }
        is TextView -> listOf(view.text.toString())
        else -> emptyList()
    }

    @Test
    fun `every page of every lesson can be read`() {
        SettingsFragment.setLanguageSharedPreference(RuntimeEnvironment.getApplication(), language)
        LESSONS.forEach { lesson ->
            val intent = LessonActivity.intent(RuntimeEnvironment.getApplication(), lesson, true)
            val activity = Robolectric.buildActivity(LessonActivity::class.java, intent).setup().get()
            assertEquals(language, activity.resources.configuration.locales[0].language)
            val isRightToLeft = activity.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
            val pages = activity.findViewById<ViewPager2>(R.id.pages)
            lesson.pages.forEachIndexed { index, page ->
                idle()
                assertEquals(index, pages.currentItem)
                val texts = textsIn(pages)
                assertTrue(activity.getString(page.title) in texts)
                texts.forEach { text -> assertFalse(text, text.any { it < ' ' && it != '\n' } || "%1$" in text || "%%" in text) }
                assertEquals(page.bricks().size, pages.findViewById<ViewGroup>(R.id.bricks).childCount)
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
                blocksIn(pages).forEach { assertEquals(if (isRightToLeft) -1f else 1f, it.scaleX) }
                val isLast = index == lesson.pages.lastIndex
                assertEquals(isLast && lesson.action != null, activity.findViewById<View>(R.id.action).visibility == View.VISIBLE)
                activity.findViewById<View>(R.id.next).performClick()
            }
            assertTrue(activity.isFinishing)
            assertTrue(TutorialProgress(activity).isDone(lesson))
        }
        val list = Robolectric.buildActivity(TutorialActivity::class.java).setup().get()
        assertEquals(LESSONS.size, list.findViewById<ViewGroup>(R.id.lessons).childCount)
        assertEquals(LESSONS.size, TutorialProgress(list).count())
    }

    @Test
    fun `the practice goes on when something was done and changes no project`() {
        SettingsFragment.setLanguageSharedPreference(RuntimeEnvironment.getApplication(), language)
        val project = Project(RuntimeEnvironment.getApplication(), "test").apply { directory = folder.root }
        projectManager.currentProject = project
        projectManager.currentlyEditedScene = project.defaultScene
        project.defaultScene.directory.mkdirs()
        val intent = WorldEditorActivity.practice(RuntimeEnvironment.getApplication())
        val controller = Robolectric.buildActivity(WorldEditorActivityWithoutGraphics::class.java, intent).setup()
        val activity = controller.get()
        val hints = ArrayList<String>()
        var content = SceneContent()
        var canRedo = false
        fun report(objects: List<Placement>) {
            content = SceneContent(objects)
            activity.onEditorChanged(EditorState(objects.map { it.id }, objects.firstOrNull(), canRedo = canRedo), content)
        }
        fun isNext(): Boolean {
            idle()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
            val hint = activity.findViewById<TextView>(R.id.guide_text).text.toString()
            return if (hint in hints) false else hints.add(hint)
        }
        report(emptyList())
        assertTrue(isNext())
        val cube = Placement("cube", Appearance(Shape.CUBE))
        report(listOf(cube))
        assertTrue(isNext())
        activity.onEditorLook(EditorLook.MOVED)
        assertFalse(isNext())
        activity.onEditorLook(EditorLook.TURNED)
        assertTrue(isNext())
        activity.onEditorLook(EditorLook.MOVED)
        assertTrue(isNext())
        val moved = cube.copy(position = Vector3(1f, 0f, 0f))
        report(listOf(moved))
        assertTrue(isNext())
        report(listOf(moved.copy(position = Vector3(2f, 0f, 0f))))
        assertFalse(isNext())
        report(listOf(moved.copy(position = Vector3(2f, 1f, 0f))))
        assertTrue(isNext())
        report(listOf(moved.copy(rotation = Vector3(0f, 15f, 0f))))
        assertTrue(isNext())
        report(listOf(moved.copy(size = 150f)))
        assertTrue(isNext())
        val copies = listOf(moved, moved.copy(id = "cube 2"))
        report(copies)
        assertTrue(isNext())
        report(listOf(copies[0], copies[1].copy(behavior = Behavior.SOLID)))
        assertTrue(isNext())
        canRedo = true
        report(copies)
        assertTrue(isNext())
        assertTrue(activity.getString(R.string.tutorial_guide_end) in hints)
        activity.findViewById<View>(R.id.guide_skip).performClick()
        assertEquals(View.GONE, activity.findViewById<View>(R.id.guide).visibility)
        controller.pause()
        assertFalse(SceneFile(project.defaultScene.directory).exists())
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun data() = listOf(arrayOf("en"), arrayOf("uk"), arrayOf("ar"), arrayOf("de"), arrayOf("ja"), arrayOf("ta"), arrayOf("fa"), arrayOf("ur"), arrayOf("hi"))
    }
}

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

import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Stage
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.content.Project
import org.catrobat.catroid.content.eventids.EventId
import org.catrobat.catroid.gamepad.GamepadInput
import org.catrobat.catroid.gamepad.GamepadStick
import org.catrobat.catroid.io.StorageOperations
import org.catrobat.catroid.io.XstreamSerializer
import org.catrobat.catroid.stage.StageActivity
import org.catrobat.catroid.stage.StageListener
import org.catrobat.catroid.stage.joystick.JoystickController
import org.catrobat.catroid.stage.three.StageWorlds
import org.catrobat.catroid.test.three.NoGraphics
import org.catrobat.catroid.three.SceneFile
import org.catrobat.catroid.ui.tutorial.ExampleGame
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import com.badlogic.gdx.utils.Array as GdxArray

/** Creates the example game of the tutorial and plays it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleGameTest {
    @get:Rule
    val graphics = NoGraphics()
    private val projectManager get() = ProjectManager.getInstance()
    private val context = RuntimeEnvironment.getApplication()
    private val projects = ArrayList<Project>()

    @Before
    fun setUp() {
        projects.add(ExampleGame(context).create(projectManager))
    }

    @After
    fun tearDown() {
        StageActivity.stageListener = null
        projectManager.currentProject = null
        projects.forEach { StorageOperations.deleteDir(it.directory) }
    }

    @Test
    fun `the game is saved with its world and its blocks`() {
        val loaded = XstreamSerializer.getInstance().loadProject(projects[0].directory, context)
        assertEquals(projects[0].name, loaded.name)
        assertEquals(listOf(2, 6), loaded.defaultScene.spriteList.drop(1).map { it.scriptList.size })
        assertEquals(ExampleGame(context).world(), SceneFile(loaded.defaultScene.directory).load())
    }

    @Test
    fun `a second game gets another name`() {
        projects.add(ExampleGame(context).create(projectManager))
        assertNotEquals(projects[0].name, projects[1].name)
    }

    @Test
    fun `the hero walks with the joystick and collects a coin`() {
        val project = projects[0]
        projectManager.currentlyPlayingScene = project.defaultScene
        val input = GamepadInput()
        val joysticks = JoystickController(input) {}
        val worlds = StageWorlds.createController(joysticks, input)
        val sprites = project.defaultScene.spriteList
        val listener = mock(StageListener::class.java)
        `when`(listener.worldController).thenReturn(worlds)
        `when`(listener.joystickController).thenReturn(joysticks)
        `when`(listener.gamepadInput).thenReturn(input)
        `when`(listener.spritesFromStage).thenReturn(ArrayList(sprites))
        val stage = mock(Stage::class.java)
        `when`(stage.actors).thenReturn(GdxArray<Actor>())
        `when`(listener.stage).thenReturn(stage)
        StageActivity.stageListener = listener
        joysticks.startScene("game", WIDTH, HEIGHT)
        worlds.startScene(project.defaultScene, WIDTH, HEIGHT)
        sprites.forEach { it.initializeEventThreads(EventId.START) }
        fun play(seconds: Int) = repeat(seconds * FRAMES) {
            input.applyPendingInput { }
            joysticks.onFrame(FRAME)
            sprites.forEach { it.look.act(FRAME) }
            worlds.onFrame(FRAME)
        }
        play(1)
        val score = project.userVariables.single()
        val coins = ExampleGame(context).world().objects.takeLast(COINS).map { it.id }
        coins.forEach { assertNotNull(worlds.world.find(it)) }
        assertEquals(0.0, (score.value as Number).toDouble(), 0.0)

        val stick = joysticks.visibleJoysticks.single { it.stick == GamepadStick.LEFT }
        joysticks.touchDown(0, stick.homeX, stick.homeY)
        joysticks.touchDragged(0, stick.homeX, stick.homeY + stick.radius)
        play(1)
        joysticks.touchUp(0)
        play(1)
        assertNull(worlds.world.find(coins[0]))
        assertEquals(1.0, (score.value as Number).toDouble(), 0.0)
        assertTrue(worlds.world.objects.first { it.id == ExampleGame(context).world().objects[1].id }.isOnGround)
    }

    private companion object {
        const val WIDTH = 1920f
        const val HEIGHT = 1080f
        const val FRAMES = 60
        const val FRAME = 1f / FRAMES
        const val COINS = 5
    }
}

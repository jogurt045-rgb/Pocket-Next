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
package org.catrobat.catroid.test.content.script

import com.thoughtworks.xstream.io.xml.DomDriver
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.content.EventWrapper
import org.catrobat.catroid.content.Project
import org.catrobat.catroid.content.Sprite
import org.catrobat.catroid.content.WhenJoystickReleasedScript
import org.catrobat.catroid.content.bricks.ChangeXByNBrick
import org.catrobat.catroid.content.eventids.EventId
import org.catrobat.catroid.content.eventids.JoystickReleasedEventId
import org.catrobat.catroid.gamepad.GamepadInput
import org.catrobat.catroid.gamepad.GamepadStick
import org.catrobat.catroid.gamepad.GamepadStick.LEFT
import org.catrobat.catroid.gamepad.GamepadStick.RIGHT
import org.catrobat.catroid.io.XstreamSerializer
import org.catrobat.catroid.stage.joystick.JoystickController
import org.catrobat.catroid.test.MockUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.io.StringReader

@RunWith(JUnit4::class)
class WhenJoystickReleasedScriptTest {
    private lateinit var project: Project
    private lateinit var sprite: Sprite
    private val released = ArrayList<GamepadStick>()
    private val controller = JoystickController(GamepadInput(), onReleased = {
        released.add(it)
        project.fireToAllSprites(EventWrapper(JoystickReleasedEventId(it), false))
    })

    @Before
    fun setUp() {
        project = Project(MockUtil.mockContextForProject(), "TestProject")
        ProjectManager.getInstance().currentProject = project
        sprite = Sprite("testSprite")
        sprite.look.setPositionInUserInterfaceDimensionUnit(0f, 0f)
        project.defaultScene.addSprite(sprite)
        controller.startScene("scene", 1000f, 2000f)
        controller.place(LEFT, -200f, 0f, 100f)
        controller.place(RIGHT, 200f, 0f, 100f)
    }

    private fun addScript(stick: String) {
        val script = WhenJoystickReleasedScript(stick)
        script.addBrick(ChangeXByNBrick(10))
        sprite.addScript(script)
        sprite.initializeEventThreads(EventId.START)
    }

    private fun release(stick: GamepadStick) {
        controller.touchDown(0, if (stick == LEFT) -200f else 200f, 0f)
        controller.touchUp(0)
        repeat(10) { sprite.look.act(1f) }
    }

    private fun x() = sprite.look.xInUserInterfaceDimensionUnit.toInt()

    @Test
    fun `the script starts each time its joystick is released`() {
        addScript(LEFT.name)
        release(RIGHT)
        assertEquals(0, x())
        release(LEFT)
        assertEquals(10, x())
        release(LEFT)
        assertEquals(20, x())
    }

    @Test
    fun `an unknown joystick never starts the script`() {
        addScript("MIDDLE")
        GamepadStick.entries.forEach { release(it) }
        assertEquals(0, x())
    }

    @Test
    fun `touching and moving is no release, and other fingers do not count`() {
        controller.touchDown(0, -200f, 0f)
        controller.touchDragged(0, -300f, 0f)
        controller.touchUp(1)
        controller.onFrame(0.1f)
        assertTrue(released.isEmpty())
        controller.touchUp(0)
        controller.touchUp(0)
        assertEquals(listOf(LEFT), released)
    }

    @Test
    fun `a joystick that disappears under the finger or during a pause is released`() {
        controller.touchDown(0, -200f, 0f)
        controller.hide(LEFT)
        controller.hide(LEFT)
        assertEquals(listOf(LEFT), released)
        controller.touchDown(0, 200f, 0f)
        controller.requestRelease()
        assertEquals(1, released.size)
        controller.onFrame(0.1f)
        assertEquals(listOf(LEFT, RIGHT), released)
    }

    @Test
    fun `leaving the scene starts nothing`() {
        controller.touchDown(0, -200f, 0f)
        controller.continueScene("other")
        controller.continueScene("scene")
        controller.touchUp(0)
        assertTrue(released.isEmpty())
    }

    @Test
    fun `the choice is saved and copied`() {
        val xstream = XstreamSerializer.getInstance().xstream
        val xml = xstream.toXML(WhenJoystickReleasedScript(RIGHT.name))
        assertTrue(xml, xml.startsWith("<script type=\"WhenJoystickReleasedScript\""))
        val loaded = xstream.unmarshal(DomDriver().createReader(StringReader(xml))) as WhenJoystickReleasedScript
        assertEquals(RIGHT.name, loaded.stick)
        assertEquals(RIGHT.name, (loaded.clone() as WhenJoystickReleasedScript).stick)
    }
}

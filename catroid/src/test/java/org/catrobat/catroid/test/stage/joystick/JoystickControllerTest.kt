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

package org.catrobat.catroid.test.stage.joystick

import org.catrobat.catroid.content.Project
import org.catrobat.catroid.content.Scene
import org.catrobat.catroid.content.Sprite
import org.catrobat.catroid.content.StartScript
import org.catrobat.catroid.content.bricks.HideJoystickBrick
import org.catrobat.catroid.content.bricks.MoveWithJoystickBrick
import org.catrobat.catroid.gamepad.GamepadInput
import org.catrobat.catroid.gamepad.GamepadStick
import org.catrobat.catroid.gamepad.GamepadStickPosition
import org.catrobat.catroid.stage.joystick.JoystickController
import org.catrobat.catroid.stage.joystick.usesOnScreenJoystick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import kotlin.math.hypot

@RunWith(JUnit4::class)
class JoystickControllerTest {

    private val gamepadInput = GamepadInput()
    private val controller = JoystickController(gamepadInput)
    private val sprite = Sprite("ship")

    @Before
    fun setUp() {
        controller.startScene(SCENE, WIDTH, HEIGHT)
    }

    @Test
    fun `scene starts without joysticks, so touches go to the stage`() {
        assertTrue(controller.visibleJoysticks.isEmpty())
        assertFalse(controller.touchDown(0, 0f, 0f))
    }

    @Test
    fun `joysticks appear completely visible in the lower corners`() {
        controller.show(GamepadStick.LEFT)
        controller.show(GamepadStick.RIGHT)

        val (left, right) = controller.visibleJoysticks
        assertTrue(left.centerX < 0 && right.centerX > 0)
        controller.visibleJoysticks.forEach {
            assertTrue(it.centerX - it.radius > -WIDTH / 2 && it.centerX + it.radius < WIDTH / 2)
            assertTrue(it.centerY - it.radius > -HEIGHT / 2 && it.centerY < 0)
        }
    }

    @Test
    fun `finger moves the stick and lifting it centers the stick`() {
        placeLeft()

        assertTrue(controller.touchDown(1, 0f, 0f))
        assertEquals(GamepadStickPosition.CENTER, left())
        assertTrue(controller.touchDragged(1, RADIUS, 0f))
        assertEquals(100.0, left().x, DELTA)
        assertEquals(0.0, left().y, DELTA)
        assertTrue(controller.touchUp(1))
        assertEquals(GamepadStickPosition.CENTER, left())
    }

    @Test
    fun `knob stays inside when the finger leaves the joystick`() {
        placeLeft()
        controller.touchDown(0, 0f, 0f)

        controller.touchDragged(0, RADIUS * 5, RADIUS * 5)

        assertEquals(100.0, hypot(left().x, left().y), DELTA)
        assertEquals(left().x, left().y, DELTA)
    }

    @Test
    fun `slight touch in the middle does not move the stick`() {
        placeLeft()

        controller.touchDown(0, RADIUS * 0.05f, 0f)

        assertEquals(GamepadStickPosition.CENTER, left())
    }

    @Test
    fun `two fingers use both joysticks at once`() {
        controller.place(GamepadStick.LEFT, -200f, 0f, 100f)
        controller.place(GamepadStick.RIGHT, 200f, 0f, 100f)

        controller.touchDown(0, -200f + RADIUS, 0f)
        controller.touchDown(1, 200f, RADIUS)
        controller.touchUp(0)

        assertEquals(GamepadStickPosition.CENTER, left())
        assertEquals(100.0, gamepadInput.stickPosition(GamepadStick.RIGHT).y, DELTA)
    }

    @Test
    fun `other fingers do not move a held joystick`() {
        placeLeft()
        controller.touchDown(0, RADIUS, 0f)

        assertFalse(controller.touchDown(1, 0f, 0f))
        assertFalse(controller.touchDragged(1, -RADIUS, 0f))
        assertFalse(controller.touchUp(1))

        assertEquals(100.0, left().x, DELTA)
    }

    @Test
    fun `hiding a held joystick centers the stick and frees the touch area`() {
        placeLeft()
        controller.touchDown(0, RADIUS, 0f)

        controller.hide(GamepadStick.LEFT)

        assertEquals(GamepadStickPosition.CENTER, left())
        assertFalse(controller.touchDown(1, 0f, 0f))
    }

    @Test
    fun `place sets the size and show keeps the place`() {
        controller.place(GamepadStick.LEFT, 10f, 20f, 50f)
        controller.hide(GamepadStick.LEFT)
        controller.show(GamepadStick.LEFT)

        val joystick = controller.visibleJoysticks.single()
        assertEquals(10f, joystick.centerX, 0f)
        assertEquals(20f, joystick.centerY, 0f)
        assertEquals(RADIUS / 2, joystick.radius, 0.01f)
    }

    @Test
    fun `move shows the joystick and moves the object at the given speed`() {
        controller.startMoving(sprite, GamepadStick.LEFT, 300f, true)
        gamepadInput.setStickPosition(GamepadStick.LEFT, 100.0, 0.0)

        controller.onFrame(0.5f)

        assertEquals(1, controller.visibleJoysticks.size)
        assertEquals(150f, sprite.look.xInUserInterfaceDimensionUnit, 0.01f)
        assertEquals(0f, sprite.look.yInUserInterfaceDimensionUnit, 0.01f)
        assertEquals(90f, sprite.look.motionDirectionInUserInterfaceDimensionUnit, 0.01f)
    }

    @Test
    fun `half deflection moves the object at half speed`() {
        controller.startMoving(sprite, GamepadStick.LEFT, 300f, true)
        gamepadInput.setStickPosition(GamepadStick.LEFT, 0.0, -50.0)

        controller.onFrame(1f)

        assertEquals(-150f, sprite.look.yInUserInterfaceDimensionUnit, 0.01f)
        assertEquals(180f, sprite.look.motionDirectionInUserInterfaceDimensionUnit, 0.01f)
    }

    @Test
    fun `object keeps its direction without turning`() {
        val direction = sprite.look.motionDirectionInUserInterfaceDimensionUnit
        controller.startMoving(sprite, GamepadStick.LEFT, 300f, false)
        gamepadInput.setStickPosition(GamepadStick.LEFT, -100.0, 0.0)

        controller.onFrame(1f)

        assertEquals(-300f, sprite.look.xInUserInterfaceDimensionUnit, 0.01f)
        assertEquals(direction, sprite.look.motionDirectionInUserInterfaceDimensionUnit, 0f)
    }

    @Test
    fun `stopped object stays where it is while the joystick stays visible`() {
        controller.startMoving(sprite, GamepadStick.LEFT, 300f, true)
        gamepadInput.setStickPosition(GamepadStick.LEFT, 100.0, 0.0)

        controller.stopMoving(sprite)
        controller.onFrame(1f)

        assertEquals(0f, sprite.look.xInUserInterfaceDimensionUnit, 0f)
        assertEquals(1, controller.visibleJoysticks.size)
    }

    @Test
    fun `pause lets go of the joystick at the next frame`() {
        placeLeft()
        controller.touchDown(0, RADIUS, 0f)

        controller.requestRelease()
        controller.onFrame(0f)

        assertEquals(GamepadStickPosition.CENTER, left())
        assertFalse(controller.touchUp(0))
    }

    @Test
    fun `each scene has its own joysticks`() {
        placeLeft()
        controller.touchDown(0, RADIUS, 0f)

        controller.startScene("other", WIDTH, HEIGHT)
        assertTrue(controller.visibleJoysticks.isEmpty())
        assertEquals(GamepadStickPosition.CENTER, left())

        controller.continueScene(SCENE)
        assertEquals(1, controller.visibleJoysticks.size)

        controller.startScene(SCENE, WIDTH, HEIGHT)
        assertTrue(controller.visibleJoysticks.isEmpty())
    }

    @Test
    fun `restart of the project removes all joysticks`() {
        placeLeft()

        controller.reset()

        assertTrue(controller.visibleJoysticks.isEmpty())
    }

    @Test
    fun `project uses a joystick only with a brick that shows one`() {
        val script = StartScript()
        val project = Project().apply {
            addScene(Scene("scene", this).apply { addSprite(sprite.apply { addScript(script) }) })
        }
        script.addBrick(HideJoystickBrick())
        assertFalse(usesOnScreenJoystick(project))
        assertFalse(usesOnScreenJoystick(null))

        script.addBrick(MoveWithJoystickBrick())
        assertTrue(usesOnScreenJoystick(project))
    }

    private fun placeLeft() = controller.place(GamepadStick.LEFT, 0f, 0f, 100f)

    private fun left(): GamepadStickPosition = gamepadInput.stickPosition(GamepadStick.LEFT)

    private companion object {
        const val SCENE = "scene"
        const val WIDTH = 1000f
        const val HEIGHT = 2000f
        const val RADIUS = 150f
        const val DELTA = 0.01
    }
}

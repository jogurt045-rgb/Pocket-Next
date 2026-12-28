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

import com.badlogic.gdx.graphics.Color
import org.catrobat.catroid.content.Sprite
import org.catrobat.catroid.gamepad.GamepadInput
import org.catrobat.catroid.gamepad.GamepadStick.LEFT
import org.catrobat.catroid.gamepad.GamepadStick.RIGHT
import org.catrobat.catroid.gamepad.GamepadStickPosition
import org.catrobat.catroid.stage.joystick.JoystickController
import org.catrobat.catroid.stage.joystick.JoystickDirections
import org.catrobat.catroid.stage.joystick.JoystickEdge
import org.catrobat.catroid.stage.joystick.JoystickMovement
import org.catrobat.catroid.stage.joystick.JoystickPlacement
import org.catrobat.catroid.stage.joystick.JoystickState
import org.catrobat.catroid.stage.joystick.JoystickStyle
import org.catrobat.catroid.stage.joystick.JoystickValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class JoystickBehaviourTest {

    private val gamepadInput = GamepadInput()
    private var vibrations = 0
    private val controller = JoystickController(gamepadInput) { vibrations++ }
    private val sprite = Sprite("ship")

    @Before
    fun setUp() {
        controller.startScene("scene", 1000f, 2000f)
        controller.place(LEFT, -200f, 0f, 100f)
    }

    @Test
    fun `floating joystick jumps to the finger and returns`() {
        controller.setPlacement(LEFT, JoystickPlacement.FLOATING)

        assertFalse("The other half belongs to the stage", controller.touchDown(0, 300f, 700f))
        assertTrue(controller.touchDown(0, -100f, 700f))
        assertPosition(0.0, 0.0)
        controller.touchDragged(0, -100f + RADIUS, 700f)
        assertPosition(100.0, 0.0)
        assertEquals(-100f, joystick().centerX, 0f)

        controller.touchUp(0)
        assertEquals(-200f, joystick().centerX, 0f)
        assertEquals(0f, joystick().centerY, 0f)
    }

    @Test
    fun `following joystick stays at the finger`() {
        controller.setPlacement(LEFT, JoystickPlacement.FOLLOWING)
        controller.touchDown(0, -200f, 0f)

        controller.touchDragged(0, 300f, 0f)
        assertEquals(300f - RADIUS, joystick().centerX, 0.01f)
        controller.touchDragged(0, 300f - 2 * RADIUS, 0f)
        assertPosition(-100.0, 0.0)
    }

    @Test
    fun `directions limit the knob`() {
        val angle = Math.toRadians(30.0)
        val x = (RADIUS * Math.cos(angle)).toFloat()
        val y = (RADIUS * Math.sin(angle)).toFloat()
        val diagonal = Math.sqrt(0.5) * 100

        assertDirection(JoystickDirections.HORIZONTAL, x, y) { it.x > 80 && it.y == 0.0 }
        assertDirection(JoystickDirections.VERTICAL, x, y) { it.x == 0.0 && it.y > 40 }
        assertDirection(JoystickDirections.FOUR, x, y) { it.x > 99.9 && it.y == 0.0 }
        assertDirection(JoystickDirections.EIGHT, x, y) {
            Math.abs(it.x - diagonal) < 0.01 && Math.abs(it.y - diagonal) < 0.01
        }
        assertDirection(JoystickDirections.EIGHT, -RADIUS, 1f) { it.x < -99.9 && it.y == 0.0 }
    }

    private fun assertDirection(
        directions: JoystickDirections, x: Float, y: Float, matches: (GamepadStickPosition) -> Boolean
    ) {
        controller.setDirections(LEFT, directions)
        controller.touchDown(0, -200f + x, y)
        assertTrue("$directions ${position()}", matches(position()))
        controller.touchUp(0)
    }

    @Test
    fun `dead zone and sensitivity change the deflection`() {
        controller.setDeadZone(LEFT, 50f)
        controller.touchDown(0, -200f + RADIUS * 0.5f, 0f)
        assertPosition(0.0, 0.0)
        controller.setDeadZone(LEFT, 0f)
        assertPosition(50.0, 0.0)
        controller.setSensitivity(LEFT, 150f)
        assertPosition(75.0, 0.0)
        controller.setSensitivity(LEFT, 300f)
        assertPosition(100.0, 0.0)
        controller.setSensitivity(LEFT, 0f)
        assertPosition(0.0, 0.0)
    }

    @Test
    fun `knob can stay where it was released, also after a pause`() {
        controller.setReturnsToCenter(LEFT, false)
        controller.touchDown(0, -200f, RADIUS)
        controller.touchUp(0)
        assertPosition(0.0, 100.0)

        controller.requestRelease()
        gamepadInput.releaseAll()
        controller.onFrame(0.1f)
        assertPosition(0.0, 100.0)

        controller.setReturnsToCenter(LEFT, true)
        assertPosition(0.0, 0.0)
    }

    @Test
    fun `disabled joystick leaves touches to the stage`() {
        controller.touchDown(0, -200f + RADIUS, 0f)
        controller.setEnabled(LEFT, false)
        assertPosition(0.0, 0.0)
        assertFalse(controller.touchDown(0, -200f, 0f))

        controller.setEnabled(LEFT, true)
        assertTrue(controller.touchDown(0, -200f, 0f))
    }

    @Test
    fun `only a joystick that shall vibrate vibrates`() {
        controller.touchDown(0, -200f, 0f)
        controller.touchUp(0)
        controller.setVibrates(LEFT, true)
        controller.touchDown(0, -200f, 0f)
        controller.touchDragged(0, -180f, 0f)
        assertEquals(1, vibrations)
    }

    @Test
    fun `knob moves without a finger to exactly the wanted position`() {
        controller.moveKnob(LEFT, 30f, -40f)
        assertPosition(30.0, -40.0)
        controller.setDeadZone(LEFT, 40f)
        controller.moveKnob(LEFT, 0f, 5f)
        assertPosition(0.0, 5.0)

        controller.touchDown(0, -200f, 0f)
        controller.moveKnob(LEFT, 100f, 0f)
        assertPosition(0.0, 0.0)
    }

    @Test
    fun `size keeps the deflection and the corner`() {
        controller.setSize(LEFT, 200f)
        assertEquals(2 * RADIUS, joystick().radius, 0f)
        assertEquals(-200f, joystick().centerX, 0f)

        controller.setSize(RIGHT, 50f)
        assertFalse(controller.visibleJoysticks.any { it.stick == RIGHT })
        controller.show(RIGHT)
        val right = controller.visibleJoysticks.first { it.stick == RIGHT }
        assertEquals(RADIUS / 2, right.radius, 0f)
        assertTrue(right.centerX + right.radius < 500f)
    }

    @Test
    fun `reset gives back the original look and place`() {
        controller.setColor(LEFT, Color.RED)
        controller.setKnobColor(LEFT, Color.BLUE)
        controller.setTransparency(LEFT, 60f)
        controller.setStyle(LEFT, JoystickStyle.RING)
        assertEquals(0.4f, joystick().opacity, 0.001f)
        controller.moveKnob(LEFT, 100f, 0f)

        controller.reset(LEFT)

        assertNull(joystick().color)
        assertNull(joystick().knobColor)
        assertEquals(1f, joystick().opacity, 0f)
        assertEquals(JoystickStyle.ARROWS, joystick().style)
        assertTrue("It is back in the corner", joystick().centerY < -500f)
        assertPosition(0.0, 0.0)
    }

    @Test
    fun `hide all lets go of the joysticks`() {
        controller.touchDown(0, -200f + RADIUS, 0f)
        controller.hideAll()
        assertTrue(controller.visibleJoysticks.isEmpty())
        assertPosition(0.0, 0.0)
    }

    @Test
    fun `states and values follow the finger`() {
        assertTrue(controller.isIn(LEFT, JoystickState.RELEASED))
        controller.touchDown(0, -200f, 0f)
        assertTrue(controller.isIn(LEFT, JoystickState.TOUCHED))
        assertFalse(controller.isIn(LEFT, JoystickState.MOVED))
        controller.touchDragged(0, -200f - RADIUS, 0f)
        assertTrue(controller.isIn(LEFT, JoystickState.MOVED))

        assertEquals(-100.0, controller.valueOf(LEFT, JoystickValue.X), DELTA)
        assertEquals(0.0, controller.valueOf(LEFT, JoystickValue.Y), DELTA)
        assertEquals(-90.0, controller.valueOf(LEFT, JoystickValue.DIRECTION), DELTA)
        assertEquals(100.0, controller.valueOf(LEFT, JoystickValue.STRENGTH), DELTA)
    }

    @Test
    fun `object moves only along the axis`() {
        controller.startMoving(sprite, JoystickMovement.Direct(LEFT, 100f, false, JoystickDirections.HORIZONTAL))
        controller.moveKnob(LEFT, 60f, 80f)
        controller.onFrame(1f)
        assertPlace(60f, 0f)
    }

    @Test
    fun `gliding object speeds up and slows down`() {
        controller.startMoving(sprite, JoystickMovement.Gliding(LEFT, 100f, 100f, true))
        controller.moveKnob(LEFT, 100f, 0f)
        controller.onFrame(0.5f)
        assertPlace(25f, 0f)
        assertEquals(90f, sprite.look.motionDirectionInUserInterfaceDimensionUnit, 0.01f)
        controller.onFrame(0.5f)
        assertPlace(75f, 0f)
        controller.moveKnob(LEFT, 0f, 0f)
        controller.onFrame(0.5f)
        assertPlace(100f, 0f)
        controller.onFrame(0.5f)
        controller.onFrame(0.5f)
        assertPlace(100f, 0f)
    }

    @Test
    fun `driving object turns and moves in its direction`() {
        sprite.look.setMotionDirectionInUserInterfaceDimensionUnit(0f)
        controller.startMoving(sprite, JoystickMovement.Driving(LEFT, 100f, 90f))
        controller.moveKnob(LEFT, 100f, 0f)
        controller.onFrame(1f)
        assertPlace(0f, 0f)
        controller.moveKnob(LEFT, 0f, 100f)
        controller.onFrame(1f)
        assertPlace(100f, 0f)
        controller.moveKnob(LEFT, 0f, -100f)
        controller.onFrame(1f)
        assertPlace(0f, 0f)
    }

    @Test
    fun `pointing object only turns`() {
        controller.startMoving(sprite, JoystickMovement.Pointing(LEFT))
        controller.moveKnob(LEFT, 0f, -100f)
        controller.onFrame(1f)
        assertPlace(0f, 0f)
        assertEquals(180f, Math.abs(sprite.look.motionDirectionInUserInterfaceDimensionUnit), 0.01f)
    }

    @Test
    fun `speed changes while the object moves`() {
        controller.startMoving(sprite, LEFT, 100f, false)
        controller.moveKnob(LEFT, 100f, 0f)
        controller.setSpeed(sprite, 10f)
        controller.changeSpeed(sprite, 5f)
        controller.onFrame(1f)
        assertPlace(15f, 0f)
    }

    @Test
    fun `edge stops the object or lets it come back`() {
        controller.startMoving(sprite, LEFT, 600f, false)
        controller.moveKnob(LEFT, 100f, 0f)
        controller.setEdge(sprite, JoystickEdge.STOP)
        controller.onFrame(1f)
        assertPlace(500f, 0f)
        controller.setEdge(sprite, JoystickEdge.WRAP)
        controller.onFrame(1f)
        assertPlace(-500f, 0f)
        controller.setEdge(sprite, JoystickEdge.LEAVE)
        controller.onFrame(2f)
        controller.onFrame(2f)
        assertPlace(1900f, 0f)
    }

    @Test
    fun `move once moves by the steps`() {
        controller.moveKnob(LEFT, 0f, 50f)
        controller.moveOnce(sprite, LEFT, 10f)
        controller.onFrame(1f)
        assertPlace(0f, 5f)
    }

    @Test
    fun `scenes keep their own joysticks`() {
        controller.setReturnsToCenter(LEFT, false)
        controller.moveKnob(LEFT, 100f, 0f)

        controller.startScene("other", 1000f, 2000f)
        assertPosition(0.0, 0.0)
        controller.continueScene("scene")
        assertPosition(100.0, 0.0)
    }

    private fun joystick() = controller.visibleJoysticks.first { it.stick == LEFT }

    private fun position() = gamepadInput.stickPosition(LEFT)

    private fun assertPosition(x: Double, y: Double) {
        assertEquals(x, position().x, DELTA)
        assertEquals(y, position().y, DELTA)
    }

    private fun assertPlace(x: Float, y: Float) {
        assertEquals(x, sprite.look.xInUserInterfaceDimensionUnit, 0.01f)
        assertEquals(y, sprite.look.yInUserInterfaceDimensionUnit, 0.01f)
    }

    private companion object {
        const val RADIUS = 150f
        const val DELTA = 0.001
    }
}

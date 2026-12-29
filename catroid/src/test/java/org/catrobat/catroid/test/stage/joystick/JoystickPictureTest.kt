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

import org.catrobat.catroid.gamepad.GamepadInput
import org.catrobat.catroid.gamepad.GamepadStick.LEFT
import org.catrobat.catroid.stage.joystick.JoystickController
import org.catrobat.catroid.stage.joystick.JoystickPart
import org.catrobat.catroid.stage.joystick.JoystickPictureFile
import org.catrobat.catroid.stage.joystick.VisibleArea
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.io.File
import java.nio.IntBuffer

@RunWith(JUnit4::class)
class JoystickPictureTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val controller = JoystickController(GamepadInput())
    private val knob = JoystickPictureFile(File("knob.png"))
    private val touchedKnob = JoystickPictureFile(File("touched.png"))
    private val joystick get() = controller.visibleJoysticks.single()

    @Before
    fun setUp() {
        controller.startScene("scene", 1000f, 2000f)
        controller.place(LEFT, 0f, 0f, 100f)
    }

    @Test
    fun `a touched knob has its own picture only while it is touched`() {
        assertNull(joystick.knobPicture)
        controller.setPicture(LEFT, JoystickPart.TOUCHED_KNOB, touchedKnob)
        assertNull(joystick.knobPicture)
        controller.setPicture(LEFT, JoystickPart.KNOB, knob)
        assertEquals(knob, joystick.knobPicture)
        controller.touchDown(0, 0f, 0f)
        assertEquals(touchedKnob, joystick.knobPicture)
        controller.touchUp(0)
        assertEquals(knob, joystick.knobPicture)
    }

    @Test
    fun `a knob without a picture for touches keeps its picture`() {
        controller.setPicture(LEFT, JoystickPart.KNOB, knob)
        controller.touchDown(0, 0f, 0f)
        assertEquals(knob, joystick.knobPicture)
    }

    @Test
    fun `pictures can be removed and are gone after a reset`() {
        controller.setPicture(LEFT, JoystickPart.BASE, knob)
        controller.setSize(LEFT, 50f)
        controller.removePictures(LEFT)
        assertTrue(joystick.pictures.isEmpty())
        assertEquals("Only the pictures are removed", 0.5f, joystick.size, 0f)

        controller.setPicture(LEFT, JoystickPart.BASE, knob)
        controller.reset(LEFT)
        assertTrue(joystick.pictures.isEmpty())
    }

    @Test
    fun `a changed file is a new picture`() {
        val file = folder.newFile("knob.png")
        file.setLastModified(1000)
        val before = JoystickPictureFile(file)
        assertEquals(before, JoystickPictureFile(file))
        file.setLastModified(5000)
        assertNotEquals(before, JoystickPictureFile(file))
    }

    @Test
    fun `the empty space around a drawing is found`() {
        val pixels = IntArray(20)
        pixels[1 * 5 + 2] = 0x000000FF
        pixels[2 * 5 + 3] = 0x11223301
        assertEquals(VisibleArea(2, 1, 2, 2), VisibleArea.of(IntBuffer.wrap(pixels), 5, 4))
        // Transparent pixels may have a color.
        val empty = IntArray(20) { 0x11223300 }
        assertEquals(VisibleArea(0, 0, 5, 4), VisibleArea.of(IntBuffer.wrap(empty), 5, 4))
    }
}

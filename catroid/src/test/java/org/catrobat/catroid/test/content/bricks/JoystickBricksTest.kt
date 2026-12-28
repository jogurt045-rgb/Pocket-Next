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

package org.catrobat.catroid.test.content.bricks

import com.thoughtworks.xstream.io.xml.DomDriver
import org.catrobat.catroid.content.bricks.Brick
import org.catrobat.catroid.content.bricks.Brick.BrickField
import org.catrobat.catroid.content.bricks.FormulaBrick
import org.catrobat.catroid.content.bricks.HideJoystickBrick
import org.catrobat.catroid.content.bricks.MoveWithJoystickBrick
import org.catrobat.catroid.content.bricks.PlaceJoystickBrick
import org.catrobat.catroid.content.bricks.ShowJoystickBrick
import org.catrobat.catroid.content.bricks.StopMovingWithJoystickBrick
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.io.XstreamSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.io.StringReader

@RunWith(JUnit4::class)
class JoystickBricksTest {

    private val xstream = XstreamSerializer.getInstance().xstream

    @Test
    fun `show and hide keep the joystick when saved and loaded`() {
        assertEquals("RIGHT", saveAndLoad(ShowJoystickBrick("RIGHT")).stick)
        assertEquals("RIGHT", saveAndLoad(HideJoystickBrick("RIGHT")).stick)
    }

    @Test
    fun `place keeps joystick, position and size when saved and loaded`() {
        val brick = saveAndLoad(PlaceJoystickBrick("RIGHT", Formula(1), Formula(2), Formula(3)))

        assertEquals("RIGHT", brick.stick)
        assertEquals(1f, brick.valueOf(BrickField.X_POSITION), 0f)
        assertEquals(2f, brick.valueOf(BrickField.Y_POSITION), 0f)
        assertEquals(3f, brick.valueOf(BrickField.SIZE), 0f)
    }

    @Test
    fun `move keeps joystick, speed and direction when saved and loaded`() {
        val brick = saveAndLoad(MoveWithJoystickBrick("RIGHT", Formula(70), MoveWithJoystickBrick.KEEP))

        assertEquals("RIGHT", brick.stick)
        assertEquals(70f, brick.valueOf(BrickField.STEPS), 0f)
        assertEquals(MoveWithJoystickBrick.KEEP, brick.direction)
    }

    @Test
    fun `stop is saved and loaded`() {
        saveAndLoad(StopMovingWithJoystickBrick())
    }

    private fun FormulaBrick.valueOf(field: BrickField): Float =
        getFormulaWithBrickField(field).interpretFloat(null)

    private inline fun <reified T : Brick> saveAndLoad(brick: T): T {
        val xml = xstream.toXML(brick)
        assertTrue(xml, xml.startsWith("<brick type=\"${T::class.java.simpleName}\">"))
        return xstream.unmarshal(DomDriver().createReader(StringReader(xml))) as T
    }
}

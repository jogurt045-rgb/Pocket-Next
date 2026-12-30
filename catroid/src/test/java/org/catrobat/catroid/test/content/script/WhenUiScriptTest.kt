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
import org.catrobat.catroid.content.WhenUiScript
import org.catrobat.catroid.content.bricks.Brick.BrickField
import org.catrobat.catroid.content.bricks.ChangeXByNBrick
import org.catrobat.catroid.content.eventids.EventId
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.io.XstreamSerializer
import org.catrobat.catroid.stage.ui.UiController
import org.catrobat.catroid.stage.ui.UiEvent
import org.catrobat.catroid.stage.ui.UiEventId
import org.catrobat.catroid.stage.ui.UiKind
import org.catrobat.catroid.test.MockUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.io.StringReader

@RunWith(JUnit4::class)
class WhenUiScriptTest {
    private lateinit var project: Project
    private lateinit var sprite: Sprite
    private val events = ArrayList<Pair<UiEvent, String>>()
    private val ui = UiController { event, id ->
        events.add(event to id)
        project.fireToAllSprites(EventWrapper(UiEventId(event, id), false))
    }

    @Before
    fun setUp() {
        project = Project(MockUtil.mockContextForProject(), "TestProject")
        ProjectManager.getInstance().currentProject = project
        sprite = Sprite("testSprite")
        sprite.look.setPositionInUserInterfaceDimensionUnit(0f, 0f)
        project.defaultScene.addSprite(sprite)
        ui.startScene("scene", 1080f, 1920f)
        ui.show("button", UiKind.BUTTON, 0f, 0f)
    }

    private fun addScript(id: String, event: UiEvent) {
        sprite.addScript(WhenUiScript(Formula(id), event.name).apply { addBrick(ChangeXByNBrick(10)) })
        sprite.initializeEventThreads(EventId.START)
    }

    private fun xAfterwards(): Int {
        repeat(10) { sprite.look.act(1f) }
        return sprite.look.xInUserInterfaceDimensionUnit.toInt()
    }

    @Test
    fun `the script starts when its button is tapped`() {
        addScript("button", UiEvent.TAPPED)
        assertTrue(ui.touchDown(0, 0f, 0f))
        assertEquals(0, xAfterwards())
        ui.touchUp(0, 0f, 0f)
        assertEquals(10, xAfterwards())
    }

    @Test
    fun `other elements do not start the script`() {
        addScript("other", UiEvent.TAPPED)
        ui.touchDown(0, 0f, 0f)
        ui.touchUp(0, 0f, 0f)
        assertEquals(0, xAfterwards())
    }

    @Test
    fun `lifting the finger beside the button is no tap`() {
        ui.touchDown(0, 0f, 0f)
        ui.touchUp(0, 500f, 900f)
        assertEquals(listOf(UiEvent.PRESSED to "button", UiEvent.RELEASED to "button"), events)
        assertFalse(ui.touchDown(0, 500f, 900f))
    }

    @Test
    fun `a countdown starts the script once`() {
        addScript("time", UiEvent.TIME_OVER)
        ui.show("time", UiKind.TIMER, 0f, 500f) { seconds = 2f }
        ui.onFrame(1.5f)
        assertTrue(events.isEmpty())
        repeat(5) { ui.onFrame(1f) }
        assertEquals(listOf(UiEvent.TIME_OVER to "time"), events)
        assertEquals(10, xAfterwards())
    }

    @Test
    fun `a removed button fades out and cannot be tapped`() {
        ui.onFrame(1f)
        ui.remove("button")
        assertFalse(ui.touchDown(0, 0f, 0f))
        assertFalse(ui.isEmpty)
        ui.onFrame(1f)
        assertTrue(ui.isEmpty)
    }

    @Test
    fun `each scene has its own elements`() {
        ui.continueScene("other")
        assertFalse(ui.touchDown(0, 0f, 0f))
        ui.continueScene("scene")
        assertTrue(ui.touchDown(0, 0f, 0f))
    }

    @Test
    fun `the choice is saved and copied`() {
        val xstream = XstreamSerializer.getInstance().xstream
        val xml = xstream.toXML(WhenUiScript(Formula("jump"), UiEvent.PRESSED.name))
        assertTrue(xml, xml.startsWith("<script type=\"WhenUiScript\""))
        val loaded = xstream.unmarshal(DomDriver().createReader(StringReader(xml))) as WhenUiScript
        val copy = loaded.clone() as WhenUiScript
        assertEquals(UiEvent.PRESSED.name, copy.event)
        assertEquals(UiEventId(UiEvent.PRESSED, "jump"), copy.createEventId(sprite))
        copy.formulaMap[BrickField.UI_ID] = Formula("other")
        assertEquals(UiEventId(UiEvent.PRESSED, "jump"), loaded.createEventId(sprite))
    }
}

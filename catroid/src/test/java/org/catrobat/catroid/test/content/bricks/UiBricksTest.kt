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

import com.badlogic.gdx.graphics.Color
import com.thoughtworks.xstream.io.xml.DomDriver
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.common.LookData
import org.catrobat.catroid.content.ActionFactory
import org.catrobat.catroid.content.Project
import org.catrobat.catroid.content.Sprite
import org.catrobat.catroid.content.actions.ScriptSequenceAction
import org.catrobat.catroid.content.bricks.*
import org.catrobat.catroid.content.bricks.Brick.BrickField
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.formulaeditor.FormulaElement
import org.catrobat.catroid.formulaeditor.FormulaElement.ElementType
import org.catrobat.catroid.formulaeditor.UserVariable
import org.catrobat.catroid.io.XstreamSerializer
import org.catrobat.catroid.stage.StageActivity
import org.catrobat.catroid.stage.StageListener
import org.catrobat.catroid.stage.ui.UiAnimation
import org.catrobat.catroid.stage.ui.UiController
import org.catrobat.catroid.stage.ui.UiKind
import org.catrobat.catroid.stage.ui.UiPart
import org.catrobat.catroid.stage.ui.UiStyle
import org.catrobat.catroid.stage.ui.UiVisibility
import org.catrobat.catroid.test.MockUtil
import org.catrobat.catroid.ui.fragment.CategoryBricksFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import java.io.File
import java.io.StringReader

@RunWith(JUnit4::class)
class UiBricksTest {
    private val ui = UiController()
    private val sprite = Sprite("test")
    private val points = UserVariable("points", 30.0)
    private var oldListener: StageListener? = null

    @Before
    fun setUp() {
        val project = Project(MockUtil.mockContextForProject(), "test")
        project.addUserVariable(points)
        ProjectManager.getInstance().currentProject = project
        ProjectManager.getInstance().currentlyPlayingScene = project.defaultScene
        oldListener = StageActivity.stageListener
        val listener = mock(StageListener::class.java)
        `when`(listener.uiController).thenReturn(ui)
        StageActivity.stageListener = listener
        ui.startScene("scene", 1080f, 1920f)
    }

    @After
    fun tearDown() {
        StageActivity.stageListener = oldListener
    }

    private fun start(brick: Brick): ScriptSequenceAction {
        val sequence = ActionFactory.createScriptSequenceAction(null) as ScriptSequenceAction
        brick.addActionToSequence(sprite, sequence)
        return sequence
    }

    private fun run(vararg bricks: Brick) = bricks.forEach { start(it).act(0f) }

    private fun text(value: String) = Formula(value)

    private fun pointsFormula() = Formula(FormulaElement(ElementType.USER_VARIABLE, "points", null))

    @Test
    fun `a bar follows its variable`() {
        run(ShowUiBarBrick(text("life"), pointsFormula(), Formula(200), Formula(10), Formula(20)))
        val bar = ui.find("life")!!
        assertEquals(UiKind.BAR, bar.kind)
        assertEquals(10f, bar.x, 0f)
        assertEquals(20f, bar.y, 0f)
        ui.onFrame(1f)
        assertEquals(30.0, bar.value, 0.0)
        points.value = 150.0
        ui.onFrame(1f)
        assertEquals(150.0, bar.value, 0.0)
        assertEquals(200.0, bar.max, 0.0)
    }

    @Test
    fun `switches and sliders change their variable`() {
        run(
            ShowUiSwitchBrick(text("switch"), Formula(0), Formula(300)).apply { userVariable = points },
            ShowUiSliderBrick(text("slider"), Formula(0), Formula(10), Formula(0), Formula(-300)).apply { userVariable = points }
        )
        points.value = 0.0
        ui.onFrame(1f)
        assertTrue(ui.touchDown(0, 0f, 300f))
        ui.touchUp(0, 0f, 300f)
        assertEquals(1.0, points.value as Double, 0.0)
        assertTrue(ui.touchDown(0, 5000f, -300f) || ui.touchDown(0, 0f, -300f))
        ui.touchDragged(0, 5000f)
        assertEquals(10.0, points.value as Double, 0.0)
        ui.touchDragged(0, -5000f)
        assertEquals(0.0, points.value as Double, 0.0)
    }

    @Test
    fun `blocks change what an element looks like`() {
        run(
            ShowUiButtonBrick(text("b"), text("Play")), SetUiSizeBrick(text("b"), Formula(300), Formula(120)),
            SetUiColorBrick(text("b"), text("#FF0000"), UiPart.TEXT.name), SetUiStyleBrick(text("b"), UiStyle.GAME.name),
            AnimateUiBrick(text("b"), UiAnimation.SHAKE.name)
        )
        val button = ui.find("b")!!
        ui.onFrame(1f)
        assertEquals("Play", button.label())
        assertEquals(300f, button.width, 0f)
        assertEquals(120f, button.height, 0f)
        assertEquals(Color.RED, button.colors[UiPart.TEXT])
        assertEquals(UiStyle.GAME, button.style)
        assertEquals(UiAnimation.SHAKE, button.animation)
        run(SetUiVisibleBrick(text("b"), UiVisibility.HIDE.name))
        assertFalse(button.isVisible)
        assertFalse(ui.touchDown(0, 0f, 0f))
    }

    @Test
    fun `gliding holds the script until the element has arrived`() {
        run(ShowUiPanelBrick(text("p")))
        val glide = start(GlideUiBrick(text("p"), Formula(100), Formula(-50), Formula(1)))
        assertFalse(glide.act(0f))
        ui.onFrame(0.5f)
        assertFalse(glide.act(0f))
        assertTrue(ui.find("p")!!.x in 1f..99f)
        ui.onFrame(0.6f)
        assertTrue(glide.act(0f))
        assertEquals(100f, ui.find("p")!!.x, 0f)
        assertEquals(-50f, ui.find("p")!!.y, 0f)
    }

    @Test
    fun `one or all elements are removed`() {
        run(ShowUiTextBrick(text("a")), ShowUiCounterBrick(text("b")), ShowUiTimerBrick(text("c")), ShowUiRingBrick(text("d")), ShowUiIconsBrick(text("e")))
        run(RemoveUiBrick(text("a")))
        assertNull(ui.find("a"))
        assertNotNull(ui.find("b"))
        run(RemoveUiBrick(text("x"), RemoveUiBrick.ALL), ShowUiMessageBrick(text("hello"), Formula(2)))
        assertNull(ui.find("b"))
        assertEquals("hello", ui.messages.single().text)
        ui.onFrame(1f)
        ui.onFrame(1f)
        ui.onFrame(1f)
        ui.onFrame(1f)
        assertTrue(ui.isEmpty)
    }

    @Test
    fun `a picture needs a look of the object`() {
        val look = LookData("look", File("look.png"))
        run(ShowUiPictureBrick(look, text("p")))
        assertNull(ui.find("p"))
        sprite.lookList.add(look)
        run(ShowUiPictureBrick(look, text("p")))
        assertEquals(File("look.png"), ui.find("p")!!.picture!!.file)
    }

    @Test
    fun `blocks for unknown IDs do nothing`() {
        run(
            SetUiSizeBrick(text("?")), GlideUiBrick(text("?")), SetUiColorBrick(text("?")), SetUiStyleBrick(text("?")),
            AnimateUiBrick(text("?")), SetUiVisibleBrick(text("?")), RemoveUiBrick(text("?"))
        )
        assertTrue(start(GlideUiBrick(text("?"))).act(0f))
        assertTrue(ui.isEmpty)
    }

    @Test
    fun `every block is saved and loaded`() {
        val xstream = XstreamSerializer.getInstance().xstream
        val bricks = CategoryBricksFactory().setupUiCategoryList()
        assertEquals(20, bricks.map { it.javaClass }.distinct().size)
        bricks.filterNot { it is WhenUiBrick }.forEach { brick ->
            val xml = xstream.toXML(brick)
            assertTrue(xml, xml.startsWith("<brick type=\"${brick.javaClass.simpleName}\">"))
            val loaded = xstream.unmarshal(DomDriver().createReader(StringReader(xml)))
            assertEquals(brick.javaClass, loaded.javaClass)
            assertEquals(xml, xstream.toXML(loaded))
        }
    }

    @Test
    fun `a copy has its own formulas`() {
        val brick = ShowUiBarBrick(text("a"))
        val copy = brick.clone() as ShowUiBarBrick
        copy.setFormulaWithBrickField(BrickField.UI_ID, text("b"))
        run(brick)
        assertNotNull(ui.find("a"))
    }
}

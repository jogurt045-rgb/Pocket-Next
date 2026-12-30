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
import com.badlogic.gdx.math.Vector3
import com.thoughtworks.xstream.io.xml.DomDriver
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.content.ActionFactory
import org.catrobat.catroid.content.Project
import org.catrobat.catroid.content.Scene
import org.catrobat.catroid.content.Sprite
import org.catrobat.catroid.content.StartScript
import org.catrobat.catroid.content.actions.ScriptSequenceAction
import org.catrobat.catroid.content.bricks.*
import org.catrobat.catroid.content.bricks.IfLogicBeginBrick
import org.catrobat.catroid.content.bricks.WaitBrick
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.formulaeditor.FormulaElement
import org.catrobat.catroid.formulaeditor.Functions
import org.catrobat.catroid.gamepad.GamepadStick
import org.catrobat.catroid.io.XstreamSerializer
import org.catrobat.catroid.stage.StageActivity
import org.catrobat.catroid.stage.StageListener
import org.catrobat.catroid.stage.joystick.JoystickController
import org.catrobat.catroid.stage.three.CameraTouch
import org.catrobat.catroid.stage.three.World3DFunctions
import org.catrobat.catroid.stage.three.WorldController
import org.catrobat.catroid.stage.three.usesWorld3D
import org.catrobat.catroid.test.MockUtil
import org.catrobat.catroid.test.three.NoGraphics
import org.catrobat.catroid.three.Appearance
import org.catrobat.catroid.three.Behavior
import org.catrobat.catroid.three.Graphics3D
import org.catrobat.catroid.three.ModelSource
import org.catrobat.catroid.three.Placement
import org.catrobat.catroid.three.SceneContent
import org.catrobat.catroid.three.SceneFile
import org.catrobat.catroid.three.model.Models
import org.catrobat.catroid.three.model.Shape
import org.catrobat.catroid.ui.fragment.CategoryBricksFactory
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
import org.junit.runners.JUnit4
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import java.io.StringReader

@RunWith(JUnit4::class)
class World3DBricksTest {
    @get:Rule
    val graphics = NoGraphics()

    @get:Rule
    val folder = TemporaryFolder()

    private val joysticks = mock(JoystickController::class.java)
    private val controller = WorldController(joysticks, { _, value -> value.set(0f, 1f) }) {
        ModelSource { it.shape?.let(Models::create) ?: Models.create(Shape.CUBE).takeIf { _ -> it.file == "hero" } }
    }
    private val world get() = controller.world
    private val scene = mock(Scene::class.java)
    private var oldListener: StageListener? = null

    @Before
    fun setUp() {
        val project = Project(MockUtil.mockContextForProject(), "test")
        ProjectManager.getInstance().currentProject = project
        ProjectManager.getInstance().currentlyPlayingScene = project.defaultScene
        `when`(scene.name).thenReturn("Scene")
        `when`(scene.directory).thenReturn(folder.root)
        oldListener = StageActivity.stageListener
        val listener = mock(StageListener::class.java)
        `when`(listener.worldController).thenReturn(controller)
        StageActivity.stageListener = listener
        controller.startScene(scene, 1080f, 1920f)
    }

    @After
    fun tearDown() {
        StageActivity.stageListener = oldListener
    }

    private fun run(vararg bricks: Brick, seconds: Float = 0f) {
        val sprite = Sprite("test")
        for (brick in bricks) {
            val sequence = ActionFactory.createScriptSequenceAction(null) as ScriptSequenceAction
            brick.addActionToSequence(sprite, sequence)
            sequence.act(seconds)
        }
    }

    private fun text(value: String) = Formula(value)

    @Test
    fun `objects are added, copied and removed by ID`() {
        run(Add3DFileBrick(text("a"), text("hero"), Formula(1), Formula(2), Formula(3)), Add3DShapeBrick(text("b")))
        assertEquals(Vector3(1f, 2f, 3f), world.find("a")?.position)
        run(Copy3DObjectBrick(text("a"), text("c")))
        assertEquals(Vector3(1f, 2f, 3f), world.find("c")?.position)
        run(Remove3DObjectBrick(text("a")))
        assertEquals(setOf("b", "c"), world.objects.map { it.id }.toSet())
        run(RemoveAll3DObjectsBrick())
        assertTrue(world.objects.isEmpty())
        assertFalse(controller.isUsed)
    }

    @Test
    fun `blocks change what their object looks like`() {
        run(Add3DShapeBrick(text("a")), Set3DVisibleBrick(text("a"), Set3DVisibleBrick.HIDE))
        val item = world.find("a")!!
        assertFalse(item.isVisible)
        run(
            Set3DVisibleBrick(text("a"), Set3DVisibleBrick.SHOW), Set3DSizeBrick(text("a"), Formula(50)),
            Set3DColorBrick(text("a"), text("#FF0000")), Set3DTransparencyBrick(text("a"), Formula(25)),
            Set3DBehaviorBrick(text("a"), Behavior.FALLING.name), Set3DVelocityBrick(text("a"), Formula(1), Formula(2), Formula(3))
        )
        assertTrue(item.isVisible)
        assertEquals(50f, item.size, 0f)
        assertEquals(Color(1f, 0f, 0f, 0.75f).toString(), item.color.toString())
        assertEquals(Behavior.FALLING, item.behavior)
        assertEquals(Vector3(1f, 2f, 3f), item.velocity)
    }

    @Test
    fun `blocks move and turn their object`() {
        run(Add3DShapeBrick(text("a")), Place3DObjectBrick(text("a"), Formula(1), Formula(0), Formula(0)))
        val item = world.find("a")!!
        run(Change3DPositionBrick(text("a"), Formula(1), Formula(1), Formula(1)))
        assertEquals(Vector3(2f, 1f, 1f), item.position)
        run(Set3DRotationBrick(text("a"), Formula(0), Formula(90), Formula(0)), Move3DForwardBrick(text("a"), Formula(2)))
        assertTrue("${item.position}", item.position.epsilonEquals(4f, 1f, 1f, NEAR))
        run(Turn3DObjectBrick(text("a"), Formula(0), Formula(15), Formula(0)))
        assertEquals(105f, item.rotation.y, NEAR)
        run(Glide3DObjectBrick(text("a"), Formula(1), Formula(0), Formula(1), Formula(1)), seconds = 0.5f)
        assertTrue("${item.position}", item.position.epsilonEquals(2f, 1f, 1f, NEAR))
        run(Glide3DObjectBrick(text("a"), Formula(1), Formula(0), Formula(0), Formula(0)), seconds = 1f)
        assertTrue("${item.position}", item.position.epsilonEquals(0f, 0f, 0f, NEAR))
    }

    @Test
    fun `blocks for the world change it and reset shows what was placed`() {
        SceneFile(folder.root).save(SceneContent(listOf(Placement("placed", Appearance(Shape.CONE), Vector3(5f, 0f, 0f)))))
        controller.startScene(scene, 1080f, 1920f)
        assertEquals(5f, world.find("placed")!!.position.x, 0f)

        run(
            Set3DSkyBrick(text("#0000FF")), Set3DShadowsBrick(Set3DShadowsBrick.OFF),
            Set3DGraphicsBrick(Graphics3D.REALISTIC_MAX.name),
            Place3DObjectBrick(text("placed"), Formula(0), Formula(0), Formula(0)), Add3DShapeBrick(text("new"))
        )
        assertEquals(Color.BLUE, world.sky)
        assertFalse(world.hasShadows)
        assertEquals(Graphics3D.REALISTIC_MAX, world.graphics)
        run(Reset3DWorldBrick())
        assertEquals(listOf("placed"), world.objects.map { it.id })
        assertEquals(5f, world.find("placed")!!.position.x, 0f)
        assertNull(world.sky)
        assertEquals(Graphics3D.CARTOON, world.graphics)
    }

    @Test
    fun `the joystick is shown and walks`() {
        run(Add3DShapeBrick(text("a")), Move3DWithJoystickBrick(text("a"), Formula(4)))
        verify(joysticks).show(GamepadStick.LEFT)
        repeat(60) { controller.onFrame(1f / 60) }
        assertTrue("${world.find("a")!!.position}", world.find("a")!!.position.z < -2f)
    }

    @Test
    fun `the player turns the camera with a finger and it can be switched off`() {
        `when`(com.badlogic.gdx.Gdx.graphics.width).thenReturn(1000)
        `when`(com.badlogic.gdx.Gdx.graphics.height).thenReturn(2000)
        val touch = CameraTouch(controller)
        fun drag() {
            assertFalse(touch.touchDown(500, 500, 0, 0))
            assertFalse(touch.touchDown(100, 100, 1, 0))
            assertFalse(touch.touchDragged(900, 900, 1))
            assertFalse(touch.touchDragged(1000, 500, 0))
            assertFalse(touch.touchUp(1000, 500, 0, 0))
        }
        val before = Vector3(world.camera.position)
        drag()
        assertEquals(before, world.camera.position)
        run(Turn3DCameraWithFingerBrick())
        drag()
        // Half of the screen is a quarter turn, so the camera now looks to the right from the left side.
        assertTrue("${world.camera.position}", world.camera.position.epsilonEquals(-8f, 3f, 0f, NEAR))
        run(Turn3DCameraWithFingerBrick(state = Turn3DCameraWithFingerBrick.OFF))
        drag()
        assertTrue("${world.camera.position}", world.camera.position.epsilonEquals(-8f, 3f, 0f, NEAR))
    }

    @Test
    fun `blocks turn the camera by degrees and with a joystick`() {
        run(Add3DShapeBrick(text("a")), Turn3DCameraBrick(Formula(90), Formula(0)))
        assertTrue("${world.camera.position}", world.camera.position.epsilonEquals(-8f, 3f, 0f, NEAR))
        // The stick of this test always points up.
        run(Turn3DCameraWithJoystickBrick(Formula(10)))
        verify(joysticks).show(GamepadStick.RIGHT)
        repeat(60) { controller.onFrame(1f / 60) }
        val length = kotlin.math.sqrt(68f)
        val wanted = 1 + length * com.badlogic.gdx.math.MathUtils.sinDeg(14.036f - 10f)
        assertEquals(wanted, world.camera.position.y, 0.05f)
        run(Turn3DCameraWithJoystickBrick(Formula(0)))
        controller.onFrame(1f)
        assertEquals(wanted, world.camera.position.y, 0.05f)
    }

    @Test
    fun `a joystick turns an object until the speed is 0`() {
        run(Add3DShapeBrick(text("a")), Turn3DWithJoystickBrick(text("a"), Formula(60)))
        verify(joysticks).show(GamepadStick.RIGHT)
        // The stick of this test always points up, and the camera looks to -z.
        repeat(60) { controller.onFrame(1f / 60) }
        val item = world.find("a")!!
        assertEquals(-60f, item.rotation.x, 0.5f)
        run(Turn3DWithJoystickBrick(text("a"), Formula(0)))
        controller.onFrame(1f / 60)
        assertEquals(-60f, item.rotation.x, 0.5f)
    }

    @Test
    fun `the camera looks from above`() {
        run(Add3DShapeBrick(text("a")), TopDown3DCameraBrick(text("a"), Formula(12), Formula(0)))
        controller.onFrame(0.01f)
        val camera = world.camera
        assertEquals(12f, camera.position.y - camera.target.y, NEAR)
        assertEquals(0f, camera.position.x, NEAR)
        run(TopDown3DCameraBrick(text("nobody"), Formula(3)))
        assertEquals(world.find("a"), camera.followed)
    }

    @Test
    fun `an object is kept at a position whose formula changes`() {
        val behind = Formula(FormulaElement(FormulaElement.ElementType.FUNCTION, Functions.THREE_X.name, null, FormulaElement(FormulaElement.ElementType.STRING, "a", null), null))
        run(Add3DShapeBrick(text("a")), Add3DShapeBrick(text("b")), Keep3DObjectBrick(text("b"), behind, Formula(3), Formula(1)))
        val (a, b) = listOf("a", "b").map { world.find(it)!! }
        a.velocity.x = 6f
        repeat(10) {
            controller.onFrame(1f / 60)
            assertEquals(a.position.x, b.position.x, 0f)
        }
        assertEquals(1f, a.position.x, NEAR)
        assertEquals(3f, b.position.y, 0f)
        run(Place3DObjectBrick(text("b"), Formula(-4), Formula(0), Formula(0)))
        controller.onFrame(1f / 60)
        assertEquals(-4f, b.position.x, 0f)
    }

    @Test
    fun `only projects with 3D objects get smooth edges`() {
        val project = mock(Project::class.java)
        val script = StartScript().apply { addBrick(WaitBrick(1)) }
        `when`(project.sceneList).thenReturn(listOf(scene))
        `when`(scene.spriteList).thenReturn(listOf(Sprite("test").apply { addScript(script) }))
        assertFalse(usesWorld3D(project))
        script.addBrick(IfLogicBeginBrick().apply { addBrickToIfBranch(Add3DShapeBrick(text("a"))) })
        assertTrue(usesWorld3D(project))
    }

    @Test
    fun `a chosen position is taken over`() {
        val brick = Place3DObjectBrick(text("a"))
        assertTrue(brick.hasOnlyNumbers())
        brick.setPosition(floatArrayOf(-2.5f, 3f, 0.1f))
        assertTrue(brick.hasOnlyNumbers())
        run(Add3DShapeBrick(text("a")), brick)
        assertTrue("${world.find("a")!!.position}", world.find("a")!!.position.epsilonEquals(-2.5f, 3f, 0.1f, 0.0001f))
        assertFalse(Place3DObjectBrick(text("a"), text("b")).hasOnlyNumbers())
    }

    @Test
    fun `blocks for unknown IDs do nothing`() {
        val bricks = CategoryBricksFactory().setupThreeCategoryList("nobody", "nothing")
        run(*bricks.filterNot { it is Add3DShapeBrick || it is Add3DFileBrick }.toTypedArray(), seconds = 1f)
        assertTrue(world.objects.isEmpty())
    }

    @Test
    fun `formulas know the objects`() {
        assertEquals(0.0, ask(Functions.THREE_X, "a"), 0.0)
        run(
            Add3DShapeBrick(text("a")), Place3DObjectBrick(text("a"), Formula(3), Formula(4), Formula(5)),
            Add3DShapeBrick(text("7")), Place3DObjectBrick(text("7"), Formula(3), Formula(4), Formula(9)),
            Set3DRotationBrick(text("a"), Formula(0), Formula(30), Formula(0))
        )
        assertEquals(listOf(3.0, 4.0, 5.0, 30.0), listOf(Functions.THREE_X, Functions.THREE_Y, Functions.THREE_Z, Functions.THREE_DIRECTION).map { ask(it, "a") })
        assertEquals(4.0, ask(Functions.THREE_DISTANCE, "a", 7.0), 0.01)
        assertEquals(0.0, ask(Functions.THREE_TOUCHES, "a", "7"), 0.0)
        run(Place3DObjectBrick(text("7"), Formula(3), Formula(4), Formula(6)))
        assertEquals(1.0, ask(Functions.THREE_TOUCHES, "a", "7"), 0.0)
        assertEquals(0.0, ask(Functions.THREE_ON_GROUND, "a"), 0.0)
        assertEquals(0.0, ask(Functions.THREE_X, "nobody"), 0.0)
        assertEquals(0.0, ask(Functions.THREE_DISTANCE, "a", null), 0.0)
    }

    private fun ask(function: Functions, vararg arguments: Any?) = World3DFunctions.interpret(function, arguments.toList()) as Double

    @Test
    fun `every block is saved and loaded`() {
        val xstream = XstreamSerializer.getInstance().xstream
        val bricks = CategoryBricksFactory().setupThreeCategoryList("hero", "model")
        assertEquals(38, bricks.map { it.javaClass }.distinct().size)
        bricks.forEach { brick ->
            val xml = xstream.toXML(brick)
            assertTrue(xml, xml.startsWith("<brick type=\"${brick.javaClass.simpleName}\">"))
            val loaded = xstream.unmarshal(DomDriver().createReader(StringReader(xml)))
            assertEquals(brick.javaClass, loaded.javaClass)
            assertEquals(xml, xstream.toXML(loaded))
        }
    }

    private companion object {
        const val NEAR = 0.01f
    }
}

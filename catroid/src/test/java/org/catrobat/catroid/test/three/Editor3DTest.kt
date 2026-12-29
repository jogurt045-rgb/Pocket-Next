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
package org.catrobat.catroid.test.three

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.Vector3
import org.catrobat.catroid.three.Appearance
import org.catrobat.catroid.three.Behavior
import org.catrobat.catroid.three.ModelSource
import org.catrobat.catroid.three.Placement
import org.catrobat.catroid.three.SceneContent
import org.catrobat.catroid.three.editor.Editor3D
import org.catrobat.catroid.three.editor.EditorState
import org.catrobat.catroid.three.model.Models
import org.catrobat.catroid.three.model.Shape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import org.mockito.Mockito.`when`

@RunWith(JUnit4::class)
class Editor3DTest {
    @get:Rule
    val graphics = NoGraphics()

    private var state = EditorState()
    private val files = mutableSetOf<String>()
    private lateinit var editor: Editor3D

    @Before
    fun setUp() {
        `when`(Gdx.graphics.height).thenReturn(HEIGHT)
        open(SceneContent())
    }

    private fun open(content: SceneContent) {
        editor = Editor3D(ModelSource { (it.shape ?: Shape.CUBE.takeIf { _ -> it.file in files })?.let(Models::create) }, content, Color.WHITE) { state = it }
        editor.resize(WIDTH, HEIGHT)
        editor.select(null)
    }

    @Test
    fun `added objects are selected and get their own IDs`() {
        repeat(2) { editor.add(Appearance(Shape.CUBE), "cube") }
        assertEquals(2, state.ids.distinct().size)
        assertEquals("cube", state.ids.first())
        assertEquals(state.ids.last(), state.selected?.id)
    }

    @Test
    fun `everything can be undone and redone`() {
        editor.add(Appearance(Shape.CUBE), "cube")
        editor.duplicate()
        editor.delete()
        val content = editor.content()
        while (state.canUndo) {
            editor.undo()
        }
        assertTrue(state.ids.isEmpty())
        while (state.canRedo) {
            editor.redo()
        }
        assertEquals(content, editor.content())
    }

    @Test
    fun `exact values are taken over`() {
        editor.add(Appearance(Shape.CUBE), "cube")
        val wanted = Placement(
            "box", Appearance(Shape.CUBE), Vector3(1f, 2f, 3f), Vector3(10f, 20f, 30f), 70f, Color(Color.RED), Behavior.FALLING
        )
        editor.replaceSelected(wanted)
        assertEquals(wanted, state.selected)
        assertEquals(listOf(wanted), editor.content().objects)
        editor.undo()
        assertEquals(listOf("cube"), state.ids)
    }

    @Test
    fun `an ID of another object is not taken over`() {
        editor.add(Appearance(Shape.CUBE), "first")
        editor.add(Appearance(Shape.CUBE), "second")
        editor.replaceSelected(state.selected!!.copy(id = "first"))
        assertEquals(listOf("first", "second"), state.ids)
    }

    @Test
    fun `objects without their file are kept`() {
        val missing = Placement("hero", Appearance("lost file"), Vector3(1f, 0f, 0f))
        open(SceneContent(listOf(missing)))
        assertTrue(state.ids.isEmpty())
        editor.add(Appearance(Shape.CUBE), "cube")
        assertEquals(setOf("cube", "hero"), editor.content().objects.map { it.id }.toSet())
    }

    @Test
    fun `objects are shown as soon as their file is there`() {
        val hero = Placement("hero", Appearance("hero file"), Vector3(1f, 0f, 0f))
        open(SceneContent(listOf(hero)))
        editor.showHidden()
        assertTrue(state.ids.isEmpty())
        files.add("hero file")
        editor.showHidden()
        assertEquals(listOf("hero"), state.ids)
        assertEquals(listOf(hero), editor.content().objects)
        assertFalse(state.canUndo)
    }

    @Test
    fun `an object that cannot be added is nothing to undo`() {
        editor.add(Appearance("lost file"), "hero")
        assertFalse(state.canUndo)
    }

    @Test
    fun `new objects do not get the ID of one without its file`() {
        open(SceneContent(listOf(Placement("hero", Appearance("lost file")))))
        editor.add(Appearance(Shape.CUBE), "hero")
        assertEquals(2, editor.content().objects.map { it.id }.distinct().size)
    }

    @Test
    fun `dropped objects stand on the one below`() {
        editor.add(Appearance(Shape.CUBE), "floor")
        editor.replaceSelected(state.selected!!.copy(position = Vector3()))
        editor.add(Appearance(Shape.CUBE), "box")
        editor.replaceSelected(state.selected!!.copy(position = Vector3(0f, 7f, 0f)))
        editor.drop()
        assertEquals(2f, state.selected!!.position.y, 0.05f)
    }

    @Test
    fun `a tap selects and a tap next to it selects nothing`() {
        editor.add(Appearance(Shape.CUBE), "cube")
        editor.select(null)
        editor.showStart()
        editor.resize(WIDTH, HEIGHT)
        tap(WIDTH / 2, HEIGHT / 2)
        assertEquals("cube", state.selected?.id)
        tap(2, 2)
        assertNull(state.selected)
    }

    @Test
    fun `the view becomes the start of the stage and the sky can be removed`() {
        editor.setSky(Color.BLUE)
        assertTrue(state.hasSky)
        editor.setSky(null)
        assertFalse(state.hasSky)
        val before = editor.content().camera
        editor.touchDown(5, 5, 0, 0)
        editor.touchDragged(200, 60, 0)
        editor.touchUp(200, 60, 0, 0)
        assertEquals(before, editor.content().camera)
        editor.useViewAsStart()
        assertFalse(before.epsilonEquals(editor.content().camera, 0.1f))
    }

    @Test
    fun `only the pinned object can be moved`() {
        open(SceneContent(listOf(Placement("other", Appearance(Shape.CUBE), Vector3(1.5f, 0f, 0f)))))
        editor.pin(Placement("a", Appearance("missing"), Vector3(0f, 0f, 0f), size = 50f))
        editor.resize(WIDTH, HEIGHT)
        assertEquals("a", state.selected?.id)
        tap(2, 2)
        assertEquals("a", state.selected?.id)
        tap(WIDTH * 3 / 4, HEIGHT / 2)
        assertEquals("a", state.selected?.id)
        editor.touchDown(WIDTH / 2, HEIGHT / 2, 0, 0)
        editor.touchDragged(WIDTH / 4, HEIGHT / 2, 0)
        editor.touchUp(WIDTH / 4, HEIGHT / 2, 0, 0)
        assertTrue("${state.selected}", state.selected!!.position.x < -0.4f)
        assertEquals(1.5f, editor.content().objects.first { it.id == "other" }.position.x, 0f)
    }

    private fun tap(x: Int, y: Int) {
        editor.touchDown(x, y, 0, 0)
        editor.touchUp(x, y, 0, 0)
    }

    private companion object {
        const val WIDTH = 800
        const val HEIGHT = 1000
    }
}

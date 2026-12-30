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

import com.badlogic.gdx.Files
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.files.FileHandle
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.Vector3
import org.catrobat.catroid.three.Appearance
import org.catrobat.catroid.three.Behavior
import org.catrobat.catroid.three.FollowMode
import org.catrobat.catroid.three.Look3D
import org.catrobat.catroid.three.Object3D
import org.catrobat.catroid.three.Placement
import org.catrobat.catroid.three.SceneContent
import org.catrobat.catroid.three.SceneFile
import org.catrobat.catroid.three.Stick
import org.catrobat.catroid.three.StickTurn
import org.catrobat.catroid.three.World3D
import org.catrobat.catroid.three.model.Shape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import java.io.File

@RunWith(JUnit4::class)
class World3DTest {
    @get:Rule
    val graphics = NoGraphics()

    @get:Rule
    val folder = TemporaryFolder()

    private val world = Samples.world()

    private fun add(id: String, shape: Shape, behavior: Behavior, x: Float = 0f, y: Float = 0f, z: Float = 0f) =
        world.add(Placement(id, Appearance(shape), Vector3(x, y, z), behavior = behavior))!!

    private fun run(seconds: Float) = repeat((seconds * FRAMES).toInt()) { world.update(1f / FRAMES) }

    @Test
    fun `falling objects land on solid ones`() {
        add("floor", Shape.CUBE, Behavior.SOLID)
        val ball = add("ball", Shape.SPHERE, Behavior.FALLING, y = 5f)
        assertFalse(ball.isOnGround)
        run(2f)
        assertEquals(2f, ball.position.y, NEAR)
        assertTrue(ball.isOnGround)
        assertTrue(world.physics.touches(ball, world.find("floor")!!))
    }

    @Test
    fun `falling objects land on the ground of the world`() {
        val ball = add("ball", Shape.SPHERE, Behavior.FALLING, y = 5f)
        world.setGravity(20f, 1f)
        run(2f)
        assertEquals(1f, ball.position.y, NEAR)
    }

    @Test
    fun `objects without behavior stay where they are`() {
        val ball = add("ball", Shape.SPHERE, Behavior.NONE, y = 5f)
        run(1f)
        assertEquals(5f, ball.position.y, 0f)
    }

    @Test
    fun `jump reaches its height and only works on the ground`() {
        val ball = add("ball", Shape.SPHERE, Behavior.FALLING)
        run(0.2f)
        world.jump(ball, 2f)
        var highest = 0f
        repeat(FRAMES) {
            world.update(1f / FRAMES)
            world.jump(ball, 2f)
            highest = maxOf(highest, ball.position.y)
        }
        assertEquals(2f, highest, 0.15f)
    }

    @Test
    fun `walls stop walking objects`() {
        add("wall", Shape.CUBE, Behavior.SOLID, z = -4f)
        val hero = add("hero", Shape.SPHERE, Behavior.FALLING)
        world.walk(hero, Stick { it.set(0f, 1f) }, 4f)
        run(3f)
        assertTrue("${hero.position}", hero.position.z in -2.1f..-1.5f)
        assertTrue(world.physics.touches(hero, world.find("wall")!!))
    }

    @Test
    fun `the stick walks away from the camera and objects look where they go`() {
        val hero = add("hero", Shape.SPHERE, Behavior.FALLING)
        world.walk(hero, Stick { it.set(0f, 1f) }, 2f)
        run(1f)
        assertTrue("${hero.position}", hero.position.z < -1f)
        assertTrue(hero.forward(Vector3()).z < -0.9f)
        world.walk(hero, Stick { it.set(0f, 1f) }, 0f)
        run(0.5f)
        val place = hero.position.z
        run(1f)
        assertEquals(place, hero.position.z, NEAR)
    }

    @Test
    fun `a ray through the middle of the screen finds the nearest object`() {
        add("back", Shape.CUBE, Behavior.NONE, z = -5f)
        val front = add("front", Shape.CUBE, Behavior.NONE)
        world.camera.place(0f, 1f, 8f)
        world.camera.lookAt(0f, 1f, 0f)
        world.update(0.01f)
        assertSame(front, world.pick(world.ray(0f, 0f)))
        assertNull(world.pick(world.ray(0f, 0.99f)))
        front.isVisible = false
        assertEquals("back", world.pick(world.ray(0f, 0f))?.id)
    }

    @Test
    fun `copies and new names keep everything else`() {
        val box = add("box", Shape.CUBE, Behavior.SOLID, x = 3f)
        box.size = 50f
        assertEquals(box.toPlacement().copy(id = "copy"), world.copy("box", "copy")!!.toPlacement())
        val placement = box.toPlacement()
        assertEquals(placement.copy(id = "new"), world.rename("box", "new")!!.toPlacement())
        assertNull(world.find("box"))
        assertEquals(listOf("new", "copy"), world.objects.map { it.id })
    }

    @Test
    fun `an object with a used ID replaces the old one`() {
        add("box", Shape.CUBE, Behavior.SOLID)
        add("box", Shape.CONE, Behavior.NONE)
        assertEquals(1, world.objects.size)
        assertEquals(Shape.CONE, world.find("box")?.appearance?.shape)
    }

    @Test
    fun `objects whose model is missing are not added`() {
        assertNull(world.add("x", Appearance("nothing")))
        assertTrue(world.objects.isEmpty())
    }

    @Test
    fun `scenes are saved and loaded`() {
        val content = SceneContent(
            listOf(
                Placement("cube \"1\"", Appearance(Shape.CUBE), Vector3(1f, 2f, 3f), Vector3(0f, 90f, 0f), 50f, Color(1f, 0f, 0f, 1f), Behavior.FALLING),
                Placement("Герой", Appearance("hero"), animation = "Walk")
            ),
            Vector3(1f, 2f, 3f), Vector3(4f, 5f, 6f), Color(0f, 0f, 1f, 1f)
        )
        val file = SceneFile(folder.root)
        assertFalse(file.exists())
        assertEquals(SceneContent(), file.load())
        file.save(content)
        assertTrue(file.exists())
        assertEquals(content, file.load())
        assertEquals(listOf(SceneFile.NAME), folder.root.list()?.toList())
    }

    @Test
    fun `damaged scenes are empty`() {
        for (text in listOf("", "{", "[]", "3", "{objects:3}", "{objects:[{id:x}],sky:zz}", "{camera:[1,2]}")) {
            File(folder.root, SceneFile.NAME).writeText(text)
            assertTrue(text, SceneFile(folder.root).load().objects.isEmpty())
        }
        assertNotNull(SceneFile(folder.root).load().camera)
    }

    private fun view(world: org.catrobat.catroid.three.World3D) = Vector3(world.camera.target).sub(world.camera.position).nor()

    @Test
    fun `a camera that follows stays on the side it was turned to`() {
        val world = Samples.world()
        val item = world.add("a", Appearance(Shape.CUBE))!!
        world.camera.follow(item, 6f, 3f, FollowMode.BEHIND)
        world.update(0.01f)
        val distance = world.camera.position.dst(world.camera.target)
        assertTrue("${view(world)}", view(world).z > 0.8f)
        // The object looks to +z, where +x is on the left.
        world.camera.turn(90f, 0f)
        repeat(FRAMES) { world.update(0.05f) }
        assertTrue("${view(world)}", view(world).x < -0.8f)
        item.rotation.y = 180f
        item.position.x = 5f
        // Blocks in a loop do not turn the camera back.
        world.camera.follow(item, 6f, 3f, FollowMode.BEHIND)
        repeat(FRAMES * 2) { world.update(0.05f) }
        assertTrue("${view(world)}", view(world).x < -0.8f)
        assertEquals(distance, world.camera.position.dst(world.camera.target), NEAR)
        assertEquals(5f, world.camera.target.x, NEAR)
        world.camera.stopFollowing()
        world.camera.follow(item, 6f, 3f, FollowMode.BEHIND)
        repeat(FRAMES * 2) { world.update(0.05f) }
        assertTrue("${view(world)}", view(world).z < -0.8f)
    }

    /** Where a point of the world is in the picture, from -1 to 1. */
    private fun inPicture(world: org.catrobat.catroid.three.World3D, x: Float, z: Float) =
        world.camera.camera.run { Vector3(x, 0f, z).prj(combined) }

    private fun worldWithCamera() = Samples.world().apply {
        camera.place(0f, 0f, 10f)
        camera.lookAt(0f, 0f, 0f)
        update(0.01f)
    }

    private fun Object3D.pointAt(x: Float, y: Float, z: Float) = Vector3(x, y, z).mul(placement())

    @Test
    fun `the surface of an object follows the stick`() {
        val world = worldWithCamera()
        val item = world.add("a", Appearance(Shape.CUBE))!!
        val stick = com.badlogic.gdx.math.Vector2(1f, 0f)
        world.turn(item, Stick { it.set(stick) }, 90f, StickTurn.FREE)
        repeat(20) { world.update(0.05f) }
        assertTrue(item.pointAt(0f, 0f, 1f).epsilonEquals(1f, 0f, 0f, NEAR))
        // It still follows when the object was turned before.
        stick.set(0f, 1f)
        repeat(10) { world.update(0.05f) }
        assertTrue(item.pointAt(-1f, 0f, 0f).epsilonEquals(0f, 0.707f, 0.707f, NEAR))
        stick.setZero()
        val rest = Vector3(item.rotation)
        world.update(0.05f)
        assertEquals(rest, item.rotation)
    }

    @Test
    fun `an object can be turned over and over in small steps`() {
        val world = worldWithCamera()
        val item = world.add("a", Appearance(Shape.CUBE))!!
        item.rotation.set(0f, 30f, 0f)
        val before = item.pointAt(1f, 2f, 3f)
        world.turn(item, Stick { it.set(0.6f, 0.8f) }, 20f, StickTurn.FREE)
        repeat(180) { world.update(0.05f) }
        assertTrue("${item.pointAt(1f, 2f, 3f)}", item.pointAt(1f, 2f, 3f).dst(before) > 2f)
        repeat(180) { world.update(0.05f) }
        assertTrue("${item.pointAt(1f, 2f, 3f)}", item.pointAt(1f, 2f, 3f).epsilonEquals(before, NEAR))
    }

    @Test
    fun `an object looks to where the stick points while another stick walks`() {
        val world = worldWithCamera()
        val item = world.add("a", Appearance(Shape.CUBE))!!
        val aim = com.badlogic.gdx.math.Vector2(1f, 0f)
        world.walk(item, Stick { it.set(0f, 1f) }, 2f)
        world.turn(item, Stick { it.set(aim) }, 360f, StickTurn.POINT)
        world.update(0.05f)
        assertEquals("Not faster than wanted", 18f, item.rotation.y, 0.1f)
        repeat(20) { world.update(0.05f) }
        assertTrue(item.forward(Vector3()).epsilonEquals(1f, 0f, 0f, NEAR))
        assertTrue(item.velocity.z < -1.9f)
        aim.setZero()
        repeat(FRAMES) { world.update(0.05f) }
        assertTrue(item.forward(Vector3()).epsilonEquals(0f, 0f, -1f, NEAR))
    }

    @Test
    fun `a short flick of the stick is enough to aim`() {
        val world = worldWithCamera()
        val item = world.add("a", Appearance(Shape.CUBE))!!
        val aim = com.badlogic.gdx.math.Vector2(1f, 0f)
        val walk = com.badlogic.gdx.math.Vector2(0f, 0f)
        world.walk(item, Stick { it.set(walk) }, 2f)
        world.turn(item, Stick { it.set(aim) }, 900f, StickTurn.POINT)
        world.update(1f / FRAMES)
        aim.setZero()
        walk.set(0f, 1f)
        repeat(FRAMES / 10) { world.update(1f / FRAMES) }
        assertTrue(item.forward(Vector3()).epsilonEquals(1f, 0f, 0f, NEAR))
        repeat(FRAMES) { world.update(1f / FRAMES) }
        assertTrue(item.forward(Vector3()).epsilonEquals(0f, 0f, -1f, NEAR))
    }

    @Test
    fun `an attack goes to where the stick was aimed until its animation ends`() {
        val world = World3D({ Samples.load("arm.glb") }).apply {
            camera.place(0f, 0f, 10f)
            camera.lookAt(0f, 0f, 0f)
            update(0.01f)
        }
        val item = world.add("a", Appearance("arm"))!!
        val aim = com.badlogic.gdx.math.Vector2(1f, 0f)
        world.walk(item, Stick { it.set(0f, 1f) }, 2f)
        world.turn(item, Stick { it.set(aim) }, 900f, StickTurn.POINT)
        repeat(FRAMES) { world.update(1f / FRAMES) }
        aim.setZero()
        val animation = item.loaded.animations.first()
        item.play(animation, false)
        assertTrue(item.playsOnce)
        val seconds = item.loaded.model.getAnimation(animation).duration
        repeat((seconds * FRAMES * 0.8f).toInt()) { world.update(1f / FRAMES) }
        val aimed = item.forward(Vector3())
        assertTrue("$aimed", aimed.epsilonEquals(1f, 0f, 0f, NEAR))
        item.play(animation, false)
        repeat((seconds * FRAMES * 0.8f).toInt()) { world.update(1f / FRAMES) }
        assertTrue("It starts from the beginning", item.playsOnce)
        repeat((seconds * FRAMES).toInt() + FRAMES) { world.update(1f / FRAMES) }
        assertFalse(item.playsOnce)
        assertTrue(item.forward(Vector3()).epsilonEquals(0f, 0f, -1f, NEAR))
    }

    @Test
    fun `the look can be put into the shader of the library`() {
        val files = Gdx.files
        Gdx.files = mock(Files::class.java)
        `when`(Gdx.files.classpath(anyString())).thenAnswer { object : FileHandle(it.getArgument<String>(0), Files.FileType.Classpath) {} }
        val (cartoon, realistic) = try {
            listOf(false, true).map { Look3D.fragmentShader(it) }
        } finally {
            Gdx.files = files
        }
        listOf(cartoon, realistic).forEach { shader ->
            assertEquals(1, Regex("float getOldShadow\\(\\)").findAll(shader).count())
            assertTrue(shader.lastIndexOf("float getShadow()") > shader.indexOf("float getOldShadow()"))
        }
        assertTrue(cartoon.contains("float edge = 1.0 - NdotV;"))
        assertNotEquals(cartoon, realistic)
    }

    @Test
    fun `a stick can turn only one way`() {
        val world = worldWithCamera()
        val item = world.add("a", Appearance(Shape.CUBE))!!
        world.turn(item, Stick { it.set(0.5f, 0.5f) }, 100f, StickTurn.LEFT_RIGHT)
        world.update(0.05f)
        assertTrue(item.rotation.epsilonEquals(0f, 2.5f, 0f, NEAR))
        item.rotation.setZero()
        world.turn(item, Stick { it.set(0.5f, 0.5f) }, -100f, StickTurn.UP_DOWN)
        world.update(0.05f)
        assertTrue("${item.rotation}", item.rotation.epsilonEquals(2.5f, 0f, 0f, NEAR))
    }

    @Test
    fun `the camera looks straight down without turning the picture`() {
        val world = Samples.world()
        val item = world.add("a", Appearance(Shape.CUBE))!!
        world.camera.lookDown(item, 10f, 0f, turns = false)
        world.update(0.01f)
        assertTrue("${view(world)}", view(world).epsilonEquals(0f, -1f, 0f, NEAR))
        assertEquals(10f, world.camera.position.dst(world.camera.target), NEAR)
        assertTrue(inPicture(world, 1f, 0f).x > 0.05f)
        assertTrue(inPicture(world, 0f, -1f).y > 0.05f)
        val right = inPicture(world, 1f, 0f)
        item.rotation.y = 90f
        repeat(FRAMES) { world.update(0.05f) }
        assertTrue(right.epsilonEquals(inPicture(world, 1f, 0f), NEAR))
        // The picture also stays when the object is gone.
        world.camera.stopFollowing()
        world.update(0.05f)
        assertTrue(right.epsilonEquals(inPicture(world, 1f, 0f), NEAR))
    }

    @Test
    fun `the camera above can turn with the object, tilt and follow`() {
        val world = Samples.world()
        val item = world.add("a", Appearance(Shape.CUBE))!!
        item.rotation.y = 90f
        world.camera.lookDown(item, 10f, 0f, turns = true)
        world.update(0.01f)
        val front = item.forward(Vector3())
        assertTrue(inPicture(world, front.x, front.z).y > 0.05f)
        assertEquals(0f, inPicture(world, front.x, front.z).x, NEAR)

        item.position.x = 20f
        world.camera.lookDown(item, 5f, 30f, turns = false)
        repeat(FRAMES * 2) { world.update(0.05f) }
        assertEquals(20f, world.camera.target.x, NEAR)
        assertEquals(5f, world.camera.position.dst(world.camera.target), NEAR)
        assertTrue("${view(world)}", view(world).epsilonEquals(0f, -0.866f, -0.5f, NEAR))
    }

    @Test
    fun `the player can turn and tilt the camera above`() {
        val world = Samples.world()
        val item = world.add("a", Appearance(Shape.CUBE))!!
        world.camera.lookDown(item, 10f, 0f, turns = false)
        world.update(0.01f)
        world.camera.turn(90f, 0f)
        world.camera.lookDown(item, 10f, 0f, turns = false)
        world.update(0.01f)
        assertTrue("${view(world)}", view(world).epsilonEquals(0f, -1f, 0f, NEAR))
        assertTrue("Right is up now", inPicture(world, 1f, 0f).y > 0.05f)
        world.camera.turn(0f, 500f)
        world.update(0.01f)
        assertTrue("The camera stays above the ground", view(world).y < 0f)
    }

    @Test
    fun `one walks up in the picture with the stick up`() {
        val world = Samples.world()
        val item = world.add("a", Appearance(Shape.CUBE))!!
        world.camera.lookDown(item, 10f, 0f, turns = false)
        world.update(0.01f)
        world.camera.turn(90f, 0f)
        world.update(0.01f)
        world.walk(item, Stick { it.set(0f, 1f) }, 2f)
        world.update(0.05f)
        assertTrue("${item.velocity}", item.velocity.x > 1.9f)
        assertEquals(0f, item.velocity.z, NEAR)
    }

    @Test
    fun `one can look around with the eyes of an object but not over the head`() {
        val world = Samples.world()
        val item = world.add("a", Appearance(Shape.CUBE))!!
        world.camera.follow(item, 6f, 3f, FollowMode.EYES)
        world.camera.turn(90f, 0f)
        world.update(0.01f)
        assertTrue("${view(world)}", view(world).epsilonEquals(-1f, 0f, 0f, NEAR))
        repeat(20) { world.camera.turn(0f, 30f) }
        world.update(0.01f)
        assertTrue("${view(world)}", view(world).y > 0.9f && view(world).x < 0f)
        assertEquals(0f, item.rotation.y, 0f)
    }

    private companion object {
        const val FRAMES = 60
        const val NEAR = 0.05f
    }
}

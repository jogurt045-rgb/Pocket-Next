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

import com.badlogic.gdx.math.Vector3
import org.catrobat.catroid.three.Appearance
import org.catrobat.catroid.three.Object3D
import org.catrobat.catroid.three.model.LoadedModel
import org.catrobat.catroid.three.model.ModelException
import org.catrobat.catroid.three.model.ModelException.Problem
import org.catrobat.catroid.three.model.ModelFiles
import org.catrobat.catroid.three.model.ModelFormats
import org.catrobat.catroid.three.model.Models
import org.catrobat.catroid.three.model.Shape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(JUnit4::class)
class ModelsTest {
    @get:Rule
    val graphics = NoGraphics()

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `all formats show the same house`() {
        val expected = Samples.load("house.glb")
        assertTrue(expected.triangles.contains(Vector3(0f, 0.5f, 0f)) || expected.bounds.isValid)
        listOf("house.fbx", "house.obj").forEach { name -> assertSameSize(expected, Samples.load(name), name) }
    }

    private fun namesOf(name: String) =
        Models.animationNames(ModelFormats.open(name, Samples.file(name)) { null })

    @Test
    fun `the names of the animations are known without loading the model`() {
        listOf("house.glb", "house.fbx", "house.obj", "arm.glb", "arm.fbx").forEach { name ->
            assertEquals(name, Samples.load(name).animations, namesOf(name))
        }
        assertEquals(1, namesOf("arm.fbx").size)
        assertEquals(listOf("Bend"), namesOf("arm.glb"))
    }

    @Test
    fun `animations without their own name get one`() {
        val file = File(folder.root, "a.gltf")
        file.writeText("""{"animations":[{"name":"Walk"},{},{"name":"Walk"},{"name":" "}]}""")
        val names = Models.animationNames(ModelFormats.open(file.name, file) { null })
        assertEquals(listOf("Walk", "animation1", "Walk 2", "animation 4"), names)
        file.writeText("{]")
        assertThrows(ModelException::class.java) { Models.animationNames(ModelFormats.open(file.name, file) { null }) }
        file.writeBytes(ByteArray(3))
        assertThrows(ModelException::class.java) { Models.animationNames(ModelFormats.open("a.glb", file) { null }) }
    }

    @Test
    fun `models are two units big and stand on the ground`() {
        listOf("house.glb", "house.fbx", "house.obj", "arm.fbx").map { Samples.load(it) }.plus(Models.create(Shape.CONE)).forEach {
            assertEquals(Models.SIZE, maxOf(it.bounds.width, it.bounds.height, it.bounds.depth), TOLERANCE)
            assertEquals(0f, it.bounds.min.y, TOLERANCE)
        }
    }

    @Test
    fun `animations of FBX move the bones like those of GLB`() {
        val bends = listOf("arm.glb", "arm.fbx").map { name ->
            val model = Samples.load(name)
            assertEquals(name, 1, model.animations.size)
            val item = Object3D("arm", Appearance(name), model)
            item.play("1", false)
            repeat(FRAMES) { item.update(FRAME) }
            val names = generateSequence(item.scene.modelInstance.nodes.toList()) { level -> level.flatMap { it.children }.ifEmpty { null } }
            val upper = names.flatten().firstOrNull { it.id.startsWith("Upper") }
            assertNotNull("$name ${names.flatten().map { it.id }.toList()}", upper)
            val rotation = upper!!.globalTransform
            Vector3(0f, 1f, 0f).rot(rotation).nor()
        }
        assertTrue("${bends[0]}", kotlin.math.abs(bends[0].y) < BENT)
        assertTrue("$bends", bends[0].epsilonEquals(bends[1], BENT))
    }

    @Test
    fun `models with more bones than the graphics chip can do are split`() {
        val whole = Samples.load("arm.fbx")
        val split = Samples.load("arm.fbx", 1)
        assertSameSize(whole, split, "arm.fbx")
        split.model.nodes.forEach { node -> node.parts.forEach { assertTrue((it.bones?.size ?: 0) <= 1) } }
    }

    @Test
    fun `text FBX is understood`() {
        val file = write("box.fbx", TEXT_FBX.toByteArray())
        val model = Samples.load(file, NOTHING)
        assertEquals(2f, model.bounds.width, TOLERANCE)
        assertEquals(1f, model.bounds.height, TOLERANCE)
    }

    @Test
    fun `archives with a model and its files are opened`() {
        val archive = File(folder.root, "house.zip")
        ZipOutputStream(archive.outputStream()).use { zip ->
            listOf("house.obj", "house.mtl").forEach {
                zip.putNextEntry(ZipEntry("my house/$it"))
                zip.write(Samples.file(it).readBytes())
            }
        }
        assertTrue(ModelFormats.isModel("house.zip", archive))
        assertSameSize(Samples.load("house.obj"), Samples.load(archive, NOTHING), "house.zip")
    }

    @Test
    fun `archives without a model are no models`() {
        val archive = File(folder.root, "notes.zip")
        ZipOutputStream(archive.outputStream()).use { it.putNextEntry(ZipEntry("notes.txt")) }
        assertFalse(ModelFormats.isModel("notes.zip", archive))
    }

    @Test
    fun `an OBJ without its material and image files is shown and says what is missing`() {
        val file = write("plane.obj", OBJ.toByteArray())
        val alone = Samples.load(file, NOTHING)
        assertEquals(setOf("plane.mtl"), alone.missingImages)

        val withMaterial = Samples.load(file, { name -> if (name == "plane.mtl") MTL.toByteArray() else null })
        assertEquals(setOf("face.png"), withMaterial.missingImages)

        val complete = Samples.load(file, { if (it == "plane.mtl") MTL.toByteArray() else Samples.file("face.png").readBytes() })
        assertTrue(complete.missingImages.isEmpty())
    }

    @Test
    fun `a glTF without its data file names the file`() {
        val file = write(
            "x.gltf",
            """{"asset":{"version":"2.0"},"buffers":[{"uri":"x.bin","byteLength":36}],"bufferViews":[{"buffer":0,"byteLength":36}],
            "accessors":[{"bufferView":0,"componentType":5126,"count":3,"type":"VEC3"}],"scene":0,"scenes":[{"nodes":[0]}],
            "meshes":[{"primitives":[{"attributes":{"POSITION":0}}]}],"nodes":[{"mesh":0}]}""".toByteArray()
        )
        val exception = assertThrows(ModelException::class.java) { Samples.load(file, NOTHING) }
        assertEquals(Problem.MISSING_PART, exception.problem)
        assertEquals("x.bin", exception.detail)
    }

    @Test
    fun `damaged files are reported and never crash`() {
        for (name in listOf("house.glb", "house.fbx", "arm.fbx", "arm.glb")) {
            val bytes = Samples.file(name).readBytes()
            for (part in 0 until PARTS) {
                val damaged = write(name, bytes.copyOf(bytes.size * part / PARTS))
                assertThrows("$name $part", ModelException::class.java) { Samples.load(damaged, NOTHING) }
            }
            for (seed in 0 until SEEDS) {
                val random = java.util.Random(seed.toLong())
                val changed = bytes.copyOf().also { copy -> repeat(CHANGES) { copy[random.nextInt(copy.size)] = random.nextInt().toByte() } }
                try {
                    Samples.load(write(name, changed), NOTHING)
                } catch (expected: ModelException) {
                    assertEquals(name, Problem.UNREADABLE, expected.problem)
                }
            }
        }
    }

    private fun write(name: String, bytes: ByteArray) = File(folder.root, name).apply { writeBytes(bytes) }

    private fun assertSameSize(expected: LoadedModel, actual: LoadedModel, name: String) {
        assertTrue("$name ${expected.bounds} ${actual.bounds}", expected.bounds.min.epsilonEquals(actual.bounds.min, TOLERANCE))
        assertTrue("$name ${expected.bounds} ${actual.bounds}", expected.bounds.max.epsilonEquals(actual.bounds.max, TOLERANCE))
    }

    private companion object {
        const val TOLERANCE = 0.01f
        const val BENT = 0.05f
        const val FRAMES = 60
        const val FRAME = 1f / 30
        const val PARTS = 8
        const val SEEDS = 12
        const val CHANGES = 6
        val NOTHING = ModelFiles { null }
        const val OBJ = "mtllib plane.mtl\nv 0 0 0\nv 2 0 0\nv 2 1 0\nv 0 1 0\nvt 0 0\nvt 1 0\nvt 1 1\nvt 0 1\n" +
            "usemtl face\nf 1/1 2/2 3/3 4/4\n"
        const val MTL = "newmtl face\nKd 1 1 1\nmap_Kd face.png\n"
        val TEXT_FBX = """
            ; FBX 7.4.0 project file
            FBXHeaderExtension:  {
                FBXVersion: 7400
            }
            Objects:  {
                Geometry: 1, "Geometry::Box", "Mesh" {
                    Vertices: *12 {
                        a: 0,0,0,2,0,0,
                           2,1,0,0,1,0
                    }
                    PolygonVertexIndex: *4 {
                        a: 0,1,2,-4
                    }
                }
                Model: 2, "Model::Box", "Mesh" {
                    Version: 232
                }
            }
            Connections:  {
                C: "OO",2,0
                C: "OO",1,2
            }
        """.trimIndent()
    }
}

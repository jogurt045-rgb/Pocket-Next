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

package org.catrobat.catroid.test.projectfiles

import org.catrobat.catroid.io.ZipArchiver
import org.catrobat.catroid.io.endsWithProjectExtension
import org.catrobat.catroid.io.exportFileName
import org.catrobat.catroid.io.projectZipName
import org.catrobat.catroid.projectfiles.ProjectFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.io.File
import java.io.IOException
import java.io.InputStream

@RunWith(JUnit4::class)
class ProjectFilesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var project: File
    private lateinit var files: ProjectFiles

    @Before
    fun setUp() {
        project = folder.newFolder("project")
        files = ProjectFiles(project)
    }

    private fun ProjectFiles.put(id: String, name: String, content: String) = put(id, name, content.byteInputStream())

    @Test
    fun `finds files by their ID after the project was opened again`() {
        assertTrue(files.list().isEmpty())
        files.put("Intro", "my film.MP4", "film")
        files.put("notes", "notes.txt", "text")

        val opened = ProjectFiles(project)
        assertEquals(listOf("Intro", "notes"), opened.list().map { it.id })
        assertEquals("film", opened.find("intro")?.file?.readText())
        assertEquals(listOf(true, false), opened.list().map { it.isVideo })
        assertNull(opened.find("outro"))
    }

    @Test
    fun `ID that only differs in case is found exactly`() {
        files.put("a", "1.mp4", "small")
        files.put("A", "2.mp4", "big")
        assertEquals("big", files.find("A")?.file?.readText())
        assertEquals("small", files.find("a")?.file?.readText())
    }

    @Test
    fun `replacing keeps the ID and removes the old content`() {
        val old = files.put("intro", "old.mp4", "old").file
        files.put("intro", "new.webm", "new")

        assertEquals("new.webm", files.list().single().name)
        assertEquals("new", files.find("intro")?.file?.readText())
        assertFalse(old.exists())
    }

    @Test
    fun `changes and removes IDs`() {
        val file = files.put("a", "a.mp4", "a").file
        files.changeId("a", "b")
        assertNull(files.find("a"))
        assertEquals(file, files.find("b")?.file)

        files.remove("b")
        assertTrue(files.list().isEmpty())
        assertFalse(file.exists())
    }

    @Test
    fun `suggests an unused ID`() {
        assertEquals("film", files.suggestId("film.mp4"))
        files.put("Film", "film.mp4", "")
        assertEquals("film 2", files.suggestId("film.mp4"))
        assertEquals("file", files.suggestId(""))
    }

    @Test
    fun `file that cannot be read leaves nothing behind`() {
        val broken = object : InputStream() {
            override fun read(): Int = throw IOException("broken")
        }
        assertThrows(IOException::class.java) { files.put("a", "a.mp4", broken) }
        assertTrue(files.list().isEmpty())
        assertTrue(File(project, "files").listFiles().orEmpty().none { it.extension == "mp4" })
    }

    @Test
    fun `damaged or malicious index does no harm`() {
        val directory = File(project, "files").apply { mkdirs() }
        File(project, "secret.mp4").writeText("secret")
        File(directory, "index.json").writeText("""[{"id":"a","name":"a","file":"../secret.mp4"},{"id":"b"},null]""")
        assertTrue(files.list().isEmpty())
        File(directory, "index.json").writeText("not json")
        assertTrue(files.list().isEmpty())
    }

    @Test
    fun `export and import keep the files`() {
        files.put("intro", "intro.mp4", "film")
        val archive = File(folder.root, exportFileName("project"))
        ZipArchiver().zip(archive, project.listFiles())
        val imported = File(folder.root, "imported")
        ZipArchiver().unzip(archive, imported)
        assertEquals("film", ProjectFiles(imported).find("intro")?.file?.readText())
    }

    @Test
    fun `object from another project brings its files`() {
        files.put("a", "a.mp4", "mine")
        val other = ProjectFiles(folder.newFolder("other"))
        other.put("a", "a.mp4", "theirs")
        other.put("b", "b.mp4", "new")
        files.addMissingFrom(other)
        assertEquals("mine", files.find("a")?.file?.readText())
        assertEquals("new", files.find("b")?.file?.readText())
    }

    @Test
    fun `exports nexttrobat files and imports catrobat files too`() {
        assertEquals("My game.nexttrobat", exportFileName("My game"))
        assertEquals("My game.zip", projectZipName("My game.nexttrobat"))
        assertEquals("My game.zip", projectZipName("My game.catrobat"))
        assertEquals("My game.zip (1)", projectZipName("My game.nexttrobat (1)"))
        assertNull(projectZipName("My game.mp4"))
        assertTrue(endsWithProjectExtension("a.nexttrobat"))
        assertTrue(endsWithProjectExtension("a.catrobat"))
        assertFalse(endsWithProjectExtension("a.catrobat.bak"))
    }
}

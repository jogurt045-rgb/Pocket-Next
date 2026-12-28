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
package org.catrobat.catroid.test.game

import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageInfo
import android.content.res.AssetManager
import androidx.test.core.app.ApplicationProvider
import org.catrobat.catroid.common.FlavoredConstants
import org.catrobat.catroid.game.BuildApkViewModel
import org.catrobat.catroid.game.GameActivity
import org.catrobat.catroid.game.GameSettings
import org.catrobat.catroid.io.StorageOperations
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.io.File

@RunWith(RobolectricTestRunner::class)
class GameActivityTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val app: Context = ApplicationProvider.getApplicationContext()
    private val settings = GameSettings("Unpacked game?", false)
    private lateinit var archive: File
    private lateinit var directory: File

    /** An installed game has its project in its own assets. */
    private val game = object : ContextWrapper(app) {
        override fun getAssets(): AssetManager = mock(AssetManager::class.java).also {
            `when`(it.open(GameSettings.PROJECT_ASSET)).thenReturn(archive.inputStream())
        }
    }

    @Before
    fun setUp() {
        archive = folder.root.resolve("game.zip")
        pack("first")
        directory = GameActivity.unpackProject(game, settings)
    }

    @After
    fun tearDown() = StorageOperations.deleteDir(directory)

    private fun pack(code: String) {
        val project = folder.newFolder()
        project.resolve("code.xml").writeText(code)
        BuildApkViewModel.packProject(project, archive)
    }

    private fun code() = directory.resolve("code.xml").readText()

    @Test
    fun `the project is unpacked where projects are`() {
        assertEquals(FlavoredConstants.DEFAULT_ROOT_DIRECTORY, directory.parentFile)
        assertEquals("first", code())
    }

    @Test
    fun `only an update unpacks it again and what was saved stays`() {
        directory.resolve("DeviceVariables.json").writeText("saved")
        pack("second")

        GameActivity.unpackProject(game, settings)
        assertEquals("first", code())

        val info: PackageInfo = app.packageManager.getPackageInfo(app.packageName, 0)
        info.lastUpdateTime += 1000
        shadowOf(app.packageManager).installPackage(info)
        GameActivity.unpackProject(game, settings)

        assertEquals("second", code())
        assertEquals("saved", directory.resolve("DeviceVariables.json").readText())
    }

    @Test
    fun `it closes in the editor, which has no project in it`() {
        assertTrue(Robolectric.buildActivity(GameActivity::class.java).create().get().isFinishing)
    }
}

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

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.android.apksig.ApkVerifier
import org.catrobat.catroid.R
import org.catrobat.catroid.game.ApkRepacker
import org.catrobat.catroid.game.BinaryManifest
import org.catrobat.catroid.game.BuildApkViewModel
import org.catrobat.catroid.game.GameActivity
import org.catrobat.catroid.game.GameApkBuilder
import org.catrobat.catroid.game.GameApkRequest
import org.catrobat.catroid.game.GameSettings
import org.catrobat.catroid.game.SigningKey
import org.catrobat.catroid.io.ZipArchiver
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.IOException
import java.util.Properties
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GameApkBuilderTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var key: SigningKey
    private lateinit var projectDirectory: File
    private val appApk by lazy {
        val config = Properties().apply {
            load(GameApkBuilderTest::class.java.classLoader!!.getResourceAsStream("com/android/tools/test_config.properties"))
        }
        File(config.getProperty("android_resource_apk"))
    }

    @Before
    fun setUp() {
        key = SigningKey.loadOrCreate(folder.root.resolve("key"))
        projectDirectory = folder.newFolder("project")
        projectDirectory.resolve("code.xml").writeText("<program/>")
        projectDirectory.resolve("Scene/images").mkdirs()
        projectDirectory.resolve("Scene/images/look ä.gif").writeBytes(ByteArray(50_000) { it.toByte() })
        projectDirectory.resolve("DeviceVariables.json").writeText("{}")
    }

    private fun build(icon: ByteArray? = null): File {
        val archive = folder.root.resolve("project.zip")
        BuildApkViewModel.packProject(projectDirectory, archive)
        val target = folder.root.resolve("out/My game.apk")
        GameApkBuilder(appApk, key).build(
            GameApkRequest("Мoя игра", PACKAGE, "My game", true, archive, icon, ICON_FILE, R.mipmap.game_icon), target
        )
        return target
    }

    @Test
    fun `the signature is accepted by all versions of Android that run the app`() {
        val result = ApkVerifier.Builder(build()).setMinCheckedPlatformVersion(24).build().verify()

        assertEquals(emptyList<Any>(), result.errors)
        assertTrue(result.isVerified && result.isVerifiedUsingV2Scheme && result.isVerifiedUsingV3Scheme)
        assertEquals(listOf(key.certificate), result.signerCertificates)
    }

    @Test
    fun `all other files are unchanged`() {
        val changed = setOf("AndroidManifest.xml", "resources.arsc", "assets/game.zip", "assets/game.json")
        ZipFile(appApk).use { old ->
            ZipFile(build()).use { new ->
                val names = old.entries().asSequence().map { it.name }.filterNot { it in changed }.toList()
                assertTrue(names.size > 100)
                assertEquals(names, new.entries().asSequence().map { it.name }.filterNot { it in changed }.toList())
                names.forEach { name ->
                    assertEquals(name, old.getEntry(name).method, new.getEntry(name).method)
                    assertArrayEquals(
                        name, old.getInputStream(old.getEntry(name)).readBytes(),
                        new.getInputStream(new.getEntry(name)).readBytes()
                    )
                }
            }
        }
    }

    @Test
    fun `the manifest has the name of the game and starts it`() {
        val manifest = ApkRepacker(build()).use { BinaryManifest(it.read("AndroidManifest.xml")) }
        val elements = manifest.elements
        fun texts(element: String, attribute: Int) =
            elements.filter { it.name == element }.map { it.text(it.android(attribute)).orEmpty() }

        val root = elements.first()
        assertEquals(PACKAGE, root.text(root.attributes.first { it.name == "package" }))
        assertEquals(listOf("Мoя игра"), texts("application", LABEL))
        assertTrue(texts("provider", AUTHORITIES).size > 1)
        assertTrue(texts("provider", AUTHORITIES).all { it.startsWith("$PACKAGE.") })
        assertFalse(texts("uses-permission", NAME).any { it.endsWith("REQUEST_INSTALL_PACKAGES") })
        assertTrue(texts("uses-permission", NAME).contains("android.permission.CAMERA"))
        assertEquals(1, texts("category", NAME).count { it == "android.intent.category.LAUNCHER" })

        val launcher = elements.indexOfFirst { it.text(it.android(NAME)) == "android.intent.category.LAUNCHER" }
        val started = elements.take(launcher).last { it.name == "activity" }
        assertEquals(GameActivity::class.java.name, started.text(started.android(NAME)))

        val open = elements.filter { it.name == "activity" && (it.android(EXPORTED)?.value ?: 0) != 0 }
            .map { it.text(it.android(NAME)).orEmpty() }.filter { it.startsWith("org.catrobat.") }
        assertEquals(listOf(GameActivity::class.java.name), open)
    }

    @Test
    fun `an unchanged manifest stays readable`() {
        val file = ApkRepacker(appApk).use { it.read("AndroidManifest.xml") }
        fun List<BinaryManifest.Element>.describe() = map { element ->
            element.name to element.attributes.map { listOf(it.name, it.resourceId, it.type, element.text(it)) }
        }

        val copy = BinaryManifest(BinaryManifest(file).toByteArray())

        assertEquals(BinaryManifest(file).elements.describe(), copy.elements.describe())
    }

    @Test
    fun `the icon is replaced`() {
        val picture = Bitmap.createBitmap(300, 200, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val icon = BuildApkViewModel.createIcon(picture)
        val png = java.io.ByteArrayOutputStream().also { icon.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()

        ApkRepacker(build(png)).use { apk ->
            assertArrayEquals(png, apk.read(ICON_FILE))
            val application = BinaryManifest(apk.read("AndroidManifest.xml")).elements.first { it.name == "application" }
            assertEquals(R.mipmap.game_icon, application.android(ICON)!!.value)
        }
        assertEquals(Color.RED, BitmapFactory.decodeByteArray(png, 0, png.size).getPixel(216, 216))
    }

    @Test
    fun `the project is in the game without what players saved`() {
        val copy = folder.newFolder("copy")
        ZipFile(build()).use { apk ->
            ZipArchiver().unzip(apk.getInputStream(apk.getEntry("assets/game.zip")), copy)
            val settings = GameSettings.fromJson(apk.getInputStream(apk.getEntry("assets/game.json")).readBytes().decodeToString())
            assertEquals("My game", settings.projectName)
            assertTrue(settings.isLandscape)
        }
        assertArrayEquals(
            projectDirectory.resolve("Scene/images/look ä.gif").readBytes(), copy.resolve("Scene/images/look ä.gif").readBytes()
        )
        assertFalse(copy.resolve("DeviceVariables.json").exists())
        assertEquals(listOf("My game.apk"), folder.root.resolve("out").list()!!.toList())
    }

    @Test
    fun `the key and the package stay the same on one phone`() {
        val again = SigningKey.loadOrCreate(folder.root.resolve("key"))
        val other = SigningKey.loadOrCreate(folder.root.resolve("other key"))
        val name = GameApkBuilder.packageNameOf("My game 2", key)

        assertEquals(key.certificate, again.certificate)
        key.certificate.verify(key.certificate.publicKey)
        key.certificate.checkValidity()
        assertEquals(name, GameApkBuilder.packageNameOf("My game 2", again))
        assertNotEquals(name, GameApkBuilder.packageNameOf("My game 2", other))
        assertNotEquals(GameApkBuilder.packageNameOf("игра", key), GameApkBuilder.packageNameOf("другая", key))
        listOf(name, GameApkBuilder.packageNameOf("игра", key)).forEach {
            assertTrue(it, Regex("([a-z][a-z0-9_]*\\.)+[a-z][a-z0-9_]*").matches(it))
        }
    }

    @Test
    fun `a file that is no APK leaves nothing behind`() {
        val target = folder.root.resolve("out/broken.apk")
        val broken = folder.newFile().apply { writeText("not an APK") }
        try {
            GameApkBuilder(broken, key).build(
                GameApkRequest("name", PACKAGE, "My game", false, broken, null, ICON_FILE, 0), target
            )
            throw AssertionError("It was built")
        } catch (expected: IOException) {
            assertEquals(0, target.parentFile!!.list()!!.size)
        }
    }

    private companion object {
        const val PACKAGE = "org.pocketnext.game.gmygame_01234567"
        const val ICON_FILE = "res/drawable-nodpi-v4/game_picture.png"
        const val LABEL = 0x01010001
        const val ICON = 0x01010002
        const val NAME = 0x01010003
        const val EXPORTED = 0x01010010
        const val AUTHORITIES = 0x01010018
    }
}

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
package org.catrobat.catroid.game

import com.android.apksig.ApkSigner
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

/** What the APK of a project is built from. */
class GameApkRequest(
    val appName: String,
    val packageName: String,
    val projectName: String,
    val isLandscape: Boolean,
    val projectArchive: File,
    /** The PNG file of the icon and where the empty one is in the APK. */
    val icon: ByteArray?,
    val iconFile: String,
    val iconResource: Int
)

/**
 * Makes an APK out of a project: a copy of this app that has the project in it, another name and
 * icon, and starts with [GameActivity]. It can be installed next to this app.
 */
class GameApkBuilder(private val appApk: File, private val key: SigningKey) {
    @Throws(IOException::class)
    fun build(request: GameApkRequest, target: File) {
        target.parentFile?.mkdirs()
        val unsigned = File(target.path + ".unsigned")
        val settings = File(target.path + ".json")
        try {
            settings.writeText(GameSettings(request.projectName, request.isLandscape).toJson())
            ApkRepacker(appApk).use { apk ->
                val changed = mutableMapOf(
                    MANIFEST to gameManifest(apk.read(MANIFEST), request),
                    RESOURCES to renameResources(apk.read(RESOURCES), request.packageName)
                )
                request.icon?.let { changed[request.iconFile] = it }
                apk.write(
                    unsigned, changed,
                    mapOf(
                        "assets/${GameSettings.PROJECT_ASSET}" to request.projectArchive,
                        "assets/${GameSettings.ASSET}" to settings
                    )
                )
            }
            sign(unsigned, target)
        } catch (exception: Exception) {
            target.delete()
            throw if (exception is IOException) exception else IOException("The APK could not be built", exception)
        } finally {
            unsigned.delete()
            settings.delete()
        }
    }

    private fun sign(unsigned: File, target: File) {
        val signer = ApkSigner.SignerConfig.Builder("PocketNext", key.privateKey, listOf(key.certificate)).build()
        ApkSigner.Builder(listOf(signer))
            .setInputApk(unsigned)
            .setOutputApk(target)
            .setMinSdkVersion(MIN_SDK)
            .setAlignmentPreserved(true)
            .setV1SigningEnabled(false)
            .setV2SigningEnabled(true)
            .setV3SigningEnabled(true)
            .build()
            .sign()
    }

    companion object {
        private const val MANIFEST = "AndroidManifest.xml"
        private const val RESOURCES = "resources.arsc"
        private const val MIN_SDK = 28
        private const val APP_CLASSES = "org.catrobat."
        private const val LAUNCHER = "android.intent.category.LAUNCHER"
        private const val INSTALL_PERMISSION = "android.permission.REQUEST_INSTALL_PACKAGES"

        private const val LABEL = 0x01010001
        private const val ICON = 0x01010002
        private const val NAME = 0x01010003
        private const val EXPORTED = 0x01010010
        private const val AUTHORITIES = 0x01010018
        private const val VERSION_CODE = 0x0101021b
        private const val VERSION_NAME = 0x0101021c
        private const val ROUND_ICON = 0x0101052c

        private const val PACKAGE_CHUNK = 0x0200
        private const val PACKAGE_NAME_CHARACTERS = 128

        /**
         * The same project gets the same package name, so that a new build replaces the older one. It
         * differs between phones, whose keys are different.
         */
        fun packageNameOf(projectName: String, key: SigningKey): String {
            val word = projectName.lowercase().filter { it in 'a'..'z' || it in '0'..'9' }.take(40)
            val hash = MessageDigest.getInstance("SHA-256").run {
                update(key.certificate.encoded)
                digest(projectName.toByteArray())
            }
            return "org.pocketnext.game.g$word" + "_" + hash.take(4).joinToString("") { "%02x".format(it) }
        }

        internal fun gameManifest(manifestFile: ByteArray, request: GameApkRequest): ByteArray {
            val manifest = BinaryManifest(manifestFile)
            val root = manifest.elements.first { it.name == "manifest" }
            val packageAttribute = root.attributes.first { it.name == "package" }
            val oldPackage = root.text(packageAttribute)!!
            root.setText(packageAttribute, request.packageName)
            root.android(VERSION_CODE)?.set(BinaryManifest.TYPE_INTEGER, 1)
            root.android(VERSION_NAME)?.let { root.setText(it, "1.0") }

            for (element in manifest.elements) {
                val name = element.android(NAME)
                val nameText = element.text(name).orEmpty()
                element.android(AUTHORITIES)?.let { attribute ->
                    val authorities = element.text(attribute).orEmpty().split(";")
                    element.setText(attribute, authorities.joinToString(";") { it.renamed(oldPackage, request.packageName) })
                }
                when (element.name) {
                    "permission", "uses-permission" -> when {
                        nameText == INSTALL_PERMISSION -> manifest.remove(element)
                        nameText.startsWith("$oldPackage.") ->
                            element.setText(name!!, nameText.renamed(oldPackage, request.packageName))
                    }
                    "application" -> {
                        element.setLabel(request.appName)
                        if (request.icon != null) {
                            listOf(ICON, ROUND_ICON).forEach {
                                element.android(it)?.set(BinaryManifest.TYPE_REFERENCE, request.iconResource)
                            }
                        }
                    }
                    "activity" -> if (nameText.startsWith(APP_CLASSES)) {
                        // The editor is not part of a game: nobody can open it from outside.
                        element.android(EXPORTED)?.set(
                            BinaryManifest.TYPE_BOOLEAN, if (nameText == GameActivity::class.java.name) -1 else 0
                        )
                        element.setLabel(request.appName)
                    }
                    "category" -> when (nameText) {
                        LAUNCHER -> element.setText(name!!, GameSettings.EDITOR_CATEGORY)
                        GameSettings.GAME_CATEGORY -> element.setText(name!!, LAUNCHER)
                    }
                }
            }
            return manifest.toByteArray()
        }

        private fun BinaryManifest.Element.setLabel(text: String) {
            android(LABEL)?.let { setText(it, text) }
        }

        private fun String.renamed(oldPackage: String, newPackage: String) =
            if (startsWith("$oldPackage.")) newPackage + removePrefix(oldPackage) else this

        /** Libraries look for resources by the name of the app, which has a fixed place in the file. */
        internal fun renameResources(resources: ByteArray, packageName: String): ByteArray {
            val data = ByteBuffer.wrap(resources).order(ByteOrder.LITTLE_ENDIAN)
            var position = data.getShort(2).toInt()
            while (position < resources.size) {
                if (data.getShort(position).toInt() == PACKAGE_CHUNK) {
                    repeat(PACKAGE_NAME_CHARACTERS) {
                        data.putChar(position + 12 + 2 * it, packageName.getOrElse(it) { '\u0000' })
                    }
                }
                position += data.getInt(position + 4)
            }
            return resources
        }
    }
}

/** What a built game knows about its project. */
class GameSettings(val projectName: String, val isLandscape: Boolean) {
    fun toJson(): String = JSONObject().put(PROJECT, projectName).put(LANDSCAPE, isLandscape).toString()

    companion object {
        const val ASSET = "game.json"
        const val PROJECT_ASSET = "game.zip"

        /** Marks the activity that a game starts with. In this app it is never started. */
        const val GAME_CATEGORY = "org.catrobat.catroid.category.GAME"
        const val EDITOR_CATEGORY = "org.catrobat.catroid.category.EDITOR"

        private const val PROJECT = "project"
        private const val LANDSCAPE = "landscape"

        fun fromJson(text: String) = JSONObject(text).run { GameSettings(getString(PROJECT), getBoolean(LANDSCAPE)) }
    }
}

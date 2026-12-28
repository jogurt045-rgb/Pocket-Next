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

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.util.Log
import android.util.TypedValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.catrobat.catroid.R
import org.catrobat.catroid.common.Constants
import org.catrobat.catroid.content.Project
import org.catrobat.catroid.io.StorageOperations
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BuildApkViewModel(application: Application) : AndroidViewModel(application) {
    sealed class State {
        object Form : State()
        object Building : State()
        class Ready(val apk: File) : State()
        object Failed : State()
    }

    val state = MutableLiveData<State>(State.Form)
    val icon = MutableLiveData<Bitmap?>()

    private val app get() = getApplication<Application>()

    /** The picture of the project, until another one is chosen. */
    fun loadIcon(projectDirectory: File) {
        if (icon.value != null) {
            return
        }
        viewModelScope.launch {
            icon.value = withContext(Dispatchers.IO) { findScreenshot(projectDirectory)?.let { createIcon(it) } }
        }
    }

    fun loadIcon(picture: Uri) {
        viewModelScope.launch {
            val chosen = withContext(Dispatchers.IO) {
                try {
                    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    app.contentResolver.openInputStream(picture)?.use { BitmapFactory.decodeStream(it, null, options) }
                    options.inSampleSize = (minOf(options.outWidth, options.outHeight) / ICON_SIZE).coerceAtLeast(1)
                    options.inJustDecodeBounds = false
                    app.contentResolver.openInputStream(picture)
                        ?.use { BitmapFactory.decodeStream(it, null, options) }?.let { createIcon(it) }
                } catch (exception: IOException) {
                    Log.e(TAG, "The picture cannot be read", exception)
                    null
                }
            }
            chosen?.let { icon.value = it }
        }
    }

    fun build(project: Project, appName: String) {
        if (state.value == State.Building) {
            return
        }
        state.value = State.Building
        val picture = icon.value
        viewModelScope.launch {
            val result: State = withContext(Dispatchers.IO) {
                try {
                    State.Ready(buildApk(project, appName, picture))
                } catch (exception: IOException) {
                    Log.e(TAG, "The APK cannot be built", exception)
                    State.Failed
                }
            }
            state.value = result
        }
    }

    fun save(apk: File, target: Uri, onSaved: (Boolean) -> Unit) {
        viewModelScope.launch {
            onSaved(withContext(Dispatchers.IO) {
                try {
                    StorageOperations.copyFileContentToUri(app.contentResolver, target, apk)
                    true
                } catch (exception: IOException) {
                    Log.e(TAG, "The APK cannot be saved", exception)
                    false
                }
            })
        }
    }

    private fun buildApk(project: Project, appName: String, picture: Bitmap?): File {
        if (!app.applicationInfo.splitSourceDirs.isNullOrEmpty()) {
            throw IOException("This app was installed in parts, so a copy of one part does not work")
        }
        val directory = File(app.cacheDir, DIRECTORY)
        StorageOperations.deleteDir(directory.apply { mkdirs() })
        directory.mkdirs()
        val archive = File(directory, GameSettings.PROJECT_ASSET)
        try {
            packProject(project.directory, archive)
            val key = SigningKey.loadOrCreate(app.getDir(KEY_DIRECTORY, 0))
            val iconFile = TypedValue().also { app.resources.getValue(R.drawable.game_picture, it, true) }.string
            val target = File(directory, appName.replace(Regex("[^\\p{L}\\p{N} ._-]"), "_") + APK)
            GameApkBuilder(File(app.applicationInfo.sourceDir), key).build(
                GameApkRequest(
                    appName, GameApkBuilder.packageNameOf(project.name, key), project.name,
                    project.xmlHeader.islandscapeMode(), archive, picture?.toPng(), iconFile.toString(), R.mipmap.game_icon
                ),
                target
            )
            return target
        } finally {
            archive.delete()
        }
    }

    private fun Bitmap.toPng() =
        ByteArrayOutputStream().also { compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()

    companion object {
        private val TAG = BuildApkViewModel::class.java.simpleName
        private const val DIRECTORY = "builtApk"
        private const val KEY_DIRECTORY = "gameSigning"
        private const val APK = ".apk"

        /** A launcher icon has 108 units, of which the 72 in the middle are visible. */
        private const val ICON_SIZE = 432
        private const val ICON_EDGE = 72

        /** Files with what players saved and with undo steps do not belong in a new game. */
        private val LEFT_OUT = setOf(
            Constants.UNDO_CODE_XML_FILE_NAME, Constants.DEVICE_VARIABLE_JSON_FILE_NAME,
            Constants.DEVICE_LIST_JSON_FILE_NAME
        )

        @Throws(IOException::class)
        internal fun packProject(projectDirectory: File, archive: File) {
            ZipOutputStream(archive.outputStream().buffered()).use { zip ->
                zip.setLevel(Deflater.BEST_SPEED)
                projectDirectory.walkTopDown().filter { it.isFile }.forEach { file ->
                    val name = file.relativeTo(projectDirectory).invariantSeparatorsPath
                    if (name !in LEFT_OUT) {
                        zip.putNextEntry(ZipEntry(name))
                        file.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            }
        }

        private fun findScreenshot(projectDirectory: File): Bitmap? {
            val directories = listOf(projectDirectory) + projectDirectory.listFiles { file -> file.isDirectory }.orEmpty()
            return listOf(Constants.SCREENSHOT_MANUAL_FILE_NAME, Constants.SCREENSHOT_AUTOMATIC_FILE_NAME)
                .flatMap { name -> directories.map { File(it, name) } }
                .filter { it.length() > 0 }
                .firstNotNullOfOrNull { BitmapFactory.decodeFile(it.path) }
        }

        /** The middle of the picture fills the visible part. Around it there is a larger copy for launchers that move it. */
        internal fun createIcon(picture: Bitmap): Bitmap {
            val side = minOf(picture.width, picture.height)
            val left = (picture.width - side) / 2
            val top = (picture.height - side) / 2
            val middle = Rect(left, top, left + side, top + side)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            return Bitmap.createBitmap(ICON_SIZE, ICON_SIZE, Bitmap.Config.ARGB_8888).also {
                val canvas = Canvas(it)
                canvas.drawBitmap(picture, middle, Rect(0, 0, ICON_SIZE, ICON_SIZE), paint)
                canvas.drawBitmap(
                    picture, middle, Rect(ICON_EDGE, ICON_EDGE, ICON_SIZE - ICON_EDGE, ICON_SIZE - ICON_EDGE), paint
                )
            }
        }

        /** The part of the icon that a launcher shows. */
        internal fun visiblePart(icon: Bitmap): Bitmap =
            Bitmap.createBitmap(icon, ICON_EDGE, ICON_EDGE, ICON_SIZE - 2 * ICON_EDGE, ICON_SIZE - 2 * ICON_EDGE)
    }
}

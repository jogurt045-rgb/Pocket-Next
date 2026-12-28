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
package org.catrobat.catroid.stage.image

import android.util.Log
import com.badlogic.gdx.Application
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.utils.GdxRuntimeException
import java.io.File
import java.nio.ByteBuffer

/** The picture of a look on the stage. All looks with the same file share it, also clones. */
class LookImage internal constructor(
    internal val key: LookImages.Key?,
    val pixmap: Pixmap,
    private val player: GifPlayer? = null
) {
    internal var users = 0
    private var ownTexture: Texture? = null
    private var shownAt = Long.MIN_VALUE

    var isDisposed = false
        private set

    val isAnimated: Boolean
        get() = player != null

    val texture: Texture
        get() = ownTexture ?: Texture(pixmap).also { ownTexture = it }

    /** Moves an animated picture on. Costs nothing for others and for a second call in a frame. */
    fun showCurrentFrame() {
        val gif = player ?: return
        val now = LookImages.stageTimeMillis
        if (isDisposed || now == shownAt) {
            return
        }
        shownAt = now
        val pixels = gif.pixelsAt(now) ?: return
        copy(pixels, pixmap.pixels)
        ownTexture?.draw(pixmap, 0, 0)
    }

    internal fun dispose() {
        if (isDisposed) {
            return
        }
        isDisposed = true
        player?.close()
        pixmap.dispose()
        // A texture of an earlier stage is gone together with that stage.
        if (key == null || key.app === Gdx.app) {
            ownTexture?.dispose()
        }
        ownTexture = null
    }

    internal companion object {
        fun copy(source: ByteBuffer, target: ByteBuffer) {
            val from = source.duplicate()
            from.rewind()
            target.clear()
            target.put(from)
            target.flip()
        }
    }
}

/**
 * Loads the pictures of the looks and keeps one of each while a look uses it. Before, every clone
 * read the same file again and had its own copy in the memory of the graphics chip.
 */
object LookImages {
    private val TAG = LookImages::class.java.simpleName
    private const val MILLIS_PER_SECOND = 1000.0

    internal class Key(val app: Application?, private val path: String, private val modified: Long, private val size: Long) {
        fun isSameFileContent(other: Key) =
            app === other.app && path == other.path && modified == other.modified && size == other.size

        fun isSamePath(other: Key) = app === other.app && path == other.path

        fun isDeleted() = size == 0L

        override fun equals(other: Any?) = other is Key && isSameFileContent(other)

        override fun hashCode() = path.hashCode()
    }

    private val images = HashMap<Key, LookImage>()
    private var stageTime = 0.0

    /** Stands still while the stage is paused, so animated looks do too. */
    val stageTimeMillis: Long
        get() = (stageTime * MILLIS_PER_SECOND).toLong()

    @JvmStatic
    fun advanceTime(seconds: Float) {
        stageTime += seconds
    }

    /** Returns null if there is no picture. Every image must be given back with [release]. */
    @JvmStatic
    @Synchronized
    fun acquire(file: File?): LookImage? {
        val path: String = file?.absolutePath ?: return null
        val key = Key(Gdx.app, path, file.lastModified(), file.length())
        val image = images[key]
            ?: findLoadedBeforeDeletion(key)
            ?: load(file, key)?.also { images[key] = it }
        image?.let { it.users++ }
        return image
    }

    @JvmStatic
    @Synchronized
    fun release(image: LookImage) {
        image.users--
        if (image.users <= 0 && !image.isDisposed) {
            image.key?.let { images.remove(it) }
            image.dispose()
        }
    }

    /** Frees what the stage of [app] still holds, for example the pictures of its clones. */
    @JvmStatic
    @Synchronized
    fun disposeAll(app: Application?) {
        val left = images.filterKeys { it.app === app }
        left.forEach { (key, image) ->
            images.remove(key)
            image.dispose()
        }
    }

    /** The file of a look from the web is deleted while its look still shows. */
    private fun findLoadedBeforeDeletion(key: Key): LookImage? =
        if (key.isDeleted()) images.entries.firstOrNull { it.key.isSamePath(key) }?.value else null

    private fun load(file: File, key: Key): LookImage? = loadGif(file, key) ?: loadPixmap(file)?.let { LookImage(key, it) }

    @Suppress("TooGenericExceptionCaught")
    private fun loadGif(file: File, key: Key): LookImage? {
        val frames = GifFrames.open(file) ?: return null
        return try {
            val first = ByteBuffer.allocateDirect(frames.byteCount)
            if (!frames.decode(0, first)) {
                return null
            }
            val pixmap = Pixmap(frames.width, frames.height, Pixmap.Format.RGBA8888)
            LookImage.copy(first, pixmap.pixels)
            val player = if (frames.count > 1) GifPlayer(frames, first) else null
            LookImage(key, pixmap, player)
        } catch (exception: RuntimeException) {
            Log.e(TAG, "Cannot decode the GIF ${file.name}", exception)
            null
        } catch (error: OutOfMemoryError) {
            Log.e(TAG, "The GIF ${file.name} is too large to play", error)
            null
        }
    }

    private fun loadPixmap(file: File): Pixmap? = try {
        Pixmap(Gdx.files.absolute(file.absolutePath))
    } catch (exception: GdxRuntimeException) {
        Log.e(TAG, "Cannot load ${file.name}", exception)
        if (exception.message?.startsWith("Couldn't load file:") == true) {
            Pixmap(1, 1, Pixmap.Format.Alpha)
        } else {
            null
        }
    } catch (exception: NullPointerException) {
        Log.e(TAG, "Cannot load ${file.name}", exception)
        null
    }
}

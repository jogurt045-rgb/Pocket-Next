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

import android.graphics.Bitmap
import android.util.Log
import com.bumptech.glide.gifdecoder.GifDecoder
import com.bumptech.glide.gifdecoder.GifHeaderParser
import com.bumptech.glide.gifdecoder.StandardGifDecoder
import java.io.File
import java.io.IOException
import java.nio.BufferUnderflowException
import java.nio.ByteBuffer

/**
 * The pictures of a GIF file, decoded one after the other into RGBA pixels. Every picture builds
 * on the one before it, so going back means decoding from the first picture again.
 * Not thread safe: only one thread may decode at a time.
 */
class GifFrames private constructor(private val decoder: StandardGifDecoder, private val bitmaps: ReusedBitmaps) {
    val width = decoder.width
    val height = decoder.height
    val count = decoder.frameCount
    val byteCount = width * height * BYTES_PER_PIXEL

    /** How often the pictures play before the last one stays, or 0 to repeat without an end. */
    val loops: Int = when (val repeats = decoder.netscapeLoopCount) {
        NO_LOOP_COUNT -> 1
        0 -> 0
        else -> repeats + 1
    }

    private var position = -1

    fun delayMillis(index: Int): Int = decoder.getDelay(index).coerceAtLeast(MIN_DELAY_MILLIS)

    /** Writes picture [index] into [target]. Returns false if the file is damaged there. */
    fun decode(index: Int, target: ByteBuffer): Boolean {
        if (index <= position) {
            decoder.resetFrameIndex()
            position = -1
        }
        while (position < index) {
            decoder.advance()
            val bitmap = decoder.nextFrame ?: return false
            position++
            if (position == index) {
                target.clear()
                bitmap.copyPixelsToBuffer(target)
                target.flip()
            }
            bitmaps.release(bitmap)
        }
        return true
    }

    fun close() {
        decoder.clear()
        bitmaps.clear()
    }

    /** Keeps one released bitmap for the next picture instead of allocating a new one each time. */
    private class ReusedBitmaps : GifDecoder.BitmapProvider {
        private var spare: Bitmap? = null

        override fun obtain(width: Int, height: Int, config: Bitmap.Config): Bitmap {
            val reused = spare?.takeIf { it.width == width && it.height == height && it.config == config }
            spare = null
            return reused ?: Bitmap.createBitmap(width, height, config)
        }

        override fun release(bitmap: Bitmap) {
            spare = bitmap
        }

        override fun obtainByteArray(size: Int) = ByteArray(size)

        override fun release(bytes: ByteArray) = Unit

        override fun obtainIntArray(size: Int) = IntArray(size)

        override fun release(array: IntArray) = Unit

        fun clear() {
            spare = null
        }
    }

    companion object {
        private val TAG = GifFrames::class.java.simpleName
        private val SIGNATURE = "GIF8".toByteArray(Charsets.US_ASCII)
        private const val BYTES_PER_PIXEL = 4
        private const val NO_LOOP_COUNT = -1
        private const val MIN_DELAY_MILLIS = 10

        /** Looks at the content, because a picked picture may have the wrong extension. */
        @JvmStatic
        fun isGif(file: File): Boolean = try {
            val start = ByteArray(SIGNATURE.size)
            file.inputStream().use { it.read(start) } == start.size && start.contentEquals(SIGNATURE)
        } catch (_: IOException) {
            false
        }

        /** Returns null if the file is not a GIF or has no picture that can be read. */
        fun open(file: File): GifFrames? {
            if (!isGif(file)) {
                return null
            }
            return try {
                val data = ByteBuffer.wrap(file.readBytes())
                val header = GifHeaderParser().setData(data).parseHeader()
                if (header.status != GifDecoder.STATUS_OK || header.numFrames <= 0) {
                    null
                } else {
                    val bitmaps = ReusedBitmaps()
                    GifFrames(StandardGifDecoder(bitmaps, header, data), bitmaps)
                }
            } catch (exception: IOException) {
                Log.e(TAG, "Cannot read ${file.name}", exception)
                null
            } catch (exception: BufferUnderflowException) {
                Log.e(TAG, "${file.name} ends too early", exception)
                null
            } catch (exception: IllegalArgumentException) {
                Log.e(TAG, "Cannot decode ${file.name}", exception)
                null
            }
        }
    }
}

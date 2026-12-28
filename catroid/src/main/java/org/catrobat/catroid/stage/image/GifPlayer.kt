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
import java.nio.ByteBuffer
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReferenceArray

/**
 * Plays the pictures of a GIF. The next picture is decoded in the background while the current
 * one shows, so the stage never waits for it. A small GIF is decoded only once and then plays
 * from memory.
 *
 * [first] holds the pixels of the first picture, which already shows.
 */
class GifPlayer(
    private val frames: GifFrames,
    private val first: ByteBuffer,
    private val decoderThread: Executor = DECODER_THREAD
) {
    private val keepsAll = frames.byteCount.toLong() * frames.count <= MAX_KEPT_BYTES
    private val kept = AtomicReferenceArray<ByteBuffer>(if (keepsAll) frames.count else 0)
    private val next: ByteBuffer? = if (keepsAll) null else ByteBuffer.allocateDirect(frames.byteCount)

    @Volatile
    private var decodedIndex = NOTHING

    @Volatile
    private var isDecoding = false

    @Volatile
    private var isBroken = false

    @Volatile
    private var isClosed = false

    private var index = 0
    private var round = 0
    private var isFinished = false
    private var changeAt = NOT_STARTED
    private var lastShown = NOT_STARTED

    val currentIndex: Int
        get() = index

    init {
        if (keepsAll) {
            kept.set(0, first)
        }
    }

    /**
     * Returns the pixels to show at [now] if they changed since the last call, else null. The GIF
     * starts from the beginning when it was not shown for a moment, for example after another look.
     */
    fun pixelsAt(now: Long): ByteBuffer? {
        if (now == lastShown) {
            return null
        }
        val wasAway = lastShown == NOT_STARTED || now - lastShown > RESTART_AFTER_MILLIS || now < lastShown
        lastShown = now
        if (wasAway) {
            return restart(now)
        }
        var changed: ByteBuffer? = null
        while (!isFinished && now >= changeAt) {
            val nextIndex = (index + 1) % frames.count
            if (nextIndex == 0 && frames.loops > 0 && round + 1 >= frames.loops) {
                isFinished = true
                break
            }
            val pixels = pixelsIfReady(nextIndex) ?: break
            if (nextIndex == 0) {
                round++
            }
            index = nextIndex
            changed = pixels
            changeAt += frames.delayMillis(index)
            if (!keepsAll) {
                // The buffer is in use until the caller has copied it, so decode with the next call.
                changeAt = maxOf(changeAt, now)
                return changed
            }
        }
        prepare((index + 1) % frames.count)
        return changed
    }

    private fun restart(now: Long): ByteBuffer? {
        val showsFirst = index == 0
        index = 0
        round = 0
        isFinished = false
        changeAt = now + frames.delayMillis(0)
        prepare(1 % frames.count)
        return if (showsFirst) null else first
    }

    private fun pixelsIfReady(wanted: Int): ByteBuffer? {
        if (wanted == 0) {
            return first
        }
        if (keepsAll) {
            return kept.get(wanted)
        }
        return next.takeIf { !isDecoding && decodedIndex == wanted }
    }

    private fun prepare(wanted: Int) {
        if (isDecoding || isBroken || isClosed || isFinished || pixelsIfReady(wanted) != null) {
            return
        }
        isDecoding = true
        decoderThread.execute { decode(wanted) }
    }

    @Suppress("TooGenericExceptionCaught")
    private fun decode(wanted: Int) {
        try {
            if (isClosed) {
                frames.close()
                return
            }
            val target = next ?: ByteBuffer.allocateDirect(frames.byteCount)
            decodedIndex = NOTHING
            if (!frames.decode(wanted, target)) {
                isBroken = true
            } else if (keepsAll) {
                kept.set(wanted, target)
            } else {
                decodedIndex = wanted
            }
        } catch (exception: RuntimeException) {
            Log.e(TAG, "Cannot decode picture $wanted", exception)
            isBroken = true
        } catch (error: OutOfMemoryError) {
            Log.e(TAG, "Not enough memory for picture $wanted", error)
            isBroken = true
        } finally {
            isDecoding = false
        }
    }

    fun close() {
        isClosed = true
    }

    companion object {
        private val TAG = GifPlayer::class.java.simpleName
        private const val MAX_KEPT_BYTES = 8L * 1024 * 1024
        private const val RESTART_AFTER_MILLIS = 250L
        private const val NOTHING = -1
        private const val NOT_STARTED = Long.MIN_VALUE

        private val DECODER_THREAD: Executor by lazy {
            Executors.newSingleThreadExecutor { task ->
                Thread(task, "GifDecoder").apply {
                    isDaemon = true
                    priority = Thread.NORM_PRIORITY - 1
                }
            }
        }
    }
}

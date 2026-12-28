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

package org.catrobat.catroid.stage.video

import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.opengl.EGL14
import android.opengl.EGLContext
import android.opengl.GLES11Ext
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Surface
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import java.io.File
import java.io.IOException

/**
 * Plays a video of Android's [MediaPlayer] into an OpenGL texture that the stage draws.
 *
 * The media player calls back on the main thread, while blocks and drawing run on the GL thread, so
 * all access to the player is synchronized. Create, draw and release it on the GL thread.
 */
class AndroidVideoPlayer(file: File) : VideoPlayer {
    private val mediaPlayer = MediaPlayer()
    private var surfaceTexture: SurfaceTexture? = null
    private var surface: Surface? = null
    private val transform = FloatArray(MATRIX_SIZE)

    private var isPrepared = false
    private var shallPlay = false
    private var jumpTarget: Long? = null
    private var speed = 1f
    private var volume = 1f
    private var repeats = false
    private var context: EGLContext? = null

    @Volatile
    private var newFrame = false

    /** The external texture with the current picture, or 0. */
    var textureId = 0
        private set

    /** Whether the texture holds a picture already. */
    var hasPicture = false
        private set

    @Volatile
    override var width = 0
        private set

    @Volatile
    override var height = 0
        private set

    @Volatile
    override var isOver = false
        private set

    @Volatile
    override var hasFailed = false
        private set

    init {
        mediaPlayer.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                .build()
        )
        mediaPlayer.setOnPreparedListener { onPrepared() }
        mediaPlayer.setOnVideoSizeChangedListener { _, newWidth, newHeight ->
            width = newWidth
            height = newHeight
        }
        mediaPlayer.setOnCompletionListener { isOver = true }
        mediaPlayer.setOnErrorListener { _, what, extra ->
            fail("Error $what, $extra", null)
            true
        }
        createTexture()
        try {
            mediaPlayer.setDataSource(file.path)
            mediaPlayer.prepareAsync()
        } catch (exception: IOException) {
            fail("Cannot open the video", exception)
        } catch (exception: IllegalStateException) {
            fail("Cannot open the video", exception)
        }
    }

    private fun createTexture() {
        context = EGL14.eglGetCurrentContext()
        textureId = Gdx.gl20.glGenTexture()
        Gdx.gl20.glBindTexture(TARGET, textureId)
        Gdx.gl20.glTexParameteri(TARGET, GL20.GL_TEXTURE_MIN_FILTER, GL20.GL_LINEAR)
        Gdx.gl20.glTexParameteri(TARGET, GL20.GL_TEXTURE_MAG_FILTER, GL20.GL_LINEAR)
        Gdx.gl20.glTexParameteri(TARGET, GL20.GL_TEXTURE_WRAP_S, GL20.GL_CLAMP_TO_EDGE)
        Gdx.gl20.glTexParameteri(TARGET, GL20.GL_TEXTURE_WRAP_T, GL20.GL_CLAMP_TO_EDGE)
        Gdx.gl20.glBindTexture(TARGET, 0)
        hasPicture = false
        newFrame = false
        val texture = SurfaceTexture(textureId)
        texture.setOnFrameAvailableListener({ newFrame = true }, Handler(Looper.getMainLooper()))
        surfaceTexture = texture
        surface = Surface(texture).also { mediaPlayer.setSurface(it) }
    }

    private fun releaseTexture() {
        surface?.release()
        surface = null
        surfaceTexture?.release()
        surfaceTexture = null
        if (textureId != 0) {
            Gdx.gl20.glDeleteTexture(textureId)
            textureId = 0
        }
    }

    /**
     * Takes the newest picture of the video into the texture, and makes a new texture if Android
     * has thrown away the OpenGL context while the app was in the background.
     *
     * @return the transformation of the texture coordinates
     */
    @Synchronized
    fun updatePicture(): FloatArray {
        if (context != EGL14.eglGetCurrentContext()) {
            // The texture went with its context, so its number may belong to another texture now.
            textureId = 0
            releaseTexture()
            createTexture()
        }
        if (newFrame) {
            newFrame = false
            surfaceTexture?.updateTexImage()
            hasPicture = true
        }
        surfaceTexture?.getTransformMatrix(transform)
        return transform
    }

    @Synchronized
    private fun onPrepared() {
        isPrepared = true
        applySettings()
        jumpTarget?.let { mediaPlayer.seekTo(it, MediaPlayer.SEEK_CLOSEST) }
        jumpTarget = null
        if (shallPlay) {
            start()
        }
    }

    private fun start() = command {
        mediaPlayer.start()
        applySpeed()
    }

    /** Setting the speed also starts a paused player, so it has to wait until the video plays. */
    private fun applySpeed() {
        if (mediaPlayer.playbackParams.speed != speed) {
            mediaPlayer.playbackParams = mediaPlayer.playbackParams.setSpeed(speed)
        }
    }

    @Synchronized
    override fun play() {
        shallPlay = true
        if (isPrepared) {
            start()
        }
    }

    @Synchronized
    override fun pause() {
        shallPlay = false
        if (isPrepared) {
            command { if (mediaPlayer.isPlaying) mediaPlayer.pause() }
        }
    }

    @Synchronized
    override fun jumpTo(seconds: Float) {
        val target = (seconds * MILLISECONDS).toLong()
        if (isPrepared) {
            command { mediaPlayer.seekTo(target, MediaPlayer.SEEK_CLOSEST) }
        } else {
            jumpTarget = target
        }
    }

    @Synchronized
    override fun setVolume(volume: Float) {
        this.volume = volume
        applySettings()
    }

    private fun applySettings() {
        if (isPrepared) {
            command {
                mediaPlayer.setVolume(volume, volume)
                mediaPlayer.isLooping = repeats
            }
        }
    }

    @Synchronized
    override fun setSpeed(speed: Float) {
        this.speed = speed
        if (isPrepared && shallPlay) {
            command { applySpeed() }
        }
    }

    @Synchronized
    override fun setRepeats(repeats: Boolean) {
        this.repeats = repeats
        applySettings()
    }

    override val positionInSeconds: Double
        @Synchronized get() = if (isPrepared && !hasFailed) mediaPlayer.currentPosition / MILLISECONDS else 0.0

    override val lengthInSeconds: Double
        @Synchronized get() =
            if (isPrepared && !hasFailed) mediaPlayer.duration.coerceAtLeast(0) / MILLISECONDS else 0.0

    @Synchronized
    override fun release() {
        isPrepared = false
        mediaPlayer.release()
        releaseTexture()
    }

    /** The player may have failed a moment ago, then it refuses commands until it is released. */
    private inline fun command(run: () -> Unit) {
        if (hasFailed) {
            return
        }
        try {
            run()
        } catch (exception: IllegalStateException) {
            Log.w(TAG, "The player refused a command", exception)
        } catch (exception: IllegalArgumentException) {
            Log.w(TAG, "The device does not support this speed", exception)
        }
    }

    private fun fail(message: String, exception: Exception?) {
        Log.e(TAG, message, exception)
        hasFailed = true
        isOver = true
    }

    companion object {
        const val TARGET = GLES11Ext.GL_TEXTURE_EXTERNAL_OES
        private const val MATRIX_SIZE = 16
        private const val MILLISECONDS = 1000.0
        private val TAG = AndroidVideoPlayer::class.java.simpleName
    }
}

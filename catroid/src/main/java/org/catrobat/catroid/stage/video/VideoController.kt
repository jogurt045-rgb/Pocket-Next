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

import java.io.File

/** What the video blocks can store in a variable. The names are stable IDs stored in projects. */
enum class VideoValue {
    POSITION, LENGTH, PLAYING;

    companion object {
        fun fromId(id: String?): VideoValue = entries.firstOrNull { it.name == id } ?: POSITION
    }
}

/** Where and how a video is shown. The coordinates are relative to the center of the screen. */
class StageVideo(val id: String) {
    var x = 0f
    var y = 0f

    /** The share of the size at which the whole video just fits on the screen. */
    var size = 1f
    var opacity = 1f
    var isInFront = true
    internal var volume = 1f
    internal var speed = 1f
    internal var repeats = false
    internal var isPaused = false

    /** Is there from the start of the video until it is over or stopped. */
    var player: VideoPlayer? = null
        internal set
}

/**
 * The videos of the running project. Blocks address them by the ID of the project file. Each scene
 * has its own videos, and what the blocks set for a video also counts when it plays again.
 *
 * [pause] and [resume] may come from any thread, everything else runs on the GL thread.
 *
 * @param findFile returns the video file with an ID
 * @param createPlayer opens a video file without starting it
 * @param report tells the user that the video with an ID is missing or cannot be played
 */
class VideoController(
    private val findFile: (id: String) -> File?,
    private val createPlayer: (file: File) -> VideoPlayer,
    private val report: (id: String, problem: Problem) -> Unit
) {
    enum class Problem { MISSING, UNPLAYABLE }

    private val scenes = mutableMapOf<String, MutableMap<String, StageVideo>>()
    private var currentName = ""
    private var current = mutableMapOf<String, StageVideo>()
    private var isPaused = false

    /** The videos that are on the stage now. */
    val activeVideos: List<StageVideo>
        @Synchronized get() = current.values.filter { it.player != null }

    /** Whether a video of the current scene plays or will play when the stage goes on. */
    val hasPlayingVideos: Boolean
        @Synchronized get() = current.values.any { it.player != null && !it.isPaused }

    @Synchronized
    fun startScene(name: String) {
        scenes.remove(name)?.values?.forEach(::close)
        continueScene(name)
    }

    @Synchronized
    fun continueScene(name: String) {
        current.values.forEach { it.player?.pause() }
        currentName = name
        current = scenes.getOrPut(name) { mutableMapOf() }
        playUnpausedVideos()
    }

    /** Stops the videos of all scenes and forgets their settings. */
    @Synchronized
    fun reset() {
        scenes.values.flatMap { it.values }.forEach(::close)
        scenes.clear()
        current = scenes.getOrPut(currentName) { mutableMapOf() }
    }

    /** Holds the videos while the stage is paused. */
    @Synchronized
    fun pause() {
        isPaused = true
        current.values.forEach { it.player?.pause() }
    }

    @Synchronized
    fun resume() {
        isPaused = false
        playUnpausedVideos()
    }

    private fun playUnpausedVideos() {
        if (!isPaused) {
            current.values.filterNot { it.isPaused }.forEach { it.player?.play() }
        }
    }

    /** Removes the videos that are over. Call it for each frame. */
    @Synchronized
    fun onFrame() {
        activeVideos.filter { it.player?.isOver == true }.forEach { video ->
            if (video.player?.hasFailed == true) {
                report(video.id, Problem.UNPLAYABLE)
            }
            close(video)
        }
    }

    private fun video(id: String): StageVideo = current.getOrPut(id) { StageVideo(id) }

    @Synchronized
    fun play(id: String) {
        val video = video(id)
        close(video)
        val file = findFile(id)
        if (file == null) {
            report(id, Problem.MISSING)
            return
        }
        // The last started video is on top of the others.
        current.remove(id)
        current[id] = video
        video.isPaused = false
        video.player = createPlayer(file).apply {
            setVolume(video.volume)
            setSpeed(video.speed)
            setRepeats(video.repeats)
            if (!isPaused) {
                play()
            }
        }
    }

    /** Whether the video is on the stage, even if it is paused. */
    @Synchronized
    fun isActive(id: String): Boolean = current[id]?.player != null

    @Synchronized
    fun stop(id: String) {
        current[id]?.let(::close)
    }

    @Synchronized
    fun stopAll() = current.values.forEach(::close)

    private fun close(video: StageVideo) {
        video.player?.release()
        video.player = null
    }

    @Synchronized
    fun pause(id: String) {
        current[id]?.let { video ->
            video.isPaused = true
            video.player?.pause()
        }
    }

    @Synchronized
    fun resume(id: String) {
        current[id]?.let { video ->
            video.isPaused = false
            if (!isPaused) {
                video.player?.play()
            }
        }
    }

    @Synchronized
    fun jumpTo(id: String, seconds: Float) {
        current[id]?.player?.jumpTo(seconds.coerceAtLeast(0f))
    }

    @Synchronized
    fun place(id: String, x: Float, y: Float, sizeInPercent: Float) {
        video(id).let {
            it.x = x
            it.y = y
            it.size = share(sizeInPercent)
        }
    }

    @Synchronized
    fun setInFront(id: String, inFront: Boolean) {
        video(id).isInFront = inFront
    }

    @Synchronized
    fun setTransparency(id: String, percent: Float) {
        video(id).opacity = 1f - share(percent).coerceAtMost(1f)
    }

    @Synchronized
    fun setVolume(id: String, percent: Float) {
        val video = video(id)
        video.volume = share(percent).coerceAtMost(1f)
        video.player?.setVolume(video.volume)
    }

    @Synchronized
    fun setSpeed(id: String, percent: Float) {
        val video = video(id)
        video.speed = share(percent).coerceIn(MIN_SPEED, MAX_SPEED)
        video.player?.setSpeed(video.speed)
    }

    @Synchronized
    fun setRepeats(id: String, repeats: Boolean) {
        val video = video(id)
        video.repeats = repeats
        video.player?.setRepeats(repeats)
    }

    @Synchronized
    fun valueOf(id: String, value: VideoValue): Double {
        val video = current[id]
        val player = video?.player ?: return 0.0
        return when (value) {
            VideoValue.POSITION -> player.positionInSeconds
            VideoValue.LENGTH -> player.lengthInSeconds
            VideoValue.PLAYING -> if (video.isPaused) 0.0 else 1.0
        }
    }

    private fun share(percent: Float): Float =
        if (percent.isNaN()) 0f else percent.coerceAtLeast(0f) / PERCENT

    private companion object {
        const val PERCENT = 100f
        const val MIN_SPEED = 0.1f
        const val MAX_SPEED = 4f
    }
}

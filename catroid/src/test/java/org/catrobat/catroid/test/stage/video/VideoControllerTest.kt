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

package org.catrobat.catroid.test.stage.video

import org.catrobat.catroid.stage.video.StageVideo
import org.catrobat.catroid.stage.video.VideoArea
import org.catrobat.catroid.stage.video.VideoController
import org.catrobat.catroid.stage.video.VideoController.Problem
import org.catrobat.catroid.stage.video.VideoPlayer
import org.catrobat.catroid.stage.video.VideoValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.io.File

@RunWith(JUnit4::class)
class VideoControllerTest {

    private class FakePlayer(val file: File) : VideoPlayer {
        var isPlaying = false
        var isReleased = false
        var currentVolume = -1f
        var currentSpeed = -1f
        var currentRepeats = false
        override var width = 200
        override var height = 100
        override var positionInSeconds = 0.0
        override var lengthInSeconds = 12.5
        override var isOver = false
        override var hasFailed = false

        override fun play() {
            isPlaying = true
        }

        override fun pause() {
            isPlaying = false
        }

        override fun jumpTo(seconds: Float) {
            positionInSeconds = seconds.toDouble()
        }

        override fun setVolume(volume: Float) {
            currentVolume = volume
        }

        override fun setSpeed(speed: Float) {
            currentSpeed = speed
        }

        override fun setRepeats(repeats: Boolean) {
            currentRepeats = repeats
        }

        override fun release() {
            isPlaying = false
            isReleased = true
        }
    }

    private val players = mutableListOf<FakePlayer>()
    private val problems = mutableListOf<Pair<String, Problem>>()
    private val controller = VideoController(
        findFile = { id -> File("$id.mp4").takeIf { id != "missing" } },
        createPlayer = { file -> FakePlayer(file).also(players::add) },
        report = { id, problem -> problems.add(id to problem) }
    )

    @Before
    fun setUp() = controller.startScene("scene")

    @Test
    fun `plays the file with the ID until it is over`() {
        controller.play("intro")

        assertEquals("intro.mp4", players.single().file.name)
        assertTrue(players.single().isPlaying)
        assertTrue(controller.isActive("intro"))

        players.single().isOver = true
        controller.onFrame()
        assertFalse(controller.isActive("intro"))
        assertTrue(players.single().isReleased)
        assertTrue(problems.isEmpty())
    }

    @Test
    fun `tells when a video is missing or cannot be played`() {
        controller.play("missing")
        assertFalse(controller.isActive("missing"))
        controller.play("broken")
        players.single().hasFailed = true
        players.single().isOver = true
        controller.onFrame()

        assertEquals(listOf("missing" to Problem.MISSING, "broken" to Problem.UNPLAYABLE), problems)
        assertTrue(controller.activeVideos.isEmpty())
    }

    @Test
    fun `playing again starts from the beginning with the same settings`() {
        controller.setVolume("intro", 30f)
        controller.setSpeed("intro", 200f)
        controller.setRepeats("intro", true)
        controller.place("intro", 10f, 20f, 50f)
        controller.play("intro")
        controller.play("intro")

        assertTrue(players[0].isReleased)
        assertEquals(0.3f, players[1].currentVolume, 0.001f)
        assertEquals(2f, players[1].currentSpeed, 0f)
        assertTrue(players[1].currentRepeats)
        val video = controller.activeVideos.single()
        assertEquals(10f, video.x, 0f)
        assertEquals(20f, video.y, 0f)
        assertEquals(0.5f, video.size, 0f)
    }

    @Test
    fun `settings stay in the possible range`() {
        controller.play("intro")
        controller.setVolume("intro", 500f)
        controller.setSpeed("intro", 0f)
        controller.setTransparency("intro", 300f)
        assertEquals(1f, players.single().currentVolume, 0f)
        assertEquals(0.1f, players.single().currentSpeed, 0f)
        assertEquals(0f, controller.activeVideos.single().opacity, 0f)
    }

    @Test
    fun `stage pause holds only the videos that play`() {
        controller.play("a")
        controller.play("b")
        controller.pause("b")

        controller.pause()
        assertTrue(players.none { it.isPlaying })
        controller.resume("b")
        assertFalse("The stage is still paused", players[1].isPlaying)
        controller.pause("b")
        controller.resume()
        assertEquals(listOf(true, false), players.map { it.isPlaying })
        controller.resume("b")
        assertTrue(players[1].isPlaying)
    }

    @Test
    fun `scenes have their own videos`() {
        controller.play("a")
        controller.startScene("other")
        assertFalse(players[0].isPlaying)
        assertFalse(controller.isActive("a"))

        controller.continueScene("scene")
        assertTrue(players[0].isPlaying)
        controller.startScene("scene")
        assertTrue(players[0].isReleased)
    }

    @Test
    fun `stop all and reset release the players`() {
        controller.play("a")
        controller.play("b")
        controller.stopAll()
        assertTrue(players.all { it.isReleased })

        controller.play("a")
        controller.startScene("other")
        controller.reset()
        assertTrue(players.all { it.isReleased })
        assertTrue(controller.activeVideos.isEmpty())
    }

    @Test
    fun `values describe the video`() {
        assertEquals(0.0, controller.valueOf("a", VideoValue.LENGTH), 0.0)
        controller.play("a")
        controller.jumpTo("a", 3f)
        assertEquals(3.0, controller.valueOf("a", VideoValue.POSITION), 0.0)
        assertEquals(12.5, controller.valueOf("a", VideoValue.LENGTH), 0.0)
        assertEquals(1.0, controller.valueOf("a", VideoValue.PLAYING), 0.0)
        controller.pause("a")
        assertEquals(0.0, controller.valueOf("a", VideoValue.PLAYING), 0.0)
    }

    @Test
    fun `video fits on the screen`() {
        controller.play("a")
        val area = VideoArea.of(video(), 1000f, 2000f)

        assertEquals(VideoArea(-500f, -250f, 500f, 250f, 0f, 0f, 1f, 1f), area)
    }

    @Test
    fun `parts outside of the screen are cut off`() {
        controller.play("a")
        controller.place("a", 500f, 0f, 100f)
        assertEquals(VideoArea(0f, -250f, 500f, 250f, 0f, 0f, 0.5f, 1f), VideoArea.of(video(), 1000f, 2000f))

        controller.place("a", 5000f, 0f, 100f)
        assertNull(VideoArea.of(video(), 1000f, 2000f))
        controller.place("a", 0f, 0f, 0f)
        assertNull(VideoArea.of(video(), 1000f, 2000f))
    }

    private fun video(): StageVideo = controller.activeVideos.single()
}

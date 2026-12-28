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

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Camera
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.VertexAttributes.Usage
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.utils.Disposable
import kotlin.math.max
import kotlin.math.min

/** A part of the screen, relative to its center, and the part of the picture from 0 to 1 it shows. */
data class VideoArea(
    val left: Float, val bottom: Float, val right: Float, val top: Float,
    val pictureLeft: Float, val pictureBottom: Float, val pictureRight: Float, val pictureTop: Float
) {
    companion object {
        /** Returns where [video] is visible on the screen, or `null` if it is not. */
        fun of(video: StageVideo, screenWidth: Float, screenHeight: Float): VideoArea? {
            val player = video.player ?: return null
            if (player.width <= 0 || player.height <= 0 || video.size <= 0f || video.opacity <= 0f) {
                return null
            }
            val scale = min(screenWidth / player.width, screenHeight / player.height) * video.size
            val width = player.width * scale
            val height = player.height * scale
            val left = video.x - width / 2
            val bottom = video.y - height / 2
            val visibleLeft = max(left, -screenWidth / 2)
            val visibleRight = min(left + width, screenWidth / 2)
            val visibleBottom = max(bottom, -screenHeight / 2)
            val visibleTop = min(bottom + height, screenHeight / 2)
            if (visibleLeft >= visibleRight || visibleBottom >= visibleTop) {
                return null
            }
            return VideoArea(
                visibleLeft, visibleBottom, visibleRight, visibleTop,
                (visibleLeft - left) / width, (visibleBottom - bottom) / height,
                (visibleRight - left) / width, (visibleTop - bottom) / height
            )
        }
    }
}

/** Draws the videos. They stay in place on the screen when the camera of the stage moves. */
class VideoRenderer(private val controller: VideoController) : Disposable {
    private var shader: ShaderProgram? = null
    private var mesh: Mesh? = null
    private val vertices = FloatArray(VERTICES * VERTEX_SIZE)

    fun draw(inFront: Boolean, camera: Camera, screenWidth: Float, screenHeight: Float) {
        controller.activeVideos.filter { it.isInFront == inFront }.forEach { video ->
            val player = video.player as? AndroidVideoPlayer ?: return@forEach
            val transform = player.updatePicture()
            if (player.hasPicture) {
                VideoArea.of(video, screenWidth, screenHeight)?.let { area ->
                    draw(player.textureId, transform, area, video.opacity, camera)
                }
            }
        }
    }

    private fun draw(textureId: Int, transform: FloatArray, area: VideoArea, opacity: Float, camera: Camera) {
        val program = shader ?: ShaderProgram(VERTEX_SHADER, FRAGMENT_SHADER).also {
            check(it.isCompiled) { it.log }
            shader = it
        }
        val quad = mesh ?: Mesh(
            false, VERTICES, 0,
            VertexAttribute(Usage.Position, 2, ShaderProgram.POSITION_ATTRIBUTE),
            VertexAttribute(Usage.TextureCoordinates, 2, ShaderProgram.TEXCOORD_ATTRIBUTE + "0")
        ).also { mesh = it }
        fillVertices(area, camera.position.x, camera.position.y)
        quad.setVertices(vertices)

        val gl = Gdx.gl20
        gl.glEnable(GL20.GL_BLEND)
        gl.glBlendFuncSeparate(
            GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA, GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA
        )
        gl.glActiveTexture(GL20.GL_TEXTURE0)
        gl.glBindTexture(AndroidVideoPlayer.TARGET, textureId)
        program.bind()
        program.setUniformMatrix("u_projection", camera.combined)
        program.setUniformMatrix4fv("u_transform", transform, 0, transform.size)
        program.setUniformi("u_texture", 0)
        program.setUniformf("u_opacity", opacity)
        quad.render(program, GL20.GL_TRIANGLE_STRIP)
        gl.glBindTexture(AndroidVideoPlayer.TARGET, 0)
        gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        gl.glDisable(GL20.GL_BLEND)
    }

    private fun fillVertices(area: VideoArea, x: Float, y: Float) = with(area) {
        var i = 0
        fun vertex(vararg values: Float) = values.forEach { vertices[i++] = it }
        vertex(left + x, bottom + y, pictureLeft, pictureBottom)
        vertex(right + x, bottom + y, pictureRight, pictureBottom)
        vertex(left + x, top + y, pictureLeft, pictureTop)
        vertex(right + x, top + y, pictureRight, pictureTop)
    }

    override fun dispose() {
        shader?.dispose()
        shader = null
        mesh?.dispose()
        mesh = null
    }

    private companion object {
        const val VERTICES = 4
        const val VERTEX_SIZE = 4
        const val VERTEX_SHADER = """
            attribute vec4 a_position;
            attribute vec4 a_texCoord0;
            uniform mat4 u_projection;
            uniform mat4 u_transform;
            varying vec2 v_picture;
            void main() {
                v_picture = (u_transform * vec4(a_texCoord0.xy, 0.0, 1.0)).xy;
                gl_Position = u_projection * vec4(a_position.xy, 0.0, 1.0);
            }
        """
        const val FRAGMENT_SHADER = """#extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 v_picture;
            uniform samplerExternalOES u_texture;
            uniform float u_opacity;
            void main() {
                gl_FragColor = vec4(texture2D(u_texture, v_picture).rgb, u_opacity);
            }
        """
    }
}

/** The layer between the background and the objects, for the videos behind the objects. */
class VideoLayer(
    private val renderer: VideoRenderer,
    private val screenWidth: Float,
    private val screenHeight: Float
) : Actor() {
    init {
        touchable = Touchable.disabled
    }

    override fun draw(batch: Batch, parentAlpha: Float) {
        batch.end()
        renderer.draw(false, stage.camera, screenWidth, screenHeight)
        batch.begin()
    }
}

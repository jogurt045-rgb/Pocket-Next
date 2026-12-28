/*
 * Catroid: An on-device visual programming system for Android devices
 * Copyright (C) 2010-2025 The Catrobat Team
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
package org.catrobat.catroid.stage

import android.content.res.Resources
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Camera
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.glutils.FrameBuffer
import com.badlogic.gdx.scenes.scene2d.Actor
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.content.Sprite
import kotlin.math.pow
import kotlin.math.sqrt

class PlotActor : Actor() {
    private val width: Int
    private val height: Int
    private val screenRatio: Float
    private var buffer: FrameBuffer? = null
    private var region: TextureRegion? = null
    private var isEmpty = true

    init {
        val header = ProjectManager.getInstance().currentProject.xmlHeader
        width = header.virtualScreenWidth
        height = header.virtualScreenHeight
        screenRatio = calculateScreenRatio()
    }

    override fun draw(batch: Batch, parentAlpha: Float) {
        val sprites = StageActivity.stageListener.spritesFromStage
        val camera = stage.viewport.camera
        var hasLines = false
        for (sprite in sprites) {
            sprite.plot.updateSize(camera)
            hasLines = hasLines || sprite.plot.hasLinesToDraw()
        }
        if (hasLines) {
            // The lines use another program on the graphics chip than the batch.
            batch.end()
            drawLines(sprites, camera)
            batch.begin()
        }
        if (!isEmpty) {
            batch.setColor(1f, 1f, 1f, parentAlpha)
            batch.draw(region, (-width / 2).toFloat(), (-height / 2).toFloat())
        }
    }

    private fun drawLines(sprites: List<Sprite>, camera: Camera) {
        val target = beginBuffer()
        Gdx.gl20.glEnable(GL20.GL_BLEND)
        Gdx.gl20.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        sprites.forEach { it.plot.drawLinesForSprite(screenRatio, camera) }
        target.end()
    }

    /** Most programs never plot, so the picture for it is only created when needed. */
    private fun beginBuffer(): FrameBuffer {
        val existing = buffer
        isEmpty = false
        if (existing != null) {
            existing.begin()
            return existing
        }
        val created = FrameBuffer(Pixmap.Format.RGBA8888, width, height, false)
        buffer = created
        region = TextureRegion(created.colorBufferTexture).apply { flip(false, true) }
        created.begin()
        clearBuffer()
        return created
    }

    private fun clearBuffer() {
        Gdx.gl20.glClearColor(0f, 0f, 0f, 0f)
        Gdx.gl20.glClear(GL20.GL_COLOR_BUFFER_BIT)
    }

    fun reset() {
        if (isEmpty) {
            return
        }
        buffer?.begin()
        clearBuffer()
        buffer?.end()
        isEmpty = true
    }

    fun dispose() {
        buffer?.dispose()
        buffer = null
        region = null
        isEmpty = true
    }

    private fun calculateScreenRatio(): Float {
        val metrics = Resources.getSystem().displayMetrics
        val deviceDiagonalPixel =
            sqrt(metrics.widthPixels.toFloat().pow(2) + metrics.heightPixels.toFloat().pow(2))

        val header = ProjectManager.getInstance().currentProject.xmlHeader
        val creatorDiagonalPixel =
            sqrt(
                header.getVirtualScreenWidth().toFloat().pow(2) + header.getVirtualScreenHeight
                    ().toFloat().pow(2)
            )
        return creatorDiagonalPixel / deviceDiagonalPixel
    }
}

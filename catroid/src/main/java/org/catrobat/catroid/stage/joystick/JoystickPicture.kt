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
package org.catrobat.catroid.stage.joystick

import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.Texture.TextureFilter
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.utils.Disposable
import org.catrobat.catroid.stage.image.LookImage
import org.catrobat.catroid.stage.image.LookImages
import java.io.File
import java.nio.ByteOrder
import java.nio.IntBuffer
import kotlin.math.max

/** The picture file for a part of a joystick. A file that was changed since counts as another one. */
data class JoystickPictureFile(val file: File, private val modified: Long = file.lastModified())

/** The part of a picture that is not fully transparent. */
data class VisibleArea(val x: Int, val y: Int, val width: Int, val height: Int) {
    companion object {
        /** Reads [pixels] in the format RGBA8888. A picture without anything visible counts as a whole. */
        fun of(pixels: IntBuffer, width: Int, height: Int): VisibleArea {
            var left = width
            var right = -1
            var top = height
            var bottom = -1
            val row = IntArray(width)
            for (y in 0 until height) {
                pixels.position(y * width)
                pixels.get(row)
                val first = row.indexOfFirst { it and ALPHA_MASK != 0 }
                if (first >= 0) {
                    left = minOf(left, first)
                    right = maxOf(right, row.indexOfLast { it and ALPHA_MASK != 0 })
                    top = minOf(top, y)
                    bottom = y
                }
            }
            return if (bottom < 0) VisibleArea(0, 0, width, height)
            else VisibleArea(left, top, right - left + 1, bottom - top + 1)
        }

        private const val ALPHA_MASK = 0xFF
    }
}

/**
 * A picture that is ready to be drawn as a part of a joystick. Pictures from Next Paint have the
 * size of the stage, so the empty space around the drawing is cut off.
 *
 * @param isPremultiplied whether the colors of [region] are multiplied by their opacity already
 */
class JoystickPicture private constructor(
    val region: TextureRegion,
    val width: Float,
    val height: Float,
    val isPremultiplied: Boolean,
    private val animation: LookImage?
) : Disposable {

    val isDisposed: Boolean
        get() = animation?.isDisposed ?: false

    fun showCurrentFrame() {
        animation?.showCurrentFrame()
    }

    override fun dispose() {
        if (animation != null) {
            LookImages.release(animation)
        } else {
            region.texture.dispose()
        }
    }

    companion object {
        private const val MAX_TEXTURE_SIZE = 1024
        private const val BYTE = 0xFF
        private const val RED_SHIFT = 24
        private const val GREEN_SHIFT = 16
        private const val BLUE_SHIFT = 8

        /** Returns `null` if the file is no picture. */
        fun load(picture: JoystickPictureFile): JoystickPicture? {
            val image = LookImages.acquire(picture.file) ?: return null
            val pixmap = image.pixmap
            if (image.isAnimated) {
                val region = TextureRegion(image.texture)
                return JoystickPicture(region, pixmap.width.toFloat(), pixmap.height.toFloat(), false, image)
            }
            try {
                // This is what [LookImages] has for a file that it cannot read.
                return if (pixmap.format == Pixmap.Format.Alpha) null else still(pixmap)
            } finally {
                LookImages.release(image)
            }
        }

        private fun still(original: Pixmap): JoystickPicture {
            val area = if (original.format == Pixmap.Format.RGBA8888) {
                VisibleArea.of(original.colors(), original.width, original.height)
            } else {
                VisibleArea(0, 0, original.width, original.height)
            }
            val cut = Pixmap(area.width, area.height, Pixmap.Format.RGBA8888)
            cut.blending = Pixmap.Blending.None
            cut.drawPixmap(original, 0, 0, area.x, area.y, area.width, area.height)
            premultiply(cut.colors())
            // Joysticks are small, and large pictures only shrink nicely with mipmaps.
            val scaled = Pixmap(textureSize(area.width), textureSize(area.height), Pixmap.Format.RGBA8888)
            scaled.blending = Pixmap.Blending.None
            scaled.filter = Pixmap.Filter.BiLinear
            scaled.drawPixmap(cut, 0, 0, area.width, area.height, 0, 0, scaled.width, scaled.height)
            val texture = Texture(scaled, true)
            texture.setFilter(TextureFilter.MipMapLinearLinear, TextureFilter.Linear)
            cut.dispose()
            scaled.dispose()
            return JoystickPicture(TextureRegion(texture), area.width.toFloat(), area.height.toFloat(), true, null)
        }

        private fun Pixmap.colors(): IntBuffer = pixels.duplicate().order(ByteOrder.BIG_ENDIAN).asIntBuffer()

        private fun textureSize(size: Int) = MathUtils.nextPowerOfTwo(size).coerceAtMost(MAX_TEXTURE_SIZE)

        /** Otherwise the color of transparent pixels would shine through at the edges. */
        private fun premultiply(colors: IntBuffer) {
            for (index in 0 until colors.limit()) {
                val color = colors.get(index)
                val alpha = color and BYTE
                if (alpha != BYTE) {
                    val red = (color ushr RED_SHIFT) * alpha / BYTE
                    val green = (color ushr GREEN_SHIFT and BYTE) * alpha / BYTE
                    val blue = (color ushr BLUE_SHIFT and BYTE) * alpha / BYTE
                    colors.put(
                        index, (red shl RED_SHIFT) or (green shl GREEN_SHIFT) or (blue shl BLUE_SHIFT) or alpha
                    )
                }
            }
        }
    }

    /** The factor that lets the longer side of the picture be [size] long. */
    fun scaleTo(size: Float): Float = size / max(width, height)
}

/** Keeps the pictures of the joysticks while they may be needed. */
internal class JoystickPictures : Disposable {
    private val pictures = HashMap<JoystickPictureFile, JoystickPicture?>()

    /** Returns `null` if the file is no picture, so that the joystick is drawn as usual. */
    operator fun get(file: JoystickPictureFile): JoystickPicture? {
        if (pictures[file]?.isDisposed == true) {
            pictures.remove(file)
        }
        return pictures.getOrPut(file) { JoystickPicture.load(file) }
    }

    /** Forgets pictures that are not in [used] if there are many. */
    inline fun tidyUp(used: () -> Set<JoystickPictureFile>) {
        if (size > MAX_PICTURES) {
            forgetAllBut(used())
        }
    }

    val size: Int
        get() = pictures.size

    fun forgetAllBut(used: Set<JoystickPictureFile>) {
        val unused = pictures.keys.filter { it !in used }
        unused.forEach { pictures.remove(it)?.dispose() }
    }

    override fun dispose() {
        pictures.values.forEach { it?.dispose() }
        pictures.clear()
    }

    companion object {
        const val MAX_PICTURES = 16
    }
}

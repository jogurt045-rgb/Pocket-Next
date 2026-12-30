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
package org.catrobat.catroid.stage.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.Texture.TextureFilter
import com.badlogic.gdx.utils.Disposable
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** Writes a white text with letters of [size] pixels, or only its [isOutline], with [paddingOf] around it. */
internal fun interface UiWriter {
    fun write(text: String, size: Int, isOutline: Boolean): Pixmap

    companion object {
        /** The space for the outline on each side of a text. */
        fun paddingOf(size: Int): Int = ceil(size * PADDING).toInt()

        const val PADDING = 0.14f
        const val LINE_HEIGHT = 1.2f
    }
}

/** Uses the fonts of the device, which know the letters of all languages and emojis. */
internal object DeviceWriter : UiWriter {
    private const val MAX_WIDTH = 2048

    override fun write(text: String, size: Int, isOutline: Boolean): Pixmap {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.DEFAULT_BOLD
            textSize = size.toFloat()
            textAlign = Paint.Align.CENTER
            color = android.graphics.Color.WHITE
            if (isOutline) {
                style = Paint.Style.STROKE
                strokeWidth = size * UiWriter.PADDING * 2
                strokeJoin = Paint.Join.ROUND
            }
        }
        val lines = text.split('\n')
        val padding = UiWriter.paddingOf(size)
        val lineHeight = size * UiWriter.LINE_HEIGHT
        val width = min(MAX_WIDTH, ceil(lines.maxOf { paint.measureText(it) }).toInt() + 2 * padding)
        val height = ceil(lines.size * lineHeight).toInt() + 2 * padding
        val bitmap = Bitmap.createBitmap(max(1, width), max(1, height), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val toBaseline = lineHeight / 2 - (paint.ascent() + paint.descent()) / 2
        lines.forEachIndexed { index, line ->
            canvas.drawText(line, width / 2f, padding + index * lineHeight + toBaseline, paint)
        }
        val pixmap = Pixmap(bitmap.width, bitmap.height, Pixmap.Format.RGBA8888)
        bitmap.copyPixelsToBuffer(pixmap.pixels)
        pixmap.pixels.rewind()
        bitmap.recycle()
        return pixmap
    }
}

/** A text on the graphics chip. Its size belongs to letters that are 1 high. */
internal class UiText(val texture: Texture, val outline: Texture?, size: Int) : Disposable {
    val width = texture.width.toFloat() / size
    val height = texture.height.toFloat() / size
    var isUsed = true

    override fun dispose() {
        texture.dispose()
        outline?.dispose()
    }
}

/** Keeps the texts that are on the screen, and white icons that get their color when they are drawn. */
internal class UiPictures(private val writer: UiWriter) : Disposable {
    private data class Key(val text: String, val size: Int, val hasOutline: Boolean)

    private val texts = HashMap<Key, UiText>()
    private val icons = HashMap<UiIcon, Texture>()

    fun text(text: String, pixels: Float, hasOutline: Boolean): UiText {
        val size = SIZES.firstOrNull { it >= pixels } ?: SIZES.last()
        val shown = if (text.length > MAX_LENGTH) text.take(MAX_LENGTH) + "…" else text
        return texts.getOrPut(Key(shown, size, hasOutline)) {
            UiText(textureOf(shown, size, false), if (hasOutline) textureOf(shown, size, true) else null, size)
        }.also { it.isUsed = true }
    }

    private fun textureOf(text: String, size: Int, isOutline: Boolean) =
        smooth(writer.write(text, size, isOutline), hasMipMaps = false)

    fun icon(icon: UiIcon): Texture = icons.getOrPut(icon) { smooth(draw(icon), hasMipMaps = true) }

    private fun smooth(pixmap: Pixmap, hasMipMaps: Boolean): Texture {
        val texture = Texture(pixmap, hasMipMaps)
        texture.setFilter(if (hasMipMaps) TextureFilter.MipMapLinearLinear else TextureFilter.Linear, TextureFilter.Linear)
        pixmap.dispose()
        return texture
    }

    /** Forgets texts that were not drawn since the last call. */
    fun tidyUp() {
        val iterator = texts.values.iterator()
        while (iterator.hasNext()) {
            val text = iterator.next()
            if (!text.isUsed) {
                text.dispose()
                iterator.remove()
            }
            text.isUsed = false
        }
    }

    override fun dispose() {
        texts.values.forEach(Disposable::dispose)
        texts.clear()
        icons.values.forEach(Disposable::dispose)
        icons.clear()
    }

    companion object {
        private val SIZES = intArrayOf(24, 36, 54, 80, 120)
        private const val MAX_LENGTH = 200
        private const val ICON_PIXELS = 128
        private const val SAMPLES = 4
        private const val WHITE = 255
        private const val COIN_CORNERS = 48

        /** Draws an icon with smooth edges and without the help of the device. */
        internal fun draw(icon: UiIcon): Pixmap {
            val corners = cornersOf(icon)
            val pixmap = Pixmap(ICON_PIXELS, ICON_PIXELS, Pixmap.Format.RGBA8888)
            pixmap.blending = Pixmap.Blending.None
            for (y in 0 until ICON_PIXELS) {
                for (x in 0 until ICON_PIXELS) {
                    var hits = 0
                    for (sample in 0 until SAMPLES * SAMPLES) {
                        val sampleX = (x + (sample % SAMPLES + 0.5f) / SAMPLES) / ICON_PIXELS * 2 - 1
                        val sampleY = 1 - (y + (sample / SAMPLES + 0.5f) / SAMPLES) / ICON_PIXELS * 2
                        if (contains(corners, sampleX, sampleY)) {
                            hits++
                        }
                    }
                    val light = hits * WHITE / (SAMPLES * SAMPLES)
                    pixmap.drawPixel(x, y, (light shl 24) or (light shl 16) or (light shl 8) or light)
                }
            }
            return pixmap
        }

        internal fun contains(corners: List<Pair<Float, Float>>, x: Float, y: Float): Boolean {
            var isInside = false
            var last = corners.last()
            for (corner in corners) {
                if ((corner.second > y) != (last.second > y) &&
                    x < (last.first - corner.first) * (y - corner.second) / (last.second - corner.second) + corner.first
                ) {
                    isInside = !isInside
                }
                last = corner
            }
            return isInside
        }

        /** The outline in a square from -1 to 1. */
        @Suppress("MagicNumber")
        internal fun cornersOf(icon: UiIcon): List<Pair<Float, Float>> = when (icon) {
            UiIcon.HEART -> (0 until 64).map {
                val angle = it * 2 * PI / 64
                val x = 16 * sin(angle).pow(3)
                val y = 13 * cos(angle) - 5 * cos(2 * angle) - 2 * cos(3 * angle) - cos(4 * angle)
                (x / 17.5).toFloat() to ((y + 2.5) / 16.5).toFloat()
            }
            UiIcon.STAR -> (0 until 10).map {
                val angle = it * PI / 5
                val radius = if (it % 2 == 0) 0.96 else 0.46
                (sin(angle) * radius).toFloat() to (cos(angle) * radius - 0.06).toFloat()
            }
            UiIcon.COIN -> (0 until COIN_CORNERS).map {
                val angle = it * 2 * PI / COIN_CORNERS
                (sin(angle) * 0.9).toFloat() to (cos(angle) * 0.9).toFloat()
            }
            UiIcon.LIGHTNING -> listOf(0.2f to 0.95f, -0.6f to -0.12f, -0.08f to -0.12f, -0.24f to -0.95f, 0.6f to 0.2f, 0.08f to 0.2f)
            UiIcon.GEM -> listOf(-0.5f to 0.7f, 0.5f to 0.7f, 0.92f to 0.2f, 0f to -0.85f, -0.92f to 0.2f)
            UiIcon.SHIELD -> listOf(0f to 0.95f) + (0..12).map {
                val y = 0.62f - it / 12f * 1.55f
                (0.78f * (1 - (it / 12f).pow(2.4f))) to y
            } + (12 downTo 0).map {
                val y = 0.62f - it / 12f * 1.55f
                (-0.78f * (1 - (it / 12f).pow(2.4f))) to y
            }
        }
    }
}

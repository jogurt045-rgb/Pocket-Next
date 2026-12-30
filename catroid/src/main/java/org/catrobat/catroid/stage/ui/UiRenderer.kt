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

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Camera
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Disposable
import org.catrobat.catroid.stage.joystick.JoystickPictures
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** Draws the elements of a [UiController] at a fixed place on the screen in front of everything else. */
class UiRenderer internal constructor(private val writer: UiWriter) : Disposable {
    constructor() : this(DeviceWriter)

    private var tools: Tools? = null

    /** Is only made when a project uses the blocks. */
    private class Tools(writer: UiWriter) : Disposable {
        val shapes = UiShapes()
        val pictures = UiPictures(writer)
        val files = JoystickPictures()
        val batch = SpriteBatch(BATCH_SIZE)
        val region = TextureRegion()

        override fun dispose() = listOf(shapes, pictures, files, batch).forEach(Disposable::dispose)
    }

    private val place = Matrix4()
    private var unit = 1f

    fun draw(controller: UiController, camera: Camera) {
        if (controller.isEmpty) {
            return
        }
        val tools = tools ?: Tools(writer).also { tools = it }
        unit = controller.unit
        val pixel = camera.viewportWidth / max(1, Gdx.graphics.backBufferWidth)
        val elements = controller.elements
        for (element in elements) {
            if (element.opacity <= 0f) {
                continue
            }
            place.idt().translate(
                camera.position.x + element.x + element.offsetX, camera.position.y + element.y + element.offsetY, 0f
            ).rotate(Vector3.Z, element.rotation).scale(element.scale, element.scale, 1f)
            tools.begin(camera, pixel / element.scale, element.opacity)
            tools.draw(element)
        }
        for (message in controller.messages) {
            tools.draw(message, controller, camera, pixel)
        }
        tools.pictures.tidyUp()
        tools.files.tidyUp { elements.mapNotNullTo(HashSet()) { it.picture } }
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        Gdx.gl.glDisable(GL20.GL_BLEND)
    }

    private fun Tools.begin(camera: Camera, pixel: Float, opacity: Float) {
        shapes.transform.set(camera.combined).mul(place)
        shapes.pixel = pixel
        shapes.opacity = opacity
        batch.projectionMatrix = shapes.transform
    }

    private fun Tools.draw(element: UiElement) = when (element.kind) {
        UiKind.BAR -> drawBar(element)
        UiKind.RING -> drawRing(element)
        UiKind.ICONS -> drawIcons(element)
        UiKind.TEXT -> drawText(element.label(), 0f, 0f, element.height, element.color(UiPart.TEXT), OUTLINE)
        UiKind.COUNTER -> drawCounter(element)
        UiKind.TIMER -> drawTimer(element)
        UiKind.BUTTON -> drawButton(element)
        UiKind.SWITCH -> drawSwitch(element)
        UiKind.SLIDER -> drawSlider(element)
        UiKind.PANEL -> drawPanel(element)
        UiKind.PICTURE -> drawPicture(element)
    }

    private fun UiElement.color(part: UiPart): Color = colors[part] ?: when (part) {
        UiPart.MAIN -> when (kind) {
            UiKind.BAR, UiKind.SWITCH -> GREEN
            UiKind.RING, UiKind.SLIDER, UiKind.BUTTON -> BLUE
            UiKind.PANEL -> PANEL
            UiKind.ICONS, UiKind.COUNTER -> ICON_COLORS.getValue(icon)
            else -> Color.WHITE
        }
        UiPart.BACKGROUND -> DARK
        UiPart.TEXT -> Color.WHITE
        UiPart.BORDER -> if (style == UiStyle.GAME) BLACK else LIGHT
    }

    private fun UiElement.radius(height: Float): Float = when (style) {
        UiStyle.FLAT -> 0f
        UiStyle.GAME -> height * GAME_CORNER
        UiStyle.PARTS -> height * PART_CORNER
        else -> if (kind == UiKind.PANEL) min(height, PANEL_CORNER * unit) else height / 2
    }

    private fun UiElement.borderWidth(height: Float): Float = when (style) {
        UiStyle.GAME -> max(height * GAME_BORDER, unit)
        UiStyle.OUTLINE -> max(height * THIN_BORDER, unit)
        else -> if (colors.containsKey(UiPart.BORDER)) max(height * THIN_BORDER, unit) else 0f
    }

    /** The empty part of bars, switches and so on. */
    private fun Tools.drawBase(element: UiElement, width: Float, height: Float, color: Color = element.color(UiPart.BACKGROUND)) {
        val radius = element.radius(height)
        if (element.style != UiStyle.OUTLINE && element.style != UiStyle.FLAT) {
            shapes.box(0f, -height * SHADOW_DISTANCE, width, height, radius, UiFill(SHADOW), softness = height * SHADOW_SOFTNESS)
        }
        val fill = if (element.style == UiStyle.OUTLINE) CLEAR else color
        val border = element.borderWidth(height)
        shapes.box(0f, 0f, width, height, radius, UiFill(fill, fill, if (border > 0f) element.color(UiPart.BORDER) else null, border))
    }

    private fun Tools.drawBar(element: UiElement) {
        val width = element.width
        val height = element.height
        if (element.style == UiStyle.PARTS) {
            drawParts(element)
        } else {
            drawBase(element, width, height)
            val border = max(element.borderWidth(height), if (element.style == UiStyle.FLAT) 0f else height * BAR_SPACE)
            val main = element.color(UiPart.MAIN)
            drawFilled(element, width - 2 * border, height - 2 * border, element.lostShare, UiFill(mix(main, Color.WHITE, LOST_LIGHT)))
            drawFilled(element, width - 2 * border, height - 2 * border, element.shownShare, glossy(element, main))
        }
        drawText(element.label(), 0f, 0f, height * BAR_TEXT, element.color(UiPart.TEXT), OUTLINE, width)
    }

    /** Fills from the left with a round end. */
    private fun Tools.drawFilled(element: UiElement, width: Float, height: Float, share: Float, fill: UiFill) {
        if (share <= 0f) {
            return
        }
        val length = width * share
        val shown = if (element.style == UiStyle.FLAT) length else max(length, min(width, height))
        shapes.box(-width / 2 + shown / 2, 0f, shown, height, element.radius(height), fill, clip = -width / 2 + length)
    }

    private fun glossy(element: UiElement, color: Color): UiFill =
        if (element.style == UiStyle.FLAT || element.style == UiStyle.OUTLINE) UiFill(color)
        else UiFill(mix(color, Color.WHITE, GLOSS), mix(color, Color.BLACK, GLOSS))

    private fun Tools.drawParts(element: UiElement) {
        val parts = ceil(element.max).toInt().takeIf { it in 2..MAX_PARTS } ?: DEFAULT_PARTS
        val gap = element.height * PART_GAP
        val width = (element.width - gap * (parts - 1)) / parts
        val height = element.height
        val radius = min(element.radius(height), width / 2)
        val base = UiFill(element.color(UiPart.BACKGROUND), border = element.colors[UiPart.BORDER], borderWidth = height * THIN_BORDER)
        val fill = glossy(element, element.color(UiPart.MAIN))
        for (index in 0 until parts) {
            val x = -element.width / 2 + width / 2 + index * (width + gap)
            shapes.box(x, 0f, width, height, radius, base)
            val share = (element.shownShare * parts - index).coerceIn(0f, 1f)
            if (share > 0f) {
                shapes.box(x, 0f, width, height, radius, fill, clip = x - width / 2 + width * share)
            }
        }
    }

    private fun Tools.drawRing(element: UiElement) {
        val radius = min(element.width, element.height) / 2
        val thickness = radius * RING_THICKNESS
        val main = element.color(UiPart.MAIN)
        if (element.style != UiStyle.OUTLINE) {
            shapes.circle(0f, 0f, radius - thickness / 2, UiFill(mix(element.color(UiPart.BACKGROUND), CLEAR, RING_CLEAR)))
        }
        shapes.ring(0f, 0f, radius, thickness, 1f, UiFill(element.color(UiPart.BACKGROUND)))
        val space = if (element.style == UiStyle.GAME) thickness * RING_SPACE else 0f
        if (element.lostShare > 0f) {
            shapes.ring(0f, 0f, radius - space, thickness - 2 * space, element.lostShare, UiFill(mix(main, Color.WHITE, LOST_LIGHT)))
        }
        if (element.shownShare > 0f) {
            shapes.ring(0f, 0f, radius - space, thickness - 2 * space, element.shownShare, glossy(element, main))
        }
        drawText(element.label(), 0f, 0f, radius * RING_TEXT, element.color(UiPart.TEXT), OUTLINE, (radius - thickness) * 2)
    }

    private fun Tools.drawIcons(element: UiElement) {
        val count = ceil(element.max).toInt().coerceIn(1, MAX_ICONS)
        val size = element.height
        val step = size * ICON_STEP
        val value = element.shownShare * count
        for (index in 0 until count) {
            val x = (index - (count - 1) / 2f) * step
            drawIcon(element.icon, x, 0f, size, BLACK, 1f)
            drawIcon(element.icon, x, 0f, size * ICON_FACE, element.color(UiPart.BACKGROUND).let { Color(it).apply { a = 1f } }, 1f)
            drawIcon(element.icon, x, 0f, size * ICON_FACE, element.color(UiPart.MAIN), (value - index).coerceIn(0f, 1f))
        }
    }

    private fun Tools.drawCounter(element: UiElement) {
        val height = element.height
        val color = element.color(UiPart.TEXT)
        val text = pictures.text(element.label().ifEmpty { "0" }, height * COUNTER_TEXT / shapes.pixel, false)
        val textWidth = text.width * height * COUNTER_TEXT
        val width = max(height * COUNTER_WIDTH, textWidth + height * COUNTER_SPACE)
        drawBase(element, width, height)
        val iconX = -width / 2 + height * COUNTER_ICON_PLACE
        drawIcon(element.icon, iconX, 0f, height * COUNTER_ICON, BLACK, 1f)
        drawIcon(element.icon, iconX, 0f, height * COUNTER_ICON * ICON_FACE, element.color(UiPart.MAIN), 1f)
        drawText(element.label().ifEmpty { "0" }, height * COUNTER_TEXT_PLACE, 0f, height * COUNTER_TEXT, color, null)
    }

    private fun Tools.drawTimer(element: UiElement) {
        val height = element.height
        drawBase(element, height * TIMER_WIDTH, height * TIMER_HEIGHT)
        val isHurry = element.seconds <= HURRY_SECONDS && !element.colors.containsKey(UiPart.TEXT)
        drawText(element.label(), 0f, 0f, height, if (isHurry) HURRY else element.color(UiPart.TEXT), null)
    }

    private fun Tools.drawButton(element: UiElement) {
        val width = element.width
        val height = element.height
        val main = element.color(UiPart.MAIN).let { if (element.pointer != null) mix(it, Color.BLACK, PRESSED_DARK) else it }
        drawBase(element, width, height, main)
        if (element.style == UiStyle.ROUND || element.style == UiStyle.GAME || element.style == UiStyle.PARTS) {
            val border = element.borderWidth(height)
            val radius = element.radius(height)
            shapes.box(0f, 0f, width - 2 * border, height - 2 * border, radius - border, glossy(element, main))
            // The shine of the light on the upper half.
            shapes.box(
                0f, height * SHINE_PLACE, width - 2 * border - height * SHINE_SPACE, height * SHINE_HEIGHT,
                min(radius, height * SHINE_HEIGHT / 2), UiFill(SHINE)
            )
        }
        drawText(element.label(), 0f, 0f, height * BUTTON_TEXT, element.color(UiPart.TEXT), OUTLINE, width * BUTTON_TEXT_WIDTH)
    }

    private fun Tools.drawSwitch(element: UiElement) {
        val width = element.width
        val height = element.height
        drawBase(element, width, height, mix(element.color(UiPart.BACKGROUND), element.color(UiPart.MAIN), element.shownShare))
        val radius = height * SWITCH_KNOB
        val way = width / 2 - height / 2
        drawKnob(element, way * (element.shownShare * 2 - 1), radius)
    }

    private fun Tools.drawSlider(element: UiElement) {
        val height = element.height * SLIDER_TRACK
        val length = element.width - element.height
        drawBase(element, length + height, height)
        drawFilled(element, length + height, height, (element.shownShare * length + height / 2) / (length + height), glossy(element, element.color(UiPart.MAIN)))
        drawKnob(element, length * (element.shownShare - HALF), element.height / 2)
    }

    private fun Tools.drawKnob(element: UiElement, x: Float, radius: Float) {
        val corner = if (element.style == UiStyle.FLAT) 0f else radius
        shapes.box(x, -radius * SHADOW_DISTANCE * 2, radius * 2, radius * 2, corner, UiFill(SHADOW), softness = radius * SHADOW_SOFTNESS * 2)
        val border = if (element.style == UiStyle.GAME) BLACK else element.colors[UiPart.BORDER]
        shapes.box(x, 0f, radius * 2, radius * 2, corner, UiFill(Color.WHITE, KNOB_SHADE, border, radius * KNOB_BORDER))
    }

    private fun Tools.drawPanel(element: UiElement) {
        val color = element.color(UiPart.MAIN)
        val radius = element.radius(min(element.height, PANEL_CORNER * unit * 2))
        if (element.style != UiStyle.OUTLINE && element.style != UiStyle.FLAT) {
            shapes.box(0f, -PANEL_SHADOW * unit / 2, element.width, element.height, radius, UiFill(SHADOW), softness = PANEL_SHADOW * unit)
        }
        val border = element.borderWidth(PANEL_CORNER * unit * 2)
        shapes.box(
            0f, 0f, element.width, element.height, radius,
            UiFill(if (element.style == UiStyle.OUTLINE) CLEAR else color, border = if (border > 0f) element.color(UiPart.BORDER) else null, borderWidth = border)
        )
    }

    private fun Tools.drawPicture(element: UiElement) {
        val picture = element.picture?.let { files[it] } ?: return
        val scale = min(element.width / picture.width, element.height / picture.height)
        picture.showCurrentFrame()
        val shade = if (element.pointer != null) 1 - PRESSED_DARK else 1f
        val opacity = shapes.opacity
        if (picture.isPremultiplied) {
            batch.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA)
            batch.setColor(shade * opacity, shade * opacity, shade * opacity, opacity)
        } else {
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
            batch.setColor(shade, shade, shade, opacity)
        }
        draw(picture.region, 0f, 0f, picture.width * scale, picture.height * scale)
    }

    private fun Tools.draw(message: UiMessage, controller: UiController, camera: Camera, pixel: Float) {
        val lines = wrap(message.text)
        val size = MESSAGE_TEXT * unit
        val text = pictures.text(lines, size / pixel, false)
        val scale = min(1f, controller.screenWidth * MESSAGE_MAX_WIDTH / (text.width * size + size * 2))
        val width = text.width * size + size * 2
        val height = text.height * size + size
        val inside = controller.screenHeight / 2 - MESSAGE_DISTANCE * unit - height * scale / 2
        val outside = controller.screenHeight / 2 + height
        val share = message.share
        val y = when (message.place) {
            UiPlace.TOP -> outside + (inside - outside) * share
            UiPlace.MIDDLE -> 0f
            UiPlace.BOTTOM -> -outside + (outside - inside) * share
        }
        place.idt().translate(camera.position.x, camera.position.y + y, 0f).scale(scale, scale, 1f)
        begin(camera, pixel / scale, share)
        val radius = min(height / 2, MESSAGE_CORNER * unit)
        shapes.box(0f, -height * SHADOW_DISTANCE, width, height, radius, UiFill(SHADOW), softness = size)
        shapes.box(0f, 0f, width, height, radius, UiFill(MESSAGE))
        drawText(lines, 0f, 0f, size, Color.WHITE, null)
    }

    /** Draws [text] around [x], [y] with letters of [size], or smaller ones if it is wider than [maxWidth]. */
    @Suppress("LongParameterList")
    private fun Tools.drawText(
        text: String, x: Float, y: Float, size: Float, color: Color, outline: Color?, maxWidth: Float = Float.MAX_VALUE
    ) {
        if (text.isBlank() || size <= 0f) {
            return
        }
        val picture = pictures.text(text, size / shapes.pixel, outline != null)
        val shown = size * min(1f, maxWidth / (picture.width * size))
        batch.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA)
        if (outline != null && picture.outline != null) {
            region.setRegion(picture.outline)
            use(outline, color.a)
            draw(region, x, y, picture.width * shown, picture.height * shown)
        }
        region.setRegion(picture.texture)
        use(color)
        draw(region, x, y, picture.width * shown, picture.height * shown)
    }

    /** Draws the left [share] of an icon. */
    private fun Tools.drawIcon(icon: UiIcon, x: Float, y: Float, size: Float, color: Color, share: Float) {
        if (share <= 0f) {
            return
        }
        region.setRegion(pictures.icon(icon))
        region.setRegion(0f, 0f, share, 1f)
        batch.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA)
        use(color)
        draw(region, x - size * (1 - share) / 2, y, size * share, size)
    }

    private fun Tools.use(color: Color, factor: Float = 1f) {
        val alpha = color.a * factor * shapes.opacity
        batch.setColor(color.r * alpha, color.g * alpha, color.b * alpha, alpha)
    }

    private fun Tools.draw(region: TextureRegion, x: Float, y: Float, width: Float, height: Float) {
        batch.begin()
        batch.draw(region, x - width / 2, y - height / 2, width, height)
        batch.end()
    }

    override fun dispose() {
        tools?.dispose()
        tools = null
    }

    companion object {
        private const val BATCH_SIZE = 4
        private const val HALF = 0.5f
        private const val SHADOW_DISTANCE = 0.06f
        private const val SHADOW_SOFTNESS = 0.3f
        private const val GAME_CORNER = 0.28f
        private const val PART_CORNER = 0.25f
        private const val PANEL_CORNER = 40f
        private const val PANEL_SHADOW = 30f
        private const val GAME_BORDER = 0.1f
        private const val THIN_BORDER = 0.07f
        private const val BAR_SPACE = 0.1f
        private const val BAR_TEXT = 0.58f
        private const val LOST_LIGHT = 0.6f
        private const val GLOSS = 0.16f
        private const val PART_GAP = 0.16f
        private const val DEFAULT_PARTS = 10
        private const val MAX_PARTS = 30
        private const val RING_THICKNESS = 0.24f
        private const val RING_CLEAR = 0.5f
        private const val RING_SPACE = 0.2f
        private const val RING_TEXT = 0.5f
        private const val MAX_ICONS = 20
        private const val ICON_STEP = 1.08f
        private const val ICON_FACE = 0.82f
        private const val COUNTER_TEXT = 0.6f
        private const val COUNTER_WIDTH = 2.2f
        private const val COUNTER_SPACE = 1.35f
        private const val COUNTER_ICON = 0.86f
        private const val COUNTER_ICON_PLACE = 0.52f
        private const val COUNTER_TEXT_PLACE = 0.38f
        private const val TIMER_WIDTH = 3.4f
        private const val TIMER_HEIGHT = 1.5f
        private const val HURRY_SECONDS = 10f
        private const val PRESSED_DARK = 0.15f
        private const val BUTTON_TEXT = 0.42f
        private const val BUTTON_TEXT_WIDTH = 0.86f
        private const val SHINE_PLACE = 0.24f
        private const val SHINE_HEIGHT = 0.3f
        private const val SHINE_SPACE = 0.3f
        private const val SWITCH_KNOB = 0.41f
        private const val SLIDER_TRACK = 0.36f
        private const val KNOB_BORDER = 0.14f
        private const val MESSAGE_TEXT = 46f
        private const val MESSAGE_MAX_WIDTH = 0.92f
        private const val MESSAGE_DISTANCE = 70f
        private const val MESSAGE_CORNER = 50f
        private const val MESSAGE_LINE = 28
        private val CLEAR = Color(0f, 0f, 0f, 0f)
        private val SHADOW = Color(0f, 0f, 0f, 0.35f)
        private val SHINE = Color(1f, 1f, 1f, 0.16f)
        private val DARK = Color(0.09f, 0.1f, 0.16f, 0.72f)
        private val PANEL = Color(0.13f, 0.14f, 0.24f, 0.88f)
        private val MESSAGE = Color(0.11f, 0.12f, 0.2f, 0.94f)
        private val BLACK = Color(0.06f, 0.06f, 0.09f, 1f)
        private val OUTLINE = Color(0.06f, 0.06f, 0.09f, 0.9f)
        private val LIGHT = Color(1f, 1f, 1f, 0.95f)
        private val KNOB_SHADE = Color(0.84f, 0.86f, 0.92f, 1f)
        private val GREEN = Color(0.27f, 0.82f, 0.36f, 1f)
        private val BLUE = Color(0.25f, 0.52f, 1f, 1f)
        private val HURRY = Color(1f, 0.36f, 0.32f, 1f)
        private val ICON_COLORS = mapOf(
            UiIcon.HEART to Color(1f, 0.27f, 0.36f, 1f), UiIcon.STAR to Color(1f, 0.8f, 0.16f, 1f),
            UiIcon.COIN to Color(1f, 0.76f, 0.12f, 1f), UiIcon.LIGHTNING to Color(1f, 0.87f, 0.2f, 1f),
            UiIcon.GEM to Color(0.24f, 0.85f, 0.95f, 1f), UiIcon.SHIELD to Color(0.36f, 0.62f, 1f, 1f)
        )

        private fun mix(from: Color, to: Color, share: Float) = Color(from).lerp(to, share).also {
            if (to.a == 1f) {
                it.a = from.a + (1 - from.a) * if (from == DARK) share else 0f
            }
        }

        /** Breaks lines that are too long for a message at spaces. */
        internal fun wrap(text: String): String = text.split('\n').joinToString("\n") { line ->
            val result = StringBuilder()
            var length = 0
            for (word in line.split(' ')) {
                if (length > 0 && length + word.length >= MESSAGE_LINE) {
                    result.append('\n')
                    length = 0
                } else if (length > 0) {
                    result.append(' ')
                }
                result.append(word)
                length += word.length + 1
            }
            result.toString()
        }
    }
}

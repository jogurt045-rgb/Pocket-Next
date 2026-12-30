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

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Camera
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.utils.Disposable
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Draws the joysticks above everything else on the stage. */
class JoystickRenderer : Disposable {
    private var shapeRenderer: ShapeRenderer? = null
    private var batch: SpriteBatch? = null
    private val pictures = JoystickPictures()

    fun draw(joysticks: List<OnScreenJoystick>, camera: Camera) {
        if (joysticks.isEmpty()) {
            return
        }
        joysticks.forEach { draw(it, camera) }
        pictures.tidyUp { joysticks.flatMapTo(HashSet()) { it.pictures.values } }
    }

    private fun draw(joystick: OnScreenJoystick, camera: Camera) {
        val x = joystick.centerX + camera.position.x
        val y = joystick.centerY + camera.position.y
        val knobX = x + joystick.knobX * KNOB_TRAVEL
        val knobY = y + joystick.knobY * KNOB_TRAVEL
        val opacity = joystick.opacity * if (joystick.isEnabled) 1f else DISABLED_OPACITY
        // Loads all at once, so that the game does not falter at the first touch.
        joystick.pictures.values.forEach { pictures[it] }
        val base = joystick.pictures[JoystickPart.BASE]?.let { pictures[it] }
        val knob = joystick.knobPicture?.let { pictures[it] }
        when {
            joystick.style == JoystickStyle.KNOB -> Unit
            base != null -> drawPicture(base, camera, x, y, joystick.radius * 2, opacity)
            else -> drawShapes(camera) { drawBase(it, joystick, x, y, opacity) }
        }
        if (knob != null) {
            drawPicture(knob, camera, knobX, knobY, joystick.radius * KNOB_SIZE * 2, opacity)
        } else {
            drawShapes(camera) { drawKnob(it, joystick, knobX, knobY, opacity) }
        }
    }

    private inline fun drawShapes(camera: Camera, draw: (ShapeRenderer) -> Unit) {
        val renderer = shapeRenderer ?: ShapeRenderer().also { shapeRenderer = it }
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        renderer.projectionMatrix = camera.combined
        renderer.begin(ShapeRenderer.ShapeType.Filled)
        draw(renderer)
        renderer.end()
        Gdx.gl.glDisable(GL20.GL_BLEND)
    }

    /** Draws [picture] around [x], [y] as large as fits into a square with sides of [size]. */
    private fun drawPicture(
        picture: JoystickPicture, camera: Camera, x: Float, y: Float, size: Float, opacity: Float
    ) {
        val batch = batch ?: SpriteBatch(BATCH_SIZE).also { batch = it }
        val scale = picture.scaleTo(size)
        val width = picture.width * scale
        val height = picture.height * scale
        picture.showCurrentFrame()
        batch.projectionMatrix = camera.combined
        if (picture.isPremultiplied) {
            batch.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA)
            batch.setColor(opacity, opacity, opacity, opacity)
        } else {
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
            batch.setColor(1f, 1f, 1f, opacity)
        }
        batch.begin()
        batch.draw(picture.region, x - width / 2, y - height / 2, width, height)
        batch.end()
    }

    private fun drawBase(renderer: ShapeRenderer, joystick: OnScreenJoystick, x: Float, y: Float, opacity: Float) {
        val radius = joystick.radius
        when (joystick.style) {
            JoystickStyle.ARROWS, JoystickStyle.PLAIN -> {
                renderer.use(RING_COLOR, opacity)
                renderer.circle(x, y, radius, SEGMENTS)
                renderer.use(joystick.color?.withAlphaOf(BASE_COLOR) ?: BASE_COLOR, opacity)
                renderer.circle(x, y, radius * BASE_SIZE, SEGMENTS)
            }
            JoystickStyle.RING -> {
                renderer.use(joystick.color?.withAlphaOf(ARROW_COLOR) ?: ARROW_COLOR, opacity)
                drawRing(renderer, x, y, radius)
            }
            JoystickStyle.KNOB -> Unit
        }
        if (joystick.style == JoystickStyle.ARROWS) {
            renderer.use(ARROW_COLOR, opacity)
            drawArrows(renderer, x, y, radius)
        }
    }

    private fun drawKnob(renderer: ShapeRenderer, joystick: OnScreenJoystick, x: Float, y: Float, opacity: Float) {
        val radius = joystick.radius * KNOB_SIZE
        renderer.use(KNOB_EDGE_COLOR, opacity)
        renderer.circle(x, y, radius, SEGMENTS)
        renderer.use(if (joystick.pointer == null) joystick.knobColor ?: KNOB_COLOR else HELD_KNOB_COLOR, opacity)
        renderer.circle(x, y, radius * KNOB_FACE_SIZE, SEGMENTS)
    }

    private fun ShapeRenderer.use(color: Color, opacity: Float) =
        setColor(color.r, color.g, color.b, color.a * opacity)

    private fun Color.withAlphaOf(other: Color) = Color(r, g, b, other.a)

    private fun drawRing(renderer: ShapeRenderer, x: Float, y: Float, radius: Float) {
        val inner = radius * RING_INNER_SIZE
        var cos = 1f
        var sin = 0f
        for (segment in 1..SEGMENTS) {
            val angle = segment * 2 * PI / SEGMENTS
            val nextCos = cos(angle).toFloat()
            val nextSin = sin(angle).toFloat()
            renderer.triangle(
                x + cos * inner, y + sin * inner, x + cos * radius, y + sin * radius,
                x + nextCos * radius, y + nextSin * radius
            )
            renderer.triangle(
                x + cos * inner, y + sin * inner, x + nextCos * radius, y + nextSin * radius,
                x + nextCos * inner, y + nextSin * inner
            )
            cos = nextCos
            sin = nextSin
        }
    }

    private fun drawArrows(renderer: ShapeRenderer, x: Float, y: Float, radius: Float) {
        val tip = radius * ARROW_TIP
        val base = radius * ARROW_BASE
        val half = radius * ARROW_HALF_WIDTH
        renderer.triangle(x, y + tip, x - half, y + base, x + half, y + base)
        renderer.triangle(x, y - tip, x - half, y - base, x + half, y - base)
        renderer.triangle(x + tip, y, x + base, y - half, x + base, y + half)
        renderer.triangle(x - tip, y, x - base, y - half, x - base, y + half)
    }

    override fun dispose() {
        shapeRenderer?.dispose()
        shapeRenderer = null
        batch?.dispose()
        batch = null
        pictures.dispose()
    }

    private companion object {
        const val SEGMENTS = 64
        const val BATCH_SIZE = 8
        const val DISABLED_OPACITY = 0.4f
        const val RING_INNER_SIZE = 0.92f
        const val BASE_SIZE = 0.95f
        const val KNOB_TRAVEL = 0.6f
        const val KNOB_SIZE = 0.44f
        const val KNOB_FACE_SIZE = 0.88f
        const val ARROW_TIP = 0.84f
        const val ARROW_BASE = 0.7f
        const val ARROW_HALF_WIDTH = 0.13f
        val RING_COLOR = Color(1f, 1f, 1f, 0.55f)
        val BASE_COLOR = Color(0.15f, 0.11f, 0.4f, 0.6f)
        val ARROW_COLOR = Color(1f, 1f, 1f, 0.7f)
        val KNOB_EDGE_COLOR = Color(1f, 1f, 1f, 0.95f)
        val KNOB_COLOR = Color(0.4f, 0.32f, 0.91f, 1f)
        val HELD_KNOB_COLOR = Color(1f, 0.54f, 0.36f, 1f)
    }
}

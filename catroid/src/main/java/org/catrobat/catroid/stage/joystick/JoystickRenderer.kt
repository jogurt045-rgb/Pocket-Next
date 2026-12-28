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
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.utils.Disposable
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Draws the joysticks above everything else on the stage. */
class JoystickRenderer : Disposable {
    private var shapeRenderer: ShapeRenderer? = null

    fun draw(joysticks: List<OnScreenJoystick>, camera: Camera) {
        if (joysticks.isEmpty()) {
            return
        }
        val renderer = shapeRenderer ?: ShapeRenderer().also { shapeRenderer = it }
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        renderer.projectionMatrix = camera.combined
        renderer.begin(ShapeRenderer.ShapeType.Filled)
        joysticks.forEach { draw(renderer, it, camera.position.x, camera.position.y) }
        renderer.end()
        Gdx.gl.glDisable(GL20.GL_BLEND)
    }

    private fun draw(renderer: ShapeRenderer, joystick: OnScreenJoystick, cameraX: Float, cameraY: Float) {
        val x = joystick.centerX + cameraX
        val y = joystick.centerY + cameraY
        val radius = joystick.radius
        val opacity = joystick.opacity * if (joystick.isEnabled) 1f else DISABLED_OPACITY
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
        val knobX = x + joystick.knobX * KNOB_TRAVEL
        val knobY = y + joystick.knobY * KNOB_TRAVEL
        renderer.use(KNOB_EDGE_COLOR, opacity)
        renderer.circle(knobX, knobY, radius * KNOB_SIZE, SEGMENTS)
        renderer.use(if (joystick.pointer == null) joystick.knobColor ?: KNOB_COLOR else HELD_KNOB_COLOR, opacity)
        renderer.circle(knobX, knobY, radius * KNOB_SIZE * KNOB_FACE_SIZE, SEGMENTS)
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
    }

    private companion object {
        const val SEGMENTS = 64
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

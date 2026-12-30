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
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.utils.Disposable

/** How a shape is filled: from [top] to [bottom], with a [border]. */
internal class UiFill(val top: Color, val bottom: Color = top, val border: Color? = null, val borderWidth: Float = 0f)

/** Draws round boxes and rings with smooth edges in any size. */
internal class UiShapes : Disposable {
    private val square = Mesh(true, 4, 0, VertexAttribute.Position()).apply {
        setVertices(floatArrayOf(-1f, -1f, 0f, 1f, -1f, 0f, -1f, 1f, 0f, 1f, 1f, 0f))
    }
    private val shader = ShaderProgram(VERTEX, FRAGMENT)

    /** From the coordinates of the element that is drawn to the display. */
    val transform = Matrix4()

    /** The size of a pixel of the display in these coordinates. */
    var pixel = 1f
    var opacity = 1f

    /** Only what is left of [clip] is drawn. */
    fun box(
        x: Float, y: Float, width: Float, height: Float, radius: Float, fill: UiFill, clip: Float = Float.MAX_VALUE,
        softness: Float = pixel
    ) = draw(x, y, width / 2, height / 2, radius, fill, minOf(clip, x + width), softness, 0f, 0f)

    fun circle(x: Float, y: Float, radius: Float, fill: UiFill) = box(x, y, radius * 2, radius * 2, radius, fill)

    /** The [share] of a ring from the top to the right. The [radius] is that of its outer edge. */
    fun ring(x: Float, y: Float, radius: Float, thickness: Float, share: Float, fill: UiFill) =
        draw(x, y, radius, radius, 0f, fill, x + radius * 2, pixel, thickness, share)

    @Suppress("LongParameterList")
    private fun draw(
        x: Float, y: Float, halfWidth: Float, halfHeight: Float, radius: Float, fill: UiFill, clip: Float,
        softness: Float, thickness: Float, share: Float
    ) {
        if (!shader.isCompiled || halfWidth <= 0f || halfHeight <= 0f) {
            return
        }
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA)
        shader.bind()
        shader.setUniformMatrix("u_transform", transform)
        shader.setUniformf("u_center", x, y)
        shader.setUniformf("u_half", halfWidth, halfHeight)
        shader.setUniformf("u_radius", minOf(radius, halfWidth, halfHeight))
        shader.setUniformf("u_top", fill.top)
        shader.setUniformf("u_bottom", fill.bottom)
        shader.setUniformf("u_border", fill.border ?: fill.top)
        shader.setUniformf("u_borderWidth", if (fill.border == null) 0f else fill.borderWidth)
        shader.setUniformf("u_soft", softness)
        shader.setUniformf("u_clip", clip)
        shader.setUniformf("u_ring", thickness, share)
        shader.setUniformf("u_opacity", opacity)
        square.render(shader, GL20.GL_TRIANGLE_STRIP)
    }

    override fun dispose() {
        square.dispose()
        shader.dispose()
    }

    private companion object {
        const val VERTEX = """
attribute vec3 a_position;
uniform mat4 u_transform;
uniform vec2 u_center;
uniform vec2 u_half;
uniform float u_soft;
varying vec2 v_place;
void main() {
    v_place = a_position.xy * (u_half + u_soft);
    gl_Position = u_transform * vec4(u_center + v_place, 0.0, 1.0);
}
"""
        const val FRAGMENT = """
#ifdef GL_ES
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
#endif
varying vec2 v_place;
uniform vec2 u_center;
uniform vec2 u_half;
uniform float u_radius;
uniform vec4 u_top;
uniform vec4 u_bottom;
uniform vec4 u_border;
uniform float u_borderWidth;
uniform float u_soft;
uniform float u_clip;
uniform vec2 u_ring;
uniform float u_opacity;
float toBox(vec2 place) {
    vec2 corner = abs(place) - u_half + u_radius;
    return min(max(corner.x, corner.y), 0.0) + length(max(corner, 0.0)) - u_radius;
}
float toRing(vec2 place) {
    float half_ = u_ring.x * 0.5;
    float middle = u_half.x - half_;
    float turn = 6.2831853 * u_ring.y;
    float angle = atan(place.x, place.y);
    if (angle < 0.0) {
        angle += 6.2831853;
    }
    if (u_ring.y >= 0.999 || angle <= turn) {
        return abs(length(place) - middle) - half_;
    }
    return min(length(place - vec2(0.0, middle)), length(place - vec2(sin(turn), cos(turn)) * middle)) - half_;
}
void main() {
    float away = u_ring.x > 0.0 ? toRing(v_place) : toBox(v_place);
    float shape = clamp(0.5 - away / u_soft, 0.0, 1.0);
    vec4 color = mix(u_bottom, u_top, clamp(v_place.y / u_half.y * 0.5 + 0.5, 0.0, 1.0));
    if (u_borderWidth > 0.0) {
        color = mix(color, u_border, clamp(0.5 + (away + u_borderWidth) / u_soft, 0.0, 1.0));
    }
    float visible = shape * color.a * u_opacity * clamp(0.5 + (u_clip - u_center.x - v_place.x) / u_soft, 0.0, 1.0);
    gl_FragColor = vec4(color.rgb * visible, visible);
}
"""
    }
}

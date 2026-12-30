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
package org.catrobat.catroid.three

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Camera
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.BufferUtils
import com.badlogic.gdx.utils.Disposable
import kotlin.math.max
import kotlin.math.min

/**
 * Takes realistic pictures of the 3D world: the world is drawn into a picture first, which then
 * gets smooth edges, dark corners and a glow around bright places before the stage shows it.
 */
internal class Film3D private constructor() : Disposable {
    private val square = Mesh(true, 4, 0, VertexAttribute.Position()).apply {
        setVertices(floatArrayOf(-1f, -1f, 0f, 1f, -1f, 0f, -1f, 1f, 0f, 1f, 1f, 0f))
    }
    private val skyShader = shader(SKY)
    private val cornerShader = shader(CORNERS)
    private val glowShader = shader(GLOW)
    private val blurShader = shader(BLUR)
    private val finalShader = shader(FINAL)
    private var picture: PictureBuffer? = null
    private var corners: PictureBuffer? = null
    private var glow: PictureBuffer? = null
    private var glowDraft: PictureBuffer? = null
    private var isImpossible = false
    private var stageBuffer = 0
    private val numbers = BufferUtils.newIntBuffer(16)
    private val zenith = Color()
    private val horizon = Color()

    /** From now on all is drawn into the picture. Returns false if the device cannot do that. */
    fun begin(area: ScreenArea): Boolean {
        if (isImpossible || area.width <= 0 || area.height <= 0) {
            return false
        }
        Gdx.gl.glGetIntegerv(GL20.GL_FRAMEBUFFER_BINDING, numbers)
        stageBuffer = numbers.get(0)
        if (picture?.width != area.width || picture?.height != area.height) {
            createPictures(area.width, area.height)
        }
        val picture = picture
        if (picture == null || !picture.isComplete) {
            isImpossible = true
            disposePictures()
            Gdx.gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, stageBuffer)
            return false
        }
        picture.bind()
        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST)
        Gdx.gl.glDepthMask(true)
        Gdx.gl.glClearColor(0f, 0f, 0f, 0f)
        Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT or GL20.GL_COLOR_BUFFER_BIT)
        return true
    }

    private fun createPictures(width: Int, height: Int) {
        disposePictures()
        val hasDepthTexture = Gdx.graphics.glVersion.majorVersion >= 3 ||
            Gdx.graphics.supportsExtension("GL_OES_depth_texture") || Gdx.graphics.supportsExtension("GL_ARB_depth_texture")
        picture = PictureBuffer(width, height, if (hasDepthTexture) DepthKind.TEXTURE else DepthKind.BUFFER)
        if (picture?.isComplete == false && hasDepthTexture) {
            picture?.dispose()
            picture = PictureBuffer(width, height, DepthKind.BUFFER)
        }
        if (picture?.hasDepthTexture == true) {
            corners = PictureBuffer(max(1, width / 2), max(1, height / 2), DepthKind.NONE)
        }
        // The glow is as wide on small as on large displays.
        val scale = GLOW_PIXELS / min(width, height)
        val glowWidth = max(1, (width * scale).toInt())
        val glowHeight = max(1, (height * scale).toInt())
        glow = PictureBuffer(glowWidth, glowHeight, DepthKind.NONE)
        glowDraft = PictureBuffer(glowWidth, glowHeight, DepthKind.NONE)
    }

    /** Draws a clear sky with a sun behind everything else. Without a sky the stage shines through. */
    fun drawSky(world: World3D, sunDirection: Vector3) {
        val sky = world.sky ?: return
        val camera = world.camera.camera
        zenith.set(sky).mul(ZENITH, ZENITH, ZENITH, 1f)
        horizonOf(sky, horizon)
        val far = camera.frustum.planePoints
        draw(skyShader) { shader ->
            shader.setUniformf("u_corner", far[4].x - camera.position.x, far[4].y - camera.position.y, far[4].z - camera.position.z)
            shader.setUniformf("u_right", far[5].x - far[4].x, far[5].y - far[4].y, far[5].z - far[4].z)
            shader.setUniformf("u_up", far[7].x - far[4].x, far[7].y - far[4].y, far[7].z - far[4].z)
            shader.setUniformf("u_sun", -sunDirection.x, -sunDirection.y, -sunDirection.z)
            shader.setUniformf("u_zenith", zenith.r, zenith.g, zenith.b)
            shader.setUniformf("u_sky", sky.r, sky.g, sky.b)
            shader.setUniformf("u_horizon", horizon.r, horizon.g, horizon.b)
            shader.setUniformf("u_shine", brightnessOf(sky) * min(world.brightness, 1f))
        }
    }

    /** Puts the picture into [area] of the stage. */
    fun end(area: ScreenArea, camera: Camera, hasSky: Boolean, hasDarkCorners: Boolean) {
        val picture = picture ?: return
        val corners = corners?.takeIf { hasDarkCorners && it.isComplete }
        if (corners != null) {
            corners.bind()
            use(0, picture.depth)
            draw(cornerShader) { shader ->
                shader.setUniformi("u_depth", 0)
                shader.setUniformf("u_range", camera.near, camera.far)
                val high = camera.projection.values
                shader.setUniformf("u_scale", 1f / high[0], 1f / high[5])
                shader.setUniformf("u_pixel", 1f / picture.width, 1f / picture.height)
            }
        }
        val glow = glow?.takeIf { it.isComplete }
        val draft = glowDraft?.takeIf { it.isComplete }
        if (glow != null && draft != null) {
            glow.bind()
            use(0, picture.color)
            draw(glowShader) { shader ->
                shader.setUniformi("u_picture", 0)
                shader.setUniformf("u_step", 0.25f / glow.width, 0.25f / glow.height)
            }
            blur(glow, draft, 1f / glow.width, 0f)
            blur(draft, glow, 0f, 1f / glow.height)
        }
        Gdx.gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, stageBuffer)
        Gdx.gl.glViewport(area.x, area.y, area.width, area.height)
        use(2, corners?.color ?: 0)
        use(1, if (draft != null) glow?.color ?: 0 else 0)
        use(0, picture.color)
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA)
        draw(finalShader, blends = true) { shader ->
            shader.setUniformi("u_picture", 0)
            shader.setUniformi("u_glow", 1)
            shader.setUniformi("u_corners", 2)
            shader.setUniformf("u_strength", if (corners != null) 1f else 0f, if (glow != null && draft != null) GLOW_STRENGTH else 0f)
            shader.setUniformf("u_opacity", if (hasSky) 1f else 0f)
            shader.setUniformf("u_pixel", 1f / picture.width, 1f / picture.height)
        }
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        for (unit in 2 downTo 0) {
            use(unit, 0)
        }
    }

    private fun blur(from: PictureBuffer, to: PictureBuffer, stepX: Float, stepY: Float) {
        to.bind()
        use(0, from.color)
        draw(blurShader) { shader ->
            shader.setUniformi("u_picture", 0)
            shader.setUniformf("u_step", stepX, stepY)
        }
    }

    private fun use(unit: Int, texture: Int) {
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0 + unit)
        Gdx.gl.glBindTexture(GL20.GL_TEXTURE_2D, texture)
    }

    private inline fun draw(shader: ShaderProgram, blends: Boolean = false, setUp: (ShaderProgram) -> Unit) {
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDisable(GL20.GL_CULL_FACE)
        Gdx.gl.glDepthMask(false)
        if (!blends) {
            Gdx.gl.glDisable(GL20.GL_BLEND)
        }
        shader.bind()
        setUp(shader)
        square.render(shader, GL20.GL_TRIANGLE_STRIP)
        Gdx.gl.glDepthMask(true)
    }

    private fun disposePictures() {
        listOfNotNull(picture, corners, glow, glowDraft).forEach(Disposable::dispose)
        picture = null
        corners = null
        glow = null
        glowDraft = null
    }

    override fun dispose() {
        disposePictures()
        listOf(square, skyShader, cornerShader, glowShader, blurShader, finalShader).forEach(Disposable::dispose)
    }

    companion object {
        private const val ZENITH = 0.72f
        private const val HAZE = 0.55f
        private const val GLOW_PIXELS = 270f
        private const val GLOW_STRENGTH = 0.55f

        /** Returns `null` if the graphics chip does not understand the shaders. */
        fun createOrNull(): Film3D? = try {
            Film3D()
        } catch (exception: IllegalStateException) {
            Gdx.app?.error("Film3D", "Realistic graphics go without a glow.", exception)
            null
        }

        /** The haze where a [sky] meets the ground. It is bright at day and dark at night. */
        fun horizonOf(sky: Color, result: Color): Color {
            val light = brightnessOf(sky)
            val haze = min(1f, light * 1.35f)
            return result.set(sky).lerp(haze, haze, haze, 1f, HAZE)
        }

        private fun brightnessOf(color: Color) = 0.3f * color.r + 0.59f * color.g + 0.11f * color.b

        private fun shader(fragment: String): ShaderProgram {
            val shader = ShaderProgram(VERTEX, PRECISION + fragment)
            if (!shader.isCompiled) {
                val problem = shader.log
                shader.dispose()
                throw IllegalStateException(problem)
            }
            return shader
        }

        private const val VERTEX = """
attribute vec3 a_position;
varying vec2 v_uv;
void main() {
    v_uv = a_position.xy * 0.5 + 0.5;
    gl_Position = vec4(a_position.xy, 0.0, 1.0);
}
"""
        private const val PRECISION = """
#ifdef GL_ES
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
#endif
varying vec2 v_uv;
float dither(vec2 place) { return fract(52.9829189 * fract(dot(place, vec2(0.06711056, 0.00583715)))); }
"""
        private const val SKY = """
uniform vec3 u_corner;
uniform vec3 u_right;
uniform vec3 u_up;
uniform vec3 u_sun;
uniform vec3 u_zenith;
uniform vec3 u_sky;
uniform vec3 u_horizon;
uniform float u_shine;
void main() {
    vec3 view = normalize(u_corner + u_right * v_uv.x + u_up * v_uv.y);
    float height = max(view.y, 0.0);
    vec3 color = mix(u_horizon, u_sky, smoothstep(0.0, 0.28, height));
    color = mix(color, u_zenith, smoothstep(0.2, 1.0, height));
    color *= 1.0 - 0.18 * smoothstep(0.0, -0.6, view.y);
    float toSun = max(dot(view, u_sun), 0.0);
    color += vec3(1.0, 0.86, 0.66) * u_shine * (pow(toSun, 6.0) * 0.12 + pow(toSun, 90.0) * 0.3);
    color = mix(color, vec3(1.0, 0.98, 0.92), smoothstep(0.9993, 0.9997, toSun) * min(u_shine * 1.6, 1.0));
    gl_FragColor = vec4(color + (dither(gl_FragCoord.xy) - 0.5) / 255.0, 1.0);
}
"""

        /** Looks around each point for things that keep the light of the sky away from it. */
        private const val CORNERS = """
uniform sampler2D u_depth;
uniform vec2 u_range;
uniform vec2 u_scale;
uniform vec2 u_pixel;
float distanceAt(vec2 uv) {
    float depth = texture2D(u_depth, uv).r * 2.0 - 1.0;
    return 2.0 * u_range.x * u_range.y / (u_range.y + u_range.x - depth * (u_range.y - u_range.x));
}
vec3 pointAt(vec2 uv) {
    float away = distanceAt(uv);
    return vec3((uv * 2.0 - 1.0) * u_scale * away, -away);
}
void main() {
    vec2 uv = (floor(gl_FragCoord.xy) * 2.0 + 0.5) * u_pixel;
    if (texture2D(u_depth, uv).r >= 0.99999) {
        gl_FragColor = vec4(1.0);
        return;
    }
    vec3 point = pointAt(uv);
    vec3 right = pointAt(uv + vec2(u_pixel.x, 0.0)) - point;
    vec3 left = point - pointAt(uv - vec2(u_pixel.x, 0.0));
    vec3 up = pointAt(uv + vec2(0.0, u_pixel.y)) - point;
    vec3 down = point - pointAt(uv - vec2(0.0, u_pixel.y));
    vec3 normal = normalize(cross(abs(right.z) < abs(left.z) ? right : left, abs(up.z) < abs(down.z) ? up : down));
    float reach = 0.6;
    vec2 size = min(reach / (-point.z * u_scale * 2.0), vec2(0.12));
    float turn = dither(gl_FragCoord.xy) * 6.2832;
    float sum = 0.0;
    for (int index = 0; index < 10; index++) {
        float share = (float(index) + 0.5) / 10.0;
        float angle = turn + float(index) * 2.4;
        vec2 place = clamp(uv + vec2(cos(angle), sin(angle)) * size * sqrt(share), vec2(0.0), vec2(1.0));
        vec3 other = pointAt(place) - point;
        float apart = dot(other, other);
        float above = dot(other, normal) - 0.012 * -point.z * 0.2 - 0.01;
        sum += max(above, 0.0) / (apart + 0.02) * max(1.0 - apart / (reach * reach), 0.0);
    }
    float light = clamp(1.0 - sum * 0.2, 0.0, 1.0);
    gl_FragColor = vec4(vec3(mix(light, 1.0, smoothstep(30.0, 60.0, -point.z))), 1.0);
}
"""
        private const val GLOW = """
uniform sampler2D u_picture;
uniform vec2 u_step;
vec3 bright(vec2 uv) {
    vec3 color = texture2D(u_picture, uv).rgb;
    float most = max(color.r, max(color.g, color.b));
    return color * smoothstep(0.82, 1.0, most);
}
void main() {
    vec3 color = bright(v_uv + u_step) + bright(v_uv - u_step) +
        bright(v_uv + vec2(u_step.x, -u_step.y)) + bright(v_uv + vec2(-u_step.x, u_step.y));
    gl_FragColor = vec4(color * 0.25, 1.0);
}
"""
        private const val BLUR = """
uniform sampler2D u_picture;
uniform vec2 u_step;
void main() {
    vec3 color = texture2D(u_picture, v_uv).rgb * 0.16;
    for (int index = 1; index < 6; index++) {
        float away = float(index) * 2.0 - 0.5;
        float weight = 0.19 * exp(-away * away / 30.0);
        color += (texture2D(u_picture, v_uv + u_step * away).rgb + texture2D(u_picture, v_uv - u_step * away).rgb) * weight;
    }
    gl_FragColor = vec4(color, 1.0);
}
"""

        /** Smooths edges along their direction, then adds the corners, the glow and darker borders. */
        private const val FINAL = """
uniform sampler2D u_picture;
uniform sampler2D u_glow;
uniform sampler2D u_corners;
uniform vec2 u_strength;
uniform vec2 u_pixel;
uniform float u_opacity;
float lightOf(vec4 color) { return dot(color, vec4(0.299, 0.587, 0.114, 0.3)); }
void main() {
    vec4 middle = texture2D(u_picture, v_uv);
    float nw = lightOf(texture2D(u_picture, v_uv + vec2(-1.0, 1.0) * u_pixel));
    float ne = lightOf(texture2D(u_picture, v_uv + vec2(1.0, 1.0) * u_pixel));
    float sw = lightOf(texture2D(u_picture, v_uv + vec2(-1.0, -1.0) * u_pixel));
    float se = lightOf(texture2D(u_picture, v_uv + vec2(1.0, -1.0) * u_pixel));
    float m = lightOf(middle);
    float least = min(m, min(min(nw, ne), min(sw, se)));
    float most = max(m, max(max(nw, ne), max(sw, se)));
    vec4 color = middle;
    if (most - least > max(0.04, most * 0.1)) {
        vec2 along = vec2((nw + ne) - (sw + se), (nw + sw) - (ne + se));
        float reduce = max((nw + ne + sw + se) * 0.03125, 0.0078);
        along = clamp(along / (min(abs(along.x), abs(along.y)) + reduce), -8.0, 8.0) * u_pixel;
        vec4 close = 0.5 * (texture2D(u_picture, v_uv + along * -0.1667) + texture2D(u_picture, v_uv + along * 0.1667));
        vec4 wide = close * 0.5 + 0.25 * (texture2D(u_picture, v_uv + along * -0.5) + texture2D(u_picture, v_uv + along * 0.5));
        float light = lightOf(wide);
        color = light < least || light > most ? close : wide;
    }
    if (u_strength.x > 0.0) {
        vec2 stride = u_pixel * 2.0;
        float corner = 0.0;
        for (int x = 0; x < 4; x++) {
            for (int y = 0; y < 4; y++) {
                corner += texture2D(u_corners, v_uv + (vec2(float(x), float(y)) - 1.5) * stride).r;
            }
        }
        color.rgb *= mix(1.0, corner / 16.0, u_strength.x);
    }
    vec3 glow = texture2D(u_glow, v_uv).rgb * u_strength.y;
    color.rgb += glow * (1.0 - color.rgb);
    vec2 side = v_uv - 0.5;
    color.rgb *= 1.0 - dot(side, side) * 0.28;
    gl_FragColor = vec4(color.rgb, max(max(color.a, u_opacity), min(max(glow.r, max(glow.g, glow.b)), 1.0)));
}
"""
    }
}

private enum class DepthKind { NONE, BUFFER, TEXTURE }

/** A picture that the graphics chip draws into. */
private class PictureBuffer(val width: Int, val height: Int, depthKind: DepthKind) : Disposable {
    val color = texture()
    val depth = if (depthKind == DepthKind.TEXTURE) texture() else 0
    private val depthBuffer = if (depthKind == DepthKind.BUFFER) Gdx.gl.glGenRenderbuffer() else 0
    private val buffer = Gdx.gl.glGenFramebuffer()
    val isComplete: Boolean
    val hasDepthTexture: Boolean
        get() = depth != 0

    init {
        val gl = Gdx.gl
        gl.glBindTexture(GL20.GL_TEXTURE_2D, color)
        gl.glTexImage2D(GL20.GL_TEXTURE_2D, 0, GL20.GL_RGBA, width, height, 0, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, null)
        setFilter(GL20.GL_LINEAR)
        gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, buffer)
        gl.glFramebufferTexture2D(GL20.GL_FRAMEBUFFER, GL20.GL_COLOR_ATTACHMENT0, GL20.GL_TEXTURE_2D, color, 0)
        when (depthKind) {
            DepthKind.TEXTURE -> {
                gl.glBindTexture(GL20.GL_TEXTURE_2D, depth)
                gl.glTexImage2D(
                    GL20.GL_TEXTURE_2D, 0, GL20.GL_DEPTH_COMPONENT, width, height, 0, GL20.GL_DEPTH_COMPONENT,
                    GL20.GL_UNSIGNED_INT, null
                )
                setFilter(GL20.GL_NEAREST)
                gl.glFramebufferTexture2D(GL20.GL_FRAMEBUFFER, GL20.GL_DEPTH_ATTACHMENT, GL20.GL_TEXTURE_2D, depth, 0)
            }
            DepthKind.BUFFER -> {
                gl.glBindRenderbuffer(GL20.GL_RENDERBUFFER, depthBuffer)
                val hasFineDepth = Gdx.graphics.glVersion.majorVersion >= 3 || Gdx.graphics.supportsExtension("GL_OES_depth24")
                val format = if (hasFineDepth) DEPTH_24 else GL20.GL_DEPTH_COMPONENT16
                gl.glRenderbufferStorage(GL20.GL_RENDERBUFFER, format, width, height)
                gl.glBindRenderbuffer(GL20.GL_RENDERBUFFER, 0)
                gl.glFramebufferRenderbuffer(GL20.GL_FRAMEBUFFER, GL20.GL_DEPTH_ATTACHMENT, GL20.GL_RENDERBUFFER, depthBuffer)
            }
            DepthKind.NONE -> Unit
        }
        gl.glBindTexture(GL20.GL_TEXTURE_2D, 0)
        isComplete = gl.glCheckFramebufferStatus(GL20.GL_FRAMEBUFFER) == GL20.GL_FRAMEBUFFER_COMPLETE
        while (gl.glGetError() != GL20.GL_NO_ERROR) {
            // A device that refuses a format says so here as well as above.
        }
    }

    private fun texture() = Gdx.gl.glGenTexture()

    private fun setFilter(filter: Int) {
        Gdx.gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_MIN_FILTER, filter)
        Gdx.gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_MAG_FILTER, filter)
        Gdx.gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_WRAP_S, GL20.GL_CLAMP_TO_EDGE)
        Gdx.gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_WRAP_T, GL20.GL_CLAMP_TO_EDGE)
    }

    fun bind() {
        Gdx.gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, buffer)
        Gdx.gl.glViewport(0, 0, width, height)
    }

    override fun dispose() {
        Gdx.gl.glDeleteFramebuffer(buffer)
        Gdx.gl.glDeleteTexture(color)
        if (depth != 0) {
            Gdx.gl.glDeleteTexture(depth)
        }
        if (depthBuffer != 0) {
            Gdx.gl.glDeleteRenderbuffer(depthBuffer)
        }
    }

    private companion object {
        const val DEPTH_24 = 0x81A6
    }
}

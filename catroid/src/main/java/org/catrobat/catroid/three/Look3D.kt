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

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.Vector3
import net.mgsx.gltf.scene3d.lights.DirectionalLightEx
import net.mgsx.gltf.scene3d.shaders.PBRShaderProvider
import net.mgsx.gltf.scene3d.utils.IBLBuilder

/** Gives the 3D world the look of a picture from a studio: soft shadows, shining edges and strong colors. */
/** How the 3D world is drawn. Projects store the names. */
enum class Graphics3D {
    /** Strong colors and bright edges like in a cartoon. */
    CARTOON,

    /** Light and colors like in a photo. */
    REALISTIC,

    /** Also with finer shadows and dark corners, for fast devices. */
    REALISTIC_MAX;

    val isRealistic: Boolean
        get() = this != CARTOON

    companion object {
        fun fromId(id: String): Graphics3D = entries.firstOrNull { it.name == id } ?: CARTOON
    }
}

internal object Look3D {
    /** What realistic objects reflect: a clear sky with a sun over a gray ground. */
    fun createOutdoors(sun: DirectionalLightEx): IBLBuilder = IBLBuilder.createCustom(sun).apply {
        nearSkyColor.set(0.42f, 0.6f, 0.86f, 1f)
        farSkyColor.set(0.84f, 0.89f, 0.95f, 1f)
        farGroundColor.set(0.5f, 0.48f, 0.45f, 1f)
        nearGroundColor.set(0.3f, 0.28f, 0.26f, 1f)
        lights.first().exponent = SUN_EXPONENT
    }

    /** What objects of a cartoon reflect: a bright sky, a warm ground and large lamps around them. */
    fun createStudio(sun: DirectionalLightEx): IBLBuilder = IBLBuilder.createCustom(sun).apply {
        nearSkyColor.set(0.72f, 0.86f, 1f, 1f)
        farSkyColor.set(0.93f, 0.95f, 1f, 1f)
        farGroundColor.set(0.62f, 0.56f, 0.5f, 1f)
        nearGroundColor.set(0.5f, 0.42f, 0.36f, 1f)
        lights.first().exponent = SUN_EXPONENT
        lights.add(lamp(Vector3(0.9f, -0.5f, -0.35f), Color(1f, 0.93f, 0.82f, 1f)))
        lights.add(lamp(Vector3(-0.3f, -0.55f, 0.9f), Color(0.9f, 0.96f, 1f, 1f)))
    }

    private fun lamp(direction: Vector3, color: Color) = IBLBuilder.Light().apply {
        this.direction.set(direction).nor()
        this.color.set(color)
        exponent = LAMP_EXPONENT
    }

    /** The shader of the library with other shadows and colors. */
    fun fragmentShader(isRealistic: Boolean): String = PBRShaderProvider.getDefaultFragmentShader()
        .replaceOnce(OLD_SHADOW, "float getOldShadow()")
        .replaceOnce(OLD_MAIN, NEW_SHADOW + OLD_MAIN)
        .replaceOnce(OLD_COLOR, (if (isRealistic) FILM_COLOR else NEW_COLOR) + OLD_COLOR)
        .let { if (isRealistic) it.withSoftTerminator() else it }

    /** Hides the steps where the light only just reaches a round surface. */
    private fun String.withSoftTerminator() = replaceOnce("uniform float u_shadowBias;", "uniform float u_shadowBias;\nfloat biasFactor = 1.0;")
        .replaceOnce("+ u_shadowBias)", "+ u_shadowBias * biasFactor)")
        .replaceOnce(
            "float shadows = getShadow();", """
    float toLight = max(dot(n, -u_dirLights[0].direction), 0.0);
    biasFactor = 1.0 + 6.0 * (1.0 - toLight) * (1.0 - toLight);
    float shadows = getShadow() * smoothstep(0.0, 0.3, toLight);"""
        )

    private fun String.replaceOnce(old: String, new: String): String {
        val index = lastIndexOf(old)
        check(index >= 0) { "The shader has changed: $old" }
        return replaceRange(index, index + old.length, new)
    }

    private const val SUN_EXPONENT = 60f
    private const val LAMP_EXPONENT = 14f
    private const val OLD_SHADOW = "float getShadow()"
    private const val OLD_MAIN = "void main() {"
    private const val OLD_COLOR = "    // final frag color"

    /** Nine neighbors in the shadow map, weighted so that the edge of a shadow has no steps. */
    private const val NEW_SHADOW = """
#ifdef shadowMapFlag
float getShadow()
{
    float size = 0.5 / u_shadowPCFOffset;
    vec2 place = v_shadowMapUv.xy * size - 0.5;
    vec2 part = fract(place);
    vec2 middle = (floor(place) + 0.5) / size;
    float pixel = 1.0 / size;
    vec3 across = vec3(1.0 - part.x, 1.0, part.x);
    vec3 down = vec3(1.0 - part.y, 1.0, part.y);
    vec3 row0 = vec3(getShadowness(middle + vec2(-pixel, -pixel) - v_shadowMapUv.xy), getShadowness(middle + vec2(0.0, -pixel) - v_shadowMapUv.xy), getShadowness(middle + vec2(pixel, -pixel) - v_shadowMapUv.xy));
    vec3 row1 = vec3(getShadowness(middle + vec2(-pixel, 0.0) - v_shadowMapUv.xy), getShadowness(middle - v_shadowMapUv.xy), getShadowness(middle + vec2(pixel, 0.0) - v_shadowMapUv.xy));
    vec3 row2 = vec3(getShadowness(middle + vec2(-pixel, pixel) - v_shadowMapUv.xy), getShadowness(middle + vec2(0.0, pixel) - v_shadowMapUv.xy), getShadowness(middle + vec2(pixel, pixel) - v_shadowMapUv.xy));
    return dot(vec3(dot(row0, across), dot(row1, across), dot(row2, across)), down) * 0.25;
}
#endif

"""

    /** A bright edge, stronger colors, and bright places that do not turn into a white area. */
    private const val NEW_COLOR = """
    float edge = 1.0 - NdotV;
    color += (baseColor.rgb * 0.7 + 0.3) * vec3(0.85, 0.95, 1.0) * (edge * edge * edge * 0.35 * clamp(n.y * 0.6 + 0.5, 0.0, 1.0) * (1.0 - perceptualRoughness * 0.75));
    color = max(mix(vec3(dot(color, vec3(0.2126, 0.7152, 0.0722))), color, 1.15), vec3(0.0));
    color = mix(color, 0.7 + 0.3 * (1.0 - exp((0.7 - color) / 0.3)), step(vec3(0.7), color));

"""

    /** Colors as on film: bright light turns white softly, and shadows stay deep. */
    private const val FILM_COLOR = """
    color = max(color, vec3(0.0)) * 0.8;
    color = clamp((color * (2.51 * color + 0.03)) / (color * (2.43 * color + 0.59) + 0.14), 0.0, 1.0);

"""
}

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
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Disposable
import net.mgsx.gltf.scene3d.attributes.FogAttribute
import net.mgsx.gltf.scene3d.attributes.PBRCubemapAttribute
import net.mgsx.gltf.scene3d.attributes.PBRFloatAttribute
import net.mgsx.gltf.scene3d.attributes.PBRTextureAttribute
import net.mgsx.gltf.scene3d.lights.DirectionalLightEx
import net.mgsx.gltf.scene3d.lights.DirectionalShadowLight
import net.mgsx.gltf.scene3d.scene.SceneManager
import net.mgsx.gltf.scene3d.shaders.PBRShaderProvider

/** The light, the reflections and the shaders for one kind of graphics. */
internal class Studio3D(private val graphics: Graphics3D) : Disposable {
    private val shadowPixels = if (graphics == Graphics3D.REALISTIC_MAX) FINE_SHADOW_PIXELS else SHADOW_PIXELS
    private val sun = DirectionalLightEx()
    private val shadowSun = DirectionalShadowLight(shadowPixels, shadowPixels, SHADOW_AREA, SHADOW_AREA, 1f, SHADOW_FAR)
    private val textures: List<Disposable>
    private var hasShadows = false
    private val center = Vector3()
    private val direction = Vector3()
    private val ambient = ColorAttribute(ColorAttribute.AmbientLight, Color(Color.WHITE))
    private val fogColor = ColorAttribute(ColorAttribute.Fog, Color(Color.WHITE))
    private val fog = FogAttribute.createFog(FOG_NEAR, FOG_FAR, FOG_CURVE)
    val manager: SceneManager

    /** Where the light goes to. */
    val sunDirection: Vector3
        get() = (if (hasShadows) shadowSun else sun).direction

    init {
        val shaders = PBRShaderProvider.createDefaultConfig().apply {
            numBones = MAX_BONES
            numDirectionalLights = 1
            numPointLights = MAX_POINT_LIGHTS
            numSpotLights = 0
            fragmentShader = Look3D.fragmentShader(graphics.isRealistic)
        }
        val depth = PBRShaderProvider.createDefaultDepthConfig().apply {
            numBones = MAX_BONES
        }
        manager = SceneManager(PBRShaderProvider.createDefault(shaders), PBRShaderProvider.createDefaultDepth(depth))
        sun.direction.set(-0.5f, -1f, -0.5f).nor()
        sun.color.set(Color.WHITE)
        val sky = if (graphics.isRealistic) Look3D.createOutdoors(sun) else Look3D.createStudio(sun)
        val diffuse = sky.buildIrradianceMap(DIFFUSE_PIXELS)
        val specular = sky.buildRadianceMap(SPECULAR_LEVELS)
        sky.dispose()
        val table = Texture(Gdx.files.classpath("net/mgsx/gltf/shaders/brdfLUT.png"))
        textures = listOf(diffuse, specular, table)
        if (graphics.isRealistic) {
            sun.color.set(SUN_COLOR)
            shadowSun.color.set(SUN_COLOR)
        }
        manager.environment.apply {
            set(PBRTextureAttribute(PBRTextureAttribute.BRDFLUTTexture, table))
            set(PBRCubemapAttribute.createDiffuseEnv(diffuse), PBRCubemapAttribute.createSpecularEnv(specular))
            set(PBRFloatAttribute(PBRFloatAttribute.ShadowBias, if (graphics.isRealistic) FINE_SHADOW_BIAS else SHADOW_BIAS))
            set(ambient)
            add(sun)
        }
    }

    /** Whether an object of this size around [center] throws a shadow that can be seen. */
    fun canShadow(center: Vector3, radius: Float): Boolean =
        center.dst(shadowSun.getCenter(direction)) < SHADOW_AREA + radius

    fun updateLight(world: World3D) {
        if (hasShadows != world.hasShadows) {
            hasShadows = world.hasShadows
            manager.environment.remove(if (hasShadows) sun else shadowSun)
            manager.environment.add(if (hasShadows) shadowSun else sun)
        }
        val light = if (hasShadows) shadowSun else sun
        light.direction.set(0f, -SUN_HEIGHT, 1f).rotate(Vector3.Y, world.lightDirection + 180f).nor()
        light.intensity = world.brightness * if (graphics.isRealistic) REAL_SUN else SUN
        light.updateColor()
        val strength = world.brightness * if (graphics.isRealistic) REAL_AMBIENT else AMBIENT
        ambient.color.set(strength, strength, strength, 1f)
        if (graphics.isRealistic) {
            updateSky(world)
        }
        if (hasShadows) {
            moveShadows(world)
        }
    }

    /** A sky gives things its color, and those far away vanish in the haze. */
    private fun updateSky(world: World3D) {
        val sky = world.sky
        if (sky == null) {
            manager.environment.remove(ColorAttribute.Fog)
            manager.environment.remove(FogAttribute.FogEquation)
            return
        }
        val brightest = maxOf(sky.r, sky.g, sky.b)
        if (brightest > 0f) {
            val tint = Color(sky.r / brightest, sky.g / brightest, sky.b / brightest, 1f)
            tint.lerp(Color.WHITE, 1f - SKY_TINT)
            ambient.color.mul(tint)
        }
        Film3D.horizonOf(sky, fogColor.color)
        fogColor.color.a = FOG_STRENGTH
        manager.environment.set(fogColor)
        manager.environment.set(fog)
    }

    /** The shadows are where the camera looks to. Whole pixels keep them from trembling. */
    private fun moveShadows(world: World3D) {
        val followed = world.camera.followed
        if (followed != null) {
            center.set(followed.position)
        } else {
            direction.set(world.camera.camera.direction)
            val distance = minOf(world.camera.position.dst(world.camera.target), SHADOW_AREA / 2)
            center.set(world.camera.position).mulAdd(direction, distance)
        }
        val step = SHADOW_AREA / SHADOW_PIXELS * 16
        center.set(MathUtils.floor(center.x / step) * step, MathUtils.floor(center.y / step) * step, MathUtils.floor(center.z / step) * step)
        shadowSun.setCenter(center)
    }

    override fun dispose() {
        manager.dispose()
        shadowSun.dispose()
        textures.forEach(Disposable::dispose)
    }

    companion object {
        const val MAX_BONES = 48
        private const val MAX_POINT_LIGHTS = 4
        private const val SHADOW_PIXELS = 1024
        private const val FINE_SHADOW_PIXELS = 2048
        private const val SHADOW_AREA = 24f
        private const val SHADOW_FAR = 60f
        private const val SHADOW_BIAS = 1f / 256f
        private const val FINE_SHADOW_BIAS = 1f / 450f
        private const val DIFFUSE_PIXELS = 32
        private const val SPECULAR_LEVELS = 7
        private const val SUN = 2.4f
        private const val AMBIENT = 0.45f
        private const val REAL_SUN = 3.4f
        private const val REAL_AMBIENT = 0.6f
        private const val SUN_HEIGHT = 1.4f
        private const val SKY_TINT = 0.35f
        private const val FOG_NEAR = 25f
        private const val FOG_FAR = 220f
        private const val FOG_CURVE = 0.8f
        private const val FOG_STRENGTH = 0.85f
        private val SUN_COLOR = Color(1f, 0.93f, 0.82f, 1f)
    }
}

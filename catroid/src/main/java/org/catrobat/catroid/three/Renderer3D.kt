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
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g3d.RenderableProvider
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.BufferUtils
import com.badlogic.gdx.utils.Disposable
import net.mgsx.gltf.scene3d.attributes.PBRCubemapAttribute
import net.mgsx.gltf.scene3d.attributes.PBRFloatAttribute
import net.mgsx.gltf.scene3d.attributes.PBRTextureAttribute
import net.mgsx.gltf.scene3d.lights.DirectionalLightEx
import net.mgsx.gltf.scene3d.lights.DirectionalShadowLight
import net.mgsx.gltf.scene3d.scene.SceneManager
import net.mgsx.gltf.scene3d.shaders.PBRShaderProvider

/** The part of the screen that shows the world, in pixels from the lower left corner. */
data class ScreenArea(val x: Int, val y: Int, val width: Int, val height: Int)

/** Draws a [World3D] with light, reflections and shadows. */
class Renderer3D : Disposable {
    private val manager: SceneManager
    private val sun = DirectionalLightEx()
    private val shadowSun = DirectionalShadowLight(SHADOW_PIXELS, SHADOW_PIXELS, SHADOW_AREA, SHADOW_AREA, 1f, SHADOW_FAR)
    private val textures: List<Disposable>
    private var hasShadows = false
    private val center = Vector3()
    private val direction = Vector3()

    init {
        val shaders = PBRShaderProvider.createDefaultConfig().apply {
            numBones = MAX_BONES
            numDirectionalLights = 1
            numPointLights = MAX_POINT_LIGHTS
            numSpotLights = 0
            fragmentShader = Look3D.fragmentShader()
        }
        val depth = PBRShaderProvider.createDefaultDepthConfig().apply {
            numBones = MAX_BONES
        }
        manager = SceneManager(PBRShaderProvider.createDefault(shaders), PBRShaderProvider.createDefaultDepth(depth))
        sun.direction.set(-0.5f, -1f, -0.5f).nor()
        sun.color.set(Color.WHITE)
        val sky = Look3D.createStudio(sun)
        val diffuse = sky.buildIrradianceMap(DIFFUSE_PIXELS)
        val specular = sky.buildRadianceMap(SPECULAR_LEVELS)
        sky.dispose()
        val table = Texture(Gdx.files.classpath("net/mgsx/gltf/shaders/brdfLUT.png"))
        textures = listOf(diffuse, specular, table)
        manager.environment.apply {
            set(PBRTextureAttribute(PBRTextureAttribute.BRDFLUTTexture, table))
            set(PBRCubemapAttribute.createDiffuseEnv(diffuse), PBRCubemapAttribute.createSpecularEnv(specular))
            set(PBRFloatAttribute(PBRFloatAttribute.ShadowBias, SHADOW_BIAS))
            add(sun)
        }
    }

    /** Draws the world into [area] over what is there already. The caller sets the viewport again. */
    fun render(world: World3D, area: ScreenArea, extras: List<RenderableProvider> = emptyList()) {
        val camera = world.camera.camera
        camera.viewportWidth = area.width.toFloat()
        camera.viewportHeight = area.height.toFloat()
        camera.update()
        manager.camera = camera
        updateLight(world)

        val scenes = manager.renderableProviders
        scenes.clear()
        if (world.hasShadows) {
            for (item in world.objects) {
                if (item.isVisible && item.color.a >= 1f && item.center(center).dst(shadowSun.getCenter(direction)) < SHADOW_AREA + item.radius) {
                    scenes.add(item.scene)
                }
            }
        }
        manager.update(0f)
        manager.renderShadows()

        scenes.clear()
        for (item in world.objects) {
            if (item.isVisible && item.color.a > 0f && camera.frustum.sphereInFrustum(item.center(center), item.radius * ANIMATION_SPACE)) {
                scenes.add(item.scene)
            }
        }
        extras.forEach(scenes::add)

        Gdx.gl.glViewport(area.x, area.y, area.width, area.height)
        Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST)
        Gdx.gl.glScissor(area.x, area.y, area.width, area.height)
        Gdx.gl.glDepthMask(true)
        val sky = world.sky
        if (sky != null) {
            Gdx.gl.glClearColor(sky.r, sky.g, sky.b, 1f)
        }
        Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT or if (sky != null) GL20.GL_COLOR_BUFFER_BIT else 0)
        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST)
        manager.renderColors()
        scenes.clear()

        // The other things on the stage do not expect any of this.
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDisable(GL20.GL_CULL_FACE)
        Gdx.gl.glDepthMask(true)
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0)
    }

    private fun updateLight(world: World3D) {
        if (hasShadows != world.hasShadows) {
            hasShadows = world.hasShadows
            manager.environment.remove(if (hasShadows) sun else shadowSun)
            manager.environment.add(if (hasShadows) shadowSun else sun)
        }
        val light = if (hasShadows) shadowSun else sun
        light.direction.set(0f, -SUN_HEIGHT, 1f).rotate(Vector3.Y, world.lightDirection + 180f).nor()
        light.intensity = world.brightness * SUN
        light.updateColor()
        manager.setAmbientLight(world.brightness * AMBIENT)
        if (hasShadows) {
            // The shadows are where the camera looks to. Whole pixels keep them from trembling.
            val followed = world.camera.followed
            if (followed != null) {
                center.set(followed.position)
            } else {
                direction.set(world.camera.camera.direction)
                val distance = minOf(world.camera.position.dst(world.camera.target), SHADOW_AREA / 2)
                center.set(world.camera.position).mulAdd(direction, distance)
            }
            val pixel = SHADOW_AREA / SHADOW_PIXELS * 16
            center.set(MathUtils.floor(center.x / pixel) * pixel, MathUtils.floor(center.y / pixel) * pixel, MathUtils.floor(center.z / pixel) * pixel)
            shadowSun.setCenter(center)
        }
    }

    override fun dispose() {
        manager.dispose()
        shadowSun.dispose()
        textures.forEach(Disposable::dispose)
    }

    companion object {
        /** How many bones fit into the memory for the numbers of a shader, next to the other numbers in it. */
        fun maxBones(): Int {
            val vectors = BufferUtils.newIntBuffer(16)
            Gdx.gl.glGetIntegerv(GL20.GL_MAX_VERTEX_UNIFORM_VECTORS, vectors)
            return ((vectors.get(0) - OTHER_VECTORS) / 4).coerceIn(MIN_BONES, MAX_BONES)
        }

        private const val MAX_BONES = 48
        private const val MIN_BONES = 12
        private const val OTHER_VECTORS = 60
        private const val MAX_POINT_LIGHTS = 4
        private const val SHADOW_PIXELS = 1024
        private const val SHADOW_AREA = 24f
        private const val SHADOW_FAR = 60f
        private const val SHADOW_BIAS = 1f / 256f
        private const val DIFFUSE_PIXELS = 32
        private const val SPECULAR_LEVELS = 7
        private const val SUN = 2.4f
        private const val AMBIENT = 0.45f
        private const val SUN_HEIGHT = 1.4f

        /** An animation can leave the box of the model. */
        private const val ANIMATION_SPACE = 1.6f
    }
}

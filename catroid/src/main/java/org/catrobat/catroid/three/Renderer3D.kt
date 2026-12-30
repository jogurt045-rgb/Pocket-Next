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
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g3d.RenderableProvider
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.BufferUtils
import com.badlogic.gdx.utils.Disposable

/** The part of the screen that shows the world, in pixels from the lower left corner. */
data class ScreenArea(val x: Int, val y: Int, val width: Int, val height: Int)

/** Draws a [World3D] with light, reflections and shadows. */
class Renderer3D : Disposable {
    private val studios = HashMap<Graphics3D, Studio3D>()
    private var film: Film3D? = null
    private var hasTriedFilm = false
    private val center = Vector3()

    /** Draws the world into [area] over what is there already. The caller sets the viewport again. */
    fun render(world: World3D, area: ScreenArea, extras: List<RenderableProvider> = emptyList()) {
        val camera = world.camera.camera
        camera.viewportWidth = area.width.toFloat()
        camera.viewportHeight = area.height.toFloat()
        camera.update()
        val studio = studios.getOrPut(world.graphics) { Studio3D(world.graphics) }
        val manager = studio.manager
        manager.camera = camera
        studio.updateLight(world)

        val scenes = manager.renderableProviders
        scenes.clear()
        if (world.hasShadows) {
            for (item in world.objects) {
                if (item.isVisible && item.color.a >= 1f && studio.canShadow(item.center(center), item.radius)) {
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

        val film = if (world.graphics.isRealistic) film() else null
        if (film?.begin(area) == true) {
            film.drawSky(world, studio.sunDirection)
            manager.renderColors()
            film.end(area, camera, hasSky = world.sky != null, hasDarkCorners = world.graphics == Graphics3D.REALISTIC_MAX)
        } else {
            clear(world, area)
            manager.renderColors()
        }
        scenes.clear()

        // The other things on the stage do not expect any of this.
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDisable(GL20.GL_CULL_FACE)
        Gdx.gl.glDepthMask(true)
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0)
    }

    private fun film(): Film3D? {
        if (!hasTriedFilm) {
            hasTriedFilm = true
            film = Film3D.createOrNull()
        }
        return film
    }

    private fun clear(world: World3D, area: ScreenArea) {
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
    }

    override fun dispose() {
        studios.values.forEach(Disposable::dispose)
        studios.clear()
        film?.dispose()
        film = null
        hasTriedFilm = false
    }

    companion object {
        /** How many bones fit into the memory for the numbers of a shader, next to the other numbers in it. */
        fun maxBones(): Int {
            val vectors = BufferUtils.newIntBuffer(16)
            Gdx.gl.glGetIntegerv(GL20.GL_MAX_VERTEX_UNIFORM_VECTORS, vectors)
            return ((vectors.get(0) - OTHER_VECTORS) / 4).coerceIn(MIN_BONES, Studio3D.MAX_BONES)
        }

        private const val MIN_BONES = 12
        private const val OTHER_VECTORS = 60

        /** An animation can leave the box of the model. */
        private const val ANIMATION_SPACE = 1.6f
    }
}

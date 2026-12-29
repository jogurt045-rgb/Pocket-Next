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
package org.catrobat.catroid.stage.three

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.utils.viewport.Viewport
import org.catrobat.catroid.content.Scene
import org.catrobat.catroid.gamepad.GamepadStick
import org.catrobat.catroid.stage.joystick.JoystickController
import org.catrobat.catroid.three.ModelSource
import org.catrobat.catroid.three.Object3D
import org.catrobat.catroid.three.Renderer3D
import org.catrobat.catroid.three.SceneFile
import org.catrobat.catroid.three.ScreenArea
import org.catrobat.catroid.three.Stick
import org.catrobat.catroid.three.StickTurn
import org.catrobat.catroid.three.World3D
import org.catrobat.catroid.utils.TouchUtil

/** The 3D worlds of the scenes of a project. Projects without 3D objects do not pay for them. */
class WorldController(
    private val joysticks: JoystickController,
    private val readStick: (GamepadStick, Vector2) -> Unit,
    private val createLibrary: () -> ModelSource
) {
    private var library: ModelSource? = null
    private var renderer: Renderer3D? = null
    private val worlds = HashMap<String, World3D>()
    private var sceneName = ""
    private var sceneFile: SceneFile? = null
    private var screenWidth = 1f
    private var screenHeight = 1f

    /** The world of the scene that is shown. */
    val world: World3D
        get() = worlds.getOrPut(sceneName) { World3D { appearance -> library().get(appearance) } }

    private fun library() = library ?: createLibrary().also { library = it }

    val isUsed: Boolean
        get() = worlds[sceneName]?.let { it.objects.isNotEmpty() || it.sky != null } == true

    /** Shows what was placed in the editor for a scene that starts from the beginning. */
    fun startScene(scene: Scene, screenWidth: Float, screenHeight: Float) {
        this.screenWidth = screenWidth
        this.screenHeight = screenHeight
        sceneName = scene.name
        sceneFile = SceneFile(scene.directory)
        worlds.remove(sceneName)
        if (sceneFile?.exists() == true) {
            resetWorld()
        }
    }

    fun continueScene(scene: Scene) {
        sceneName = scene.name
        sceneFile = SceneFile(scene.directory)
    }

    fun resetWorld() {
        sceneFile?.let { world.show(it.load()) }
    }

    /** The project starts from the beginning. The models stay loaded. */
    fun reset() = worlds.clear()

    fun walkWithJoystick(item: Object3D, stick: GamepadStick, speed: Float) {
        if (speed != 0f) {
            joysticks.show(stick)
        }
        world.walk(item, Stick { readStick(stick, it) }, speed)
    }

    fun turnWithJoystick(item: Object3D, stick: GamepadStick, speed: Float, way: StickTurn) {
        if (speed != 0f) {
            joysticks.show(stick)
        }
        world.turn(item, Stick { readStick(stick, it) }, speed, way)
    }

    fun turnCameraWithJoystick(stick: GamepadStick, speed: Float) {
        if (speed != 0f) {
            joysticks.show(stick)
        }
        world.turnCamera(Stick { readStick(stick, it) }, speed)
    }

    fun onFrame(seconds: Float) {
        if (isUsed) {
            world.update(seconds)
        }
    }

    /** Returns the ID of the object at a point of the stage, or null. */
    fun objectAt(x: Float, y: Float): Object3D? =
        if (isUsed) world.pick(world.ray(2 * x / screenWidth, 2 * y / screenHeight)) else null

    fun isTouched(item: Object3D): Boolean =
        TouchUtil.getCurrentTouchingPoints().any { point -> objectAt(point.x, point.y) === item }

    fun draw(area: ScreenArea) = (renderer ?: Renderer3D().also { renderer = it }).render(world, area)

    fun dispose() {
        reset()
        renderer?.dispose()
        renderer = null
        (library as? com.badlogic.gdx.utils.Disposable)?.dispose()
        library = null
    }
}

/** The layer with the 3D world between the background and the objects. The camera of the stage does not move it. */
class WorldLayer(
    private val controller: WorldController, private val viewport: Viewport,
    private val screenWidth: Float, private val screenHeight: Float
) : Actor() {
    init {
        touchable = Touchable.disabled
    }

    override fun draw(batch: com.badlogic.gdx.graphics.g2d.Batch, parentAlpha: Float) {
        if (!controller.isUsed) {
            return
        }
        batch.end()
        controller.draw(areaOf(viewport, screenWidth, screenHeight))
        Gdx.gl.glViewport(viewport.screenX, viewport.screenY, viewport.screenWidth, viewport.screenHeight)
        batch.begin()
    }

    companion object {
        /** The part of the display that shows the screen of the project. */
        fun areaOf(viewport: Viewport, width: Float, height: Float): ScreenArea {
            val areaWidth = Math.round(width * viewport.screenWidth / viewport.worldWidth)
            val areaHeight = Math.round(height * viewport.screenHeight / viewport.worldHeight)
            return ScreenArea(
                viewport.screenX + (viewport.screenWidth - areaWidth) / 2,
                viewport.screenY + (viewport.screenHeight - areaHeight) / 2, areaWidth, areaHeight
            )
        }
    }
}

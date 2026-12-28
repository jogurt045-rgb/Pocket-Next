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

import org.catrobat.catroid.content.Sprite
import org.catrobat.catroid.gamepad.GamepadInput
import org.catrobat.catroid.gamepad.GamepadStick
import org.catrobat.catroid.gamepad.GamepadStickPosition
import java.util.IdentityHashMap
import kotlin.math.atan2
import kotlin.math.min

/**
 * The on-screen joysticks of the running project and the objects that move with them.
 *
 * A joystick reports its position to the stick of the same name of [gamepadInput], so the stick
 * sensors of the formula editor work with it. Each scene has its own joysticks.
 *
 * Call all methods on the GL thread, except for [requestRelease], which any thread may call.
 */
class JoystickController(private val gamepadInput: GamepadInput) {

    private class Movement(val stick: GamepadStick, val stepsPerSecond: Float, val turns: Boolean)

    private class SceneJoysticks {
        val joysticks = GamepadStick.entries.associateWith { OnScreenJoystick(it) }
        val placed = mutableSetOf<GamepadStick>()
        val movements = IdentityHashMap<Sprite, Movement>()
    }

    private val scenes = mutableMapOf<String, SceneJoysticks>()
    private var currentName = ""
    private var current = SceneJoysticks()
    private var screenWidth = 0f
    private var screenHeight = 0f

    @Volatile
    private var releaseRequested = false

    val visibleJoysticks: List<OnScreenJoystick>
        get() = current.joysticks.values.filter { it.isVisible }

    /** Starts the scene [name] without joysticks. */
    fun startScene(name: String, screenWidth: Float, screenHeight: Float) {
        this.screenWidth = screenWidth
        this.screenHeight = screenHeight
        scenes.remove(name)
        continueScene(name)
    }

    /** Goes on with the scene [name] and the joysticks it had when it was left. */
    fun continueScene(name: String) {
        releaseAll()
        currentName = name
        current = scenes.getOrPut(name) { SceneJoysticks() }
    }

    /** Forgets the joysticks of all scenes, for a restart of the project in the current scene. */
    fun reset() {
        releaseAll()
        scenes.clear()
        continueScene(currentName)
    }

    /** Shows the joystick where it was placed last, or in the lower corner on its side. */
    fun show(stick: GamepadStick) {
        val joystick = current.joysticks.getValue(stick)
        if (stick !in current.placed) {
            val radius = defaultRadius()
            val distanceToEdge = radius * CORNER_DISTANCE_FACTOR
            val x = screenWidth / 2 - distanceToEdge
            joystick.place(
                if (stick == GamepadStick.LEFT) -x else x,
                distanceToEdge - screenHeight / 2,
                radius
            )
        }
        joystick.isVisible = true
    }

    /** Shows the joystick with its center at [x], [y] and [sizeInPercent] of its normal size. */
    fun place(stick: GamepadStick, x: Float, y: Float, sizeInPercent: Float) {
        current.placed.add(stick)
        val size = sizeInPercent.coerceAtLeast(0f) / PERCENT
        current.joysticks.getValue(stick).place(x, y, defaultRadius() * size)
        show(stick)
    }

    fun hide(stick: GamepadStick) {
        val joystick = current.joysticks.getValue(stick)
        release(joystick)
        joystick.isVisible = false
    }

    /**
     * Shows the joystick and lets [sprite] move with it until [stopMoving]. A fully deflected
     * joystick moves the sprite by [stepsPerSecond].
     */
    fun startMoving(sprite: Sprite, stick: GamepadStick, stepsPerSecond: Float, turns: Boolean) {
        if (!current.joysticks.getValue(stick).isVisible) {
            show(stick)
        }
        current.movements[sprite] = Movement(stick, stepsPerSecond, turns)
    }

    fun stopMoving(sprite: Sprite) {
        current.movements.remove(sprite)
    }

    /** Lets go of all joysticks at the next frame, because the stage may miss that a finger is lifted. */
    fun requestRelease() {
        releaseRequested = true
    }

    /** Moves the objects by the time [seconds] that has passed since the last frame. */
    fun onFrame(seconds: Float) {
        if (releaseRequested) {
            releaseRequested = false
            releaseAll()
        }
        current.movements.forEach { (sprite, movement) -> move(sprite, movement, seconds) }
    }

    private fun move(sprite: Sprite, movement: Movement, seconds: Float) {
        val position = gamepadInput.stickPosition(movement.stick)
        if (position == GamepadStickPosition.CENTER) {
            return
        }
        val look = sprite.look
        if (movement.turns) {
            // Up is 0 degrees and right is 90 degrees.
            look.setMotionDirectionInUserInterfaceDimensionUnit(
                Math.toDegrees(atan2(position.x, position.y)).toFloat()
            )
        }
        val steps = movement.stepsPerSecond * seconds / GamepadStickPosition.MAX_DEFLECTION
        look.setPositionInUserInterfaceDimensionUnit(
            look.xInUserInterfaceDimensionUnit + (position.x * steps).toFloat(),
            look.yInUserInterfaceDimensionUnit + (position.y * steps).toFloat()
        )
    }

    /** Returns whether the finger took a joystick, so the touch is not meant for the stage. */
    fun touchDown(pointer: Int, x: Float, y: Float): Boolean {
        val joystick = visibleJoysticks.firstOrNull { it.isHitBy(x, y) } ?: return false
        joystick.hold(pointer, x, y)
        report(joystick)
        return true
    }

    fun touchDragged(pointer: Int, x: Float, y: Float): Boolean {
        val joystick = joystickHeldBy(pointer) ?: return false
        joystick.drag(x, y)
        report(joystick)
        return true
    }

    fun touchUp(pointer: Int): Boolean {
        val joystick = joystickHeldBy(pointer) ?: return false
        release(joystick)
        return true
    }

    private fun joystickHeldBy(pointer: Int): OnScreenJoystick? =
        current.joysticks.values.firstOrNull { it.pointer == pointer }

    private fun releaseAll() = current.joysticks.values.forEach(::release)

    private fun release(joystick: OnScreenJoystick) {
        if (joystick.pointer != null) {
            joystick.release()
            report(joystick)
        }
    }

    private fun report(joystick: OnScreenJoystick) {
        val position = joystick.position()
        gamepadInput.setStickPosition(joystick.stick, position.x, position.y)
    }

    private fun defaultRadius(): Float = min(screenWidth, screenHeight) * RADIUS_FACTOR

    private companion object {
        const val RADIUS_FACTOR = 0.15f
        const val CORNER_DISTANCE_FACTOR = 1.4f
        const val PERCENT = 100f
    }
}

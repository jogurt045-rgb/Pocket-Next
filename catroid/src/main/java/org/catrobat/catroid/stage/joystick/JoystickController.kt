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

import com.badlogic.gdx.graphics.Color
import org.catrobat.catroid.content.Sprite
import org.catrobat.catroid.gamepad.GamepadInput
import org.catrobat.catroid.gamepad.GamepadStick
import org.catrobat.catroid.gamepad.GamepadStickPosition
import java.util.IdentityHashMap
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

/**
 * The on-screen joysticks of the running project and the objects that move with them.
 *
 * A joystick reports its position to the stick of the same name of [gamepadInput], so the stick
 * sensors of the formula editor work with it. Each scene has its own joysticks.
 *
 * Call all methods on the GL thread, except for [requestRelease], which any thread may call.
 *
 * @param onReleased is called when a joystick is no longer held, but not when its scene is left
 * @param vibrate is called when a finger touches a joystick that shall vibrate
 */
class JoystickController @JvmOverloads constructor(
    private val gamepadInput: GamepadInput,
    private val onReleased: (GamepadStick) -> Unit = {},
    private val vibrate: () -> Unit = {}
) {

    private class SceneJoysticks {
        val joysticks = GamepadStick.entries.associateWithTo(mutableMapOf()) { OnScreenJoystick(it) }
        val placed = mutableSetOf<GamepadStick>()
        val movements = IdentityHashMap<Sprite, JoystickMovement>()
        val edges = IdentityHashMap<Sprite, JoystickEdge>()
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
        leaveScene()
        scenes.remove(name)
        enterScene(name)
    }

    /** Goes on with the scene [name] and the joysticks it had when it was left. */
    fun continueScene(name: String) {
        leaveScene()
        enterScene(name)
    }

    private fun leaveScene() {
        current.joysticks.values.filter { it.pointer != null }.forEach {
            it.release()
            report(it)
        }
        current.joysticks.values.filter { it.isDeflected }.forEach {
            gamepadInput.setStickPosition(it.stick, 0.0, 0.0)
        }
    }

    private fun enterScene(name: String) {
        currentName = name
        current = scenes.getOrPut(name) { SceneJoysticks() }
        current.joysticks.values.filter { it.isDeflected }.forEach(::report)
    }

    /** Forgets the joysticks of all scenes, for a restart of the project in the current scene. */
    fun reset() {
        leaveScene()
        scenes.clear()
        enterScene(currentName)
    }

    /** Shows the joystick where it was placed last, or in the lower corner on its side. */
    fun show(stick: GamepadStick) {
        joystickInPlace(stick).isVisible = true
    }

    private fun joystickInPlace(stick: GamepadStick): OnScreenJoystick {
        val joystick = current.joysticks.getValue(stick)
        if (stick !in current.placed) {
            val radius = defaultRadius() * joystick.size
            val distanceToEdge = radius * CORNER_DISTANCE_FACTOR
            val x = screenWidth / 2 - distanceToEdge
            val homeX = if (stick == GamepadStick.LEFT) -x else x
            val homeY = distanceToEdge - screenHeight / 2
            if (joystick.homeX != homeX || joystick.homeY != homeY || joystick.radius != radius) {
                joystick.place(homeX, homeY, radius)
            }
        }
        return joystick
    }

    /** Shows the joystick with its center at [x], [y] and [sizeInPercent] of its normal size. */
    fun place(stick: GamepadStick, x: Float, y: Float, sizeInPercent: Float) {
        current.placed.add(stick)
        val joystick = current.joysticks.getValue(stick)
        joystick.size = share(sizeInPercent)
        joystick.place(x, y, defaultRadius() * joystick.size)
        show(stick)
    }

    fun setSize(stick: GamepadStick, sizeInPercent: Float) {
        val joystick = joystickInPlace(stick)
        joystick.size = share(sizeInPercent)
        if (stick in current.placed) {
            joystick.resize(defaultRadius() * joystick.size)
        } else {
            joystickInPlace(stick)
        }
    }

    fun setTransparency(stick: GamepadStick, percent: Float) {
        current.joysticks.getValue(stick).opacity = (1f - share(percent)).coerceAtLeast(0f)
    }

    fun setColor(stick: GamepadStick, color: Color) {
        current.joysticks.getValue(stick).color = color
    }

    fun setKnobColor(stick: GamepadStick, color: Color) {
        current.joysticks.getValue(stick).knobColor = color
    }

    fun setStyle(stick: GamepadStick, style: JoystickStyle) {
        current.joysticks.getValue(stick).style = style
    }

    /** Draws [part] of the joystick with [picture] instead of the usual shape. */
    fun setPicture(stick: GamepadStick, part: JoystickPart, picture: JoystickPictureFile) {
        current.joysticks.getValue(stick).pictures[part] = picture
    }

    fun removePictures(stick: GamepadStick) = current.joysticks.getValue(stick).pictures.clear()

    fun setDeadZone(stick: GamepadStick, percent: Float) =
        change(stick) { deadZone = share(percent).coerceAtMost(MAX_DEAD_ZONE) }

    fun setSensitivity(stick: GamepadStick, percent: Float) =
        change(stick) { sensitivity = share(percent) }

    fun setDirections(stick: GamepadStick, directions: JoystickDirections) {
        current.joysticks.getValue(stick).directions = directions
    }

    fun setPlacement(stick: GamepadStick, placement: JoystickPlacement) {
        current.joysticks.getValue(stick).placement = placement
    }

    /** A joystick that is not [enabled] stays visible, but fingers cannot move it. */
    fun setEnabled(stick: GamepadStick, enabled: Boolean) {
        val joystick = current.joysticks.getValue(stick)
        if (!enabled) {
            release(joystick)
        }
        joystick.isEnabled = enabled
    }

    fun setVibrates(stick: GamepadStick, vibrates: Boolean) {
        current.joysticks.getValue(stick).vibrates = vibrates
    }

    fun setReturnsToCenter(stick: GamepadStick, returns: Boolean) = change(stick) {
        returnsToCenter = returns
        if (returns && pointer == null) {
            center()
        }
    }

    /** Moves the knob by itself to [x], [y] from -100 to 100, unless a finger holds it. */
    fun moveKnob(stick: GamepadStick, x: Float, y: Float) {
        val joystick = joystickInPlace(stick)
        if (joystick.pointer == null) {
            joystick.deflect(x, y)
            report(joystick)
        }
    }

    private inline fun change(stick: GamepadStick, change: OnScreenJoystick.() -> Unit) {
        val joystick = current.joysticks.getValue(stick)
        val wasDeflected = joystick.isDeflected
        joystick.change()
        if (wasDeflected) {
            report(joystick)
        }
    }

    fun hide(stick: GamepadStick) {
        val joystick = current.joysticks.getValue(stick)
        joystick.isVisible = false
        center(joystick)
    }

    fun hideAll() = GamepadStick.entries.forEach(::hide)

    /** Gives the joystick its original place, look and behaviour. It stays visible if it is. */
    fun reset(stick: GamepadStick) {
        val old = current.joysticks.getValue(stick)
        center(old)
        current.placed.remove(stick)
        current.joysticks[stick] = OnScreenJoystick(stick)
        if (old.isVisible) {
            show(stick)
        }
    }

    /**
     * Shows the joystick and lets [sprite] move with it until [stopMoving]. A fully deflected
     * joystick moves the sprite by [stepsPerSecond].
     */
    fun startMoving(sprite: Sprite, stick: GamepadStick, stepsPerSecond: Float, turns: Boolean) =
        startMoving(sprite, JoystickMovement.Direct(stick, stepsPerSecond, turns))

    /** Shows the joystick of [movement] and lets [sprite] move that way until [stopMoving]. */
    fun startMoving(sprite: Sprite, movement: JoystickMovement) {
        if (!current.joysticks.getValue(movement.stick).isVisible) {
            show(movement.stick)
        }
        current.movements[sprite] = movement
    }

    fun stopMoving(sprite: Sprite) {
        current.movements.remove(sprite)
    }

    /** Forgets [sprite], because it was deleted. */
    fun remove(sprite: Sprite) {
        stopMoving(sprite)
        current.edges.remove(sprite)
    }

    /** Changes the speed of [sprite] if it moves with a joystick. */
    fun setSpeed(sprite: Sprite, stepsPerSecond: Float) {
        current.movements[sprite]?.speed = stepsPerSecond
    }

    fun changeSpeed(sprite: Sprite, stepsPerSecond: Float) {
        current.movements[sprite]?.let { it.speed += stepsPerSecond }
    }

    fun setEdge(sprite: Sprite, edge: JoystickEdge) {
        current.edges[sprite] = edge
    }

    /** Moves [sprite] once by up to [steps] in the direction of the joystick. */
    fun moveOnce(sprite: Sprite, stick: GamepadStick, steps: Float) =
        JoystickMovement.Direct(stick, steps, false)
            .move(sprite.look, gamepadInput.stickPosition(stick), 1f, edgeFor(sprite))

    private fun edgeFor(sprite: Sprite) =
        StageEdge(current.edges[sprite] ?: JoystickEdge.LEAVE, screenWidth, screenHeight)

    fun isIn(stick: GamepadStick, state: JoystickState): Boolean = when (state) {
        JoystickState.TOUCHED -> isTouched(stick)
        JoystickState.RELEASED -> !isTouched(stick)
        JoystickState.MOVED -> gamepadInput.stickPosition(stick) != GamepadStickPosition.CENTER
    }

    private fun isTouched(stick: GamepadStick) = current.joysticks.getValue(stick).pointer != null

    /** The direction has up as 0 degrees and right as 90 degrees, like the direction of objects. */
    fun valueOf(stick: GamepadStick, value: JoystickValue): Double {
        val (x, y) = gamepadInput.stickPosition(stick)
        return when (value) {
            JoystickValue.X -> x
            JoystickValue.Y -> y
            JoystickValue.DIRECTION -> Math.toDegrees(atan2(x, y))
            JoystickValue.STRENGTH -> hypot(x, y).coerceAtMost(GamepadStickPosition.MAX_DEFLECTION)
        }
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
        // A knob that stays deflected without a finger still counts after the stage was paused.
        current.joysticks.values.filter { it.isDeflected && it.pointer == null }.forEach(::report)
        current.movements.forEach { (sprite, movement) ->
            movement.move(sprite.look, gamepadInput.stickPosition(movement.stick), seconds, edgeFor(sprite))
        }
    }

    /** Returns whether the finger took a joystick, so the touch is not meant for the stage. */
    fun touchDown(pointer: Int, x: Float, y: Float): Boolean {
        val joystick = visibleJoysticks.firstOrNull { it.isHitBy(x, y) }
            ?: visibleJoysticks.firstOrNull { it.jumpsTo(x) }
            ?: return false
        joystick.hold(pointer, x, y)
        report(joystick)
        if (joystick.vibrates) {
            vibrate()
        }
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
            onReleased(joystick.stick)
        }
    }

    private fun center(joystick: OnScreenJoystick) {
        release(joystick)
        if (joystick.isDeflected) {
            joystick.center()
            report(joystick)
        }
    }

    private fun report(joystick: OnScreenJoystick) {
        val position = joystick.position()
        gamepadInput.setStickPosition(joystick.stick, position.x, position.y)
    }

    private fun defaultRadius(): Float = min(screenWidth, screenHeight) * RADIUS_FACTOR

    private fun share(percent: Float): Float =
        if (percent.isNaN()) 0f else percent.coerceAtLeast(0f) / PERCENT

    private companion object {
        const val RADIUS_FACTOR = 0.15f
        const val CORNER_DISTANCE_FACTOR = 1.4f
        const val PERCENT = 100f
        const val MAX_DEAD_ZONE = 0.95f
    }
}

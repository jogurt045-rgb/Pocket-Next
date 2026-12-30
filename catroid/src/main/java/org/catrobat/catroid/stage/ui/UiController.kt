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

import com.badlogic.gdx.graphics.Color
import kotlin.math.min

/**
 * Keeps bars, buttons and other elements of each scene by their IDs. [onEvent] starts the scripts
 * that wait for the player. All coordinates start at the center of the screen.
 */
class UiController(private val onEvent: (UiEvent, String) -> Unit = { _, _ -> }) {
    private class SceneUi {
        val elements = LinkedHashMap<String, UiElement>()

        /** What was removed and still fades out. */
        val leaving = ArrayList<UiElement>()
        val messages = ArrayList<UiMessage>()
    }

    private val scenes = HashMap<String, SceneUi>()
    private var currentName = ""
    private var current = SceneUi()

    @Volatile
    private var releaseRequested = false
    var screenWidth = 1f
        private set
    var screenHeight = 1f
        private set

    /** The size of elements is the same on small and large screens of projects. */
    val unit: Float
        get() = min(screenWidth, screenHeight) / UNITS

    /** What is drawn, from back to front. */
    val elements: List<UiElement>
        get() = current.leaving + current.elements.values

    val messages: List<UiMessage>
        get() = current.messages

    val isEmpty: Boolean
        get() = current.elements.isEmpty() && current.leaving.isEmpty() && current.messages.isEmpty()

    fun startScene(name: String, screenWidth: Float, screenHeight: Float) {
        this.screenWidth = screenWidth
        this.screenHeight = screenHeight
        scenes.remove(name)
        continueScene(name)
    }

    fun continueScene(name: String) {
        current.elements.values.forEach { it.pointer = null }
        currentName = name
        current = scenes.getOrPut(name) { SceneUi() }
    }

    /** Forgets everything, for a restart of the project in the current scene. */
    fun reset() {
        scenes.clear()
        current = scenes.getOrPut(currentName) { SceneUi() }
    }

    fun find(id: String): UiElement? = current.elements[id]

    /** Shows a new element instead of the one with the same [id]. */
    fun show(id: String, kind: UiKind, x: Float, y: Float, setUp: UiElement.() -> Unit = {}): UiElement {
        val element = UiElement(id, kind)
        val (width, height) = defaultSize(kind)
        element.width = width * unit
        element.height = height * unit
        element.x = x
        element.y = y
        current.elements[id]?.let {
            element.appearsLike(it)
            if (it.kind == kind) {
                element.width = it.width
                element.height = it.height
            }
        }
        element.setUp()
        current.elements[id] = element
        return element
    }

    private fun defaultSize(kind: UiKind): Pair<Float, Float> = when (kind) {
        UiKind.BAR -> 420f to 56f
        UiKind.RING -> 200f to 200f
        UiKind.ICONS -> 90f to 90f
        UiKind.TEXT, UiKind.TIMER -> 72f to 72f
        UiKind.COUNTER -> 84f to 84f
        UiKind.BUTTON -> 340f to 130f
        UiKind.SWITCH -> 160f to 84f
        UiKind.SLIDER -> 460f to 70f
        UiKind.PANEL -> 700f to 500f
        UiKind.PICTURE -> 220f to 220f
    }

    fun remove(id: String) {
        current.elements.remove(id)?.let {
            it.setVisible(false)
            current.leaving.add(it)
        }
    }

    fun removeAll() {
        current.elements.keys.toList().forEach(::remove)
        current.messages.forEach(UiMessage::leave)
    }

    /** Shows [text] for some [seconds] instead of the last message at this [place]. */
    fun showMessage(text: String, seconds: Float, place: UiPlace) {
        current.messages.filter { it.place == place }.forEach(UiMessage::leave)
        current.messages.add(UiMessage(text, place, seconds.coerceAtLeast(0f)))
    }

    fun setColor(id: String, part: UiPart, color: Color) {
        find(id)?.colors?.set(part, Color(color))
    }

    /** Lets go of everything at the next frame, because the stage may miss that a finger is lifted. */
    fun requestRelease() {
        releaseRequested = true
    }

    fun onFrame(seconds: Float) {
        if (releaseRequested) {
            releaseRequested = false
            current.elements.values.forEach { it.pointer = null }
        }
        if (isEmpty) {
            return
        }
        val over = current.elements.values.filter { it.update(seconds) }
        current.leaving.forEach { it.update(seconds) }
        current.leaving.removeAll(UiElement::isGone)
        current.messages.forEach { it.update(seconds) }
        current.messages.removeAll { it.isOver }
        over.forEach { onEvent(UiEvent.TIME_OVER, it.id) }
    }

    /** Returns whether the finger is on an element that can be tapped, so the touch is not for the stage. */
    fun touchDown(pointer: Int, x: Float, y: Float): Boolean {
        val element = current.elements.values.lastOrNull {
            it.canBeTapped && it.isVisible && it.pointer == null && it.isHitBy(x, y, LEAST_TOUCH_SIZE * unit)
        } ?: return false
        element.pointer = pointer
        if (element.kind == UiKind.SLIDER) {
            slide(element, x)
        }
        onEvent(UiEvent.PRESSED, element.id)
        return true
    }

    fun touchDragged(pointer: Int, x: Float): Boolean {
        val element = heldBy(pointer) ?: return false
        if (element.kind == UiKind.SLIDER) {
            slide(element, x)
        }
        return true
    }

    fun touchUp(pointer: Int, x: Float, y: Float): Boolean {
        val element = heldBy(pointer) ?: return false
        element.pointer = null
        onEvent(UiEvent.RELEASED, element.id)
        if (element.kind == UiKind.SLIDER) {
            onEvent(UiEvent.CHANGED, element.id)
        } else if (element.isHitBy(x, y, LEAST_TOUCH_SIZE * unit)) {
            tap(element)
        }
        return true
    }

    /** The system took the touch away, so nothing was tapped. */
    fun touchCancelled(pointer: Int): Boolean {
        val element = heldBy(pointer) ?: return false
        element.pointer = null
        onEvent(UiEvent.RELEASED, element.id)
        return true
    }

    private fun tap(element: UiElement) {
        if (element.kind == UiKind.SWITCH) {
            element.variable?.let { it.value = if (it.value != 0.0) 0.0 else 1.0 }
            onEvent(UiEvent.CHANGED, element.id)
        }
        onEvent(UiEvent.TAPPED, element.id)
    }

    private fun slide(element: UiElement, x: Float) {
        element.variable?.value = element.sliderValueAt(x)
    }

    private fun heldBy(pointer: Int): UiElement? = current.elements.values.firstOrNull { it.pointer == pointer }

    private companion object {
        /** The shorter side of the screen has this many units. */
        const val UNITS = 1080f
        const val LEAST_TOUCH_SIZE = 90f
    }
}

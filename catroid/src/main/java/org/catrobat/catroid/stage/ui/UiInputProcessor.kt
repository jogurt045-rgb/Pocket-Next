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

import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.scenes.scene2d.Stage

/** Gives touches on buttons and other elements to them before the stage gets them. */
class UiInputProcessor(private val controller: UiController, private val stage: Stage) : InputAdapter() {
    private val touch = Vector2()

    override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        updateTouch(screenX, screenY)
        return controller.touchDown(pointer, touch.x, touch.y)
    }

    override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
        updateTouch(screenX, screenY)
        return controller.touchDragged(pointer, touch.x)
    }

    override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        updateTouch(screenX, screenY)
        return controller.touchUp(pointer, touch.x, touch.y)
    }

    override fun touchCancelled(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean =
        controller.touchCancelled(pointer)

    /** The elements stay in place on the screen, so the position of the camera does not count. */
    private fun updateTouch(screenX: Int, screenY: Int) {
        stage.screenToStageCoordinates(touch.set(screenX.toFloat(), screenY.toFloat()))
        touch.sub(stage.camera.position.x, stage.camera.position.y)
    }
}

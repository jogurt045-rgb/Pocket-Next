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
import com.badlogic.gdx.InputAdapter

/** Turns the 3D camera with a finger. The touches still reach the objects of the stage. */
class CameraTouch(private val controller: WorldController) : InputAdapter() {
    private var finger = NOBODY
    private var x = 0
    private var y = 0

    override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        if (finger == NOBODY) {
            finger = pointer
            x = screenX
            y = screenY
        }
        return false
    }

    override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
        if (finger == pointer) {
            val size = minOf(Gdx.graphics.width, Gdx.graphics.height).coerceAtLeast(1).toFloat()
            controller.world.dragCamera((screenX - x) / size, (y - screenY) / size)
            x = screenX
            y = screenY
        }
        return false
    }

    override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        if (finger == pointer) {
            finger = NOBODY
        }
        return false
    }

    override fun touchCancelled(screenX: Int, screenY: Int, pointer: Int, button: Int) =
        touchUp(screenX, screenY, pointer, button)

    private companion object {
        const val NOBODY = -1
    }
}

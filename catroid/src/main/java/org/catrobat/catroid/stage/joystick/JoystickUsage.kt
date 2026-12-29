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

import org.catrobat.catroid.content.Project
import org.catrobat.catroid.content.bricks.Brick
import org.catrobat.catroid.content.bricks.DriveWithJoystickBrick
import org.catrobat.catroid.content.bricks.GlideWithJoystickBrick
import org.catrobat.catroid.content.bricks.Move3DWithJoystickBrick
import org.catrobat.catroid.content.bricks.MoveAlongAxisWithJoystickBrick
import org.catrobat.catroid.content.bricks.MoveWithJoystickBrick
import org.catrobat.catroid.content.bricks.PlaceJoystickBrick
import org.catrobat.catroid.content.bricks.PointWithJoystickBrick
import org.catrobat.catroid.content.bricks.ShowJoystickBrick
import org.catrobat.catroid.content.bricks.Turn3DCameraWithJoystickBrick
import org.catrobat.catroid.content.bricks.Turn3DWithJoystickBrick

/** Whether a brick of [project] shows an on-screen joystick, whose position the sticks report. */
fun usesOnScreenJoystick(project: Project?): Boolean =
    project?.sceneList.orEmpty()
        .flatMap { scene -> scene.spriteList }
        .flatMap { sprite -> sprite.scriptList }
        .flatMap { script -> mutableListOf<Brick>().also { script.addToFlatList(it) } }
        .any(::showsJoystick)

private fun showsJoystick(brick: Brick): Boolean = when (brick) {
    is DriveWithJoystickBrick,
    is GlideWithJoystickBrick,
    is Move3DWithJoystickBrick,
    is MoveAlongAxisWithJoystickBrick,
    is MoveWithJoystickBrick,
    is PlaceJoystickBrick,
    is PointWithJoystickBrick,
    is ShowJoystickBrick,
    is Turn3DCameraWithJoystickBrick,
    is Turn3DWithJoystickBrick -> true
    else -> false
}

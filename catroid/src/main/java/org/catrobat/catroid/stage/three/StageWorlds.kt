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

import android.content.Context
import org.catrobat.catroid.R
import org.catrobat.catroid.gamepad.GamepadInput
import org.catrobat.catroid.projectfiles.ProjectFiles
import org.catrobat.catroid.stage.StageActivity
import org.catrobat.catroid.stage.joystick.JoystickController
import org.catrobat.catroid.three.model.ModelException
import org.catrobat.catroid.utils.ToastUtil

/** Connects the 3D worlds of the stage with the project files, the joysticks and the user. */
object StageWorlds {
    @JvmStatic
    fun createController(joysticks: JoystickController, input: GamepadInput) = WorldController(
        joysticks,
        { stick, result ->
            val position = input.stickPosition(stick)
            result.set(position.x.toFloat(), position.y.toFloat())
        },
        { ModelLibrary(ProjectFiles.ofCurrentProject(), ::report) }
    )

    private fun report(id: String, problem: ModelException.Problem?, detail: String) {
        val activity = StageActivity.activeStageActivity?.get() ?: return
        activity.runOnUiThread { ToastUtil.showError(activity, messageOf(activity, problem, detail)) }
    }
}

/** What is wrong with a 3D file, in the words of the user. */
fun messageOf(context: Context, problem: ModelException.Problem?, detail: String): String = context.getString(
    when (problem) {
        ModelException.Problem.MISSING -> R.string.three_error_missing
        ModelException.Problem.MISSING_PART -> R.string.three_error_part
        ModelException.Problem.UNREADABLE -> R.string.three_error_unreadable
        null -> R.string.three_error_images
    }, detail
)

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

package org.catrobat.catroid.stage.video

import org.catrobat.catroid.R
import org.catrobat.catroid.projectfiles.ProjectFiles
import org.catrobat.catroid.stage.StageActivity
import org.catrobat.catroid.utils.ToastUtil
import java.io.File

/** Connects the videos of the stage with the project files and the user. */
object StageVideos {
    @JvmStatic
    fun createController() = VideoController(::findFile, { AndroidVideoPlayer(it) }, ::report)

    /** Finds the file with the ID [id], and gets the sound of the stage ready for it. */
    private fun findFile(id: String): File? {
        val file = ProjectFiles.ofCurrentProject()?.find(id)?.file ?: return null
        activeStage()?.requestAudioFocus()
        return file
    }

    /** Tells the user that the project has no video with the ID [id]. */
    fun reportMissing(id: String) = report(id, VideoController.Problem.MISSING)

    private fun report(id: String, problem: VideoController.Problem) {
        val activity = activeStage() ?: return
        val message = when (problem) {
            VideoController.Problem.MISSING -> R.string.video_missing
            VideoController.Problem.UNPLAYABLE -> R.string.video_unplayable
        }
        activity.runOnUiThread { ToastUtil.showError(activity, activity.getString(message, id)) }
    }

    private fun activeStage(): StageActivity? = StageActivity.activeStageActivity?.get()
}

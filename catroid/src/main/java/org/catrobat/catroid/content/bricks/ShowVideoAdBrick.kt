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
package org.catrobat.catroid.content.bricks

import android.content.Context
import android.view.View
import org.catrobat.catroid.R
import org.catrobat.catroid.ads.VideoAdActivity
import org.catrobat.catroid.content.Sprite
import org.catrobat.catroid.content.actions.ScriptSequenceAction
import org.catrobat.catroid.content.bricks.Brick.BrickField
import org.catrobat.catroid.content.bricks.brickspinner.setUpIdSpinner
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.projectfiles.DEFAULT_VIDEO_ID
import org.catrobat.catroid.projectfiles.ProjectFiles
import org.catrobat.catroid.stage.StageWindows
import org.catrobat.catroid.stage.video.StageVideos

class ShowVideoAdBrick @JvmOverloads constructor(
    id: Formula = Formula(DEFAULT_VIDEO_ID),
    var seconds: String = "5"
) : FormulaBrick() {

    init {
        addAllowedBrickField(BrickField.VIDEO_ID, R.id.brick_show_video_ad_edit_text_id)
        setFormulaWithBrickField(BrickField.VIDEO_ID, id)
    }

    override fun getViewResource(): Int = R.layout.brick_show_video_ad

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.VIDEO_ID

    override fun getView(context: Context): View {
        super.getView(context)
        val secondsOptions = AD_SECONDS.associateWith { String.format(context.resources.configuration.locales[0], "%d", it.toInt()) }
        setUpIdSpinner(R.id.brick_show_video_ad_spinner_seconds, view, secondsOptions, seconds) { seconds = it }
        return view
    }

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val id = getFormulaWithBrickField(BrickField.VIDEO_ID)
        val seconds = seconds
        sequence.addAction(sprite.actionFactory.createStageTaskAction(sprite, sequence) {
            val videoId = text(id)
            val file = ProjectFiles.ofCurrentProject()?.find(videoId)?.file
            if (file == null) {
                StageVideos.reportMissing(videoId)
                null
            } else {
                StageWindows.open { VideoAdActivity.createIntent(it, videoId, file, seconds.toIntOrNull() ?: 0) }
            }
        })
    }

    companion object {
        private const val serialVersionUID = 1L

        /** After how many seconds the cross can come. */
        private val AD_SECONDS = listOf("5", "10", "15")
    }
}

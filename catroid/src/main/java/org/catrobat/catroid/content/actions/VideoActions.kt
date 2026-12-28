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

package org.catrobat.catroid.content.actions

import android.util.Log
import com.badlogic.gdx.scenes.scene2d.Action
import com.badlogic.gdx.scenes.scene2d.actions.TemporalAction
import org.catrobat.catroid.content.Scope
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.formulaeditor.InterpretationException
import org.catrobat.catroid.stage.StageActivity
import org.catrobat.catroid.stage.video.VideoController

/** What a video brick does. */
fun interface VideoCommand {
    fun VideoCall.run()
}

/** What a [VideoCommand] works with when its brick runs. */
class VideoCall(val controller: VideoController, val videoId: String, private val scope: Scope?) {
    fun number(formula: Formula): Float = formula.interpretFloat(scope)
}

/** Runs the command of a video brick. */
class VideoCommandAction : TemporalAction() {
    var scope: Scope? = null

    /** The ID of the video, or `null` if the command is not about a single video. */
    var videoId: Formula? = null
    var command: VideoCommand? = null

    override fun update(percent: Float) {
        val controller = StageActivity.stageListener?.videoController ?: return
        try {
            val call = VideoCall(controller, interpretVideoId(videoId, scope), scope)
            command?.run { call.run() }
        } catch (exception: InterpretationException) {
            Log.d(javaClass.simpleName, "Formula interpretation for a video failed.", exception)
        }
    }
}

/** Plays a video and goes on when it is over or stopped. */
class PlayVideoAndWaitAction : Action() {
    var scope: Scope? = null
    var videoId: Formula? = null
    private var playedId: String? = null

    override fun act(delta: Float): Boolean {
        val controller = StageActivity.stageListener?.videoController ?: return true
        val id = playedId
        if (id != null) {
            return !controller.isActive(id)
        }
        return try {
            val newId = interpretVideoId(videoId, scope)
            playedId = newId
            controller.play(newId)
            false
        } catch (exception: InterpretationException) {
            Log.d(javaClass.simpleName, "Formula interpretation for a video failed.", exception)
            true
        }
    }

    override fun restart() {
        playedId = null
    }

    override fun reset() {
        super.reset()
        playedId = null
    }
}

private fun interpretVideoId(formula: Formula?, scope: Scope?): String =
    formula?.interpretString(scope).orEmpty().trim()

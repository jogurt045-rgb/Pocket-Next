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
package org.catrobat.catroid.stage

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import org.catrobat.catroid.content.actions.StageWait
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Screens above the stage that a script waits for. As every other screen above the stage, they pause
 * the project while they are open.
 */
object StageWindows {
    private const val EXTRA_WINDOW = "stageWindow"
    private const val EXTRA_ORIENTATION = "stageOrientation"
    private val open: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** Opens the screen of [createIntent] with the orientation of the stage. */
    fun open(createIntent: (Context) -> Intent): StageWait {
        val stage = StageActivity.activeStageActivity?.get()
        val id = UUID.randomUUID().toString()
        if (stage != null) {
            open.add(id)
            stage.runOnUiThread {
                if (stage.isFinishing || stage.isDestroyed) {
                    open.remove(id)
                } else {
                    stage.startActivity(
                        createIntent(stage).putExtra(EXTRA_WINDOW, id)
                            .putExtra(EXTRA_ORIENTATION, stage.requestedOrientation)
                    )
                }
            }
        }
        return object : StageWait {
            override val isOver get() = id !in open
        }
    }

    /** Call it when the screen is created. */
    fun useStageOrientation(activity: Activity) {
        activity.requestedOrientation =
            activity.intent.getIntExtra(EXTRA_ORIENTATION, ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)
    }

    /** Call it when the screen is destroyed. Android may create it again, unless it is finishing. */
    fun onDestroy(activity: Activity) {
        if (activity.isFinishing) {
            activity.intent.getStringExtra(EXTRA_WINDOW)?.let(open::remove)
        }
    }
}

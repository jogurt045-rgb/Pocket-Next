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
package org.catrobat.catroid.ads

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import org.catrobat.catroid.CatroidApplication
import org.catrobat.catroid.R
import org.catrobat.catroid.game.GameSettings
import org.catrobat.catroid.stage.StageActivity
import org.catrobat.catroid.utils.ToastUtil
import java.io.IOException

/** Connects the ads with the stage and the user. */
object StageAds {
    /** Whether this app is a built game and not Pocket Next itself. */
    private val isGame: Boolean by lazy { isGame(CatroidApplication.getAppContext()) }
    private var wasHintShown = false

    private val lazyController = lazy { AdController(AdMob(isGame), MainThread, ::activeStage, ::report) }
    private var testController: AdController? = null

    val controller: AdController get() = testController ?: lazyController.value

    fun setControllerForTest(controller: AdController?) {
        testController = controller
    }

    private object MainThread : AdScheduler {
        private val handler = Handler(Looper.getMainLooper())

        override fun post(task: () -> Unit) {
            handler.post(task)
        }

        override fun postDelayed(milliseconds: Long, task: () -> Unit) {
            handler.postDelayed(task, milliseconds)
        }

        override fun now(): Long = SystemClock.elapsedRealtime()
    }

    internal fun isGame(context: Context): Boolean = try {
        context.assets.open(GameSettings.ASSET).close()
        true
    } catch (expected: IOException) {
        false
    }

    /** People who set up their own ads may wonder why only test ads come. */
    fun explainTestAds() {
        val stage = activeStage() ?: return
        if (!isGame && !wasHintShown) {
            wasHintShown = true
            stage.runOnUiThread { ToastUtil.showInfoLong(stage, stage.getString(R.string.ad_test_hint)) }
        }
    }

    private fun report(problem: String) {
        val stage = activeStage() ?: return
        ToastUtil.showError(stage, stage.getString(R.string.ad_failed, problem))
    }

    private fun activeStage(): StageActivity? =
        StageActivity.activeStageActivity?.get()?.takeUnless { it.isFinishing || it.isDestroyed }

    private val usedController: AdController?
        get() = testController ?: if (lazyController.isInitialized()) lazyController.value else null

    @JvmStatic
    fun pause() {
        usedController?.pause()
    }

    @JvmStatic
    fun resume() {
        usedController?.resume()
    }

    @JvmStatic
    fun reset() {
        usedController?.reset()
    }
}

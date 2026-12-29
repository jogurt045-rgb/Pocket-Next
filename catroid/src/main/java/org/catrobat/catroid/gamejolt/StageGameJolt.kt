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
package org.catrobat.catroid.gamejolt

import android.content.Context
import okhttp3.OkHttpClient
import org.catrobat.catroid.CatroidApplication
import org.catrobat.catroid.R
import org.catrobat.catroid.content.actions.StageWait
import org.catrobat.catroid.stage.StageActivity
import org.catrobat.catroid.stage.StageWindows
import org.catrobat.catroid.utils.ToastUtil
import java.util.concurrent.TimeUnit

/** Connects Game Jolt with the stage and the user. */
object StageGameJolt {
    private const val TIMEOUT_SECONDS = 15L

    private val lazyService = lazy {
        val http = OkHttpClient.Builder().callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS).build()
        GameJolt(http, SavedPlayer(CatroidApplication.getAppContext()), report = ::reportOnStage)
    }
    private var testService: GameJolt? = null

    val service: GameJolt get() = testService ?: lazyService.value

    fun setServiceForTest(service: GameJolt?) {
        testService = service
    }

    /** Only this app can read the token. It is of no use without the private key of the game. */
    private class SavedPlayer(context: Context) : PlayerStore {
        private val preferences = context.getSharedPreferences("gameJolt", Context.MODE_PRIVATE)

        override var player: Player?
            get() {
                val name = preferences.getString(NAME, null) ?: return null
                return Player(name, preferences.getString(TOKEN, null).orEmpty())
            }
            set(value) = preferences.edit().putString(NAME, value?.name).putString(TOKEN, value?.token).apply()

        private companion object {
            const val NAME = "name"
            const val TOKEN = "token"
        }
    }

    /** Lets the player log in, unless the one from the last time can go on. */
    fun showLogin(): StageWait = object : StageWait {
        private val known = service.logInAgain()
        private var window: StageWait? = null

        override val isOver: Boolean
            get() {
                if (!known.isOver) {
                    return false
                }
                if (known.value != false) {
                    return true
                }
                val current = window
                    ?: StageWindows.open { GameJoltActivity.createIntent(it, GameJoltActivity.Page.LOGIN) }
                window = current
                return current.isOver
            }
    }

    fun textOf(context: Context, problem: GameJoltProblem): String = when (problem.kind) {
        GameJoltProblem.Kind.NOT_SET_UP -> context.getString(R.string.game_jolt_set_up_first)
        GameJoltProblem.Kind.NOT_LOGGED_IN -> context.getString(R.string.game_jolt_log_in_first)
        GameJoltProblem.Kind.NO_CONNECTION -> context.getString(R.string.error_internet_connection)
        GameJoltProblem.Kind.REFUSED -> context.getString(R.string.game_jolt_message, problem.detail)
    }

    private fun reportOnStage(problem: GameJoltProblem) {
        val stage = StageActivity.activeStageActivity?.get() ?: return
        stage.runOnUiThread { ToastUtil.showError(stage, textOf(stage, problem)) }
    }

    private val usedService: GameJolt?
        get() = testService ?: if (lazyService.isInitialized()) lazyService.value else null

    @JvmStatic
    fun pause() {
        usedService?.pause()
    }

    @JvmStatic
    fun resume() {
        usedService?.resume()
    }

    @JvmStatic
    fun reset() {
        usedService?.reset()
    }
}

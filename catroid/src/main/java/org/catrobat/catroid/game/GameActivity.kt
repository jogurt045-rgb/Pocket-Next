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
package org.catrobat.catroid.game

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.R
import org.catrobat.catroid.common.FlavoredConstants
import org.catrobat.catroid.io.ZipArchiver
import org.catrobat.catroid.io.asynctask.loadProject
import org.catrobat.catroid.stage.StageActivity
import org.catrobat.catroid.utils.FileMetaDataExtractor
import org.catrobat.catroid.utils.ToastUtil
import java.io.File
import java.io.IOException

/**
 * The first screen of a game that was built with [GameApkBuilder]. It shows that the game was made with
 * Pocket Next while the project loads, and starts the stage afterwards.
 */
class GameActivity : ComponentActivity() {
    private lateinit var progress: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settings = readSettings()
        if (settings == null) {
            finish()
            return
        }
        requestedOrientation = if (settings.isLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        setContentView(R.layout.activity_game)
        progress = findViewById(R.id.game_progress)
        findViewById<TextView>(R.id.game_name).text = applicationInfo.loadLabel(packageManager)
        animate()
        lifecycleScope.launch { loadAndStart(settings) }
    }

    private fun readSettings() = try {
        GameSettings.fromJson(assets.open(GameSettings.ASSET).use { it.readBytes().decodeToString() })
    } catch (exception: IOException) {
        Log.e(TAG, "This app is not a game", exception)
        null
    }

    private suspend fun loadAndStart(settings: GameSettings) {
        val start = SystemClock.elapsedRealtime()
        val loaded = withContext(Dispatchers.IO) {
            try {
                loadProject(unpackProject(this@GameActivity, settings), applicationContext)
            } catch (exception: IOException) {
                Log.e(TAG, "The project cannot be unpacked", exception)
                false
            }
        }
        if (!loaded) {
            ToastUtil.showError(this, R.string.error_load_project)
            finish()
            return
        }
        delay(SHOW_TIME - (SystemClock.elapsedRealtime() - start))
        ObjectAnimator.ofInt(progress, "progress", progress.max).setDuration(FINISH_TIME).start()
        delay(FINISH_TIME)

        ProjectManager.getInstance().apply {
            val scene = currentProject.defaultScene
            currentlyEditedScene = scene
            setCurrentlyPlayingScene(scene)
            startScene = scene
        }
        startActivity(Intent(this, StageActivity::class.java).putExtra(StageActivity.EXTRA_IS_FROM_SHORTCUT, true))
        finish()
    }

    private fun animate() {
        val logo = findViewById<View>(R.id.game_logo)
        logo.alpha = 0f
        logo.scaleX = LOGO_START_SCALE
        logo.scaleY = LOGO_START_SCALE
        logo.rotation = LOGO_START_ROTATION
        logo.animate().alpha(1f).scaleX(1f).scaleY(1f).rotation(0f).setDuration(LOGO_TIME)
            .setInterpolator(OvershootInterpolator()).start()

        listOf(R.id.game_made_with, R.id.game_pocket_next, R.id.game_loading).forEachIndexed { index, id ->
            val view = findViewById<View>(id)
            view.alpha = 0f
            view.translationY = TEXT_MOVE * resources.displayMetrics.density
            view.animate().alpha(1f).translationY(0f).setStartDelay(TEXT_DELAY * (index + 2)).setDuration(TEXT_TIME)
                .setInterpolator(DecelerateInterpolator()).start()
        }

        ObjectAnimator.ofPropertyValuesHolder(
            findViewById<View>(R.id.game_brand),
            PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, BRAND_ZOOM),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, BRAND_ZOOM)
        ).apply {
            duration = 2 * SHOW_TIME
            interpolator = LinearInterpolator()
        }.start()

        ObjectAnimator.ofPropertyValuesHolder(
            findViewById<View>(R.id.game_glow),
            PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, GLOW_ZOOM),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, GLOW_ZOOM)
        ).apply {
            duration = SHOW_TIME / 2
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
        }.start()

        ObjectAnimator.ofInt(progress, "progress", 0, progress.max * 9 / 10).apply {
            duration = SHOW_TIME
            interpolator = DecelerateInterpolator()
        }.start()
    }

    companion object {
        private val TAG = GameActivity::class.java.simpleName
        private const val SHOW_TIME = 2600L
        private const val FINISH_TIME = 250L
        private const val LOGO_TIME = 800L
        private const val LOGO_START_SCALE = 0.5f
        private const val LOGO_START_ROTATION = -20f
        private const val TEXT_DELAY = 150L
        private const val TEXT_TIME = 500L
        private const val TEXT_MOVE = 24f
        private const val BRAND_ZOOM = 1.08f
        private const val GLOW_ZOOM = 1.25f
        private const val UNPACKED_KEY = "gameUnpacked"

        /**
         * Unpacks the project after the game was installed or updated. What the game saved on the phone
         * is not in the archive and stays.
         */
        @Throws(IOException::class)
        internal fun unpackProject(context: Context, settings: GameSettings): File {
            val directory = File(
                FlavoredConstants.DEFAULT_ROOT_DIRECTORY,
                FileMetaDataExtractor.encodeSpecialCharsForFileSystem(settings.projectName)
            )
            val preferences = context.getSharedPreferences(TAG, Context.MODE_PRIVATE)
            val installed = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
            if (!directory.isDirectory || preferences.getLong(UNPACKED_KEY, -1) != installed) {
                directory.parentFile?.mkdirs()
                ZipArchiver().unzip(context.assets.open(GameSettings.PROJECT_ASSET), directory)
                preferences.edit().putLong(UNPACKED_KEY, installed).apply()
            }
            return directory
        }
    }
}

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
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import org.catrobat.catroid.R
import org.catrobat.catroid.databinding.ActivityVideoAdBinding
import org.catrobat.catroid.stage.StageWindows
import org.catrobat.catroid.utils.ToastUtil
import java.io.File

/** Shows a video of the project as an ad. The cross to close it comes after some seconds. */
class VideoAdActivity : ComponentActivity() {
    private lateinit var binding: ActivityVideoAdBinding
    private val handler = Handler(Looper.getMainLooper())
    private var secondsLeft = 0
    private var position = 0

    private val lockedBack = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() = Unit
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        StageWindows.useStageOrientation(this)
        secondsLeft = savedInstanceState?.getInt(SECONDS_LEFT) ?: intent.getIntExtra(EXTRA_SECONDS, 0)
        position = savedInstanceState?.getInt(POSITION) ?: 0
        binding = ActivityVideoAdBinding.inflate(layoutInflater)
        setContentView(binding.root)
        hideSystemBars()
        onBackPressedDispatcher.addCallback(this, lockedBack)
        binding.videoAdClose.setOnClickListener { finish() }
        binding.videoAdVideo.setOnPreparedListener { it.isLooping = true }
        binding.videoAdVideo.setOnErrorListener { _, _, _ ->
            ToastUtil.showError(this, getString(R.string.video_unplayable, intent.getStringExtra(EXTRA_ID)))
            finish()
            true
        }
        binding.videoAdVideo.setVideoURI(Uri.fromFile(File(intent.getStringExtra(EXTRA_FILE).orEmpty())))
        showSecondsLeft()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, binding.root).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        ViewCompat.setOnApplyWindowInsetsListener(binding.videoAdControls) { controls, insets ->
            val edges = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            controls.setPadding(edges.left, edges.top, edges.right, edges.bottom)
            insets
        }
    }

    override fun onResume() {
        super.onResume()
        binding.videoAdVideo.seekTo(position)
        binding.videoAdVideo.start()
        handler.postDelayed(::countDown, SECOND)
    }

    override fun onPause() {
        handler.removeCallbacksAndMessages(null)
        position = binding.videoAdVideo.currentPosition
        binding.videoAdVideo.pause()
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(SECONDS_LEFT, secondsLeft)
        outState.putInt(POSITION, position)
    }

    override fun onDestroy() {
        StageWindows.onDestroy(this)
        super.onDestroy()
    }

    private fun countDown() {
        if (secondsLeft > 0) {
            secondsLeft--
            showSecondsLeft()
            handler.postDelayed(::countDown, SECOND)
        }
    }

    private fun showSecondsLeft() {
        val canClose = secondsLeft <= 0
        binding.videoAdSeconds.text = String.format(resources.configuration.locales[0], "%d", secondsLeft)
        binding.videoAdSeconds.isInvisible = canClose
        binding.videoAdClose.isVisible = canClose
        lockedBack.isEnabled = !canClose
    }

    companion object {
        private const val EXTRA_ID = "id"
        private const val EXTRA_FILE = "file"
        private const val EXTRA_SECONDS = "seconds"
        private const val SECONDS_LEFT = "secondsLeft"
        private const val POSITION = "position"
        private const val SECOND = 1000L

        fun createIntent(context: Context, id: String, file: File, seconds: Int): Intent =
            Intent(context, VideoAdActivity::class.java).putExtra(EXTRA_ID, id).putExtra(EXTRA_FILE, file.path)
                .putExtra(EXTRA_SECONDS, seconds)
    }
}

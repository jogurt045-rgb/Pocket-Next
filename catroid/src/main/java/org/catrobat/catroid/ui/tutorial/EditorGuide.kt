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
package org.catrobat.catroid.ui.tutorial

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.view.View
import android.view.ViewGroup
import androidx.annotation.IdRes
import androidx.annotation.StringRes
import org.catrobat.catroid.R
import org.catrobat.catroid.databinding.EditorGuideBinding
import org.catrobat.catroid.three.Behavior
import org.catrobat.catroid.three.Placement
import org.catrobat.catroid.three.SceneContent
import org.catrobat.catroid.utils.setVisibleOrGone

/** What happened in the editor since a step of the guide was shown. */
class EditorProgress(private val before: SceneContent) {
    private val known = before.objects.associateBy { it.id }.toMutableMap()
    var content = before
        private set
    var wasTurned = false
    var wasZoomed = false
    var canRedo = false
        private set

    fun update(content: SceneContent, canRedo: Boolean) {
        // An object that appears later is compared with how it looked at first.
        content.objects.forEach { known.putIfAbsent(it.id, it) }
        this.content = content
        this.canRedo = canRedo
    }

    val hasNewObject get() = content.objects.size > before.objects.size

    fun anyChanged(isChanged: (old: Placement, new: Placement) -> Boolean) =
        content.objects.any { isChanged(known.getValue(it.id), it) }
}

/** The steps of the practice. Each one is done as soon as the user really did it in the editor. */
enum class GuideStep(
    @StringRes val text: Int, val names: List<Int> = emptyList(), @IdRes val button: Int? = null,
    val isDone: (EditorProgress) -> Boolean
) {
    ADD(R.string.tutorial_guide_add, listOf(R.string.three_cube), R.id.add_object, { it.hasNewObject }),
    LOOK(R.string.tutorial_guide_look, isDone = { it.wasTurned }),
    ZOOM(R.string.tutorial_guide_zoom, isDone = { it.wasZoomed }),
    MOVE(R.string.tutorial_guide_move, button = R.id.mode_move, isDone = { progress ->
        progress.anyChanged { old, new -> old.position.x != new.position.x || old.position.z != new.position.z }
    }),
    RAISE(R.string.tutorial_guide_raise, button = R.id.mode_move, isDone = { progress ->
        progress.anyChanged { old, new -> new.position.y > old.position.y }
    }),
    TURN(R.string.tutorial_guide_turn, listOf(R.string.three_turn), R.id.mode_turn, { progress ->
        progress.anyChanged { old, new -> old.rotation != new.rotation }
    }),
    SIZE(R.string.tutorial_guide_size, listOf(R.string.formula_editor_object_size), R.id.mode_size, { progress ->
        progress.anyChanged { old, new -> old.size != new.size }
    }),
    COPY(R.string.tutorial_guide_copy, listOf(R.string.vector_duplicate), R.id.duplicate_object, { it.hasNewObject }),
    EXACT(
        R.string.tutorial_guide_exact, listOf(R.string.three_behavior, R.string.three_behavior_solid), R.id.edit_object,
        { progress -> progress.anyChanged { old, new -> new.behavior != old.behavior && new.behavior == Behavior.SOLID } }
    ),
    UNDO(R.string.tutorial_guide_undo, isDone = { it.canRedo }),
    END(R.string.tutorial_guide_end, isDone = { false })
}

/** Leads the user through the 3D editor and goes on when something was done. */
class EditorGuide(private val views: EditorGuideBinding, private val screen: ViewGroup, private var content: SceneContent) {
    var step = GuideStep.ADD
        private set
    private var progress = EditorProgress(content)
    private var isWaiting = false
    private var pulse: ObjectAnimator? = null
    private val goOn = Runnable { show(GuideStep.entries[step.ordinal + 1]) }

    init {
        views.guideClose.setOnClickListener { close() }
        views.guideSkip.setOnClickListener {
            if (step == GuideStep.END) close() else skip()
        }
        views.guideProgress.max = GuideStep.entries.size - 1
        views.root.setVisibleOrGone(true)
        show(step)
    }

    private fun show(step: GuideStep) {
        this.step = step
        isWaiting = false
        progress = EditorProgress(content)
        val context = views.root.context
        views.guideText.text = emphasize(context, step.text, step.names)
        views.guideProgress.setProgressCompat(step.ordinal, true)
        views.guideDone.visibility = View.INVISIBLE
        views.guideSkip.setText(if (step == GuideStep.END) R.string.done else R.string.next)
        pulse(step.button?.let { screen.findViewById(it) })
    }

    private fun skip() {
        views.root.removeCallbacks(goOn)
        goOn.run()
    }

    fun onChanged(content: SceneContent, canRedo: Boolean) {
        this.content = content
        progress.update(content, canRedo)
        check()
    }

    fun onTurned() {
        progress.wasTurned = true
        check()
    }

    fun onZoomed() {
        progress.wasZoomed = true
        check()
    }

    private fun check() {
        if (!isWaiting && step.isDone(progress)) {
            isWaiting = true
            views.guideDone.visibility = View.VISIBLE
            views.guideProgress.setProgressCompat(step.ordinal + 1, true)
            pulse(null)
            views.root.postDelayed(goOn, PAUSE)
        }
    }

    /** Shows which button is meant. */
    private fun pulse(button: View?) {
        pulse?.let {
            it.cancel()
            (it.target as? View)?.apply {
                scaleX = 1f
                scaleY = 1f
            }
        }
        pulse = button?.let {
            ObjectAnimator.ofPropertyValuesHolder(
                it, PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, BIG), PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, BIG)
            ).apply {
                duration = PULSE
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                start()
            }
        }
    }

    fun close() {
        views.root.removeCallbacks(goOn)
        pulse(null)
        views.root.setVisibleOrGone(false)
    }

    private companion object {
        const val PAUSE = 900L
        const val PULSE = 500L
        const val BIG = 1.08f
    }
}

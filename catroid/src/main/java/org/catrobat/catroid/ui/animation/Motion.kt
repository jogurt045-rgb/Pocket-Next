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
package org.catrobat.catroid.ui.animation

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.core.animation.doOnEnd
import androidx.core.view.children
import org.catrobat.catroid.R
import org.catrobat.catroid.ui.BlockDrawable

/**
 * The movements of the app. All of them end in the normal state of the view, so a screen is
 * complete when the system has animations turned off.
 */
object Motion {
    private const val POP_DURATION = 420L
    private const val POP_START_SCALE = 0.3f
    private const val POP_START_ROTATION = -90f
    private const val POP_TENSION = 2.4f
    private const val STAGGER_DELAY = 55L
    private const val STAGGER_RISE = 0.6f
    private const val PRESS_SCALE = 0.86f
    private const val PRESS_DURATION = 110L
    private const val RELEASE_DURATION = 380L
    private const val RELEASE_TENSION = 5f
    private const val HEARTBEAT_DURATION = 2600L
    private const val HEARTBEAT_SCALE = 1.07f
    private const val LAND_DURATION = 520L
    private const val SHINE_DURATION = 750L

    val isEnabled: Boolean
        get() = ValueAnimator.areAnimatorsEnabled()

    /** The view jumps out of nothing, and turns into place with [spin]. */
    @JvmStatic
    @JvmOverloads
    fun popIn(view: View?, delay: Long = 0, spin: Boolean = false) {
        if (view == null || !isEnabled) {
            return
        }
        view.scaleX = POP_START_SCALE
        view.scaleY = POP_START_SCALE
        view.alpha = 0f
        view.rotation = if (spin) POP_START_ROTATION else 0f
        view.animate().scaleX(1f).scaleY(1f).alpha(1f).rotation(0f)
            .setStartDelay(delay)
            .setDuration(POP_DURATION)
            .setInterpolator(OvershootInterpolator(POP_TENSION))
            .start()
    }

    /** The children rise into place one after the other. */
    @JvmStatic
    fun staggerIn(parent: ViewGroup) {
        if (!isEnabled) {
            return
        }
        parent.children.filter { it.visibility == View.VISIBLE }.forEachIndexed { index, child ->
            popIn(child, index * STAGGER_DELAY)
            child.translationY = child.resources.getDimension(R.dimen.brick_height_small) * STAGGER_RISE
            child.animate().translationY(0f)
        }
    }

    /** The items of the list rise into place when the list is shown for the first time. */
    @JvmStatic
    fun animateList(list: ViewGroup) {
        if (isEnabled) {
            list.layoutAnimation = AnimationUtils.loadLayoutAnimation(list.context, R.anim.list_enter)
        }
    }

    /** The view is squeezed while a finger is on it. Buttons of the library ignore a state animator. */
    @SuppressLint("ClickableViewAccessibility")
    @JvmStatic
    fun squishOnTouch(vararg views: View?) {
        views.filterNotNull().forEach { view ->
            view.setOnTouchListener { touched, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> touched.animate().scaleX(PRESS_SCALE).scaleY(PRESS_SCALE)
                        .setStartDelay(0).setDuration(PRESS_DURATION)
                        .setInterpolator(DecelerateInterpolator()).start()
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> touched.animate().scaleX(1f).scaleY(1f)
                        .setStartDelay(0).setDuration(RELEASE_DURATION)
                        .setInterpolator(OvershootInterpolator(RELEASE_TENSION)).start()
                }
                false
            }
        }
    }

    /** Two quick beats and a rest, again and again. The caller cancels it with its screen. */
    fun heartbeat(view: View): ObjectAnimator {
        val beat = floatArrayOf(1f, HEARTBEAT_SCALE, 1f, HEARTBEAT_SCALE, 1f, 1f, 1f, 1f, 1f, 1f, 1f)
        return ObjectAnimator.ofPropertyValuesHolder(
            view,
            PropertyValuesHolder.ofFloat(View.SCALE_X, *beat),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, *beat)
        ).apply {
            duration = HEARTBEAT_DURATION
            repeatCount = ValueAnimator.INFINITE
            if (isEnabled) {
                start()
            }
        }
    }

    /** A block was put down: it wobbles into its place and light runs over it. */
    @JvmStatic
    fun landBlock(view: View?) {
        if (view == null || !isEnabled) {
            return
        }
        val side = if (view.scaleX < 0) -1f else 1f // blocks are mirrored in languages written from right to left
        ObjectAnimator.ofPropertyValuesHolder(
            view,
            PropertyValuesHolder.ofFloat(View.SCALE_X, side * 1.05f, side * 0.97f, side * 1.015f, side),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 1.08f, 0.92f, 1.03f, 1f)
        ).setDuration(LAND_DURATION).start()
        shine(view)
    }

    /** Lets a band of light run over the block in [view]. */
    @JvmStatic
    fun shine(view: View?) {
        val block = view?.let { findBlock(it) } ?: return
        if (!isEnabled) {
            return
        }
        ObjectAnimator.ofFloat(block, "shine", 0f, 1f).apply {
            duration = SHINE_DURATION
            interpolator = DecelerateInterpolator()
            doOnEnd { block.shine = 0f }
            start()
        }
    }

    private fun findBlock(view: View): BlockDrawable? {
        (view.background as? BlockDrawable)?.let { return it }
        return (view as? ViewGroup)?.children?.firstNotNullOfOrNull { findBlock(it) }
    }
}

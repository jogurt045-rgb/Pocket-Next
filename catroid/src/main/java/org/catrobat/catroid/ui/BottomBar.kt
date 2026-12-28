/*
 * Catroid: An on-device visual programming system for Android devices
 * Copyright (C) 2010-2025 The Catrobat Team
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
package org.catrobat.catroid.ui

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import androidx.core.view.children
import org.catrobat.catroid.R
import org.catrobat.catroid.ui.animation.Motion

object BottomBar {
    @JvmStatic
    fun showBottomBar(activity: Activity?) {
        val bar = activity?.findViewById<ViewGroup?>(R.id.bottom_bar) ?: return
        if (bar.visibility != View.VISIBLE) {
            bar.visibility = View.VISIBLE
            Motion.staggerIn(bar)
        }
    }

    @JvmStatic
    fun hideBottomBar(activity: Activity?) {
        activity?.findViewById<View?>(R.id.bottom_bar)?.visibility = View.GONE
    }

    @JvmStatic
    fun showAddButton(activity: Activity?) {
        show(activity?.findViewById(R.id.button_add))
    }

    @JvmStatic
    fun hideAddButton(activity: Activity?) {
        activity?.findViewById<View?>(R.id.button_add)?.visibility = View.GONE
    }

    @JvmStatic
    fun showPlayButton(activity: Activity?) {
        show(activity?.findViewById(R.id.button_play))
    }

    @JvmStatic
    fun hidePlayButton(activity: Activity?) {
        activity?.findViewById<View?>(R.id.button_play)?.visibility = View.GONE
    }

    @JvmStatic
    fun showAiAssistButton(activity: Activity?) {
        show(activity?.findViewById(R.id.button_ai_assist))
    }

    @JvmStatic
    fun hideAiAssistButton(activity: Activity?) {
        activity?.findViewById<View?>(R.id.button_ai_assist)?.visibility = View.GONE
    }

    private fun show(button: View?) {
        if (button != null && button.visibility != View.VISIBLE) {
            button.visibility = View.VISIBLE
            Motion.popIn(button)
        }
    }

    /** Lets the buttons enter with their screen, and react to a touch. */
    @JvmStatic
    fun animateButtons(activity: Activity) {
        val bar = activity.findViewById<ViewGroup?>(R.id.bottom_bar) ?: return
        Motion.staggerIn(bar)
        Motion.squishOnTouch(*bar.children.toList().toTypedArray())
    }
}

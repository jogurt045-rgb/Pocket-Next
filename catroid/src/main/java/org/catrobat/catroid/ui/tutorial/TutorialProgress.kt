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

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.widget.FrameLayout
import android.preference.PreferenceManager

/** Shows bricks that can only be looked at. Nothing in it reacts to a finger. */
class LookOnlyLayout @JvmOverloads constructor(context: Context, attributes: AttributeSet? = null) : FrameLayout(context, attributes) {
    override fun onInterceptTouchEvent(event: MotionEvent) = true
}

/** Remembers which lessons the user has finished. */
class TutorialProgress(context: Context) {
    private val preferences = PreferenceManager.getDefaultSharedPreferences(context)
    private val done get() = preferences.getStringSet(KEY, null).orEmpty()

    fun isDone(lesson: Lesson) = lesson.id in done

    fun count() = LESSONS.count(::isDone)

    fun finish(lesson: Lesson) = preferences.edit().putStringSet(KEY, done + lesson.id).apply()

    private companion object {
        const val KEY = "tutorial_3d_done"
    }
}

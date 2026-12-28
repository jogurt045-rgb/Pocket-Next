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

package org.catrobat.catroid.ui.paint

import android.content.Context
import android.graphics.Outline
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.ImageView
import androidx.core.view.children
import com.google.android.material.R as MaterialR
import com.google.android.material.bottomnavigation.BottomNavigationView
import org.catrobat.catroid.R

/**
 * The bottom bar of the paint editor.
 *
 * The editor looks up the icon of the color item with the ID that older versions of the Material
 * library gave to all icons, and crashes when there is none. So this bar brings that ID back.
 */
class PaintBottomNavigationView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : BottomNavigationView(context, attrs) {

    init {
        (getChildAt(0) as ViewGroup).children.forEach { item ->
            val icon = item.findViewById<ImageView>(MaterialR.id.navigation_bar_item_icon_view)
            icon.id = R.id.icon
            if (item.id == R.id.action_color_picker) {
                icon.outlineProvider = CircleOutline
                icon.clipToOutline = true
            }
        }
    }

    /** The library calls this once, after it has created all of its parts and before the tools. */
    @Suppress("OVERRIDE_DEPRECATION")
    override fun setOnNavigationItemSelectedListener(listener: OnNavigationItemSelectedListener?) {
        val nextPaint = if (listener == null) null else NextPaint.install(context)
        setOnItemSelectedListener { item ->
            nextPaint?.onNavigationItemSelected(item) == true ||
                listener?.onNavigationItemSelected(item) ?: false
        }
    }

    /** Shows the selected color as a round swatch. */
    private object CircleOutline : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) =
            outline.setOval(0, 0, view.width, view.height)
    }
}

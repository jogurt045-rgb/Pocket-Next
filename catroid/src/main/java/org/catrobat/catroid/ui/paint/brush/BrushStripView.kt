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

package org.catrobat.catroid.ui.paint.brush

import android.content.Context
import android.content.res.Configuration
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.catrobat.catroid.R

/** A row with all brushes and a button that shows them in groups. */
class BrushStripView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    var onBrushSelected: (Brush) -> Unit = {}

    var brush: Brush = Brushes.pen
        set(value) {
            field = value
            name.setText(value.title)
            adapter.selected = value
            val position = Brushes.all.indexOf(value)
            list.post { list.scrollToPosition(position) }
        }

    private val adapter = BrushAdapter(R.layout.next_paint_brush_small) { onBrushSelected(it) }
    private val list: RecyclerView
    private val name: TextView

    init {
        val isLandscape =
            resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        orientation = if (isLandscape) HORIZONTAL else VERTICAL
        gravity = Gravity.CENTER_VERTICAL
        inflate(context, R.layout.next_paint_brush_strip, this)
        name = findViewById(R.id.next_paint_brush_name)
        list = findViewById(R.id.next_paint_brush_list)
        list.layoutManager = LinearLayoutManager(context, RecyclerView.HORIZONTAL, false)
        list.adapter = adapter
        list.itemAnimator = null
        adapter.brushes = Brushes.all
        findViewById<View>(R.id.next_paint_all_brushes).setOnClickListener {
            BrushSheet(context, brush) { onBrushSelected(it) }.show()
        }
    }
}

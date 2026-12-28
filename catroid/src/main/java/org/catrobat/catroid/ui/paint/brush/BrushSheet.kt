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
import android.os.Bundle
import android.view.LayoutInflater
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import org.catrobat.catroid.R

/** All brushes in groups, to select one. */
class BrushSheet(
    context: Context,
    private val selected: Brush,
    private val onBrushSelected: (Brush) -> Unit
) : BottomSheetDialog(context) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.next_paint_brush_sheet)
        behavior.skipCollapsed = true
        behavior.state = BottomSheetBehavior.STATE_EXPANDED

        val adapter = BrushAdapter(R.layout.next_paint_brush_large) {
            onBrushSelected(it)
            dismiss()
        }
        adapter.selected = selected
        val list = requireNotNull(findViewById<RecyclerView>(R.id.next_paint_brush_list))
        val columns = context.resources.configuration.screenWidthDp / COLUMN_WIDTH
        list.layoutManager = GridLayoutManager(context, columns.coerceIn(2, MAX_COLUMNS))
        list.adapter = adapter
        showGroups(adapter, list)
    }

    private fun showGroups(adapter: BrushAdapter, list: RecyclerView) {
        val chips = requireNotNull(findViewById<ChipGroup>(R.id.next_paint_brush_groups))
        for (group in listOf(null) + BrushGroup.values()) {
            val chip = LayoutInflater.from(context)
                .inflate(R.layout.next_paint_brush_group, chips, false) as Chip
            chip.id = android.view.View.generateViewId()
            chip.setText(group?.title ?: R.string.brush_group_all)
            chip.setOnCheckedChangeListener { _, checked ->
                if (checked) {
                    adapter.brushes = Brushes.all.filter { group == null || it.group == group }
                    list.scrollToPosition(adapter.brushes.indexOf(selected).coerceAtLeast(0))
                }
            }
            chips.addView(chip)
            chip.isChecked = group == null
        }
    }

    private companion object {
        const val COLUMN_WIDTH = 120
        const val MAX_COLUMNS = 6
    }
}

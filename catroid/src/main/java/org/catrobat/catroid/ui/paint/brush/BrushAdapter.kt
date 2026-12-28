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

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.annotation.LayoutRes
import androidx.recyclerview.widget.RecyclerView
import org.catrobat.catroid.R

/** Shows brushes with a stroke of each. */
class BrushAdapter(
    @LayoutRes private val layout: Int,
    private val onClick: (Brush) -> Unit
) : RecyclerView.Adapter<BrushAdapter.BrushViewHolder>() {

    var brushes: List<Brush> = emptyList()
        set(value) {
            val oldSize = field.size
            field = value
            notifyItemRangeRemoved(0, oldSize)
            notifyItemRangeInserted(0, value.size)
        }

    var selected: Brush = Brushes.pen
        set(value) {
            val changed = listOf(field, value).map { brushes.indexOf(it) }.filter { it >= 0 }
            field = value
            changed.forEach { notifyItemChanged(it) }
        }

    class BrushViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val stroke: BrushStrokeView = view.findViewById(R.id.next_paint_brush_stroke)
        val name: TextView? = view.findViewById(R.id.next_paint_brush_title)
    }

    override fun getItemCount() = brushes.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        BrushViewHolder(LayoutInflater.from(parent.context).inflate(layout, parent, false))

    override fun onBindViewHolder(holder: BrushViewHolder, position: Int) {
        val brush = brushes[position]
        val title = holder.itemView.context.getString(brush.title)
        holder.stroke.brush = brush
        holder.name?.text = title
        holder.itemView.contentDescription = title
        holder.itemView.isSelected = brush == selected
        holder.itemView.setOnClickListener { onClick(brush) }
    }
}

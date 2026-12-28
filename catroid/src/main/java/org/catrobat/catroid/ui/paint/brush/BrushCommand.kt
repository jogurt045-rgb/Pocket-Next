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

import android.graphics.Canvas
import com.esotericsoftware.kryo.Kryo
import com.esotericsoftware.kryo.Serializer
import com.esotericsoftware.kryo.io.Input
import com.esotericsoftware.kryo.io.Output
import org.catrobat.paintroid.command.Command
import org.catrobat.paintroid.contract.LayerContracts

/** Draws the stroke of a brush on the current layer, can be undone and saved with the image. */
class BrushCommand(
    val brushId: String,
    val color: Int,
    val size: Float,
    private val seed: Int,
    private val antiAlias: Boolean,
    private val points: FloatArray
) : Command {

    override fun run(canvas: Canvas, layerModel: LayerContracts.Model) = BrushPainter.drawStroke(
        canvas, Brushes.find(brushId), color, size, seed, antiAlias, points
    )

    override fun freeResources() = Unit

    object KryoSerializer : Serializer<BrushCommand>() {
        override fun write(kryo: Kryo, output: Output, command: BrushCommand) {
            output.writeInt(VERSION)
            output.writeString(command.brushId)
            output.writeInt(command.color)
            output.writeFloat(command.size)
            output.writeInt(command.seed)
            output.writeBoolean(command.antiAlias)
            output.writeInt(command.points.size)
            command.points.forEach { output.writeFloat(it) }
        }

        override fun read(
            kryo: Kryo,
            input: Input,
            type: Class<out BrushCommand>
        ): BrushCommand {
            check(input.readInt() == VERSION) { "Image of a newer version" }
            return BrushCommand(
                input.readString(),
                input.readInt(),
                input.readFloat(),
                input.readInt(),
                input.readBoolean(),
                FloatArray(input.readInt()) { input.readFloat() }
            )
        }

        private const val VERSION = 1
    }
}

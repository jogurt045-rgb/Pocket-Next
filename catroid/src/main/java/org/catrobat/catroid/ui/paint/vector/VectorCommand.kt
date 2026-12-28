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

package org.catrobat.catroid.ui.paint.vector

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.esotericsoftware.kryo.Kryo
import com.esotericsoftware.kryo.Serializer
import com.esotericsoftware.kryo.io.Input
import com.esotericsoftware.kryo.io.Output
import org.catrobat.paintroid.command.Command
import org.catrobat.paintroid.contract.LayerContracts
import org.catrobat.paintroid.model.Layer
import java.nio.IntBuffer
import java.util.IdentityHashMap
import java.util.WeakHashMap

/**
 * Knows the drawings of the layers that have only shapes on them. The paint editor library saves
 * only the pixels of a layer, and all of its other tools draw directly on them. A layer that
 * another tool has changed is not a vector layer anymore.
 */
object VectorLayers {
    private class Entry(val drawing: VectorDrawing, val pixels: Int)

    private val entries = WeakHashMap<LayerContracts.Layer, Entry>()

    @Synchronized
    fun drawingOf(layer: LayerContracts.Layer?): VectorDrawing? {
        val entry = entries[layer ?: return null] ?: return null
        return entry.drawing.takeIf { pixels(layer.bitmap) == entry.pixels }
    }

    /** Draws only this on the layer, and remembers it. */
    @Synchronized
    fun setDrawing(layer: LayerContracts.Layer, drawing: VectorDrawing) {
        show(layer, drawing)
        entries[layer] = Entry(drawing, pixels(layer.bitmap))
    }

    /** Draws only this on the layer, for example while a shape is moved. */
    fun show(layer: LayerContracts.Layer, drawing: VectorDrawing) {
        layer.bitmap.eraseColor(Color.TRANSPARENT)
        drawing.draw(Canvas(layer.bitmap))
    }

    fun isEmpty(bitmap: Bitmap): Boolean = allPixels(bitmap).none { it != 0 }

    private fun pixels(bitmap: Bitmap): Int = allPixels(bitmap).contentHashCode()

    private fun allPixels(bitmap: Bitmap): IntArray {
        val pixels = IntArray(bitmap.width * bitmap.height)
        if (bitmap.rowBytes == bitmap.width * Int.SIZE_BYTES) {
            bitmap.copyPixelsToBuffer(IntBuffer.wrap(pixels))
        } else {
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        }
        return pixels
    }
}

/**
 * Replaces the shapes of the current layer, or of a new layer above it. Contains all shapes of the
 * layer, so that undo and redo work without knowing what was changed.
 */
class VectorCommand(val drawing: VectorDrawing, val onNewLayer: Boolean) : Command {

    @Volatile
    var isDone = false
        private set

    override fun run(canvas: Canvas, layerModel: LayerContracts.Model) {
        if (onNewLayer) {
            val layer = Layer(
                Bitmap.createBitmap(layerModel.width, layerModel.height, Bitmap.Config.ARGB_8888)
            )
            layerModel.addLayerAt(0, layer)
            layerModel.currentLayer = layer
        }
        layerModel.currentLayer?.let { VectorLayers.setDrawing(it, drawing) }
        isDone = true
    }

    override fun freeResources() = Unit

    /** Writes a shape that is in many commands only once. */
    object KryoSerializer : Serializer<VectorCommand>() {
        private const val VERSION = 1
        private const val SHAPES = "next_paint_shapes"

        override fun write(kryo: Kryo, output: Output, command: VectorCommand) {
            @Suppress("UNCHECKED_CAST")
            val known = kryo.shared(SHAPES) {
                IdentityHashMap<VectorShape, Int>()
            } as IdentityHashMap<VectorShape, Int>
            output.writeInt(VERSION)
            output.writeBoolean(command.onNewLayer)
            output.writeInt(command.drawing.shapes.size)
            for (shape in command.drawing.shapes) {
                val index = known[shape]
                output.writeInt(index ?: -1)
                if (index == null) {
                    known[shape] = known.size
                    writeShape(output, shape)
                }
            }
        }

        override fun read(
            kryo: Kryo,
            input: Input,
            type: Class<out VectorCommand>
        ): VectorCommand {
            @Suppress("UNCHECKED_CAST")
            val known = kryo.shared(SHAPES) {
                ArrayList<VectorShape>()
            } as ArrayList<VectorShape>
            check(input.readInt() == VERSION) { "Image of a newer version" }
            val onNewLayer = input.readBoolean()
            val shapes = List(input.readInt()) {
                val index = input.readInt()
                if (index >= 0) known[index] else readShape(input).also { known.add(it) }
            }
            return VectorCommand(VectorDrawing(shapes), onNewLayer)
        }

        /** Something that is the same for all commands of an image. */
        private fun Kryo.shared(key: String, create: () -> Any): Any {
            val existing: Any? = graphContext.get(key)
            return existing ?: create().also { graphContext.put(key, it) }
        }

        private fun writeShape(output: Output, shape: VectorShape) {
            output.writeInt(shape.id)
            output.writeInt(shape.group)
            output.writeInt(shape.contours.size)
            for (contour in shape.contours) {
                output.writeBoolean(contour.closed)
                output.writeInt(contour.nodes.size)
                for (node in contour.nodes) {
                    output.writeFloat(node.x)
                    output.writeFloat(node.y)
                    output.writeFloat(node.inX)
                    output.writeFloat(node.inY)
                    output.writeFloat(node.outX)
                    output.writeFloat(node.outY)
                }
            }
            val style = shape.style
            output.writeInt(style.fill)
            output.writeInt(style.stroke)
            output.writeFloat(style.strokeWidth)
            output.writeInt(style.cap.ordinal)
            output.writeInt(style.join.ordinal)
            output.writeBoolean(style.evenOdd)
            writeGradient(output, style.fillGradient)
            writeGradient(output, style.strokeGradient)
        }

        private fun readShape(input: Input): VectorShape {
            val id = input.readInt()
            val group = input.readInt()
            val contours = List(input.readInt()) {
                val closed = input.readBoolean()
                Contour(
                    List(input.readInt()) {
                        Node(
                            input.readFloat(), input.readFloat(), input.readFloat(),
                            input.readFloat(), input.readFloat(), input.readFloat()
                        )
                    },
                    closed
                )
            }
            val style = ShapeStyle(
                input.readInt(),
                input.readInt(),
                input.readFloat(),
                Paint.Cap.values()[input.readInt()],
                Paint.Join.values()[input.readInt()],
                input.readBoolean(),
                readGradient(input),
                readGradient(input)
            )
            return VectorShape(id, contours, style, group)
        }

        private fun writeGradient(output: Output, gradient: Gradient?) {
            output.writeInt(gradient?.colors?.size ?: 0)
            gradient ?: return
            output.writeBoolean(gradient.radial)
            gradient.colors.forEach { output.writeInt(it) }
            gradient.stops.forEach { output.writeFloat(it) }
            gradient.matrix.forEach { output.writeFloat(it) }
        }

        private fun readGradient(input: Input): Gradient? {
            val size = input.readInt()
            if (size == 0) {
                return null
            }
            return Gradient(
                input.readBoolean(),
                IntArray(size) { input.readInt() },
                FloatArray(size) { input.readFloat() },
                FloatArray(Gradient.MATRIX_VALUES) { input.readFloat() }
            )
        }
    }
}

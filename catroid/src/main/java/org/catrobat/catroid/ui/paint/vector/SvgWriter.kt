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
import android.graphics.Color
import android.graphics.Paint
import android.util.Base64
import org.catrobat.paintroid.contract.LayerContracts
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.math.RoundingMode

/** Writes the layers of an image as SVG. Vector layers become paths, the others pictures. */
class SvgWriter private constructor(private val width: Int, private val height: Int) {
    private val definitions = StringBuilder()
    private val body = StringBuilder()
    private var gradients = 0

    private fun write(layers: List<LayerContracts.Layer>): String {
        for (layer in layers.asReversed()) {
            if (!layer.isVisible) {
                continue
            }
            val drawing = VectorLayers.drawingOf(layer)
            val content = when {
                drawing != null -> drawing.shapes.joinToString("") { shape(it) }
                VectorLayers.isEmpty(layer.bitmap) -> ""
                else -> picture(layer.bitmap)
            }
            if (content.isNotEmpty()) {
                val opacity = layer.opacityPercentage
                val attribute = if (opacity < 100) """ opacity="${number(opacity / 100f)}"""" else ""
                body.append("<g$attribute>\n").append(content).append("</g>\n")
            }
        }
        val defs = if (definitions.isEmpty()) "" else "<defs>\n$definitions</defs>\n"
        return """<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="$width" height="$height" viewBox="0 0 $width $height">
$defs$body</svg>
"""
    }

    private fun picture(bitmap: Bitmap): String {
        val png = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, png)
        val data = Base64.encodeToString(png.toByteArray(), Base64.NO_WRAP)
        return """<image width="$width" height="$height" xlink:href="data:image/png;base64,$data"/>
"""
    }

    private fun shape(shape: VectorShape): String {
        val style = shape.style
        val attributes = StringBuilder()
        attributes.append(paint("fill", style.hasFill, style.fill, style.fillGradient))
        if (style.evenOdd) {
            attributes.append(""" fill-rule="evenodd"""")
        }
        if (style.hasStroke) {
            attributes.append(paint("stroke", true, style.stroke, style.strokeGradient))
            attributes.append(""" stroke-width="${number(style.strokeWidth)}"""")
            val cap = when (style.cap) {
                Paint.Cap.ROUND -> "round"
                Paint.Cap.SQUARE -> "square"
                Paint.Cap.BUTT -> "butt"
            }
            val join = when (style.join) {
                Paint.Join.ROUND -> "round"
                Paint.Join.BEVEL -> "bevel"
                Paint.Join.MITER -> "miter"
            }
            attributes.append(""" stroke-linecap="$cap" stroke-linejoin="$join"""")
        }
        return """<path d="${pathData(shape.contours)}"$attributes/>
"""
    }

    private fun paint(key: String, visible: Boolean, color: Int, gradient: Gradient?): String =
        when {
            !visible -> """ $key="none""""
            gradient != null -> """ $key="url(#${define(gradient)})""""
            Color.alpha(color) == 255 -> """ $key="${SvgColors.toHex(color)}""""
            else -> """ $key="${SvgColors.toHex(color)}" $key-opacity="${
                number(Color.alpha(color) / 255f)
            }""""
        }

    private fun define(gradient: Gradient): String {
        val id = "gradient${++gradients}"
        val matrix = gradient.matrix
        val transform = listOf(0, 3, 1, 4, 2, 5).joinToString(" ") { number(matrix[it], 6) }
        val name = if (gradient.radial) "radialGradient" else "linearGradient"
        val place = if (gradient.radial) """cx="0" cy="0" r="1"""" else """x1="0" y1="0" x2="1" y2="0""""
        definitions.append(
            """<$name id="$id" gradientUnits="userSpaceOnUse" $place gradientTransform="matrix($transform)">
"""
        )
        gradient.colors.forEachIndexed { index, color ->
            definitions.append("""<stop offset="${number(gradient.stops[index], 4)}" stop-color="${SvgColors.toHex(color)}"""")
            if (Color.alpha(color) < 255) {
                definitions.append(""" stop-opacity="${number(Color.alpha(color) / 255f)}"""")
            }
            definitions.append("/>\n")
        }
        definitions.append("</$name>\n")
        return id
    }

    companion object {
        fun write(model: LayerContracts.Model): String =
            SvgWriter(model.width, model.height).write(model.layers)

        fun pathData(contours: List<Contour>): String = contours.joinToString("") { contour ->
            val data = StringBuilder()
            val first = contour.nodes.first()
            data.append("M${number(first.x)} ${number(first.y)}")
            if (contour.nodes.size == 1) {
                data.append("h0")
            }
            for (index in 0 until contour.segments) {
                val from = contour.nodes[index]
                val to = contour.nodes[(index + 1) % contour.nodes.size]
                val straight =
                    from.outX == from.x && from.outY == from.y && to.inX == to.x && to.inY == to.y
                if (!straight) {
                    data.append("C${number(from.outX)} ${number(from.outY)} ")
                    data.append("${number(to.inX)} ${number(to.inY)} ")
                } else if (index < contour.nodes.size - 1) {
                    data.append("L")
                } else {
                    // The line back to the first node is part of closing
                    continue
                }
                data.append("${number(to.x)} ${number(to.y)}")
            }
            if (contour.closed) {
                data.append("Z")
            }
            data.toString()
        }

        private fun number(value: Float, digits: Int = 2): String =
            BigDecimal(value.toDouble()).setScale(digits, RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString()
    }
}

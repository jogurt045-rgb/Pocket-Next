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

import android.graphics.Color
import androidx.core.graphics.ColorUtils
import kotlin.math.roundToInt

/** Reads the colors of SVG files. */
object SvgColors {
    @Suppress("SwallowedException")
    fun parse(text: String): Int? {
        val color = text.trim().lowercase()
        return try {
            when {
                color.startsWith("#") -> parseHex(color.drop(1))
                color == "transparent" -> Color.TRANSPARENT
                color.startsWith("rgb") -> parseFunction(color) { values, alpha ->
                    fun part(value: Float, percent: Boolean) =
                        (if (percent) value * 2.55f else value).roundToInt().coerceIn(0, 255)
                    val percent = "%" in color.substringBefore('/').split(',').take(3).joinToString()
                    Color.argb(
                        alpha, part(values[0], percent), part(values[1], percent),
                        part(values[2], percent)
                    )
                }
                color.startsWith("hsl") -> parseFunction(color) { values, alpha ->
                    val hue = (values[0] % 360 + 360) % 360
                    val hsl = floatArrayOf(hue, values[1] / 100, values[2] / 100)
                    ColorUtils.setAlphaComponent(ColorUtils.HSLToColor(hsl), alpha)
                }
                else -> NAMES[color]?.let { it or (0xFF shl 24) }
            }
        } catch (exception: NumberFormatException) {
            null
        }
    }

    fun toHex(color: Int) = String.format(java.util.Locale.ROOT, "#%06x", color and 0xFFFFFF)

    private fun parseHex(hex: String): Int? {
        val long = if (hex.length <= 4) hex.map { "$it$it" }.joinToString("") else hex
        val value = long.toLong(16)
        return when (long.length) {
            6 -> (value or 0xFF000000).toInt()
            8 -> ((value ushr 8) or ((value and 0xFF) shl 24)).toInt()
            else -> null
        }
    }

    private fun parseFunction(color: String, build: (List<Float>, Int) -> Int): Int? {
        val parts = color.substringAfter('(', "").substringBefore(')')
            .split(',', ' ', '/').filter { it.isNotBlank() }
        if (parts.size < 3) {
            return null
        }
        val values = parts.take(3).map { it.removeSuffix("%").removeSuffix("deg").toFloat() }
        val alpha = parts.getOrNull(3)?.let {
            if (it.endsWith("%")) it.dropLast(1).toFloat() / 100 else it.toFloat()
        } ?: 1f
        return build(values, (alpha * 255).roundToInt().coerceIn(0, 255))
    }

    private val NAMES: Map<String, Int> by lazy {
        TABLE.split(' ', '\n').filter { it.isNotBlank() }
            .associate { it.substringBefore('=') to it.substringAfter('=').toInt(16) }
    }

    /** All color names of the SVG specification. */
    private const val TABLE = """
aliceblue=f0f8ff antiquewhite=faebd7 aqua=00ffff aquamarine=7fffd4 azure=f0ffff beige=f5f5dc
bisque=ffe4c4 black=000000 blanchedalmond=ffebcd blue=0000ff blueviolet=8a2be2 brown=a52a2a
burlywood=deb887 cadetblue=5f9ea0 chartreuse=7fff00 chocolate=d2691e coral=ff7f50
cornflowerblue=6495ed cornsilk=fff8dc crimson=dc143c cyan=00ffff darkblue=00008b darkcyan=008b8b
darkgoldenrod=b8860b darkgray=a9a9a9 darkgreen=006400 darkgrey=a9a9a9 darkkhaki=bdb76b
darkmagenta=8b008b darkolivegreen=556b2f darkorange=ff8c00 darkorchid=9932cc darkred=8b0000
darksalmon=e9967a darkseagreen=8fbc8f darkslateblue=483d8b darkslategray=2f4f4f
darkslategrey=2f4f4f darkturquoise=00ced1 darkviolet=9400d3 deeppink=ff1493 deepskyblue=00bfff
dimgray=696969 dimgrey=696969 dodgerblue=1e90ff firebrick=b22222 floralwhite=fffaf0
forestgreen=228b22 fuchsia=ff00ff gainsboro=dcdcdc ghostwhite=f8f8ff gold=ffd700 goldenrod=daa520
gray=808080 green=008000 greenyellow=adff2f grey=808080 honeydew=f0fff0 hotpink=ff69b4
indianred=cd5c5c indigo=4b0082 ivory=fffff0 khaki=f0e68c lavender=e6e6fa lavenderblush=fff0f5
lawngreen=7cfc00 lemonchiffon=fffacd lightblue=add8e6 lightcoral=f08080 lightcyan=e0ffff
lightgoldenrodyellow=fafad2 lightgray=d3d3d3 lightgreen=90ee90 lightgrey=d3d3d3 lightpink=ffb6c1
lightsalmon=ffa07a lightseagreen=20b2aa lightskyblue=87cefa lightslategray=778899
lightslategrey=778899 lightsteelblue=b0c4de lightyellow=ffffe0 lime=00ff00 limegreen=32cd32
linen=faf0e6 magenta=ff00ff maroon=800000 mediumaquamarine=66cdaa mediumblue=0000cd
mediumorchid=ba55d3 mediumpurple=9370db mediumseagreen=3cb371 mediumslateblue=7b68ee
mediumspringgreen=00fa9a mediumturquoise=48d1cc mediumvioletred=c71585 midnightblue=191970
mintcream=f5fffa mistyrose=ffe4e1 moccasin=ffe4b5 navajowhite=ffdead navy=000080 oldlace=fdf5e6
olive=808000 olivedrab=6b8e23 orange=ffa500 orangered=ff4500 orchid=da70d6 palegoldenrod=eee8aa
palegreen=98fb98 paleturquoise=afeeee palevioletred=db7093 papayawhip=ffefd5 peachpuff=ffdab9
peru=cd853f pink=ffc0cb plum=dda0dd powderblue=b0e0e6 purple=800080 rebeccapurple=663399
red=ff0000 rosybrown=bc8f8f royalblue=4169e1 saddlebrown=8b4513 salmon=fa8072 sandybrown=f4a460
seagreen=2e8b57 seashell=fff5ee sienna=a0522d silver=c0c0c0 skyblue=87ceeb slateblue=6a5acd
slategray=708090 slategrey=708090 snow=fffafa springgreen=00ff7f steelblue=4682b4 tan=d2b48c
teal=008080 thistle=d8bfd8 tomato=ff6347 turquoise=40e0d0 violet=ee82ee wheat=f5deb3 white=ffffff
whitesmoke=f5f5f5 yellow=ffff00 yellowgreen=9acd32"""
}

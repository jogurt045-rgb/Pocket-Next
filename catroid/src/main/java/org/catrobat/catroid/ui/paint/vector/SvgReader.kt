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
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import java.io.IOException
import java.io.InputStream
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.tan

/** An SVG image as shapes that can be edited. */
class SvgImage(
    val width: Float,
    val height: Float,
    val shapes: List<VectorShape>,
    /** Whether all of the file could be read. Text and filters for example can not. */
    val isComplete: Boolean
) {
    /** The shapes in the middle of an area, as large as possible. They get new ids and a group. */
    fun fitInto(areaWidth: Float, areaHeight: Float, firstId: Int, group: Int): List<VectorShape> {
        val scale = min(areaWidth / width, areaHeight / height)
        val matrix = Matrix()
        matrix.setScale(scale, scale)
        matrix.postTranslate((areaWidth - width * scale) / 2, (areaHeight - height * scale) / 2)
        return shapes.mapIndexed { index, shape ->
            shape.transform(matrix)
                .copy(id = firstId + index, group = if (shapes.size > 1) group else 0)
        }
    }
}

class SvgException(message: String, cause: Throwable? = null) : IOException(message, cause)

/** Reads the shapes, colors and gradients of an SVG file. */
class SvgReader private constructor(private val root: Element) {

    private class Element(val name: String, val attributes: Map<String, String>) {
        val children = ArrayList<Element>()
        val text = StringBuilder()
        operator fun get(attribute: String) = attributes[attribute]
    }

    private class Rule(val element: String, val id: String, val classes: List<String>, val style: Map<String, String>) {
        val weight = (if (id.isEmpty()) 0 else 100) + classes.size * 10 + if (element.isEmpty()) 0 else 1

        fun matches(candidate: Element): Boolean {
            val ownClasses = candidate["class"].orEmpty().split(' ', '\n', '\t')
            return (element.isEmpty() || element == "*" || element == candidate.name) &&
                (id.isEmpty() || id == candidate["id"]) && ownClasses.containsAll(classes)
        }
    }

    private val byId = HashMap<String, Element>()
    private val rules = ArrayList<Rule>()
    private val shapes = ArrayList<VectorShape>()
    private var isComplete = true
    private var viewSize = 0f

    private fun read(): SvgImage {
        if (root.name != "svg") {
            throw SvgException("No svg element")
        }
        collect(root)
        rules.sortBy { it.weight }
        val viewBox = root["viewBox"]?.let { NumberReader(it).allNumbers() }
            ?.takeIf { it.size == 4 && it[2] > 0 && it[3] > 0 }
        val boxWidth = viewBox?.get(2)
        val boxHeight = viewBox?.get(3)
        var width = root["width"]?.takeUnless { "%" in it }?.let { length(it, 0f) }
        var height = root["height"]?.takeUnless { "%" in it }?.let { length(it, 0f) }
        if (boxWidth != null && boxHeight != null) {
            width = width ?: height?.let { it * boxWidth / boxHeight } ?: boxWidth
            height = height ?: (width * boxHeight / boxWidth)
        }
        width = width?.takeIf { it > 0 } ?: DEFAULT_WIDTH
        height = height?.takeIf { it > 0 } ?: DEFAULT_HEIGHT
        viewSize = hypot(boxWidth ?: width, boxHeight ?: height) / hypot(1f, 1f)

        val matrix = Matrix()
        if (viewBox != null && boxWidth != null && boxHeight != null) {
            matrix.setTranslate(-viewBox[0], -viewBox[1])
            if (root["preserveAspectRatio"]?.trim()?.startsWith("none") == true) {
                matrix.postScale(width / boxWidth, height / boxHeight)
            } else {
                val scale = min(width / boxWidth, height / boxHeight)
                matrix.postScale(scale, scale)
                matrix.postTranslate((width - boxWidth * scale) / 2, (height - boxHeight * scale) / 2)
            }
        }
        val style = styleOf(root, INITIAL_STYLE)
        root.children.forEach { readElement(it, style, matrix, opacityOf(style), 0) }
        return SvgImage(width, height, shapes, isComplete)
    }

    private fun collect(element: Element) {
        element["id"]?.let { byId.putIfAbsent(it, element) }
        if (element.name == "style") {
            readRules(element.text.toString())
        }
        element.children.forEach { collect(it) }
    }

    private fun readRules(css: String) {
        val clean = css.replace(Regex("/\\*.*?\\*/", RegexOption.DOT_MATCHES_ALL), "")
        for (match in Regex("([^{}]+)\\{([^{}]*)\\}").findAll(clean)) {
            val style = declarations(match.groupValues[2])
            for (selector in match.groupValues[1].split(',')) {
                val simple = Regex("([\\w-]+|\\*)?(#[\\w-]+)?((?:\\.[\\w-]+)*)")
                    .matchEntire(selector.trim())
                if (simple == null) {
                    isComplete = false
                    continue
                }
                val (element, id, classes) = simple.destructured
                rules.add(
                    Rule(element, id.drop(1), classes.split('.').filter { it.isNotEmpty() }, style)
                )
            }
        }
    }

    private fun declarations(css: String): Map<String, String> = css.split(';')
        .filter { ':' in it }
        .associate {
            it.substringBefore(':').trim() to
                it.substringAfter(':').substringBefore("!important").trim()
        }

    /** The style of an element: attributes, then rules, then its style attribute. */
    private fun styleOf(element: Element, parent: Map<String, String>): Map<String, String> {
        val style = HashMap(parent)
        style.keys.removeAll(NOT_INHERITED)
        val own = HashMap<String, String>()
        own.putAll(element.attributes.filterKeys { it in STYLES })
        rules.filter { it.matches(element) }.forEach { own.putAll(it.style) }
        element["style"]?.let { own.putAll(declarations(it)) }
        own.filterValues { it != "inherit" }.forEach { (key, value) -> style[key] = value }
        return style
    }

    private fun Map<String, String>.number(key: String, default: Float): Float =
        this[key]?.let { if (it.endsWith("%")) percent(it) else it.toFloatOrNull() } ?: default

    private fun opacityOf(style: Map<String, String>) = style.number("opacity", 1f).coerceIn(0f, 1f)

    private fun readElement(
        element: Element,
        parentStyle: Map<String, String>,
        parentMatrix: Matrix,
        parentOpacity: Float,
        depth: Int
    ) {
        if (depth > MAX_DEPTH) {
            isComplete = false
            return
        }
        val style = styleOf(element, parentStyle)
        if (style["display"] == "none") {
            return
        }
        val matrix = Matrix(parentMatrix)
        element["transform"]?.let { matrix.preConcat(transform(it)) }
        val opacity = parentOpacity * opacityOf(style)
        if (UNSUPPORTED_STYLES.any { style[it] != null && style[it] != "none" }) {
            isComplete = false
        }

        when (element.name) {
            "g", "a", "svg" -> {
                if (element.name == "svg") {
                    enterView(element, element["width"], element["height"], matrix)
                }
                element.children.forEach { readElement(it, style, matrix, opacity, depth + 1) }
            }
            "switch" -> element.children.firstOrNull { it.name != "foreignObject" }
                ?.let { readElement(it, style, matrix, opacity, depth + 1) }
            "use" -> readUse(element, style, matrix, opacity, depth)
            in SHAPES -> readShape(element, style, matrix, opacity)
            in IGNORED -> Unit
            else -> isComplete = false
        }
    }

    private fun readUse(
        element: Element,
        style: Map<String, String>,
        matrix: Matrix,
        opacity: Float,
        depth: Int
    ) {
        val target = element.reference()?.let { byId[it] }
        if (target == null) {
            isComplete = false
            return
        }
        matrix.preTranslate(length(element["x"]), length(element["y"]))
        if (target.name == "symbol") {
            enterView(target, element["width"], element["height"], matrix)
            val symbolStyle = styleOf(target, style)
            target.children.forEach { readElement(it, symbolStyle, matrix, opacity, depth + 1) }
        } else {
            readElement(target, style, matrix, opacity, depth + 1)
        }
    }

    private fun enterView(element: Element, width: String?, height: String?, matrix: Matrix) {
        matrix.preTranslate(length(element["x"]), length(element["y"]))
        val box = element["viewBox"]?.let { NumberReader(it).allNumbers() }
            ?.takeIf { it.size == 4 && it[2] > 0 && it[3] > 0 } ?: return
        val viewWidth = width?.takeUnless { "%" in it }?.let { length(it) } ?: box[2]
        val viewHeight = height?.takeUnless { "%" in it }?.let { length(it) } ?: box[3]
        val scale = min(viewWidth / box[2], viewHeight / box[3])
        matrix.preTranslate(
            (viewWidth - box[2] * scale) / 2, (viewHeight - box[3] * scale) / 2
        )
        matrix.preScale(scale, scale)
        matrix.preTranslate(-box[0], -box[1])
    }

    private fun Element.reference(): String? =
        (this["href"] ?: this["xlink:href"])?.trim()?.takeIf { it.startsWith("#") }?.drop(1)

    private fun readShape(
        element: Element,
        style: Map<String, String>,
        matrix: Matrix,
        opacity: Float
    ) {
        if (style["visibility"] == "hidden" || style["visibility"] == "collapse") {
            return
        }
        val contours = contoursOf(element)
        if (contours.isEmpty()) {
            return
        }
        if (shapes.size >= MAX_SHAPES) {
            isComplete = false
            return
        }
        val outline = VectorShape(0, contours, ShapeStyle()).bounds
        val fill = paint(style, "fill", outline, opacity)
        val stroke = paint(style, "stroke", outline, opacity)
        val strokeWidth = style["stroke-width"]?.let { length(it) } ?: 1f
        if (style["stroke-dasharray"] != null && style["stroke-dasharray"] != "none" &&
            (stroke.color != 0 || stroke.gradient != null)
        ) {
            isComplete = false
        }
        val shapeStyle = ShapeStyle(
            fill = if (element.name == "line") Color.TRANSPARENT else fill.color,
            stroke = stroke.color,
            strokeWidth = strokeWidth.coerceAtLeast(0f),
            cap = when (style["stroke-linecap"]) {
                "round" -> Paint.Cap.ROUND
                "square" -> Paint.Cap.SQUARE
                else -> Paint.Cap.BUTT
            },
            join = when (style["stroke-linejoin"]) {
                "round" -> Paint.Join.ROUND
                "bevel" -> Paint.Join.BEVEL
                else -> Paint.Join.MITER
            },
            evenOdd = style["fill-rule"] == "evenodd",
            fillGradient = if (element.name == "line") null else fill.gradient,
            strokeGradient = stroke.gradient
        )
        if (shapeStyle.hasFill || shapeStyle.hasStroke) {
            shapes.add(VectorShape(shapes.size + 1, contours, shapeStyle).transform(matrix))
        }
    }

    private fun contoursOf(element: Element): List<Contour> {
        val builder = ContourBuilder()
        when (element.name) {
            "path" -> return SvgPath.parse(element["d"].orEmpty())
            "rect" -> builder.addRect(element)
            "circle" -> length(element["r"]).let {
                builder.addOval(length(element["cx"]), length(element["cy"]), it, it)
            }
            "ellipse" -> builder.addOval(
                length(element["cx"]), length(element["cy"]), length(element["rx"]),
                length(element["ry"])
            )
            "line" -> {
                builder.moveTo(length(element["x1"]), length(element["y1"]))
                builder.lineTo(length(element["x2"]), length(element["y2"]))
            }
            "polyline", "polygon" -> {
                val points = NumberReader(element["points"].orEmpty()).allNumbers().chunked(2)
                    .filter { it.size == 2 }
                points.forEachIndexed { index, (x, y) ->
                    if (index == 0) builder.moveTo(x, y) else builder.lineTo(x, y)
                }
                if (element.name == "polygon" && points.isNotEmpty()) builder.close()
            }
        }
        return builder.build()
    }

    private fun ContourBuilder.addOval(x: Float, y: Float, radiusX: Float, radiusY: Float) {
        if (radiusX <= 0 || radiusY <= 0) {
            return
        }
        moveTo(x + radiusX, y)
        arcTo(radiusX, radiusY, 0f, false, true, x, y + radiusY)
        arcTo(radiusX, radiusY, 0f, false, true, x - radiusX, y)
        arcTo(radiusX, radiusY, 0f, false, true, x, y - radiusY)
        arcTo(radiusX, radiusY, 0f, false, true, x + radiusX, y)
        close()
    }

    private fun ContourBuilder.addRect(element: Element) {
        val left = length(element["x"])
        val top = length(element["y"])
        val width = length(element["width"])
        val height = length(element["height"])
        if (width <= 0 || height <= 0) {
            return
        }
        val rx = element["rx"]?.takeUnless { it == "auto" }?.let { length(it) }
        val ry = element["ry"]?.takeUnless { it == "auto" }?.let { length(it) }
        val radiusX = (rx ?: ry ?: 0f).coerceIn(0f, width / 2)
        val radiusY = (ry ?: rx ?: 0f).coerceIn(0f, height / 2)
        val right = left + width
        val bottom = top + height
        moveTo(left + radiusX, top)
        lineTo(right - radiusX, top)
        arcTo(radiusX, radiusY, 0f, false, true, right, top + radiusY)
        lineTo(right, bottom - radiusY)
        arcTo(radiusX, radiusY, 0f, false, true, right - radiusX, bottom)
        lineTo(left + radiusX, bottom)
        arcTo(radiusX, radiusY, 0f, false, true, left, bottom - radiusY)
        lineTo(left, top + radiusY)
        arcTo(radiusX, radiusY, 0f, false, true, left + radiusX, top)
        close()
    }

    private class SvgPaint(val color: Int, val gradient: Gradient? = null)

    private fun paint(
        style: Map<String, String>,
        key: String,
        bounds: RectF,
        opacity: Float
    ): SvgPaint {
        val alpha = opacity * style.number("$key-opacity", 1f).coerceIn(0f, 1f)
        var value = style[key] ?: "none"
        if (value.startsWith("url(")) {
            val id = value.substringAfter('(').substringBefore(')').trim('"', '\'', ' ').drop(1)
            val server = byId[id]
            if (server != null && server.name in GRADIENTS) {
                return gradient(server, bounds, alpha, style)
            }
            isComplete = false
            value = value.substringAfter(')').trim().ifEmpty { "none" }
        }
        val color = color(value, style) ?: return SvgPaint(Color.TRANSPARENT)
        return SvgPaint(color.withAlpha(alpha))
    }

    private fun color(value: String, style: Map<String, String>): Int? = when (value) {
        "none" -> null
        "currentColor", "currentcolor" -> style["color"]?.let { SvgColors.parse(it) } ?: Color.BLACK
        else -> SvgColors.parse(value) ?: run {
            isComplete = false
            Color.BLACK
        }
    }

    private fun Int.withAlpha(alpha: Float) =
        (this and 0xFFFFFF) or ((Color.alpha(this) * alpha).roundToInt() shl 24)

    private fun gradient(
        element: Element,
        bounds: RectF,
        alpha: Float,
        style: Map<String, String>
    ): SvgPaint {
        // A gradient takes everything that it does not have itself from the one it refers to
        val chain = generateSequence(element) { it.reference()?.let { id -> byId[id] } }
            .take(MAX_DEPTH).toList()
        fun attribute(name: String) = chain.firstNotNullOfOrNull { it[name] }
        val stops = chain.map { link -> link.children.filter { it.name == "stop" } }
            .firstOrNull { it.isNotEmpty() }.orEmpty()
        val offsets = FloatArray(stops.size)
        val colors = IntArray(stops.size) { index ->
            val stopStyle = styleOf(stops[index], style)
            val offset = stops[index]["offset"].orEmpty().trim()
            val number = if (offset.endsWith("%")) percent(offset) else offset.toFloatOrNull()
            offsets[index] = (number ?: 0f).coerceIn(0f, 1f)
                .coerceAtLeast(if (index == 0) 0f else offsets[index - 1])
            (color(stopStyle["stop-color"] ?: "black", stopStyle) ?: Color.TRANSPARENT)
                .withAlpha(alpha * stopStyle.number("stop-opacity", 1f).coerceIn(0f, 1f))
        }
        if (colors.size < 2) {
            return SvgPaint(colors.firstOrNull() ?: Color.TRANSPARENT)
        }
        if (attribute("spreadMethod")?.let { it != "pad" } == true) {
            isComplete = false
        }

        val userSpace = attribute("gradientUnits") == "userSpaceOnUse"
        fun value(name: String, default: String): Float {
            val text = attribute(name) ?: default
            return if (userSpace) length(text)
            else if (text.endsWith("%")) percent(text) ?: 0f
            else text.toFloatOrNull() ?: 0f
        }
        val matrix = Matrix()
        val radial = element.name == "radialGradient"
        if (radial) {
            val radius = value("r", "50%")
            matrix.setScale(radius, radius)
            matrix.postTranslate(value("cx", "50%"), value("cy", "50%"))
        } else {
            val x = value("x1", "0%")
            val y = value("y1", "0%")
            val dx = value("x2", "100%") - x
            val dy = value("y2", "0%") - y
            matrix.setValues(floatArrayOf(dx, -dy, x, dy, dx, y, 0f, 0f, 1f))
        }
        attribute("gradientTransform")?.let { matrix.postConcat(transform(it)) }
        if (!userSpace) {
            matrix.postScale(bounds.width(), bounds.height())
            matrix.postTranslate(bounds.left, bounds.top)
        }
        if (!matrix.invert(Matrix())) {
            // Without a size there is only the last color
            return SvgPaint(colors.last())
        }
        val values = FloatArray(Gradient.MATRIX_VALUES).also { matrix.getValues(it) }
        return SvgPaint(Color.BLACK, Gradient(radial, colors, offsets, values))
    }

    private fun percent(text: String): Float? = text.trim().dropLast(1).toFloatOrNull()?.div(100)

    private fun length(text: String?, default: Float = 0f): Float {
        val clean = text?.trim() ?: return default
        if (clean.endsWith("%")) {
            return (percent(clean) ?: return default) * viewSize
        }
        val unit = clean.takeLastWhile { it.isLetter() }
        val number = clean.dropLast(unit.length).trim().toFloatOrNull() ?: return default
        return number * (UNITS[unit.lowercase()] ?: 1f)
    }

    private fun transform(text: String): Matrix {
        val matrix = Matrix()
        for (match in Regex("(\\w+)\\s*\\(([^)]*)\\)").findAll(text)) {
            val values = NumberReader(match.groupValues[2]).allNumbers()
            fun value(index: Int, default: Float = 0f) = values.getOrElse(index) { default }
            val part = Matrix()
            when (match.groupValues[1]) {
                "matrix" -> if (values.size == 6) {
                    part.setValues(
                        floatArrayOf(
                            values[0], values[2], values[4], values[1], values[3], values[5],
                            0f, 0f, 1f
                        )
                    )
                }
                "translate" -> part.setTranslate(value(0), value(1))
                "scale" -> part.setScale(value(0, 1f), value(1, value(0, 1f)))
                "rotate" -> part.setRotate(value(0), value(1), value(2))
                "skewX" -> part.setSkew(tan(value(0) * PI / 180).toFloat(), 0f)
                "skewY" -> part.setSkew(0f, tan(value(0) * PI / 180).toFloat())
            }
            matrix.preConcat(part)
        }
        return matrix
    }

    companion object {
        private const val MAX_BYTES = 8 shl 20
        private const val MAX_SHAPES = 5000
        private const val MAX_DEPTH = 32
        private const val DEFAULT_WIDTH = 300f
        private const val DEFAULT_HEIGHT = 150f
        private val INITIAL_STYLE = mapOf("fill" to "black")
        private val NOT_INHERITED =
            setOf("opacity", "stop-color", "stop-opacity", "clip-path", "mask", "filter")
        private val UNSUPPORTED_STYLES = listOf("clip-path", "mask", "filter")
        private val STYLES = setOf(
            "fill", "fill-opacity", "fill-rule", "stroke", "stroke-opacity", "stroke-width",
            "stroke-linecap", "stroke-linejoin", "stroke-dasharray", "opacity", "color", "display",
            "visibility", "stop-color", "stop-opacity", "clip-path", "mask", "filter"
        )
        private val SHAPES =
            setOf("path", "rect", "circle", "ellipse", "line", "polyline", "polygon")
        private val GRADIENTS = setOf("linearGradient", "radialGradient")
        private val IGNORED = GRADIENTS + setOf(
            "defs", "symbol", "style", "title", "desc", "metadata", "script", "clipPath", "mask",
            "filter", "pattern", "marker", "namedview", "sodipodi:namedview"
        )
        private val UNITS = mapOf(
            "pt" to 4 / 3f, "pc" to 16f, "in" to 96f, "cm" to 96 / 2.54f, "mm" to 96 / 25.4f,
            "em" to 16f, "rem" to 16f, "ex" to 8f
        )

        @Throws(IOException::class)
        fun read(stream: InputStream): SvgImage {
            val bytes = stream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val size = input.read(buffer)
                    if (size < 0) break
                    output.write(buffer, 0, size)
                    if (output.size() > MAX_BYTES) throw SvgException("Too large")
                }
                output.toByteArray()
            }
            try {
                return SvgReader(parse(bytes)).read()
            } catch (exception: XmlPullParserException) {
                throw SvgException("No valid XML", exception)
            } catch (exception: NumberFormatException) {
                throw SvgException("Wrong number", exception)
            }
        }

        private fun parse(bytes: ByteArray): Element {
            val parser = Xml.newPullParser()
            // Editors like Illustrator write entities, unknown ones are not important for shapes
            parser.setFeature(Xml.FEATURE_RELAXED, true)
            parser.setInput(bytes.inputStream(), null)
            val open = ArrayDeque<Element>()
            var root: Element? = null
            while (true) {
                when (parser.next()) {
                    XmlPullParser.START_TAG -> {
                        val attributes = (0 until parser.attributeCount)
                            .associate { parser.getAttributeName(it) to parser.getAttributeValue(it) }
                        val element = Element(parser.name.removePrefix("svg:"), attributes)
                        open.lastOrNull()?.children?.add(element)
                        root = root ?: element
                        open.addLast(element)
                        if (open.size > MAX_DEPTH * 8) throw SvgException("Too deep")
                    }
                    XmlPullParser.TEXT -> open.lastOrNull()?.text?.append(parser.text)
                    XmlPullParser.END_TAG -> open.removeLast()
                    XmlPullParser.END_DOCUMENT -> return root ?: throw SvgException("Empty")
                }
            }
        }
    }
}

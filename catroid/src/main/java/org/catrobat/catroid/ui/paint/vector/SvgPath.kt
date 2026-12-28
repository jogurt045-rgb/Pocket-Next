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

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Collects the nodes of a shape. */
class ContourBuilder {
    private val contours = ArrayList<Contour>()
    private var nodes = ArrayList<Node>()

    var x = 0f
        private set
    var y = 0f
        private set
    private var startX = 0f
    private var startY = 0f

    fun moveTo(toX: Float, toY: Float) {
        end(false)
        startX = toX
        startY = toY
        x = toX
        y = toY
    }

    fun lineTo(toX: Float, toY: Float) {
        begin()
        nodes.add(Node(toX, toY))
        x = toX
        y = toY
    }

    fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, toX: Float, toY: Float) {
        begin()
        nodes[nodes.lastIndex] = nodes.last().copy(outX = x1, outY = y1)
        nodes.add(Node(toX, toY, x2, y2))
        x = toX
        y = toY
    }

    fun quadTo(x1: Float, y1: Float, toX: Float, toY: Float) = cubicTo(
        x + (x1 - x) * 2 / 3, y + (y1 - y) * 2 / 3,
        toX + (x1 - toX) * 2 / 3, toY + (y1 - toY) * 2 / 3, toX, toY
    )

    fun close() {
        begin()
        end(true)
        x = startX
        y = startY
    }

    /** Part of an ellipse as in the path data of SVG. */
    @Suppress("LongParameterList")
    fun arcTo(
        radiusX: Float,
        radiusY: Float,
        rotation: Float,
        large: Boolean,
        sweep: Boolean,
        toX: Float,
        toY: Float
    ) {
        if (x == toX && y == toY) {
            return
        }
        if (radiusX == 0f || radiusY == 0f) {
            lineTo(toX, toY)
            return
        }
        // Formulas of the SVG specification, appendix B.2.4
        val phi = rotation * PI / 180
        val cosPhi = cos(phi)
        val sinPhi = sin(phi)
        val halfX = (x - toX) / 2.0
        val halfY = (y - toY) / 2.0
        val x1 = cosPhi * halfX + sinPhi * halfY
        val y1 = -sinPhi * halfX + cosPhi * halfY
        var rx = abs(radiusX).toDouble()
        var ry = abs(radiusY).toDouble()
        val tooSmall = x1 * x1 / (rx * rx) + y1 * y1 / (ry * ry)
        if (tooSmall > 1) {
            rx *= sqrt(tooSmall)
            ry *= sqrt(tooSmall)
        }
        val divisor = rx * rx * y1 * y1 + ry * ry * x1 * x1
        val factor = sqrt(((rx * rx * ry * ry - divisor) / divisor).coerceAtLeast(0.0)) *
            if (large == sweep) -1 else 1
        val centerX1 = factor * rx * y1 / ry
        val centerY1 = -factor * ry * x1 / rx
        val centerX = cosPhi * centerX1 - sinPhi * centerY1 + (x + toX) / 2
        val centerY = sinPhi * centerX1 + cosPhi * centerY1 + (y + toY) / 2
        val start = angle((x1 - centerX1) / rx, (y1 - centerY1) / ry)
        var turn = angle((-x1 - centerX1) / rx, (-y1 - centerY1) / ry) - start
        if (sweep && turn < 0) turn += 2 * PI
        if (!sweep && turn > 0) turn -= 2 * PI

        val parts = ceil(abs(turn) / (PI / 2) - ROUNDING).toInt().coerceAtLeast(1)
        val step = turn / parts
        val handle = 4.0 / 3 * tan(step / 4)
        fun place(angle: Double, along: Double): Pair<Float, Float> {
            val px = rx * (cos(angle) - along * sin(angle))
            val py = ry * (sin(angle) + along * cos(angle))
            return Pair(
                (centerX + cosPhi * px - sinPhi * py).toFloat(),
                (centerY + sinPhi * px + cosPhi * py).toFloat()
            )
        }
        for (part in 0 until parts) {
            val from = start + part * step
            val to = from + step
            val (outX, outY) = place(from, handle)
            val (inX, inY) = place(to, -handle)
            val (endX, endY) = if (part == parts - 1) Pair(toX, toY) else place(to, 0.0)
            cubicTo(outX, outY, inX, inY, endX, endY)
        }
    }

    fun build(): List<Contour> {
        end(false)
        return contours
    }

    private fun begin() {
        if (nodes.isEmpty()) {
            nodes.add(Node(x, y))
        }
    }

    private fun end(closed: Boolean) {
        if (nodes.isEmpty()) {
            return
        }
        val first = nodes.first()
        val last = nodes.last()
        if (closed && nodes.size > 1 && abs(first.x - last.x) < SAME && abs(first.y - last.y) < SAME) {
            // The last line goes back to the first node
            nodes[0] = first.copy(inX = last.inX, inY = last.inY).let {
                if (last.inX == last.x && last.inY == last.y) it.copy(inX = it.x, inY = it.y)
                else it
            }
            nodes.removeAt(nodes.lastIndex)
        }
        contours.add(Contour(nodes, closed))
        nodes = ArrayList()
    }

    private fun angle(x: Double, y: Double): Double {
        val angle = acos((x / sqrt(x * x + y * y)).coerceIn(-1.0, 1.0))
        return if (y < 0) -angle else angle
    }

    private companion object {
        const val SAME = 0.001f
        const val ROUNDING = 1e-6
    }
}

/** Reads the numbers of SVG attributes. */
class NumberReader(private val text: String) {
    private var position = 0

    private fun skipSeparators() {
        while (position < text.length && (text[position].isWhitespace() || text[position] == ',')) {
            position++
        }
    }

    fun nextCommand(): Char? {
        skipSeparators()
        val command = text.getOrNull(position) ?: return null
        if (command in PATH_COMMANDS) {
            position++
            return command
        }
        return null
    }

    fun hasNumber(): Boolean {
        skipSeparators()
        val next = text.getOrNull(position) ?: return false
        return next.isDigit() || next in "+-."
    }

    fun nextNumber(): Float {
        skipSeparators()
        val start = position
        if (text.getOrNull(position)?.let { it in "+-" } == true) position++
        var point = false
        while (position < text.length &&
            (text[position].isDigit() || text[position] == '.' && !point)
        ) {
            if (text[position] == '.') point = true
            position++
        }
        if (text.getOrNull(position)?.let { it in "eE" } == true) {
            var end = position + 1
            if (text.getOrNull(end)?.let { it in "+-" } == true) end++
            // The unit em also starts with an e
            if (text.getOrNull(end)?.isDigit() == true) {
                while (end < text.length && text[end].isDigit()) end++
                position = end
            }
        }
        return text.substring(start, position).toFloatOrNull()
            ?: throw NumberFormatException("No number at $start of $text")
    }

    /** The flags of an arc need no space between them. */
    fun nextFlag(): Boolean {
        skipSeparators()
        val flag = text.getOrNull(position)
        if (flag != '0' && flag != '1') {
            throw NumberFormatException("No flag at $position of $text")
        }
        position++
        return flag == '1'
    }

    fun allNumbers(): List<Float> {
        val numbers = ArrayList<Float>()
        while (hasNumber()) numbers.add(nextNumber())
        return numbers
    }

    private companion object {
        const val PATH_COMMANDS = "MmLlHhVvCcSsQqTtAaZz"
    }
}

object SvgPath {
    /** Reads path data. What comes before a mistake is still used, as the specification says. */
    @Suppress("SwallowedException")
    fun parse(data: String): List<Contour> {
        val builder = ContourBuilder()
        try {
            Reader(data, builder).read()
        } catch (exception: NumberFormatException) {
            return builder.build()
        }
        return builder.build()
    }

    private class Reader(data: String, private val path: ContourBuilder) {
        private val numbers = NumberReader(data)
        private var controlX = 0f
        private var controlY = 0f
        private var lastCurve = ' '

        fun read() {
            var command = numbers.nextCommand() ?: return
            while (true) {
                readSegment(command)
                val next = numbers.nextCommand()
                command = when {
                    next != null -> next
                    !numbers.hasNumber() || command in "Zz" -> return
                    command == 'M' -> 'L'
                    command == 'm' -> 'l'
                    else -> command
                }
            }
        }

        private fun number(offset: Float) = numbers.nextNumber() + offset

        private fun readSegment(command: Char) {
            val offsetX = if (command.isLowerCase()) path.x else 0f
            val offsetY = if (command.isLowerCase()) path.y else 0f
            val type = command.uppercaseChar()
            when (type) {
                'M' -> path.moveTo(number(offsetX), number(offsetY))
                'L' -> path.lineTo(number(offsetX), number(offsetY))
                'H' -> path.lineTo(number(offsetX), path.y)
                'V' -> path.lineTo(path.x, number(offsetY))
                'C' -> cubic(number(offsetX), number(offsetY), offsetX, offsetY)
                'S' -> {
                    val smooth = lastCurve == 'C'
                    val x = if (smooth) 2 * path.x - controlX else path.x
                    val y = if (smooth) 2 * path.y - controlY else path.y
                    cubic(x, y, offsetX, offsetY)
                }
                'Q' -> quad(number(offsetX), number(offsetY), offsetX, offsetY)
                'T' -> {
                    val smooth = lastCurve == 'Q'
                    val x = if (smooth) 2 * path.x - controlX else path.x
                    val y = if (smooth) 2 * path.y - controlY else path.y
                    quad(x, y, offsetX, offsetY)
                }
                'A' -> path.arcTo(
                    numbers.nextNumber(), numbers.nextNumber(), numbers.nextNumber(),
                    numbers.nextFlag(), numbers.nextFlag(), number(offsetX), number(offsetY)
                )
                'Z' -> path.close()
            }
            lastCurve = when (type) {
                'C', 'S' -> 'C'
                'Q', 'T' -> 'Q'
                else -> ' '
            }
        }

        private fun cubic(x1: Float, y1: Float, offsetX: Float, offsetY: Float) {
            controlX = number(offsetX)
            controlY = number(offsetY)
            path.cubicTo(x1, y1, controlX, controlY, number(offsetX), number(offsetY))
        }

        private fun quad(x1: Float, y1: Float, offsetX: Float, offsetY: Float) {
            controlX = x1
            controlY = y1
            path.quadTo(x1, y1, number(offsetX), number(offsetY))
        }
    }
}

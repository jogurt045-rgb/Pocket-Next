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
package org.catrobat.catroid.three.model

import com.badlogic.gdx.utils.Base64Coder
import java.nio.BufferUnderflowException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.DataFormatException
import java.util.zip.Inflater

/** An element of an FBX file: a name, values and elements in it. */
internal class FbxNode(val name: String, val values: List<Any>, val children: List<FbxNode>) {
    fun child(name: String) = children.firstOrNull { it.name == name }

    fun children(name: String) = children.filter { it.name == name }

    fun text(index: Int = 0): String? = when (val value = values.getOrNull(index)) {
        is String -> value
        is ByteArray -> String(value, Charsets.UTF_8)
        else -> null
    }

    fun number(index: Int = 0): Double? = (values.getOrNull(index) as? Number)?.toDouble()

    fun id(index: Int = 0): Long? = (values.getOrNull(index) as? Number)?.toLong()

    /** The list of numbers of this element, which the two kinds of files store in different ways. */
    fun numbers(): DoubleArray = when (val first = values.firstOrNull()) {
        is DoubleArray -> first
        is LongArray -> DoubleArray(first.size) { first[it].toDouble() }
        else -> numbersInside() ?: values.filterIsInstance<Number>().map { it.toDouble() }.toDoubleArray()
    }

    fun longs(): LongArray = when (val first = values.firstOrNull()) {
        is LongArray -> first
        is DoubleArray -> LongArray(first.size) { first[it].toLong() }
        else -> child(TEXT_ARRAY)?.longs() ?: values.filterIsInstance<Number>().map { it.toLong() }.toLongArray()
    }

    private fun numbersInside() = child(TEXT_ARRAY)?.numbers()

    private companion object {
        const val TEXT_ARRAY = "a"
    }
}

/** Reads the elements of an FBX file, which is either binary or a text. */
internal object FbxDocument {
    private val MAGIC = "Kaydara FBX Binary  ".toByteArray()

    fun read(bytes: ByteArray, name: String): FbxNode {
        try {
            val isBinary = bytes.size > MAGIC.size && MAGIC.indices.all { bytes[it] == MAGIC[it] }
            val root = if (isBinary) BinaryReader(bytes).read() else TextReader(String(bytes, Charsets.UTF_8)).read()
            if (root.child("Objects") == null) {
                throw ModelException(ModelException.Problem.UNREADABLE, name)
            }
            return root
        } catch (exception: BufferUnderflowException) {
            throw ModelException(ModelException.Problem.UNREADABLE, name, exception)
        } catch (exception: DataFormatException) {
            throw ModelException(ModelException.Problem.UNREADABLE, name, exception)
        } catch (exception: IllegalArgumentException) {
            throw ModelException(ModelException.Problem.UNREADABLE, name, exception)
        } catch (exception: IndexOutOfBoundsException) {
            throw ModelException(ModelException.Problem.UNREADABLE, name, exception)
        }
    }

    private class BinaryReader(bytes: ByteArray) {
        private val data = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        private var hasLongOffsets = false

        fun read(): FbxNode {
            data.position(VERSION_OFFSET)
            val version = data.int
            hasLongOffsets = version >= FIRST_VERSION_WITH_LONG_OFFSETS
            val nodes = ArrayList<FbxNode>()
            while (data.remaining() > 0) {
                nodes.add(readNode() ?: break)
            }
            return FbxNode("", listOf(version), nodes)
        }

        private fun offset(): Int = if (hasLongOffsets) Math.toIntExact(data.long) else data.int

        private fun readNode(): FbxNode? {
            val end = offset()
            val count = offset()
            offset()
            val name = String(ByteArray(data.get().toInt() and 0xFF).also { data.get(it) }, Charsets.UTF_8)
            if (end == 0) {
                return null
            }
            val values = List(count) { readValue() }
            val children = ArrayList<FbxNode>()
            while (data.position() < end) {
                children.add(readNode() ?: break)
            }
            data.position(end)
            return FbxNode(name, values, children)
        }

        private fun readValue(): Any = when (val type = data.get().toInt().toChar()) {
            'Y' -> data.short
            'C', 'B' -> data.get()
            'I' -> data.int
            'F' -> data.float
            'D' -> data.double
            'L' -> data.long
            'S' -> String(readBytes(), Charsets.UTF_8)
            'R' -> readBytes()
            'f' -> readArray(4) { buffer, size -> DoubleArray(size) { buffer.float.toDouble() } }
            'd' -> readArray(8) { buffer, size -> DoubleArray(size) { buffer.double } }
            'i' -> readArray(4) { buffer, size -> LongArray(size) { buffer.int.toLong() } }
            'l' -> readArray(8) { buffer, size -> LongArray(size) { buffer.long } }
            'b', 'c' -> readArray(1) { buffer, size -> LongArray(size) { buffer.get().toLong() } }
            else -> throw IllegalArgumentException("Unknown type $type")
        }

        private fun readBytes(): ByteArray {
            val size = data.int
            require(size in 0..data.remaining())
            return ByteArray(size).also { data.get(it) }
        }

        private fun readArray(itemSize: Int, convert: (ByteBuffer, Int) -> Any): Any {
            val count = data.int
            val isPacked = data.int == 1
            val stored = readBytes()
            require(count >= 0)
            var content = stored
            if (isPacked) {
                // A damaged file must not ask for more memory than its content can fill.
                require(count.toLong() * itemSize <= stored.size.toLong() * MAX_PACKING + 64)
                content = ByteArray(count * itemSize)
                val inflater = Inflater()
                inflater.setInput(stored)
                var size = 0
                while (size < content.size && !inflater.finished()) {
                    val read = inflater.inflate(content, size, content.size - size)
                    require(read > 0)
                    size += read
                }
                inflater.end()
            }
            return convert(ByteBuffer.wrap(content).order(ByteOrder.LITTLE_ENDIAN), count)
        }

        private companion object {
            const val VERSION_OFFSET = 23
            const val FIRST_VERSION_WITH_LONG_OFFSETS = 7500
            const val MAX_PACKING = 1100L
        }
    }

    private class TextReader(private val text: String) {
        private var position = 0

        fun read() = FbxNode("", emptyList(), readNodes())

        private fun readNodes(): List<FbxNode> {
            val nodes = ArrayList<FbxNode>()
            while (true) {
                skipSpace(true)
                if (position >= text.length || text[position] == '}') {
                    position++
                    return nodes
                }
                nodes.add(readNode())
            }
        }

        private fun readNode(): FbxNode {
            val colon = text.indexOf(':', position)
            require(colon >= 0)
            val name = text.substring(position, colon).trim()
            position = colon + 1
            val values = ArrayList<Any>()
            if (name == "a") {
                return FbxNode(name, listOf(readNumbers()), emptyList())
            }
            while (true) {
                skipSpace(false)
                when {
                    position >= text.length || text[position] == '}' -> return FbxNode(name, values, emptyList())
                    text[position] == '\n' || text[position] == '\r' -> {
                        if (!continuesAfterLine()) {
                            return FbxNode(name, values, emptyList())
                        }
                    }
                    text[position] == ',' -> position++
                    text[position] == '{' -> {
                        position++
                        return FbxNode(name, values, readNodes())
                    }
                    text[position] == '"' -> {
                        val end = text.indexOf('"', position + 1)
                        require(end >= 0)
                        values.add(text.substring(position + 1, end).replace("&quot;", "\""))
                        position = end + 1
                    }
                    else -> values.add(readWord())
                }
            }
        }

        /** A long text goes on in the next line after a comma. */
        private fun continuesAfterLine(): Boolean {
            val start = position
            skipSpace(true)
            if (position < text.length && text[position] == ',') {
                return true
            }
            val before = text.substring(maxOf(0, start - 2), start).trim()
            if (before.endsWith(",")) {
                return true
            }
            position = start
            return false
        }

        private fun readWord(): Any {
            val start = position
            while (position < text.length && text[position] !in WORD_ENDS) {
                position++
            }
            val word = text.substring(start, position)
            require(word.isNotEmpty())
            return word.toLongOrNull() ?: word.toDoubleOrNull() ?: word
        }

        private fun readNumbers(): Any {
            val end = text.indexOf('}', position)
            require(end >= 0)
            val numbers = text.substring(position, end).split(',').map { it.trim() }.filter { it.isNotEmpty() }
            position = end
            val longs = LongArray(numbers.size)
            for (index in numbers.indices) {
                longs[index] = numbers[index].toLongOrNull()
                    ?: return DoubleArray(numbers.size) { numbers[it].toDoubleOrNull() ?: 0.0 }
            }
            return longs
        }

        private fun skipSpace(overLines: Boolean) {
            while (position < text.length) {
                val character = text[position]
                if (character == ';') {
                    position = text.indexOf('\n', position).let { if (it < 0) text.length else it }
                } else if (character == ' ' || character == '\t' || overLines && character.isWhitespace()) {
                    position++
                } else {
                    return
                }
            }
        }

        private companion object {
            const val WORD_ENDS = " \t\r\n,{}"
        }
    }

    /** The content of a file that is stored in an FBX file. */
    fun embedded(content: FbxNode?): ByteArray? {
        val values = content?.values.orEmpty()
        (values.firstOrNull() as? ByteArray)?.let { return it.takeIf(ByteArray::isNotEmpty) }
        val text = values.filterIsInstance<String>().joinToString("")
        return try {
            if (text.isEmpty()) null else Base64Coder.decode(text)
        } catch (exception: IllegalArgumentException) {
            null
        }
    }
}

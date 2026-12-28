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
package org.catrobat.catroid.game

import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * The compiled AndroidManifest.xml of an APK, which can be changed without the tools of the Android
 * SDK. New texts are added behind the old ones, so that nothing else in the file has to move.
 */
class BinaryManifest(bytes: ByteArray) {
    class Attribute(val nameIndex: Int, val name: String, val resourceId: Int, private val data: ByteBuffer, private val offset: Int) {
        var rawValue: Int
            get() = data.getInt(offset + RAW_VALUE)
            set(value) {
                data.putInt(offset + RAW_VALUE, value)
            }
        val type get() = data.get(offset + VALUE_TYPE).toInt() and 0xFF
        val value get() = data.getInt(offset + VALUE_DATA)

        fun set(type: Int, value: Int, raw: Int = NO_STRING) {
            rawValue = raw
            data.put(offset + VALUE_TYPE, type.toByte())
            data.putInt(offset + VALUE_DATA, value)
        }
    }

    inner class Element(val name: String, val attributes: List<Attribute>, internal val chunkIndex: Int) {
        /** The attribute of Android with this resource id. */
        fun android(resourceId: Int) = attributes.firstOrNull { it.resourceId == resourceId }

        fun text(attribute: Attribute?): String? = when {
            attribute == null -> null
            attribute.type == TYPE_STRING -> strings[attribute.value]
            else -> strings.getOrNull(attribute.rawValue)
        }

        fun setText(attribute: Attribute, text: String) {
            val index = strings.indexOf(text).takeIf { it >= 0 } ?: strings.size.also { strings.add(text) }
            attribute.set(TYPE_STRING, index, index)
        }
    }

    private val chunks = ArrayList<ByteBuffer>()
    private val strings = ArrayList<String>()
    val elements: List<Element>

    init {
        val file = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if (file.short.toInt() != XML_FILE) {
            throw IOException("Not a compiled XML file")
        }
        var position = file.getShort(2).toInt()
        while (position < bytes.size) {
            val size = file.getInt(position + CHUNK_SIZE)
            chunks.add(ByteBuffer.wrap(bytes.copyOfRange(position, position + size)).order(ByteOrder.LITTLE_ENDIAN))
            position += size
        }
        readStrings(chunks.first { it.chunkType == STRING_POOL })
        val resources = chunks.firstOrNull { it.chunkType == RESOURCE_MAP }
        val resourceIds = resources?.let { map -> IntArray((map.capacity() - 8) / 4) { map.getInt(8 + 4 * it) } } ?: IntArray(0)
        elements = chunks.withIndex().filter { it.value.chunkType == START_ELEMENT }.map { readElement(it.index, it.value, resourceIds) }
    }

    private val ByteBuffer.chunkType get() = getShort(0).toInt()

    private fun readStrings(pool: ByteBuffer) {
        val isUtf8 = pool.getInt(16) and FLAG_UTF8 != 0
        val start = pool.getInt(20)
        if (pool.getInt(12) != 0) {
            throw IOException("Styled texts are not supported")
        }
        repeat(pool.getInt(8)) { index ->
            var position = start + pool.getInt(STRING_POOL_HEADER + 4 * index)
            if (isUtf8) {
                position += if (pool.get(position) < 0) 2 else 1
                var length = pool.get(position++).toInt()
                if (length < 0) {
                    length = (length and 0x7F shl 8) or (pool.get(position++).toInt() and 0xFF)
                }
                strings.add(String(pool.array(), position, length, Charsets.UTF_8))
            } else {
                var length = pool.getShort(position).toInt()
                position += 2
                if (length < 0) {
                    length = (length and 0x7FFF shl 16) or (pool.getShort(position).toInt() and 0xFFFF)
                    position += 2
                }
                strings.add(String(pool.array(), position, 2 * length, Charsets.UTF_16LE))
            }
        }
    }

    private fun readElement(chunkIndex: Int, chunk: ByteBuffer, resourceIds: IntArray): Element {
        val body = chunk.getShort(2).toInt()
        val firstAttribute = body + chunk.getShort(body + 8)
        val attributeSize = chunk.getShort(body + 10).toInt()
        val attributes = List(chunk.getShort(body + 12).toInt()) {
            val offset = firstAttribute + it * attributeSize
            val name = chunk.getInt(offset + 4)
            Attribute(name, strings[name], resourceIds.getOrElse(name) { 0 }, chunk, offset)
        }
        return Element(strings[chunk.getInt(body + 4)], attributes, chunkIndex)
    }

    /** Takes out the element with everything in it. */
    fun remove(element: Element) {
        var depth = 0
        for (index in element.chunkIndex until chunks.size) {
            val type = chunks[index].chunkType
            chunks[index].putShort(0, REMOVED)
            if (type == START_ELEMENT) {
                depth++
            } else if (type == END_ELEMENT && --depth == 0) {
                return
            }
        }
    }

    fun toByteArray(): ByteArray {
        val parts = chunks.filter { it.getShort(0) != REMOVED }
            .map { if (it.chunkType == STRING_POOL) stringPool() else it.array() }
        val size = 8 + parts.sumOf { it.size }
        val file = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)
        file.putShort(XML_FILE.toShort()).putShort(8).putInt(size)
        parts.forEach { file.put(it) }
        return file.array()
    }

    private fun stringPool(): ByteArray {
        val texts = strings.map { it.toByteArray(Charsets.UTF_16LE) }
        val headers = texts.map { if (it.size / 2 > 0x7FFF) 4 else 2 }
        val start = STRING_POOL_HEADER + 4 * texts.size
        val length = texts.indices.sumOf { headers[it] + texts[it].size + 2 }
        val size = start + (length + 3) / 4 * 4
        val pool = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)
        pool.putShort(STRING_POOL.toShort()).putShort(STRING_POOL_HEADER.toShort()).putInt(size)
        pool.putInt(texts.size).putInt(0).putInt(0).putInt(start).putInt(0)
        var offset = 0
        texts.forEachIndexed { index, text ->
            pool.putInt(offset)
            offset += headers[index] + text.size + 2
        }
        texts.forEach { text ->
            val characters = text.size / 2
            if (characters > 0x7FFF) {
                pool.putShort((characters shr 16 or 0x8000).toShort())
            }
            pool.putShort(characters.toShort()).put(text).putShort(0)
        }
        return pool.array()
    }

    companion object {
        const val TYPE_REFERENCE = 0x01
        const val TYPE_STRING = 0x03
        const val TYPE_INTEGER = 0x10
        const val TYPE_BOOLEAN = 0x12

        private const val NO_STRING = -1
        private const val XML_FILE = 0x0003
        private const val STRING_POOL = 0x0001
        private const val RESOURCE_MAP = 0x0180
        private const val START_ELEMENT = 0x0102
        private const val END_ELEMENT = 0x0103
        private const val REMOVED: Short = -1
        private const val STRING_POOL_HEADER = 28
        private const val FLAG_UTF8 = 0x100
        private const val CHUNK_SIZE = 4
        private const val RAW_VALUE = 8
        private const val VALUE_TYPE = 15
        private const val VALUE_DATA = 16
    }
}

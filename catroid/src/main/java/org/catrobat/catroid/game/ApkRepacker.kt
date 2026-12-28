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

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream

/**
 * Writes a copy of an APK with some files changed. All other files are copied as they are, without
 * packing them again, which would take very long on a phone.
 */
class ApkRepacker(source: File) : AutoCloseable {
    private class Entry(
        val name: String, val flags: Int, val method: Int, val time: Int, val crc: Int, val packedSize: Long,
        val size: Long, val headerOffset: Long
    )

    private val file = RandomAccessFile(source, "r")
    private val channel = file.channel
    private val entries: Map<String, Entry> = try {
        readEntries().associateBy { it.name }
    } catch (exception: IOException) {
        file.close()
        throw exception
    }

    override fun close() = file.close()

    fun read(name: String): ByteArray {
        val entry = entries[name] ?: throw IOException("$name is missing")
        channel.position(dataOffset(entry))
        val data = ByteArray(entry.packedSize.toInt())
        file.readFully(data)
        return if (entry.method == STORED) data else InflaterInputStream(data.inputStream(), Inflater(true)).use(InputStream::readBytes)
    }

    /** Signatures of the source are left out, because they do not fit to the changed files. */
    fun write(target: File, changed: Map<String, ByteArray>, added: Map<String, File>) {
        changed.keys.firstOrNull { it !in entries }?.let { throw IOException("$it is missing") }
        RandomAccessFile(target, "rw").use { output ->
            output.setLength(0)
            val written = ArrayList<Entry>()
            for (entry in entries.values) {
                val content = changed[entry.name]
                if (isSignature(entry.name) || entry.name in added) {
                    continue
                }
                written += if (content == null) {
                    output.channel.copy(entry)
                } else {
                    output.channel.write(entry, content)
                }
            }
            added.forEach { (name, file) -> written += output.channel.store(name, file) }
            output.channel.writeDirectory(written)
        }
    }

    private fun isSignature(name: String) =
        name == "META-INF/MANIFEST.MF" || name.startsWith("META-INF/") && SIGNATURE_ENDINGS.any { name.endsWith(it) }

    private fun FileChannel.copy(entry: Entry): Entry {
        val copy = writeHeader(entry)
        transfer(channel, dataOffset(entry), entry.packedSize)
        return copy
    }

    private fun FileChannel.write(entry: Entry, content: ByteArray): Entry {
        val crc = CRC32().apply { update(content) }.value.toInt()
        val data = if (entry.method == STORED) content else deflate(content)
        val new = Entry(entry.name, entry.flags, entry.method, entry.time, crc, data.size.toLong(), content.size.toLong(), 0)
        return writeHeader(new).also { writeFully(ByteBuffer.wrap(data)) }
    }

    private fun FileChannel.store(name: String, file: File): Entry {
        val crc = CRC32()
        file.inputStream().use { input ->
            val buffer = ByteArray(BUFFER)
            generateSequence { input.read(buffer) }.takeWhile { it >= 0 }.forEach { crc.update(buffer, 0, it) }
        }
        val entry = Entry(name, 0, STORED, NEW_FILE_TIME, crc.value.toInt(), file.length(), file.length(), 0)
        return writeHeader(entry).also {
            FileInputStream(file).use { input -> transfer(input.channel, 0, file.length()) }
        }
    }

    private fun FileChannel.transfer(source: FileChannel, offset: Long, count: Long) {
        var done = 0L
        while (done < count) {
            val moved = source.transferTo(offset + done, count - done, this)
            if (moved <= 0) {
                throw IOException("The file ends too early")
            }
            done += moved
        }
    }

    private fun FileChannel.writeFully(data: ByteBuffer) {
        while (data.hasRemaining()) {
            write(data)
        }
    }

    /** Android reads files that are not packed right from the APK, so they have to start at certain places. */
    private fun FileChannel.writeHeader(entry: Entry): Entry {
        val name = entry.name.toByteArray()
        val offset = position()
        var extra = 0
        val alignment = if (entry.name.endsWith(".so")) PAGE else WORD
        if (entry.method == STORED) {
            val dataStart = offset + LOCAL_HEADER + name.size + ALIGNMENT_FIELD
            extra = ALIGNMENT_FIELD + ((alignment - dataStart % alignment) % alignment).toInt()
        }
        val header = buffer(LOCAL_HEADER + name.size + extra)
        header.putInt(LOCAL_SIGNATURE).putShort(VERSION).putShort((entry.flags and FLAG_SIZES_FOLLOW.inv()).toShort())
        header.putShort(entry.method.toShort()).putInt(entry.time).putInt(entry.crc)
        header.putInt(entry.packedSize.toInt()).putInt(entry.size.toInt())
        header.putShort(name.size.toShort()).putShort(extra.toShort()).put(name)
        if (extra > 0) {
            header.putShort(ALIGNMENT_ID).putShort((extra - 4).toShort()).putShort(alignment.toShort())
        }
        header.rewind()
        writeFully(header)
        return Entry(
            entry.name, entry.flags and FLAG_SIZES_FOLLOW.inv(), entry.method, entry.time, entry.crc, entry.packedSize,
            entry.size, offset
        )
    }

    private fun FileChannel.writeDirectory(written: List<Entry>) {
        val start = position()
        val directory = ByteArrayOutputStream()
        for (entry in written) {
            val name = entry.name.toByteArray()
            val header = buffer(DIRECTORY_HEADER + name.size)
            header.putInt(DIRECTORY_SIGNATURE).putShort(VERSION).putShort(VERSION).putShort(entry.flags.toShort())
            header.putShort(entry.method.toShort()).putInt(entry.time).putInt(entry.crc)
            header.putInt(entry.packedSize.toInt()).putInt(entry.size.toInt()).putShort(name.size.toShort())
            header.position(DIRECTORY_HEADER - 4)
            header.putInt(entry.headerOffset.toInt()).put(name)
            directory.write(header.array())
        }
        if (written.size > MAX_ENTRIES || start + directory.size() > Int.MAX_VALUE) {
            throw IOException("The APK is too large")
        }
        val end = buffer(END_HEADER)
        end.putInt(END_SIGNATURE).putInt(0).putShort(written.size.toShort()).putShort(written.size.toShort())
        end.putInt(directory.size()).putInt(start.toInt()).putShort(0).rewind()
        writeFully(ByteBuffer.wrap(directory.toByteArray()))
        writeFully(end)
    }

    private fun readEntries(): List<Entry> {
        val tail = readAt((channel.size() - END_HEADER - MAX_COMMENT).coerceAtLeast(0), channel.size())
        val end = (tail.capacity() - END_HEADER downTo 0).firstOrNull { tail.getInt(it) == END_SIGNATURE }
            ?: throw IOException("Not an APK")
        val directoryOffset = tail.getUnsignedInt(end + 16)
        val directory = readAt(directoryOffset, directoryOffset + tail.getUnsignedInt(end + 12))
        var position = 0
        return List(tail.getUnsignedShort(end + 10)) {
            if (directory.getInt(position) != DIRECTORY_SIGNATURE) {
                throw IOException("The file list of the APK is damaged")
            }
            val nameLength = directory.getUnsignedShort(position + 28)
            Entry(
                String(directory.array(), position + DIRECTORY_HEADER, nameLength),
                directory.getUnsignedShort(position + 8), directory.getUnsignedShort(position + 10),
                directory.getInt(position + 12), directory.getInt(position + 16),
                directory.getUnsignedInt(position + 20), directory.getUnsignedInt(position + 24),
                directory.getUnsignedInt(position + 42)
            ).also {
                position += DIRECTORY_HEADER + nameLength + directory.getUnsignedShort(position + 30) +
                    directory.getUnsignedShort(position + 32)
            }
        }
    }

    private fun dataOffset(entry: Entry): Long {
        val header = readAt(entry.headerOffset, entry.headerOffset + LOCAL_HEADER)
        return entry.headerOffset + LOCAL_HEADER + header.getUnsignedShort(26) + header.getUnsignedShort(28)
    }

    private fun readAt(start: Long, end: Long): ByteBuffer {
        val data = ByteArray((end - start).toInt())
        file.seek(start)
        file.readFully(data)
        return ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
    }

    private fun buffer(size: Int) = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)

    private fun ByteBuffer.getUnsignedShort(index: Int) = getShort(index).toInt() and 0xFFFF

    private fun ByteBuffer.getUnsignedInt(index: Int) = getInt(index).toLong() and 0xFFFFFFFFL

    private fun deflate(content: ByteArray): ByteArray {
        val packed = ByteArrayOutputStream()
        val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, true)
        DeflaterOutputStream(packed, deflater).use { it.write(content) }
        deflater.end()
        return packed.toByteArray()
    }

    private companion object {
        val SIGNATURE_ENDINGS = listOf(".SF", ".RSA", ".DSA", ".EC")
        const val STORED = 0
        const val VERSION: Short = 20
        const val FLAG_SIZES_FOLLOW = 0x08
        /** The first day of 1980, as builds of Android use it. */
        const val NEW_FILE_TIME = 0x00210000
        const val PAGE = 16384
        const val WORD = 4
        const val ALIGNMENT_ID: Short = 0xD935.toShort()
        const val ALIGNMENT_FIELD = 6
        const val LOCAL_SIGNATURE = 0x04034b50
        const val LOCAL_HEADER = 30
        const val DIRECTORY_SIGNATURE = 0x02014b50
        const val DIRECTORY_HEADER = 46
        const val END_SIGNATURE = 0x06054b50
        const val END_HEADER = 22
        const val MAX_COMMENT = 0xFFFF
        const val MAX_ENTRIES = 0xFFFF
        const val BUFFER = 65536
    }
}

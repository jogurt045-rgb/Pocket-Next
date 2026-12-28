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
package org.catrobat.catroid.test.stage.image

import java.io.ByteArrayOutputStream
import java.io.File

/** Writes GIF files whose pictures have one color each: 0 clear, 1 red, 2 green, 3 blue. */
object TestGif {
    private const val CLEAR_CODE = 4
    private const val END_CODE = 5
    private const val CODE_BITS = 3

    fun write(file: File, width: Int, height: Int, colors: List<Int>, delayHundredths: Int = 10, repeats: Int? = 0): File {
        val out = ByteArrayOutputStream()
        out.write("GIF89a".toByteArray())
        out.short(width)
        out.short(height)
        out.bytes(0xF1, 0, 0)
        out.bytes(0, 0, 0, 255, 0, 0, 0, 255, 0, 0, 0, 255)
        if (repeats != null) {
            out.bytes(0x21, 0xFF, 11)
            out.write("NETSCAPE2.0".toByteArray())
            out.bytes(3, 1)
            out.short(repeats)
            out.bytes(0)
        }
        colors.forEach { color ->
            // Restores the empty background after each picture, color 0 is transparent.
            out.bytes(0x21, 0xF9, 4, 0x09)
            out.short(delayHundredths)
            out.bytes(0, 0, 0x2C, 0, 0, 0, 0)
            out.short(width)
            out.short(height)
            out.bytes(0, 2)
            out.pixels(width * height, color)
        }
        out.bytes(0x3B)
        file.writeBytes(out.toByteArray())
        return file
    }

    /** A clear code before every pixel keeps all codes at three bits. */
    private fun ByteArrayOutputStream.pixels(count: Int, color: Int) {
        val data = ByteArrayOutputStream()
        var buffer = 0
        var bits = 0
        fun code(value: Int) {
            buffer = buffer or (value shl bits)
            bits += CODE_BITS
            while (bits >= 8) {
                data.write(buffer and 0xFF)
                buffer = buffer shr 8
                bits -= 8
            }
        }
        repeat(count) {
            code(CLEAR_CODE)
            code(color)
        }
        code(END_CODE)
        if (bits > 0) {
            data.write(buffer and 0xFF)
        }
        data.toByteArray().toList().chunked(255).forEach { block ->
            write(block.size)
            write(block.toByteArray())
        }
        write(0)
    }

    private fun ByteArrayOutputStream.bytes(vararg values: Int) = values.forEach { write(it) }

    private fun ByteArrayOutputStream.short(value: Int) {
        write(value and 0xFF)
        write(value shr 8)
    }
}

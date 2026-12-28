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
import java.io.IOException
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec

/**
 * The key all games built on this phone are signed with. It stays the same, because Android installs
 * a newer version of a game only with the key of the older one.
 */
class SigningKey private constructor(val privateKey: PrivateKey, val certificate: X509Certificate) {
    companion object {
        private const val ALGORITHM = "RSA"
        private const val KEY_BITS = 2048
        private const val INTEGER = 0x02
        private const val BIT_STRING = 0x03
        private const val UTF8_TEXT = 0x0C
        private const val SEQUENCE = 0x30
        private const val SET = 0x31
        private const val VERSION = 0xA0
        private const val SHA256_WITH_RSA = "300d06092a864886f70d01010b0500"
        private const val COMMON_NAME = "0603550403"

        /** From 2020 to 2119 */
        private const val VALIDITY = "170d3230303130313030303030305a180f32313139303130313030303030305a"

        @Synchronized
        @Throws(IOException::class)
        fun loadOrCreate(directory: File): SigningKey {
            val keyFile = File(directory, "key.pk8")
            val certificateFile = File(directory, "certificate.der")
            if (keyFile.exists() && certificateFile.exists()) {
                return SigningKey(
                    KeyFactory.getInstance(ALGORITHM).generatePrivate(PKCS8EncodedKeySpec(keyFile.readBytes())),
                    readCertificate(certificateFile.readBytes())
                )
            }
            directory.mkdirs()
            val pair = KeyPairGenerator.getInstance(ALGORITHM).apply { initialize(KEY_BITS) }.generateKeyPair()
            val certificate = createCertificate(pair.private, pair.public.encoded)
            keyFile.writeBytes(pair.private.encoded)
            certificateFile.writeBytes(certificate)
            return SigningKey(pair.private, readCertificate(certificate))
        }

        private fun readCertificate(bytes: ByteArray) =
            CertificateFactory.getInstance("X.509").generateCertificate(bytes.inputStream()) as X509Certificate

        /** Android has no function for a certificate signed by its own key, so its few fields are written here. */
        private fun createCertificate(key: PrivateKey, publicKey: ByteArray): ByteArray {
            val name = der(SEQUENCE, der(SET, der(SEQUENCE, hex(COMMON_NAME), der(UTF8_TEXT, "Pocket Next".toByteArray()))))
            val content = der(
                SEQUENCE,
                der(VERSION, der(INTEGER, byteArrayOf(2))),
                der(INTEGER, BigInteger.valueOf(System.currentTimeMillis()).toByteArray()),
                hex(SHA256_WITH_RSA), name, der(SEQUENCE, hex(VALIDITY)), name, publicKey
            )
            val signature = Signature.getInstance("SHA256withRSA").run {
                initSign(key)
                update(content)
                sign()
            }
            return der(SEQUENCE, content, hex(SHA256_WITH_RSA), der(BIT_STRING, byteArrayOf(0), signature))
        }

        private fun der(tag: Int, vararg parts: ByteArray): ByteArray {
            val size = parts.sumOf { it.size }
            val out = ByteArrayOutputStream()
            out.write(tag)
            if (size < 0x80) {
                out.write(size)
            } else {
                val length = BigInteger.valueOf(size.toLong()).toByteArray().dropWhile { it.toInt() == 0 }.toByteArray()
                out.write(0x80 or length.size)
                out.write(length)
            }
            parts.forEach { out.write(it) }
            return out.toByteArray()
        }

        private fun hex(text: String) = text.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    }
}

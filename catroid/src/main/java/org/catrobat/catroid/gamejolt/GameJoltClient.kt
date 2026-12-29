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
package org.catrobat.catroid.gamejolt

import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import okhttp3.Call
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.catrobat.catroid.common.Constants
import java.io.IOException
import java.math.BigInteger
import java.net.URLEncoder
import java.security.MessageDigest

/** Game Jolt has refused something. The message comes from Game Jolt. */
class GameJoltException(message: String) : Exception(message)

/** Sends requests of one game to the Game API of Game Jolt, version 1.2. */
class GameJoltClient(
    private val http: Call.Factory,
    private val baseUrl: String,
    private val gameId: String,
    private val privateKey: String
) {
    /**
     * Waits for the answer. Parameters that are `null` are left out.
     *
     * @throws GameJoltException if Game Jolt has refused the request
     * @throws IOException if there is no answer
     */
    @Throws(GameJoltException::class, IOException::class)
    fun call(path: String, vararg parameters: Pair<String, String?>): JsonObject {
        val url = signedUrl(path, parameters.toList())
        val request = Request.Builder().url(url).header("User-Agent", Constants.USER_AGENT).build()
        val (code, body) = http.newCall(request).execute().use { it.code to it.body?.string().orEmpty() }
        val response = try {
            JsonParser.parseString(body).asJsonObject.getAsJsonObject("response")
        } catch (exception: JsonParseException) {
            throw IOException("No answer of Game Jolt, HTTP $code", exception)
        } catch (exception: IllegalStateException) {
            throw IOException("No answer of Game Jolt, HTTP $code", exception)
        } ?: throw IOException("No answer of Game Jolt, HTTP $code")
        // It is sent as a text or as a boolean.
        if (response["success"]?.asString != "true") {
            throw GameJoltException(response["message"]?.takeUnless { it.isJsonNull }?.asString ?: "HTTP $code")
        }
        return response
    }

    internal fun signedUrl(path: String, parameters: List<Pair<String, String?>>): String {
        val query = (listOf("game_id" to gameId, "format" to "json") + parameters)
            .mapNotNull { (name, value) -> value?.let { "$name=${encode(it)}" } }.joinToString("&")
        // The signature has to match the URL letter by letter, so it is taken from what is really sent.
        val url = "$baseUrl$path/?$query".toHttpUrl().toString()
        return "$url&signature=${md5(url + privateKey)}"
    }

    companion object {
        const val URL = "https://api.gamejolt.com/api/game/v1_2/"
        private const val HEX = 16
        private const val MD5_LENGTH = 32

        private fun encode(text: String) = URLEncoder.encode(text, "UTF-8").replace("+", "%20")

        private fun md5(text: String) =
            BigInteger(1, MessageDigest.getInstance("MD5").digest(text.toByteArray())).toString(HEX)
                .padStart(MD5_LENGTH, '0')
    }
}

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

package org.catrobat.catroid.test.web

import io.mockk.mockk
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import org.catrobat.catroid.web.DownloadClient
import org.catrobat.catroid.web.WebConnectionException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.io.File

@RunWith(JUnit4::class)
class DownloadClientTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun buildResponse(code: Int, body: String): Response {
        val request = Request.Builder().url("https://example.com/test").build()
        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code == 200) "OK" else "Error")
            .body(ResponseBody.create(null, body))
            .build()
    }

    private fun clientAnswering(code: Int, body: String) = DownloadClient(
        OkHttpClient.Builder().addInterceptor { buildResponse(code, body) }.build()
    )

    @Test
    fun `a media file is written to the given path`() {
        val destination = File(tempFolder.root, "media/look.png")

        clientAnswering(200, "picture").downloadMedia(URL, destination.path, mockk(relaxed = true))

        assertEquals("picture", destination.readText())
    }

    @Test
    fun `an error of the server is passed on`() {
        val destination = File(tempFolder.root, "look.png")

        val exception = assertThrows(WebConnectionException::class.java) {
            clientAnswering(404, "Not Found").downloadMedia(URL, destination.path, mockk(relaxed = true))
        }

        assertEquals(404, exception.statusCode)
        assertFalse(destination.exists())
    }

    private companion object {
        const val URL = "https://example.com/api/media/assets/1/download"
    }
}

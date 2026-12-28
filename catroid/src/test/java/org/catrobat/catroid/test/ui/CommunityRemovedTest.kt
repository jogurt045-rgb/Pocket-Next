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

package org.catrobat.catroid.test.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.preference.PreferenceManager
import androidx.test.core.app.ApplicationProvider
import org.catrobat.catroid.common.FlavoredConstants
import org.catrobat.catroid.ui.WebViewActivity
import org.catrobat.catroid.utils.CommunityDataCleaner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CommunityRemovedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `the media library opens`() {
        assertTrue(WebViewActivity.isLibraryUrl(FlavoredConstants.LIBRARY_BASE_URL))
        assertTrue(WebViewActivity.isLibraryUrl(FlavoredConstants.CATROBAT_CONTENT_LOOKS_URL))
        assertTrue(WebViewActivity.isLibraryUrl(FlavoredConstants.LIBRARY_BASE_URL + "/animals"))
    }

    @Test
    fun `the media library does not lead to the community`() {
        val server = FlavoredConstants.LIBRARY_BASE_URL.substringBefore("/media-library")
        listOf(
            null, "", server, "$server/", "$server/login", "$server/media-library-other",
            "$server/media-library/../login", "http" + FlavoredConstants.LIBRARY_BASE_URL.removePrefix("https"),
            "https://example.com/pocketcode/media-library", "javascript:alert(1)"
        ).forEach { assertFalse("$it", WebViewActivity.isLibraryUrl(it)) }
    }

    @Test
    fun `links to community projects do not open the app`() {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://share.catrobat.org/pocketcode/project/1"))
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .setPackage(context.packageName)

        assertTrue(context.packageManager.queryIntentActivities(intent, 0).isEmpty())
    }

    @Test
    fun `an old login is removed and other settings stay`() {
        val settings = PreferenceManager.getDefaultSharedPreferences(context)
        settings.edit().putString("token", "secret").putString("username", "me").putBoolean("mine", true).commit()
        val tokens = context.getSharedPreferences("jwt_token_store", Context.MODE_PRIVATE)
        tokens.edit().putString("jwt_access_token", "secret").commit()
        val database = context.getDatabasePath("app_database")
        database.parentFile?.mkdirs()
        database.writeText("cached projects")
        val project = java.io.File(context.filesDir, "My project").apply { mkdirs() }

        CommunityDataCleaner.clean(context)

        assertFalse(settings.contains("token"))
        assertFalse(settings.contains("username"))
        assertTrue(settings.getBoolean("mine", false))
        assertEquals(0, context.getSharedPreferences("jwt_token_store", Context.MODE_PRIVATE).all.size)
        assertFalse(database.exists())
        assertTrue(project.exists())
    }
}

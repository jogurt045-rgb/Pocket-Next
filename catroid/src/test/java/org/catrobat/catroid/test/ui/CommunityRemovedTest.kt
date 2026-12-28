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
import android.content.pm.PackageManager
import android.net.Uri
import android.preference.PreferenceManager
import androidx.test.core.app.ApplicationProvider
import org.catrobat.catroid.utils.CommunityDataCleaner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class CommunityRemovedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `the media library is gone`() {
        val packageInfo = context.packageManager.getPackageInfo(
            context.packageName, PackageManager.GET_ACTIVITIES or PackageManager.GET_SERVICES
        )
        val names = packageInfo.activities.orEmpty().map { it.name } + packageInfo.services.orEmpty().map { it.name }
        assertTrue(names.isNotEmpty())
        assertTrue(names.none { it.contains("WebView") || it.contains("MediaDownload") })
        listOf("dialog_new_look", "dialog_new_actor", "dialog_new_sound").forEach {
            val id = context.resources.getIdentifier("${it}_media_library", "id", context.packageName)
            assertEquals(it, 0, id)
        }
    }

    @Test
    fun `downloaded library files are removed`() {
        val file = File(context.cacheDir, "mediaLibrary/animals/cat.png")
        file.parentFile!!.mkdirs()
        file.writeText("x")

        CommunityDataCleaner.clean(context)

        assertFalse(file.exists())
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

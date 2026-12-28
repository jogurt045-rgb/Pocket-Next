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
package org.catrobat.catroid.utils

import android.content.Context
import android.preference.PreferenceManager
import android.webkit.CookieManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

/**
 * Earlier versions had the online community and the media library in the app. Removes the login,
 * the cached project lists and the downloaded files that such a version left on the device.
 * Projects are not touched.
 */
object CommunityDataCleaner {
    private const val DONE_KEY = "onlineDataRemoved"
    private const val DATABASE_NAME = "app_database"
    private const val TOKEN_PREFERENCES = "jwt_token_store"
    private const val LIBRARY_DIRECTORY = "mediaLibrary"
    private val OLD_PREFERENCES = listOf(
        "token", "username", "email", "GOOGLE_ID_TOKEN", "GOOGLE_EXCHANGE_CODE", "GOOGLE_EMAIL",
        "GOOGLE_USERNAME", "GOOGLE_ID", "GOOGLE_LOCALE", "restricted_user", "showSurvey", "surveyUrl1Hash",
        "surveyUrl2Hash"
    )

    @JvmStatic
    fun cleanInBackground(context: Context) {
        val preferences = PreferenceManager.getDefaultSharedPreferences(context)
        if (preferences.getBoolean(DONE_KEY, false)) {
            return
        }
        CoroutineScope(Dispatchers.IO).launch { clean(context) }
    }

    fun clean(context: Context) {
        File(context.cacheDir, LIBRARY_DIRECTORY).deleteRecursively()
        context.deleteDatabase(DATABASE_NAME)
        context.deleteSharedPreferences(TOKEN_PREFERENCES)
        val editor = PreferenceManager.getDefaultSharedPreferences(context).edit()
        OLD_PREFERENCES.forEach { editor.remove(it) }
        editor.putBoolean(DONE_KEY, true).apply()
        // A device without a WebView has no web session to end.
        runCatching {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
    }
}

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
package org.catrobat.catroid.ads

import android.app.Activity

/** The ads that fill the screen. The names are stable IDs stored in projects. */
enum class AdKind {
    FULL_SCREEN, REWARDED;

    companion object {
        fun fromId(id: String?): AdKind = entries.firstOrNull { it.name == id } ?: FULL_SCREEN
    }
}

/** Who plays the game. The names are stable IDs stored in projects. */
enum class AdAudience {
    CHILDREN, EVERYONE;

    companion object {
        /** Projects that say nothing about it are treated as games for children. */
        fun fromId(id: String?): AdAudience = entries.firstOrNull { it.name == id } ?: CHILDREN
    }
}

/** An ad that has been loaded and can be shown once. */
fun interface LoadedAd {
    /**
     * @param onReward called when the player has earned the reward
     * @param onClosed called when the ad is over, with the reason if it could not be shown
     */
    fun show(activity: Activity, onReward: () -> Unit, onClosed: (problem: String?) -> Unit)
}

/**
 * A company that delivers ads. Call it on the main thread, its answers may come on any thread. A
 * `problem` is a text for the user, and `null` if all went well.
 */
interface AdNetwork {
    fun setUp(activity: Activity, appId: String, audience: AdAudience, onReady: (problem: String?) -> Unit)
    fun load(kind: AdKind, unit: String, onLoaded: (LoadedAd) -> Unit, onFailed: (problem: String) -> Unit)
    fun showBanner(activity: Activity, unit: String, atTop: Boolean, onFailed: (problem: String) -> Unit)
    fun hideBanner()
    fun showPrivacySettings(activity: Activity, onFailed: (problem: String) -> Unit)
}

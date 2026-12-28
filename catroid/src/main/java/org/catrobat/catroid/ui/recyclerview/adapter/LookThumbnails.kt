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
package org.catrobat.catroid.ui.recyclerview.adapter

import android.os.Handler
import android.os.Looper
import android.widget.ImageView
import org.catrobat.catroid.R
import org.catrobat.catroid.common.LookData
import java.util.concurrent.Executors

/** Shows the pictures of looks in lists. Reading them from the storage does not stop the scrolling. */
object LookThumbnails {
    private val executor = Executors.newFixedThreadPool(2) { task ->
        Thread(task, "Look thumbnails").apply { isDaemon = true }
    }
    private val mainThread = Handler(Looper.getMainLooper())

    @JvmStatic
    fun show(look: LookData?, view: ImageView) {
        view.setTag(R.id.look_thumbnail, look)
        val thumbnail = look?.loadedThumbnailBitmap
        view.setImageBitmap(thumbnail)
        if (look == null || thumbnail != null) {
            return
        }
        executor.execute {
            val loaded = look.thumbnailBitmap
            mainThread.post {
                if (view.getTag(R.id.look_thumbnail) === look) {
                    view.setImageBitmap(loaded)
                }
            }
        }
    }
}

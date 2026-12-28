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

package org.catrobat.catroid.stage.video

/** Plays one video. The [VideoController] calls all methods; the state changes on other threads. */
interface VideoPlayer {
    /** The size of the picture, 0 as long as it is not known. */
    val width: Int
    val height: Int
    val positionInSeconds: Double
    val lengthInSeconds: Double

    /** Whether the video has reached its end or cannot be played. */
    val isOver: Boolean

    /** Whether the video cannot be played. */
    val hasFailed: Boolean

    fun play()
    fun pause()
    fun jumpTo(seconds: Float)

    /** Sets the volume from 0 to 1. */
    fun setVolume(volume: Float)

    /** Sets the speed, with 1 as the normal speed. */
    fun setSpeed(speed: Float)
    fun setRepeats(repeats: Boolean)
    fun release()
}

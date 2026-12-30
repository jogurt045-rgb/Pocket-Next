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
package org.catrobat.catroid.stage.ui

import org.catrobat.catroid.content.eventids.EventId

// Projects store the names of all these.

enum class UiKind { BAR, RING, ICONS, TEXT, COUNTER, TIMER, BUTTON, SWITCH, SLIDER, PANEL, PICTURE }

enum class UiIcon { HEART, STAR, COIN, LIGHTNING, GEM, SHIELD }

/** What a bar shows as text. */
enum class UiNumbers { NONE, VALUE, VALUE_AND_MAX, PERCENT }

enum class UiStyle { ROUND, FLAT, GAME, PARTS, OUTLINE }

enum class UiPart { MAIN, BACKGROUND, TEXT, BORDER }

enum class UiAnimation { NONE, PULSE, SHAKE, JUMP, BLINK, SWING }

enum class UiPlace { TOP, MIDDLE, BOTTOM }

enum class UiVisibility { SHOW, HIDE }

enum class UiEvent {
    TAPPED, PRESSED, RELEASED,

    /** The player has moved a slider or a switch. */
    CHANGED,

    /** A timer has reached 0. */
    TIME_OVER
}

data class UiEventId(val event: UiEvent?, val element: String) : EventId()

/** Returns the option with the stored [id], or the first one for an ID of a newer version. */
inline fun <reified T : Enum<T>> uiOption(id: String): T =
    enumValues<T>().firstOrNull { it.name == id } ?: enumValues<T>().first()

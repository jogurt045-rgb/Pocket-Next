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
package org.catrobat.catroid.stage

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Decides in how many small steps the scripts run between two pictures of the stage. A script runs
 * at most one brick in a step, so more steps make scripts faster and leave less time for drawing.
 *
 * The steps depend on the time since the last picture, so scripts have the same speed on a screen
 * with 60 and with 120 pictures per second, and never use more than their share of that time.
 */
class ActionSteps {
    private var allowed = START
    private var smoothedDelta = 0f

    fun stepsFor(delta: Float): Int {
        smoothedDelta = if (smoothedDelta == 0f) delta else smoothedDelta + (delta - smoothedDelta) * SMOOTHING
        val wanted = (delta * STEPS_PER_SECOND).roundToInt().coerceIn(1, MAXIMUM)
        return min(wanted, allowed.toInt())
    }

    /** Learns from the time the last steps took. */
    fun onStepsDone(steps: Int, nanos: Long) {
        val budget = min(MAXIMUM_NANOS, smoothedDelta * SHARE * NANOS_PER_SECOND)
        if (nanos <= budget) {
            if (steps >= allowed.toInt()) {
                allowed = min(MAXIMUM.toFloat(), allowed + max(1f, allowed * GROWTH))
            }
        } else {
            // One long step, such as creating many clones, must not slow the scripts for long.
            allowed = max(1f, steps * max(LARGEST_CUT, budget / nanos))
        }
    }

    fun reset() {
        allowed = START
        smoothedDelta = 0f
    }

    companion object {
        const val MAXIMUM = 50
        private const val START = 10f
        private const val STEPS_PER_SECOND = 3000
        private const val SMOOTHING = 0.1f
        private const val SHARE = 0.45f
        private const val GROWTH = 0.1f
        private const val LARGEST_CUT = 0.5f
        private const val NANOS_PER_SECOND = 1e9f
        private const val MAXIMUM_NANOS = 8e6f
        private const val PHYSICS_STEPS_PER_SECOND = 600f

        /**
         * After how many action steps of [delta] seconds the physics moves on. It needs far fewer
         * steps than the scripts to be exact.
         */
        @JvmStatic
        fun actionStepsPerPhysicsStep(delta: Float): Int =
            max(1, ceil(1f / (PHYSICS_STEPS_PER_SECOND * delta) - TOLERANCE).toInt())

        private const val TOLERANCE = 0.01f
    }
}

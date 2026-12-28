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
package org.catrobat.catroid.test.stage

import android.view.Display
import org.catrobat.catroid.stage.ActionSteps
import org.catrobat.catroid.stage.StageLifeCycleController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

class ActionStepsTest {
    /** Runs frames in which every step takes [nanosPerStep] and returns the steps of the last ones per second. */
    private fun stepsPerSecond(framesPerSecond: Int, nanosPerStep: Long): Int {
        val steps = ActionSteps()
        val counts = List(600) {
            steps.stepsFor(1f / framesPerSecond).also { count -> steps.onStepsDone(count, count * nanosPerStep) }
        }
        return (counts.takeLast(300).average() * framesPerSecond).toInt()
    }

    @Test
    fun `scripts are as fast on a fast screen`() {
        assertEquals(3000, stepsPerSecond(60, 1_000))
        assertEquals(3000, stepsPerSecond(120, 1_000))
    }

    @Test
    fun `heavy scripts leave time for drawing`() {
        listOf(30, 60, 120).forEach { framesPerSecond ->
            val share = stepsPerSecond(framesPerSecond, 500_000) * 500_000 / 1e9
            assertTrue("$framesPerSecond: $share", share in 0.2..0.5)
        }
    }

    @Test
    fun `there is always a step`() {
        assertTrue(stepsPerSecond(60, 100_000_000) >= 60)
    }

    @Test
    fun `one long step does not slow scripts for long`() {
        val steps = ActionSteps()
        repeat(100) { steps.onStepsDone(steps.stepsFor(1f / 60), 1_000) }
        steps.onStepsDone(steps.stepsFor(1f / 60), 200_000_000)

        assertEquals(25, steps.stepsFor(1f / 60))
        repeat(10) { steps.onStepsDone(steps.stepsFor(1f / 60), 1_000) }
        assertEquals(50, steps.stepsFor(1f / 60))
    }

    @Test
    fun `the physics moves in larger steps than the scripts`() {
        assertEquals(5, ActionSteps.actionStepsPerPhysicsStep(1f / 3000))
        assertEquals(1, ActionSteps.actionStepsPerPhysicsStep(1f / 60))
    }

    @Test
    fun `the stage uses the fastest mode with the same resolution`() {
        fun mode(width: Int, rate: Float) = mock(Display.Mode::class.java).also {
            `when`(it.physicalWidth).thenReturn(width)
            `when`(it.physicalHeight).thenReturn(2400)
            `when`(it.refreshRate).thenReturn(rate)
        }
        val slow = mode(1080, 60f)
        val fast = mode(1080, 120f)

        assertEquals(fast, StageLifeCycleController.fastestMode(slow, listOf(slow, mode(1440, 144f), fast)))
        assertEquals(fast, StageLifeCycleController.fastestMode(fast, listOf(slow, fast)))
        assertEquals(slow, StageLifeCycleController.fastestMode(slow, emptyList()))
    }
}

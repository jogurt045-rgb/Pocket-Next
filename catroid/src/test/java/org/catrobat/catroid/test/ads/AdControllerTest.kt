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
package org.catrobat.catroid.test.ads

import android.app.Activity
import org.catrobat.catroid.ads.AdAudience
import org.catrobat.catroid.ads.AdController
import org.catrobat.catroid.ads.AdKind
import org.catrobat.catroid.ads.AdNetwork
import org.catrobat.catroid.ads.AdScheduler
import org.catrobat.catroid.ads.LoadedAd
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import org.mockito.Mockito.mock

@RunWith(JUnit4::class)
class AdControllerTest {
    private class FakeAd : LoadedAd {
        var reward: (() -> Unit)? = null
        var close: ((String?) -> Unit)? = null

        override fun show(activity: Activity, onReward: () -> Unit, onClosed: (problem: String?) -> Unit) {
            reward = onReward
            close = onClosed
        }
    }

    private class FakeNetwork : AdNetwork {
        val calls = ArrayList<String>()
        var onReady: (String?) -> Unit = {}
        var onLoaded: (LoadedAd) -> Unit = {}
        var onFailed: (String) -> Unit = {}

        override fun setUp(activity: Activity, appId: String, audience: AdAudience, onReady: (problem: String?) -> Unit) {
            calls.add("setUp $appId $audience")
            this.onReady = onReady
        }

        override fun load(
            kind: AdKind, unit: String, onLoaded: (LoadedAd) -> Unit, onFailed: (problem: String) -> Unit
        ) {
            calls.add("load $kind $unit")
            this.onLoaded = onLoaded
            this.onFailed = onFailed
        }

        override fun showBanner(activity: Activity, unit: String, atTop: Boolean, onFailed: (problem: String) -> Unit) {
            calls.add("banner $unit $atTop")
        }

        override fun hideBanner() {
            calls.add("hide")
        }

        override fun showPrivacySettings(activity: Activity, onFailed: (problem: String) -> Unit) {
            calls.add("privacy")
        }
    }

    private class FakeScheduler : AdScheduler {
        var time = 0L
        val later = ArrayList<Pair<Long, () -> Unit>>()

        override fun post(task: () -> Unit) = task()

        override fun postDelayed(milliseconds: Long, task: () -> Unit) {
            later.add(time + milliseconds to task)
        }

        override fun now() = time

        fun pass(milliseconds: Long) {
            time += milliseconds
            val due = later.filter { it.first <= time }
            later.removeAll(due)
            due.forEach { it.second() }
        }
    }

    private val network = FakeNetwork()
    private val scheduler = FakeScheduler()
    private val problems = ArrayList<String>()
    private val activity = mock(Activity::class.java)
    private val controller = AdController(network, scheduler, { activity }) { problems.add(it) }

    private fun setUp() {
        controller.setUp("app", AdAudience.EVERYONE)
        network.onReady(null)
        network.calls.clear()
    }

    @Test
    fun `nothing is asked for before the network is ready`() {
        controller.setUp("app", AdAudience.CHILDREN)
        controller.showBanner("b", atTop = true)
        controller.load(AdKind.FULL_SCREEN, "u")
        assertEquals(listOf("setUp app CHILDREN"), network.calls)
        network.onReady(null)
        assertEquals(listOf("setUp app CHILDREN", "banner b true", "load FULL_SCREEN u"), network.calls)
    }

    @Test
    fun `blocks also work without a set up`() {
        controller.show(AdKind.FULL_SCREEN, "test")
        assertEquals(listOf("setUp  CHILDREN"), network.calls)
        network.onReady(null)
        assertEquals("load FULL_SCREEN test", network.calls.last())
    }

    @Test
    fun `a block waits until its ad is loaded and closed`() {
        setUp()
        val show = controller.show(AdKind.FULL_SCREEN, "u")
        val ad = FakeAd()
        network.onLoaded(ad)
        assertFalse(show.isOver)
        scheduler.pass(1_000_000)
        assertFalse("A long ad is not cut off", show.isOver)
        ad.close!!(null)
        assertTrue(show.isOver)
        assertFalse(show.isRewarded)
        assertTrue(problems.isEmpty())
    }

    @Test
    fun `an ad that was loaded before is shown at once and only once`() {
        setUp()
        controller.load(AdKind.REWARDED, "u")
        controller.load(AdKind.REWARDED, "u")
        val ad = FakeAd()
        network.onLoaded(ad)
        assertEquals(1, network.calls.size)
        val results = ArrayList<Boolean>()
        val show = controller.show(AdKind.REWARDED, "u") { results.add(it.isRewarded) }
        ad.reward!!()
        ad.close!!(null)
        show.finish()
        assertEquals(listOf(true), results)
        controller.show(AdKind.REWARDED, "u")
        assertEquals(2, network.calls.size)
    }

    @Test
    fun `an ad that is too old is loaded again`() {
        setUp()
        controller.load(AdKind.FULL_SCREEN, "u")
        val old = FakeAd()
        network.onLoaded(old)
        scheduler.pass(3_600_000)
        val show = controller.show(AdKind.FULL_SCREEN, "u")
        assertEquals(null, old.close)
        assertFalse(show.isOver)
        val fresh = FakeAd()
        network.onLoaded(fresh)
        assertTrue(fresh.close != null)
    }

    @Test
    fun `the game goes on without an ad`() {
        setUp()
        val failed = controller.show(AdKind.FULL_SCREEN, "u")
        network.onFailed("no ad")
        assertTrue(failed.isOver)
        val slow = controller.show(AdKind.FULL_SCREEN, "u")
        scheduler.pass(20_000)
        assertTrue(slow.isOver)
        assertEquals(2, problems.size)
        // The late ad is kept for the next time instead of surprising the player.
        val ad = FakeAd()
        network.onLoaded(ad)
        assertEquals(null, ad.close)
    }

    @Test
    fun `no set up means no waiting, and the next block tries again`() {
        val show = controller.show(AdKind.FULL_SCREEN, "u")
        network.onReady("offline")
        assertTrue(show.isOver)
        assertEquals(listOf("offline"), problems)
        controller.show(AdKind.FULL_SCREEN, "u")
        assertEquals(2, network.calls.size)
    }

    @Test
    fun `an ad does not cover the menu of the paused stage`() {
        setUp()
        controller.show(AdKind.FULL_SCREEN, "u")
        controller.pause()
        val ad = FakeAd()
        network.onLoaded(ad)
        assertEquals(null, ad.close)
        controller.resume()
        assertTrue(ad.close != null)
    }

    @Test
    fun `the end of the stage takes away the banner and frees the blocks`() {
        setUp()
        val show = controller.show(AdKind.FULL_SCREEN, "u")
        controller.reset()
        assertTrue(show.isOver)
        assertEquals("hide", network.calls.last())
        assertTrue(problems.isEmpty())
    }

    @Test
    fun `a banner that was hidden while it waited does not come`() {
        controller.showBanner("b", atTop = false)
        controller.hideBanner()
        network.onReady(null)
        assertFalse(network.calls.any { it.startsWith("banner") })
    }
}

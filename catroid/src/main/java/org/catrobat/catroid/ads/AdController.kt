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
import org.catrobat.catroid.content.actions.StageWait

/** Runs code on the main thread. */
interface AdScheduler {
    fun post(task: () -> Unit)
    fun postDelayed(milliseconds: Long, task: () -> Unit)
    fun now(): Long
}

/**
 * The ads of the running project. Blocks may call it from any thread. Everything is done on the main
 * thread, one after the other: nothing is asked for before the ad network is set up, and a loaded ad
 * waits for its block, or the block for its ad.
 *
 * @param stage the activity to show ads on, or `null` if there is none
 * @param report tells the user why there is no ad
 */
class AdController(
    private val network: AdNetwork,
    private val scheduler: AdScheduler,
    private val stage: () -> Activity?,
    private val report: (problem: String) -> Unit
) {
    private enum class State { NEW, STARTING, READY }

    private class Key(val kind: AdKind, val unit: String) {
        override fun equals(other: Any?) = other is Key && other.kind == kind && other.unit == unit
        override fun hashCode() = 31 * kind.hashCode() + unit.hashCode()
    }

    private class Loaded(val ad: LoadedAd, val time: Long)

    /** A block that shows an ad. */
    inner class Show internal constructor() : StageWait {
        internal var onOver: (Show) -> Unit = {}

        @Volatile
        override var isOver = false
            internal set

        /** Whether the player has watched the ad to the end. */
        @Volatile
        var isRewarded = false
            internal set

        override fun finish() = onOver(this)
    }

    private var state = State.NEW
    private var appId = ""
    private var audience = AdAudience.CHILDREN
    private val tasksWhenReady = ArrayList<(problem: String?) -> Unit>()
    private val loading = HashSet<Key>()
    private val loaded = HashMap<Key, Loaded>()
    private val shows = LinkedHashMap<Show, Key>()
    private var isPaused = false

    /** Counts the starts of the stage, so that answers for an older one can be left out. */
    private var run = 0

    fun setUp(appId: String, audience: AdAudience) = scheduler.post {
        this.appId = appId
        this.audience = audience
        if (state != State.STARTING) {
            state = State.NEW
            whenReady { it?.let(report) }
        }
    }

    private fun whenReady(task: (problem: String?) -> Unit) {
        if (state == State.READY) {
            task(null)
            return
        }
        tasksWhenReady.add(task)
        if (state == State.STARTING) {
            return
        }
        val activity = stage()
        if (activity == null) {
            onSetUp(NO_STAGE)
            return
        }
        state = State.STARTING
        network.setUp(activity, appId, audience) { problem -> scheduler.post { onSetUp(problem) } }
    }

    private fun onSetUp(problem: String?) {
        state = if (problem == null) State.READY else State.NEW
        val tasks = tasksWhenReady.toList()
        tasksWhenReady.clear()
        tasks.forEach { it(problem) }
    }

    fun load(kind: AdKind, unit: String) = scheduler.post { load(Key(kind, unit)) }

    private fun takeLoaded(key: Key): LoadedAd? =
        loaded.remove(key)?.takeIf { scheduler.now() - it.time < LIFETIME }?.ad

    private fun load(key: Key) {
        val isThere = loaded[key]?.let { scheduler.now() - it.time < LIFETIME } == true
        if (isThere || !loading.add(key)) {
            return
        }
        whenReady { problem ->
            if (problem != null) {
                onFailed(key, problem)
                return@whenReady
            }
            network.load(key.kind, key.unit, { ad ->
                scheduler.post {
                    loading.remove(key)
                    loaded[key] = Loaded(ad, scheduler.now())
                    present()
                }
            }, { scheduler.post { onFailed(key, it) } })
        }
    }

    private fun onFailed(key: Key, problem: String) {
        loading.remove(key)
        shows.filterValues { it == key }.keys.toList().forEach(::end)
        report(problem)
    }

    /** Shows an ad as soon as it is loaded, but not if that takes too long: then the game goes on. */
    fun show(kind: AdKind, unit: String, onOver: (Show) -> Unit = {}): Show {
        val show = Show()
        show.onOver = onOver
        scheduler.post {
            val key = Key(kind, unit)
            shows[show] = key
            load(key)
            present()
            scheduler.postDelayed(PATIENCE) { if (shows.containsKey(show)) giveUp(show) }
        }
        return show
    }

    private fun giveUp(show: Show) {
        end(show)
        report(TOO_SLOW)
    }

    private fun end(show: Show) {
        shows.remove(show)
        show.isOver = true
    }

    /** Shows the first ad that is there for a waiting block. The stage menu must not be covered by it. */
    private fun present() {
        val activity = stage()
        if (isPaused || activity == null) {
            return
        }
        val (show, key) = shows.entries.firstOrNull { loaded.containsKey(it.value) } ?: return
        val ad = takeLoaded(key)
        if (ad == null) {
            load(key)
            return
        }
        // From now on the ad decides when it is over, so the block does not lose its patience.
        shows.remove(show)
        ad.show(activity, { show.isRewarded = true }) { problem ->
            show.isOver = true
            problem?.let { scheduler.post { report(it) } }
        }
    }

    fun showBanner(unit: String, atTop: Boolean) = scheduler.post {
        val startedIn = run
        whenReady { problem ->
            val activity = stage()
            when {
                problem != null -> report(problem)
                activity != null && startedIn == run ->
                    network.showBanner(activity, unit, atTop) { scheduler.post { report(it) } }
            }
        }
    }

    fun hideBanner() = scheduler.post {
        // A banner that waits for the set up shall not come later.
        run++
        network.hideBanner()
    }

    fun showPrivacySettings() = scheduler.post {
        whenReady { problem ->
            val activity = stage()
            if (problem != null) {
                report(problem)
            } else if (activity != null) {
                network.showPrivacySettings(activity) { scheduler.post { report(it) } }
            }
        }
    }

    fun pause() = scheduler.post { isPaused = true }

    fun resume() = scheduler.post {
        isPaused = false
        present()
    }

    /** The stage ends or starts again: takes away the banner, and lets no block wait any longer. */
    fun reset() = scheduler.post {
        run++
        isPaused = false
        shows.keys.toList().forEach(::end)
        network.hideBanner()
    }

    companion object {
        /** AdMob does not pay for ads that were loaded more than an hour ago. */
        private const val LIFETIME = 55 * 60 * 1000L
        private const val PATIENCE = 20_000L
        private const val TOO_SLOW = "timeout"
        private const val NO_STAGE = "no stage"
    }
}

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
package org.catrobat.catroid.gamejolt

import android.util.Log
import com.google.gson.JsonObject
import okhttp3.Call
import org.catrobat.catroid.content.actions.StageWait
import java.io.IOException
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.math.roundToLong

class Player(val name: String, val token: String)

class Trophy(val title: String, val description: String, val difficulty: String, val image: String, val isUnlocked: Boolean)

class Score(val text: String, val player: String)

/** Why something could not be done. The [detail] comes from Game Jolt. */
class GameJoltProblem(val kind: Kind, val detail: String = "") {
    enum class Kind { NOT_SET_UP, NOT_LOGGED_IN, NO_CONNECTION, REFUSED }
}

/** Remembers the player, so that nobody has to type in the token each time. */
interface PlayerStore {
    var player: Player?
}

/** The answer of Game Jolt, which comes later. It stays `null` if there was a problem. */
class Answer<T> : StageWait {
    @Volatile
    var value: T? = null
        internal set

    @Volatile
    override var isOver = false
        internal set

    internal var onOver: (T) -> Unit = {}

    override fun finish() {
        value?.let(onOver)
    }
}

/**
 * Game Jolt for the running project. All requests are sent one after the other in the background, in
 * the order of the blocks.
 *
 * While a player is logged in, Game Jolt sees that the game is played. It has to hear from the game
 * every two minutes for that.
 *
 * @param report tells the user about a problem, on any thread
 */
class GameJolt(
    private val http: Call.Factory,
    private val store: PlayerStore,
    private val baseUrl: String = GameJoltClient.URL,
    private val executor: ScheduledExecutorService = createExecutor(),
    private val report: (GameJoltProblem) -> Unit
) {
    private class ProblemException(val kind: GameJoltProblem.Kind) : Exception()

    // Only the thread of the executor uses these.
    private var client: GameJoltClient? = null
    private var player: Player? = null

    @Volatile
    private var isPaused = false

    init {
        executor.scheduleWithFixedDelay(::keepSession, PING_SECONDS, PING_SECONDS, TimeUnit.SECONDS)
    }

    private fun <T : Any> ask(onOver: (T) -> Unit = {}, request: () -> T): Answer<T> {
        val answer = Answer<T>()
        answer.onOver = onOver
        executor.execute {
            try {
                answer.value = request()
            } catch (exception: ProblemException) {
                report(GameJoltProblem(exception.kind))
            } catch (exception: GameJoltException) {
                report(GameJoltProblem(GameJoltProblem.Kind.REFUSED, exception.message.orEmpty()))
            } catch (exception: IOException) {
                Log.w(TAG, "Game Jolt does not answer", exception)
                report(GameJoltProblem(GameJoltProblem.Kind.NO_CONNECTION))
            } finally {
                answer.isOver = true
            }
        }
        return answer
    }

    private fun game() = client ?: throw ProblemException(GameJoltProblem.Kind.NOT_SET_UP)

    private fun loggedIn() = player ?: throw ProblemException(GameJoltProblem.Kind.NOT_LOGGED_IN)

    private fun Player.call(path: String, vararg parameters: Pair<String, String?>): JsonObject =
        game().call(path, "username" to name, "user_token" to token, *parameters)

    fun setUp(gameId: String, privateKey: String) = executor.execute {
        client = if (gameId.isEmpty() || privateKey.isEmpty()) {
            null
        } else {
            GameJoltClient(http, baseUrl, gameId, privateKey)
        }
    }

    fun logIn(name: String, token: String): Answer<Player> = ask { start(Player(name, token)) }

    private fun start(newPlayer: Player): Player {
        newPlayer.call("users/auth")
        player = newPlayer
        store.player = newPlayer
        openSession()
        return newPlayer
    }

    /** Logs in the player who was there the last time. The value is `false` if someone has to log in. */
    fun logInAgain(): Answer<Boolean> = ask {
        game()
        val known = player ?: store.player
        when {
            player != null -> true
            known == null -> false
            else -> try {
                start(known)
                true
            } catch (exception: GameJoltException) {
                Log.i(TAG, "The player has to log in again", exception)
                false
            }
        }
    }

    fun logOut() = executor.execute {
        closeSession()
        store.player = null
    }

    private fun openSession() = quietly { player?.call("sessions/open") }

    private fun closeSession() {
        quietly { player?.call("sessions/close") }
        player = null
    }

    private fun keepSession() {
        val current = player
        if (current == null || isPaused) {
            return
        }
        quietly {
            try {
                current.call("sessions/ping", "status" to "active")
            } catch (exception: GameJoltException) {
                // It was closed, because the game was in the background for some time.
                Log.i(TAG, "The session is over", exception)
                openSession()
            }
        }
    }

    /** The game works without a session as well, so nobody has to know about problems with it. */
    private fun quietly(request: () -> Unit) {
        try {
            request()
        } catch (exception: IOException) {
            Log.w(TAG, "No session", exception)
        } catch (exception: GameJoltException) {
            Log.w(TAG, "No session", exception)
        } catch (exception: ProblemException) {
            Log.w(TAG, "No session", exception)
        }
    }

    /** The name of the player, or an empty text if nobody is logged in. */
    fun playerName(onOver: (String) -> Unit): Answer<String> = ask(onOver) { player?.name.orEmpty() }

    fun setTrophy(id: String, isUnlocked: Boolean): Answer<Unit> = ask {
        val path = if (isUnlocked) "trophies/add-achieved" else "trophies/remove-achieved"
        val current = loggedIn()
        try {
            current.call(path, "trophy_id" to id)
        } catch (exception: GameJoltException) {
            // Games often unlock a trophy each time, although the player has got it already.
            if (current.hasTrophy(id) != isUnlocked) {
                throw exception
            }
        }
    }

    private fun Player.hasTrophy(id: String): Boolean? =
        call("trophies", "trophy_id" to id).items("trophies").firstOrNull()?.let(::isUnlocked)

    fun trophies(): Answer<List<Trophy>> = ask {
        loggedIn().call("trophies").items("trophies").map {
            Trophy(it.text("title"), it.text("description"), it.text("difficulty"), it.text("image_url"), isUnlocked(it))
        }
    }

    /** Game Jolt sends when it was unlocked, or `false`. */
    private fun isUnlocked(trophy: JsonObject) = trophy.text("achieved").let { it.isNotEmpty() && it != "false" }

    fun addScore(score: Double, tableId: String): Answer<Unit> = ask {
        val number = score.roundToLong()
        val text = if (score == number.toDouble()) number.toString() else score.toString()
        val current = player
        val from = if (current == null) {
            arrayOf<Pair<String, String?>>("guest" to GUEST)
        } else {
            arrayOf("username" to current.name, "user_token" to current.token)
        }
        game().call("scores/add", *from, "score" to text, "sort" to number.toString(), "table_id" to table(tableId))
        Unit
    }

    /** The best scores of all players, the best one first. */
    fun scores(tableId: String, limit: Int): Answer<List<Score>> = ask { fetchScores(tableId, limit) }

    private fun fetchScores(tableId: String, limit: Int): List<Score> =
        game().call("scores", "limit" to limit.toString(), "table_id" to table(tableId)).items("scores").map {
            Score(it.text("score"), it.text("user").ifEmpty { it.text("guest") })
        }

    /** The score at a place, where 1 is the best. It is empty if there are fewer scores. */
    fun scoreAt(place: Int, tableId: String, onOver: (Score) -> Unit): Answer<Score> = ask(onOver) {
        val scores = if (place in 1..MAX_SCORES) fetchScores(tableId, place) else emptyList()
        scores.getOrNull(place - 1) ?: Score("", "")
    }

    /** Without a table, Game Jolt takes the main one. */
    private fun table(id: String) = id.takeUnless { it.isEmpty() || it == "0" }

    fun save(key: String, value: String, isShared: Boolean): Answer<Unit> = ask {
        val parameters = arrayOf<Pair<String, String?>>("key" to key, "data" to value)
        if (isShared) game().call("data-store/set", *parameters) else loggedIn().call("data-store/set", *parameters)
        Unit
    }

    /** What is saved with the [key], or an empty text if there is nothing yet. */
    fun load(key: String, isShared: Boolean, onOver: (String) -> Unit): Answer<String> = ask(onOver) {
        val current = if (isShared) null else loggedIn()
        try {
            val parameter = "key" to key
            (current?.call("data-store", parameter) ?: game().call("data-store", parameter)).text("data")
        } catch (exception: GameJoltException) {
            if (exception.message.orEmpty().contains(NO_ITEM, ignoreCase = true)) "" else throw exception
        }
    }

    private fun JsonObject.items(name: String): List<JsonObject> =
        this[name]?.takeIf { it.isJsonArray }?.asJsonArray?.map { it.asJsonObject }.orEmpty()

    private fun JsonObject.text(name: String): String = this[name]?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()

    fun pause() {
        isPaused = true
    }

    fun resume() {
        isPaused = false
    }

    /** The stage ends or starts again. The next start of the project sets up everything itself. */
    fun reset() {
        isPaused = false
        executor.execute {
            closeSession()
            client = null
        }
    }

    companion object {
        private val TAG = GameJolt::class.java.simpleName
        private const val PING_SECONDS = 30L
        private const val MAX_SCORES = 100
        private const val GUEST = "Guest"

        /** Part of the message for a key without data: "No item with that key could be found." */
        private const val NO_ITEM = "no item"

        private fun createExecutor(): ScheduledExecutorService =
            ScheduledThreadPoolExecutor(1) { task -> Thread(task, "GameJolt").apply { isDaemon = true } }
    }
}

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
package org.catrobat.catroid.test.gamejolt

import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.catrobat.catroid.gamejolt.Answer
import org.catrobat.catroid.gamejolt.GameJolt
import org.catrobat.catroid.gamejolt.GameJoltProblem
import org.catrobat.catroid.gamejolt.GameJoltProblem.Kind
import org.catrobat.catroid.gamejolt.Player
import org.catrobat.catroid.gamejolt.PlayerStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.math.BigInteger
import java.security.MessageDigest
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit

@RunWith(JUnit4::class)
class GameJoltTest {
    private class Store : PlayerStore {
        @Volatile
        override var player: Player? = null
    }

    private val server = MockWebServer()
    private val answers = HashMap<String, String>()
    private val requests = CopyOnWriteArrayList<RecordedRequest>()
    private val problems = CopyOnWriteArrayList<GameJoltProblem>()
    private val store = Store()
    private val executor = ScheduledThreadPoolExecutor(1)
    private lateinit var gameJolt: GameJolt

    @Before
    fun setUp() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requests.add(request)
                val body = answers[path(request)] ?: """{"response":{"success":"true"}}"""
                return MockResponse().setBody(body)
            }
        }
        server.start()
        gameJolt = GameJolt(OkHttpClient(), store, server.url("/v1_2/").toString(), executor) { problems.add(it) }
        gameJolt.setUp("123", "secret")
    }

    @After
    fun tearDown() {
        executor.shutdownNow()
        server.shutdown()
    }

    private fun path(request: RecordedRequest) = request.requestUrl!!.encodedPath.removePrefix("/v1_2/").trimEnd('/')

    private fun parameter(name: String) = requests.last().requestUrl!!.queryParameter(name)

    private fun respond(path: String, fields: String) {
        answers[path] = """{"response":{$fields}}"""
    }

    private fun refuse(path: String, message: String) = respond(path, """"success":"false","message":"$message"""")

    private fun <T> wait(answer: Answer<T>): T? {
        idle()
        assertTrue(answer.isOver)
        return answer.value
    }

    private fun idle() = executor.submit {}.get(10, TimeUnit.SECONDS)

    @Test
    fun `requests are signed as they are sent`() {
        wait(gameJolt.save("my key", "50% & 'more' + ä", isShared = true))
        val url = requests.single().requestUrl.toString()
        val (signed, signature) = url.split("&signature=")
        val hash = MessageDigest.getInstance("MD5").digest((signed + "secret").toByteArray())
        assertEquals(String.format("%032x", BigInteger(1, hash)), signature)
        assertEquals("123", parameter("game_id"))
        assertEquals("my key", parameter("key"))
        assertEquals("50% & 'more' + ä", parameter("data"))
        assertFalse(url.contains("secret"))
    }

    @Test
    fun `a player logs in and out`() {
        assertEquals("Ada", wait(gameJolt.logIn("Ada", "t0ken"))?.name)
        assertEquals(listOf("users/auth", "sessions/open"), requests.map(::path))
        assertEquals("t0ken", parameter("user_token"))
        assertEquals("Ada", wait(gameJolt.playerName {}))
        gameJolt.logOut()
        assertEquals("", wait(gameJolt.playerName {}))
        assertEquals("sessions/close", path(requests.last()))
        assertNull(store.player)
    }

    @Test
    fun `a wrong token is refused`() {
        refuse("users/auth", "No such user.")
        assertNull(wait(gameJolt.logIn("Ada", "wrong")))
        assertEquals("No such user.", problems.single().detail)
        assertNull(store.player)
    }

    @Test
    fun `the player from the last time does not have to log in again`() {
        assertEquals(false, wait(gameJolt.logInAgain()))
        store.player = Player("Ada", "t0ken")
        assertEquals(true, wait(gameJolt.logInAgain()))
        gameJolt.reset()
        gameJolt.setUp("123", "secret")
        assertEquals("", wait(gameJolt.playerName {}))
        refuse("users/auth", "changed")
        assertEquals(false, wait(gameJolt.logInAgain()))
        assertTrue(problems.isEmpty())
    }

    @Test
    fun `trophies need a player`() {
        wait(gameJolt.setTrophy("7", isUnlocked = true))
        assertEquals(Kind.NOT_LOGGED_IN, problems.single().kind)
        wait(gameJolt.logIn("Ada", "t"))
        wait(gameJolt.setTrophy("7", isUnlocked = true))
        assertEquals("trophies/add-achieved", path(requests.last()))
        assertEquals("7", parameter("trophy_id"))
        wait(gameJolt.setTrophy("7", isUnlocked = false))
        assertEquals("trophies/remove-achieved", path(requests.last()))
    }

    @Test
    fun `a trophy that is unlocked already is no problem`() {
        wait(gameJolt.logIn("Ada", "t"))
        refuse("trophies/add-achieved", "The user already has this trophy.")
        respond("trophies", """"success":"true","trophies":[{"id":"7","achieved":"2 weeks ago"}]""")
        wait(gameJolt.setTrophy("7", isUnlocked = true))
        assertTrue(problems.isEmpty())
        respond("trophies", """"success":"true","trophies":[{"id":"7","achieved":"false"}]""")
        wait(gameJolt.setTrophy("7", isUnlocked = true))
        assertEquals(Kind.REFUSED, problems.single().kind)
    }

    @Test
    fun `trophies are listed`() {
        wait(gameJolt.logIn("Ada", "t"))
        respond(
            "trophies",
            """"success":true,"trophies":[{"title":"A","description":"a","difficulty":"Gold","image_url":"i","achieved":"now"},
                {"title":"B","achieved":false}]"""
        )
        val trophies = wait(gameJolt.trophies())!!
        assertEquals(listOf("A" to true, "B" to false), trophies.map { it.title to it.isUnlocked })
        assertEquals("Gold", trophies.first().difficulty)
    }

    @Test
    fun `scores come from players and guests`() {
        wait(gameJolt.addScore(1500.0, "0"))
        assertEquals("1500", parameter("score"))
        assertEquals("1500", parameter("sort"))
        assertNull(parameter("table_id"))
        assertEquals("Guest", parameter("guest"))
        wait(gameJolt.logIn("Ada", "t"))
        wait(gameJolt.addScore(2.5, "9"))
        assertEquals("2.5", parameter("score"))
        assertEquals("9", parameter("table_id"))
        assertEquals("Ada", parameter("username"))
        assertNull(parameter("guest"))
    }

    @Test
    fun `a place of the leaderboard is read`() {
        respond("scores", """"success":"true","scores":[{"score":"90","user":"Ada","guest":""},{"score":"80","user":"","guest":"Bob"}]""")
        val second = gameJolt.scoreAt(2, "9") {}
        assertEquals("Bob", wait(second)?.player)
        assertEquals("80", second.value?.text)
        assertEquals("2", parameter("limit"))
        assertEquals("", wait(gameJolt.scoreAt(3, "9") {})?.text)
        val count = requests.size
        assertEquals("", wait(gameJolt.scoreAt(0, "9") {})?.text)
        assertEquals(count, requests.size)
    }

    @Test
    fun `data is loaded, and a new key is empty`() {
        respond("data-store", """"success":"true","data":"12"""")
        val loaded = ArrayList<String>()
        val answer = gameJolt.load("level", isShared = true) { loaded.add(it) }
        wait(answer)
        answer.finish()
        assertEquals(listOf("12"), loaded)
        refuse("data-store", "No item with that key could be found.")
        assertEquals("", wait(gameJolt.load("other", isShared = true) {}))
        assertTrue(problems.isEmpty())
        wait(gameJolt.load("level", isShared = false) {})
        assertEquals(Kind.NOT_LOGGED_IN, problems.single().kind)
    }

    @Test
    fun `problems do not stop the script`() {
        gameJolt.setUp("", "")
        wait(gameJolt.addScore(1.0, "0"))
        gameJolt.setUp("123", "secret")
        answers["scores/add"] = "<html>Bad gateway</html>"
        wait(gameJolt.addScore(1.0, "0"))
        server.shutdown()
        wait(gameJolt.addScore(1.0, "0"))
        assertEquals(listOf(Kind.NOT_SET_UP, Kind.NO_CONNECTION, Kind.NO_CONNECTION), problems.map { it.kind })
    }
}

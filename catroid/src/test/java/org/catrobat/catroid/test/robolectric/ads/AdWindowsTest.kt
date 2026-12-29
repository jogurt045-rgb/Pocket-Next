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
package org.catrobat.catroid.test.robolectric.ads

import android.content.Context
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.catrobat.catroid.R
import org.catrobat.catroid.ads.StageAds
import org.catrobat.catroid.ads.VideoAdActivity
import org.catrobat.catroid.gamejolt.GameJolt
import org.catrobat.catroid.gamejolt.GameJoltActivity
import org.catrobat.catroid.gamejolt.Player
import org.catrobat.catroid.gamejolt.PlayerStore
import org.catrobat.catroid.gamejolt.StageGameJolt
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.time.Duration
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AdWindowsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val server = MockWebServer()
    private val executor = ScheduledThreadPoolExecutor(1)

    @After
    fun tearDown() {
        StageGameJolt.setServiceForTest(null)
        executor.shutdownNow()
        server.shutdown()
    }

    private fun pass(milliseconds: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(milliseconds))

    @Test
    fun `the cross comes after the chosen time and only then the ad can be left`() {
        val intent = VideoAdActivity.createIntent(context, "video", File("video.mp4"), 5)
        val controller = Robolectric.buildActivity(VideoAdActivity::class.java, intent).setup()
        val activity = controller.get()
        val cross = activity.findViewById<View>(R.id.video_ad_close)
        val seconds = activity.findViewById<TextView>(R.id.video_ad_seconds)
        assertEquals("5", seconds.text)
        pass(4_500)
        assertEquals("1", seconds.text)
        assertEquals(View.GONE, cross.visibility)
        goBack(activity)
        assertFalse(activity.isFinishing)
        // The time only counts while the player sees the ad.
        controller.pause()
        pass(10_000)
        assertEquals(View.GONE, cross.visibility)
        controller.resume()
        pass(1_100)
        assertEquals(View.VISIBLE, cross.visibility)
        cross.performClick()
        assertTrue(activity.isFinishing)
    }

    private fun goBack(activity: ComponentActivity) = activity.onBackPressedDispatcher.onBackPressed()

    @Test
    fun `Pocket Next itself is no built game and shows only test ads`() {
        assertFalse(StageAds.isGame(context))
    }

    private fun useServer(): GameJolt {
        val store = object : PlayerStore {
            override var player: Player? = null
        }
        val service = GameJolt(OkHttpClient(), store, server.url("/").toString(), executor) {}
        StageGameJolt.setServiceForTest(service)
        service.setUp("1", "key")
        return service
    }

    private fun answer(fields: String) = server.enqueue(MockResponse().setBody("""{"response":{"success":"true"$fields}}"""))

    private fun waitForAnswer() {
        executor.submit {}.get(10, TimeUnit.SECONDS)
        pass(200)
    }

    @Test
    fun `the login window closes after the login`() {
        val service = useServer()
        val activity = Robolectric.buildActivity(
            GameJoltActivity::class.java, GameJoltActivity.createIntent(context, GameJoltActivity.Page.LOGIN)
        ).setup().get()
        val button = activity.findViewById<View>(R.id.game_jolt_log_in_button)
        button.performClick()
        assertEquals(0, server.requestCount)
        activity.findViewById<TextView>(R.id.game_jolt_name).text = "Ada"
        activity.findViewById<TextView>(R.id.game_jolt_token).text = "token"
        server.enqueue(MockResponse().setBody("""{"response":{"success":"false","message":"no"}}"""))
        button.performClick()
        waitForAnswer()
        assertFalse(activity.isFinishing)
        assertTrue(button.isEnabled)
        answer("")
        answer("")
        button.performClick()
        waitForAnswer()
        assertTrue(activity.isFinishing)
        val name = service.playerName {}
        waitForAnswer()
        assertEquals("Ada", name.value)
    }

    @Test
    fun `the leaderboard is listed`() {
        useServer()
        answer(""","scores":[{"score":"90 points","user":"Ada"},{"score":"80","guest":"Bob"}]""")
        val activity = Robolectric.buildActivity(
            GameJoltActivity::class.java, GameJoltActivity.createIntent(context, GameJoltActivity.Page.SCORES, "9")
        ).setup().get()
        waitForAnswer()
        val list = activity.findViewById<RecyclerView>(R.id.game_jolt_list)
        assertEquals(View.VISIBLE, list.visibility)
        assertEquals(2, list.adapter!!.itemCount)
        assertEquals("9", server.takeRequest().requestUrl!!.queryParameter("table_id"))
    }
}

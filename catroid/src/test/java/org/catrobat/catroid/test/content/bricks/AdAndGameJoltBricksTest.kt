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
package org.catrobat.catroid.test.content.bricks

import com.thoughtworks.xstream.io.xml.DomDriver
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.ads.AdController
import org.catrobat.catroid.ads.AdKind
import org.catrobat.catroid.ads.AdScheduler
import org.catrobat.catroid.ads.AdNetwork
import org.catrobat.catroid.ads.LoadedAd
import org.catrobat.catroid.ads.StageAds
import org.catrobat.catroid.content.ActionFactory
import org.catrobat.catroid.content.Project
import org.catrobat.catroid.content.Sprite
import org.catrobat.catroid.content.actions.ScriptSequenceAction
import org.catrobat.catroid.content.actions.StageTaskAction
import org.catrobat.catroid.content.actions.StageWait
import org.catrobat.catroid.content.bricks.AddScoreBrick
import org.catrobat.catroid.content.bricks.Brick
import org.catrobat.catroid.content.bricks.LoadFromCloudBrick
import org.catrobat.catroid.content.bricks.SetUpGameJoltBrick
import org.catrobat.catroid.content.bricks.ShowRewardedAdBrick
import org.catrobat.catroid.content.bricks.StoreScoreBrick
import org.catrobat.catroid.content.bricks.UnlockTrophyBrick
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.formulaeditor.UserVariable
import org.catrobat.catroid.gamejolt.GameJolt
import org.catrobat.catroid.gamejolt.PlayerStore
import org.catrobat.catroid.gamejolt.StageGameJolt
import org.catrobat.catroid.io.XstreamSerializer
import org.catrobat.catroid.test.MockUtil
import org.catrobat.catroid.ui.fragment.CategoryBricksFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import org.mockito.Mockito.mock
import java.io.StringReader
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer

@RunWith(JUnit4::class)
class AdAndGameJoltBricksTest {
    private val server = MockWebServer()
    private val executor = ScheduledThreadPoolExecutor(1)
    private val variable = UserVariable("result", "old")

    @Before
    fun setUp() {
        val project = Project(MockUtil.mockContextForProject(), "test")
        ProjectManager.getInstance().currentProject = project
        val store = object : PlayerStore {
            override var player: org.catrobat.catroid.gamejolt.Player? = null
        }
        StageGameJolt.setServiceForTest(GameJolt(OkHttpClient(), store, server.url("/").toString(), executor) {})
    }

    @After
    fun tearDown() {
        StageGameJolt.setServiceForTest(null)
        StageAds.setControllerForTest(null)
        executor.shutdownNow()
        server.shutdown()
    }

    /** Lets the script run while the answers come in. */
    private fun run(vararg bricks: Brick) {
        for (brick in bricks) {
            val sequence = ActionFactory.createScriptSequenceAction(null) as ScriptSequenceAction
            brick.addActionToSequence(Sprite("test"), sequence)
            while (!sequence.act(0.1f)) {
                executor.submit {}.get(10, TimeUnit.SECONDS)
            }
            executor.submit {}.get(10, TimeUnit.SECONDS)
        }
    }

    private fun respond(fields: String) = server.enqueue(MockResponse().setBody("""{"response":{"success":"true"$fields}}"""))

    private fun parameter(name: String) = server.takeRequest().requestUrl!!.queryParameter(name)

    @Test
    fun `numbers are sent as people write them`() {
        respond("")
        run(SetUpGameJoltBrick(Formula(1234567), Formula("key")), AddScoreBrick(Formula(100), Formula(7654321)))
        val url = server.takeRequest().requestUrl!!
        assertEquals("1234567", url.queryParameter("game_id"))
        assertEquals("7654321", url.queryParameter("table_id"))
        assertEquals("100", url.queryParameter("score"))
    }

    @Test
    fun `answers are stored in the variable`() {
        respond(""","scores":[{"score":"90","user":"Ada"}]""")
        val score = StoreScoreBrick().apply { userVariable = variable }
        run(SetUpGameJoltBrick(Formula(1), Formula("key")), score)
        assertEquals(90.0, variable.value)
        respond(""","scores":[{"score":"90","user":"Ada"}]""")
        run(StoreScoreBrick(part = StoreScoreBrick.PLAYER).apply { userVariable = variable })
        assertEquals("Ada", variable.value)
        respond(""","data":"some text"""")
        run(LoadFromCloudBrick(owner = LoadFromCloudBrick.EVERYONE).apply { userVariable = variable })
        assertEquals("some text", variable.value)
    }

    @Test
    fun `a problem leaves the variable as it is and the script goes on`() {
        run(
            LoadFromCloudBrick(owner = LoadFromCloudBrick.EVERYONE).apply { userVariable = variable },
            UnlockTrophyBrick(Formula(1)), StoreScoreBrick()
        )
        assertEquals("old", variable.value)
    }

    @Test
    fun `the reward is stored after the ad`() {
        val network = object : AdNetwork by mock(AdNetwork::class.java) {
            override fun setUp(
                activity: android.app.Activity, appId: String, audience: org.catrobat.catroid.ads.AdAudience,
                onReady: (problem: String?) -> Unit
            ) = onReady(null)

            override fun load(
                kind: AdKind, unit: String, onLoaded: (LoadedAd) -> Unit, onFailed: (problem: String) -> Unit
            ) = onLoaded { _, onReward, onClosed ->
                if (unit == "good") onReward()
                onClosed(null)
            }
        }
        val scheduler = object : AdScheduler {
            override fun post(task: () -> Unit) = task()
            override fun postDelayed(milliseconds: Long, task: () -> Unit) = Unit
            override fun now() = 0L
        }
        val activity = mock(android.app.Activity::class.java)
        StageAds.setControllerForTest(AdController(network, scheduler, { activity }) {})
        run(ShowRewardedAdBrick(Formula("good")).apply { userVariable = variable })
        assertEquals(1.0, variable.value)
        run(ShowRewardedAdBrick(Formula("skipped")).apply { userVariable = variable })
        assertEquals(0.0, variable.value)
    }

    @Test
    fun `an action waits, finishes once and can run again`() {
        var isDone = false
        var starts = 0
        var ends = 0
        val action = StageTaskAction().apply {
            task = org.catrobat.catroid.content.actions.StageTask {
                starts++
                object : StageWait {
                    override val isOver get() = isDone
                    override fun finish() {
                        ends++
                    }
                }
            }
        }
        assertFalse(action.act(1f))
        assertFalse(action.act(1f))
        isDone = true
        assertTrue(action.act(1f))
        action.restart()
        assertTrue(action.act(1f))
        assertEquals(2, starts)
        assertEquals(2, ends)
    }

    @Test
    fun `every block is saved and loaded`() {
        val xstream = XstreamSerializer.getInstance().xstream
        val factory = CategoryBricksFactory()
        val bricks = factory.setupAdCategoryList("video") + factory.setupGameJoltCategoryList()
        assertEquals(21, bricks.map { it.javaClass }.distinct().size)
        bricks.forEach { brick ->
            val xml = xstream.toXML(brick)
            assertTrue(xml, xml.startsWith("<brick type=\"${brick.javaClass.simpleName}\">"))
            val loaded = xstream.unmarshal(DomDriver().createReader(StringReader(xml)))
            assertEquals(xml, xstream.toXML(loaded))
        }
    }
}

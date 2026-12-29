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

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.catrobat.catroid.R
import org.catrobat.catroid.databinding.ActivityGameJoltBinding
import org.catrobat.catroid.databinding.ItemGameJoltBinding
import org.catrobat.catroid.stage.StageWindows

/** The windows of Game Jolt above the stage: the login, the trophies and a leaderboard. */
class GameJoltActivity : AppCompatActivity() {
    enum class Page(val title: Int) {
        LOGIN(R.string.brick_log_in_game_jolt),
        TROPHIES(R.string.category_game_jolt),
        SCORES(R.string.category_game_jolt)
    }

    private lateinit var binding: ActivityGameJoltBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        StageWindows.useStageOrientation(this)
        val page = Page.valueOf(intent.getStringExtra(EXTRA_PAGE)!!)
        binding = ActivityGameJoltBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { root, insets ->
            val edges = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.ime()
            )
            root.setPadding(edges.left, edges.top, edges.right, edges.bottom)
            WindowInsetsCompat.CONSUMED
        }
        binding.gameJoltToolbar.setTitle(page.title)
        binding.gameJoltToolbar.setNavigationOnClickListener { finish() }
        when (page) {
            Page.LOGIN -> showLogin()
            Page.TROPHIES -> showList(StageGameJolt.service.trophies()) { it.map(::trophyRow) }
            Page.SCORES -> {
                val table = intent.getStringExtra(EXTRA_TABLE).orEmpty()
                showList(StageGameJolt.service.scores(table, SHOWN_SCORES)) { it.mapIndexed(::scoreRow) }
            }
        }
    }

    override fun onDestroy() {
        StageWindows.onDestroy(this)
        super.onDestroy()
    }

    private fun showLogin() {
        binding.gameJoltLogin.isVisible = true
        binding.gameJoltLogInButton.setOnClickListener {
            val name = binding.gameJoltName.text.toString().trim()
            val token = binding.gameJoltToken.text.toString().trim()
            if (name.isNotEmpty() && token.isNotEmpty()) {
                logIn(name, token)
            }
        }
    }

    private fun logIn(name: String, token: String) {
        binding.gameJoltLogInButton.isEnabled = false
        whenOver(StageGameJolt.service.logIn(name, token)) { player ->
            if (player != null) {
                finish()
            }
            binding.gameJoltLogInButton.isEnabled = true
        }
    }

    private fun <T> showList(answer: Answer<List<T>>, toRows: (List<T>) -> List<Row>) = whenOver(answer) { items ->
        if (items == null) {
            finish()
        } else {
            binding.gameJoltList.adapter = Rows(toRows(items))
            binding.gameJoltList.isVisible = items.isNotEmpty()
            binding.gameJoltEmpty.isVisible = items.isEmpty()
        }
    }

    private fun <T> whenOver(answer: Answer<T>, action: (T?) -> Unit) {
        binding.gameJoltProgress.isVisible = true
        lifecycleScope.launch {
            while (!answer.isOver) {
                delay(WAIT_TIME)
            }
            binding.gameJoltProgress.isVisible = false
            action(answer.value)
        }
    }

    internal class Row(
        val title: String, val subtitle: String, val end: String, val image: String? = null, val opacity: Float = 1f
    )

    private fun trophyRow(trophy: Trophy) = Row(
        trophy.title, trophy.description, if (trophy.isUnlocked) UNLOCKED else "", trophy.image,
        if (trophy.isUnlocked) 1f else LOCKED_OPACITY
    )

    private fun scoreRow(index: Int, score: Score) = Row("${index + 1}. ${score.player}", "", score.text)

    private class RowHolder(val binding: ItemGameJoltBinding) : RecyclerView.ViewHolder(binding.root)

    private class Rows(private val rows: List<Row>) : RecyclerView.Adapter<RowHolder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            RowHolder(ItemGameJoltBinding.inflate(android.view.LayoutInflater.from(parent.context), parent, false))

        override fun getItemCount() = rows.size

        override fun onBindViewHolder(holder: RowHolder, position: Int) = holder.binding.run {
            val row = rows[position]
            root.alpha = row.opacity
            gameJoltItemTitle.text = row.title
            gameJoltItemSubtitle.text = row.subtitle
            gameJoltItemSubtitle.visibility = if (row.subtitle.isEmpty()) View.GONE else View.VISIBLE
            gameJoltItemEnd.text = row.end
            gameJoltItemImage.isVisible = row.image != null
            if (row.image != null) {
                Glide.with(gameJoltItemImage).load(row.image).placeholder(R.drawable.ic_game_jolt_trophy)
                    .error(R.drawable.ic_game_jolt_trophy).into(gameJoltItemImage)
            }
        }
    }

    companion object {
        private const val EXTRA_PAGE = "page"
        private const val EXTRA_TABLE = "table"
        private const val SHOWN_SCORES = 50
        private const val WAIT_TIME = 50L
        private const val LOCKED_OPACITY = 0.5f
        private const val UNLOCKED = "✓"

        fun createIntent(context: Context, page: Page, tableId: String = ""): Intent =
            Intent(context, GameJoltActivity::class.java).putExtra(EXTRA_PAGE, page.name).putExtra(EXTRA_TABLE, tableId)
    }
}

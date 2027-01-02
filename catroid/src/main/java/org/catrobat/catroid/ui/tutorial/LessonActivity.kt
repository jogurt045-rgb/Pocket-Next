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
package org.catrobat.catroid.ui.tutorial

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.StyleSpan
import android.util.Log
import android.view.MenuItem
import android.view.ViewGroup
import android.widget.TextView
import androidx.activity.addCallback
import androidx.appcompat.widget.Toolbar
import androidx.core.view.children
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.R
import org.catrobat.catroid.databinding.ActivityLessonBinding
import org.catrobat.catroid.databinding.ItemTutorialLegendBinding
import org.catrobat.catroid.databinding.PageTutorialBinding
import org.catrobat.catroid.ui.BaseActivity
import org.catrobat.catroid.ui.ProjectActivity
import org.catrobat.catroid.ui.ProjectFilesActivity
import org.catrobat.catroid.ui.world.WorldEditorActivity
import org.catrobat.catroid.ui.world.capitalized
import org.catrobat.catroid.utils.ToastUtil
import org.catrobat.catroid.utils.setVisibleOrGone
import org.koin.android.ext.android.inject
import java.io.IOException

/** Shows the pages of one lesson. One swipes through them or uses the buttons. */
class LessonActivity : BaseActivity() {
    private val projectManager: ProjectManager by inject()
    private lateinit var binding: ActivityLessonBinding
    private lateinit var lesson: Lesson
    private val action by lazy {
        lesson.action?.takeIf { it != LessonAction.FILES || intent.getBooleanExtra(EXTRA_IN_PROJECT, false) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val wanted = LESSONS.firstOrNull { it.id == intent.getStringExtra(EXTRA_LESSON) }
        if (isFinishing || wanted == null) {
            finish()
            return
        }
        lesson = wanted
        binding = ActivityLessonBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setTitle(lesson.title)
        // Some languages need two lines for the name of a lesson
        toolbar.children.filterIsInstance<TextView>().forEach {
            it.isSingleLine = false
            it.maxLines = 2
        }
        val space = resources.getDimensionPixelSize(R.dimen.material_design_spacing_small)
        toolbar.clipToPadding = false
        toolbar.setPadding(toolbar.paddingLeft, space, toolbar.paddingRight, space)
        binding.pages.adapter = PagesAdapter()
        binding.pages.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) = showPosition(position)
        })
        binding.back.setOnClickListener { goBack() }
        binding.next.setOnClickListener { goOn() }
        action?.let { binding.action.setText(it.label) }
        binding.action.setOnClickListener { runAction() }
        binding.progress.max = lesson.pages.size
        onBackPressedDispatcher.addCallback(this) { goBack() }
        showPosition(0)
    }

    private fun isLast(position: Int) = position == lesson.pages.lastIndex

    private fun showPosition(position: Int) {
        supportActionBar?.subtitle = getString(R.string.tutorial_page, position + 1, lesson.pages.size)
        binding.progress.setProgressCompat(position + 1, true)
        binding.next.setText(if (isLast(position)) R.string.done else R.string.next)
        binding.action.setVisibleOrGone(isLast(position) && action != null)
        if (isLast(position)) {
            TutorialProgress(this).finish(lesson)
        }
    }

    private fun goOn() {
        if (isLast(binding.pages.currentItem)) {
            finish()
        } else {
            binding.pages.currentItem += 1
        }
    }

    private fun goBack() {
        if (binding.pages.currentItem == 0) {
            finish()
        } else {
            binding.pages.currentItem -= 1
        }
    }

    private fun runAction() {
        when (action) {
            LessonAction.FILES -> startActivity(Intent(this, ProjectFilesActivity::class.java))
            LessonAction.PRACTICE -> startActivity(WorldEditorActivity.practice(this))
            LessonAction.GAME -> createGame()
            null -> Unit
        }
    }

    private fun createGame() {
        // A second tap must not create a second game.
        binding.action.isEnabled = false
        try {
            ExampleGame(this).create(projectManager)
            startActivity(
                Intent(this, ProjectActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            )
            finish()
        } catch (exception: IOException) {
            Log.e(TAG, "Cannot create the example game", exception)
            ToastUtil.showError(this, R.string.tutorial_game_error)
            binding.action.isEnabled = true
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private class PageHolder(val binding: PageTutorialBinding) : RecyclerView.ViewHolder(binding.root)

    private inner class PagesAdapter : RecyclerView.Adapter<PageHolder>() {
        override fun getItemCount() = lesson.pages.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            PageHolder(PageTutorialBinding.inflate(layoutInflater, parent, false))

        override fun onBindViewHolder(holder: PageHolder, position: Int) = show(lesson.pages[position], holder.binding)
    }

    private fun show(page: Page, view: PageTutorialBinding) {
        view.picture.setVisibleOrGone(page.picture != null)
        page.picture?.let { view.picture.show(it, page.highlights.map(::getString)) }
        view.title.setText(page.title)
        view.text.text = textOf(this, page)
        view.legend.removeAllViews()
        page.legend.forEach { (icon, name) ->
            val row = ItemTutorialLegendBinding.inflate(layoutInflater, view.legend, true)
            row.icon.setImageResource(icon)
            row.name.setText(name)
        }
        view.bricks.removeAllViews()
        page.bricks().forEach { view.bricks.addView(it.getPrototypeView(this)) }
        view.root.scrollTo(0, 0)
    }

    companion object {
        private const val EXTRA_LESSON = "lesson"
        private const val EXTRA_IN_PROJECT = "inProject"
        private val TAG: String = LessonActivity::class.java.simpleName

        fun intent(context: Context, lesson: Lesson, isInProject: Boolean): Intent =
            Intent(context, LessonActivity::class.java)
                .putExtra(EXTRA_LESSON, lesson.id).putExtra(EXTRA_IN_PROJECT, isInProject)

        private fun textOf(context: Context, page: Page) = emphasize(context, page.text, page.names)
    }
}

/** A text in which the names of buttons and other things of the app are bold. */
internal fun emphasize(context: Context, text: Int, names: List<Int>): CharSequence {
    if (names.isEmpty()) {
        return context.getString(text)
    }
    // The button for the size is the only one that shows its name with a capital letter.
    val labels = names.map { context.getString(it).let { name -> if (it == R.string.formula_editor_object_size) name.capitalized() else name } }
    val marked = context.getString(text, *labels.map { "$START$it$END" }.toTypedArray())
    val result = SpannableStringBuilder()
    marked.split(START).forEachIndexed { index, part ->
        val from = result.length
        result.append(part.replace(END.toString(), ""))
        if (index > 0) {
            result.setSpan(StyleSpan(Typeface.BOLD), from, from + part.indexOf(END), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }
    return result
}

// These characters never appear in a text.
private const val START = '\u0001'
private const val END = '\u0002'

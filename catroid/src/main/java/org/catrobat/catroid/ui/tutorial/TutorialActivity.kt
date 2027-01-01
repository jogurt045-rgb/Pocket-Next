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
import android.os.Bundle
import android.view.View
import org.catrobat.catroid.R
import org.catrobat.catroid.databinding.ActivityTutorialBinding
import org.catrobat.catroid.databinding.ItemTutorialLessonBinding
import org.catrobat.catroid.ui.BaseActivity
import org.catrobat.catroid.ui.world.WorldEditorActivity

/** The list of all lessons about 3D games. */
class TutorialActivity : BaseActivity() {
    private lateinit var binding: ActivityTutorialBinding
    private val rows = ArrayList<ItemTutorialLessonBinding>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (isFinishing) {
            return
        }
        binding = ActivityTutorialBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(findViewById(R.id.toolbar))
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setTitle(R.string.tutorial)
        binding.practice.setOnClickListener { startActivity(WorldEditorActivity.practice(this)) }
        LESSONS.forEachIndexed(::addLesson)
    }

    private fun addLesson(index: Int, lesson: Lesson) {
        val row = ItemTutorialLessonBinding.inflate(layoutInflater, binding.lessons, true)
        row.icon.setImageResource(lesson.icon)
        row.title.text = "${index + 1}. ${getString(lesson.title)}"
        row.summary.setText(lesson.summary)
        row.root.setOnClickListener { startActivity(LessonActivity.intent(this, lesson, isInProject())) }
        rows.add(row)
    }

    private fun isInProject() = intent.getBooleanExtra(EXTRA_IN_PROJECT, false)

    override fun onResume() {
        super.onResume()
        if (!::binding.isInitialized) {
            return
        }
        val progress = TutorialProgress(this)
        rows.zip(LESSONS).forEach { (row, lesson) ->
            row.done.visibility = if (progress.isDone(lesson)) View.VISIBLE else View.INVISIBLE
        }
        binding.progressText.text = getString(R.string.tutorial_progress, progress.count(), LESSONS.size)
        binding.progress.max = LESSONS.size
        binding.progress.setProgressCompat(progress.count(), true)
    }

    companion object {
        private const val EXTRA_IN_PROJECT = "inProject"

        /** From a project, a lesson can also lead to the files of the project. */
        fun intent(context: Context, isInProject: Boolean): Intent =
            Intent(context, TutorialActivity::class.java).putExtra(EXTRA_IN_PROJECT, isInProject)
    }
}

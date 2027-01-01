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
package org.catrobat.catroid.ui.world

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.content.res.AppCompatResources
import com.badlogic.gdx.graphics.Color
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.R
import org.catrobat.catroid.databinding.ActivityWorldEditorBinding
import org.catrobat.catroid.projectfiles.ProjectFiles
import org.catrobat.catroid.stage.three.messageOf
import org.catrobat.catroid.three.Appearance
import org.catrobat.catroid.three.Placement
import org.catrobat.catroid.three.SceneContent
import org.catrobat.catroid.three.SceneFile
import org.catrobat.catroid.three.editor.EditMode
import org.catrobat.catroid.three.editor.Editor3D
import org.catrobat.catroid.three.editor.EditorLook
import org.catrobat.catroid.three.editor.EditorState
import org.catrobat.catroid.three.model.ModelException
import org.catrobat.catroid.three.model.Shape
import org.catrobat.catroid.ui.BaseActivity
import org.catrobat.catroid.ui.ProjectFilesActivity
import org.catrobat.catroid.ui.tutorial.EditorGuide
import org.catrobat.catroid.ui.tutorial.TutorialActivity
import org.catrobat.catroid.utils.ToastUtil
import org.catrobat.catroid.utils.setVisibleOrGone
import org.catrobat.paintroid.colorpicker.ColorPickerDialog
import org.catrobat.paintroid.colorpicker.OnColorPickedListener
import org.koin.android.ext.android.inject
import java.io.File
import java.io.IOException
import java.util.Locale

/** Lets the user place the 3D objects of a scene with the fingers. Everything is saved on its own. */
open class WorldEditorActivity : BaseActivity(), WorldEditorFragment.Host {
    private val projectManager: ProjectManager by inject()
    private lateinit var binding: ActivityWorldEditorBinding

    /** Nothing is saved without a directory. */
    private var directory: File? = null

    /** In the practice one tries the editor out, and nothing of a project is changed. */
    private val isPractice get() = intent.getBooleanExtra(EXTRA_PRACTICE, false)
    private var guide: EditorGuide? = null
    private var state = EditorState()

    /** What was changed since the last time it was saved. */
    private var unsaved: SceneContent? = null
    private var isFirstChange = true

    override lateinit var startContent: SceneContent
        protected set
    override val editorBackground: Color
        get() = toGdx(MaterialColors.getColor(binding.root, com.google.android.material.R.attr.colorSurfaceDim))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(null)
        val scene = projectManager.currentlyEditedScene.takeUnless { isPractice }
        if (isFinishing || !isPractice && (projectManager.currentProject == null || scene == null)) {
            finish()
            return
        }
        directory = scene?.directory
        startContent = scene?.let { SceneFile(it.directory).load() } ?: SceneContent(sky = SKY.cpy())
        binding = ActivityWorldEditorBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(findViewById(R.id.toolbar))
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setTitle(if (isPractice) R.string.tutorial_practice_title else R.string.three_editor)
        supportActionBar?.subtitle = scene?.name?.takeIf { projectManager.currentProject.sceneList.size > 1 }
        setUpButtons()
        show(state)
        showEditor()
        if (isPractice) {
            guide = EditorGuide(binding.guide, binding.root, startContent)
        }
    }

    protected open fun showEditor() {
        supportFragmentManager.beginTransaction().replace(R.id.world_container, WorldEditorFragment()).commit()
    }

    private fun edit(action: (Editor3D) -> Unit) {
        (supportFragmentManager.findFragmentById(R.id.world_container) as? WorldEditorFragment)?.edit(action)
    }

    private fun setUpButtons() {
        binding.addObject.setOnClickListener { askWhatToAdd() }
        binding.selectedObject.setOnClickListener { askWhatToSelect() }
        binding.editModes.addOnButtonCheckedListener { _, id, isChecked ->
            if (isChecked) {
                val mode = when (id) {
                    R.id.mode_turn -> EditMode.TURN
                    R.id.mode_size -> EditMode.SIZE
                    else -> EditMode.MOVE
                }
                edit { it.mode = mode }
            }
        }
        binding.showMe.setOnClickListener { startActivity(practice(this)) }
        binding.modeSize.text = getString(R.string.formula_editor_object_size).capitalized()
        binding.snapToGrid.addOnCheckedChangeListener { _, isChecked -> edit { it.isSnapping = isChecked } }
        binding.dropObject.setOnClickListener { edit(Editor3D::drop) }
        binding.duplicateObject.setOnClickListener { edit(Editor3D::duplicate) }
        binding.deleteObject.setOnClickListener { edit(Editor3D::delete) }
        binding.editObject.setOnClickListener { state.selected?.let(::editExactly) }
        listOf(binding.snapToGrid, binding.dropObject, binding.duplicateObject, binding.deleteObject, binding.editObject)
            .forEach { it.tooltipText = it.contentDescription }
    }

    // What the editor reports

    override fun onEditorChanged(state: EditorState, content: SceneContent) = runOnUiThread {
        // The first report is about what was loaded.
        if (!isFirstChange && content != startContent) {
            unsaved = content
        }
        isFirstChange = false
        show(state)
        guide?.onChanged(content, state.canRedo)
    }

    override fun onEditorLook(look: EditorLook) {
        val guide = guide ?: return
        runOnUiThread { if (look == EditorLook.TURNED) guide.onTurned() else guide.onZoomed() }
    }

    fun show(state: EditorState) {
        this.state = state
        val selected = state.selected
        binding.worldHint.setVisibleOrGone(state.ids.isEmpty() && !isPractice)
        binding.selectedObject.setVisibleOrGone(state.ids.isNotEmpty())
        binding.selectedObject.text = selected?.id ?: "…"
        listOf(binding.dropObject, binding.duplicateObject, binding.deleteObject, binding.editObject).forEach {
            it.isEnabled = selected != null
            it.alpha = if (selected != null) 1f else INACTIVE
        }
        invalidateOptionsMenu()
    }

    override fun onProblem(problem: ModelException.Problem?, detail: String) = runOnUiThread {
        ToastUtil.showError(this, messageOf(this, problem, detail))
    }

    override fun exit() = Unit

    // Choosing

    private class Choice(val label: String, val icon: Int, val action: () -> Unit)

    private fun choose(title: Int, choices: List<Choice>) {
        val adapter = object : ArrayAdapter<Choice>(this, R.layout.item_choice_3d, choices) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val view = (convertView ?: layoutInflater.inflate(R.layout.item_choice_3d, parent, false)) as TextView
                view.text = choices[position].label
                view.setCompoundDrawablesRelative(iconOf(choices[position].icon), null, null, null)
                return view
            }
        }
        MaterialAlertDialogBuilder(this).setTitle(title)
            .setAdapter(adapter) { _, position -> choices[position].action() }
            .setNegativeButton(R.string.cancel, null).show()
    }

    private fun iconOf(id: Int): Drawable? = AppCompatResources.getDrawable(this, id)?.mutate()?.apply {
        setTint(MaterialColors.getColor(binding.root, androidx.appcompat.R.attr.colorPrimary))
        val size = resources.getDimensionPixelSize(R.dimen.choice_icon_size)
        setBounds(0, 0, size, size)
    }

    private fun askWhatToAdd() {
        val files = ProjectFiles.ofCurrentProject()?.list().orEmpty().filter { it.isModel }.map { file ->
            Choice("${file.id} (${file.name})", R.drawable.ic_file) { edit { it.add(Appearance(file.id), file.id) } }
        }
        val shapes = Shape.entries.map { shape ->
            val name = getString(nameOf(shape))
            Choice(name, R.drawable.ic_three_pos) { edit { it.add(Appearance(shape), name) } }
        }
        val more = Choice(getString(R.string.project_files), R.drawable.ic_plus, ::showProjectFiles)
        choose(R.string.three_add, files + shapes + listOfNotNull(more.takeUnless { isPractice }))
    }

    private fun nameOf(shape: Shape) = when (shape) {
        Shape.CUBE -> R.string.three_cube
        Shape.SPHERE -> R.string.three_sphere
        Shape.CYLINDER -> R.string.three_cylinder
        Shape.CONE -> R.string.three_cone
        Shape.GROUND -> R.string.three_ground
    }

    private fun askWhatToSelect() = choose(R.string.three_object, state.ids.map { id ->
        Choice(id, R.drawable.ic_three_pos) {
            edit {
                it.select(id)
                it.showSelected()
            }
        }
    })

    private fun showProjectFiles() = startActivity(Intent(this, ProjectFilesActivity::class.java))

    private fun editExactly(placement: Placement) {
        Object3DDialog(this, placement, state.animations, state.ids - placement.id) { changed ->
            edit { it.replaceSelected(changed) }
        }.show()
    }

    // The menu

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_world_editor, menu)
        return true
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        menu.findItem(R.id.undo).apply {
            isEnabled = state.canUndo
            setIcon(if (state.canUndo) R.drawable.icon_undo else R.drawable.icon_undo_disabled)
        }
        menu.findItem(R.id.redo).apply {
            isEnabled = state.canRedo
            setIcon(if (state.canRedo) R.drawable.icon_redo else R.drawable.icon_redo_disabled)
        }
        listOf(R.id.project_files, R.id.tutorial).forEach { menu.findItem(it).isVisible = !isPractice }
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            android.R.id.home -> finish()
            R.id.undo -> edit(Editor3D::undo)
            R.id.redo -> edit(Editor3D::redo)
            R.id.three_use_view -> edit(Editor3D::useViewAsStart)
            R.id.three_show_all -> edit(Editor3D::showStart)
            R.id.three_sky -> changeSky()
            R.id.project_files -> showProjectFiles()
            R.id.tutorial -> startActivity(TutorialActivity.intent(this, true))
            else -> return super.onOptionsItemSelected(item)
        }
        return true
    }

    /** Choosing a color fills the sky, and a fully transparent one shows the background of the scene again. */
    private fun changeSky() = pickColor(this, SKY) { color -> edit { it.setSky(color.takeIf { sky -> sky.a > 0f }) } }

    // Saving

    override fun onPause() {
        save()
        super.onPause()
    }

    override fun onDestroy() {
        guide?.close()
        super.onDestroy()
    }

    private fun save() {
        val content = unsaved ?: return
        val directory = directory ?: return
        try {
            SceneFile(directory).save(content)
            unsaved = null
            projectManager.currentProject?.let { projectManager.changedProject(it.name) }
        } catch (exception: IOException) {
            Log.e(TAG, "Cannot save the 3D objects", exception)
            ToastUtil.showError(this, R.string.project_files_error)
        }
    }

    companion object {
        private const val INACTIVE = 0.4f
        private const val EXTRA_PRACTICE = "practice"
        private val SKY: Color = Color.valueOf("87CEEB")
        private val TAG: String = WorldEditorActivity::class.java.simpleName

        /** An empty world with hints that lead through the editor. */
        fun practice(context: Context): Intent =
            Intent(context, WorldEditorActivity::class.java).putExtra(EXTRA_PRACTICE, true)
    }
}

internal fun String.capitalized() = replaceFirstChar { it.titlecase(Locale.getDefault()) }

internal fun pickColor(activity: AppCompatActivity, color: Color, onPicked: (Color) -> Unit) {
    if (activity.supportFragmentManager.isStateSaved) {
        return
    }
    ColorPickerDialog.newInstance(toAndroid(color), true, false).apply {
        addOnColorPickedListener(object : OnColorPickedListener {
            override fun colorChanged(color: Int) = onPicked(toGdx(color))
        })
        setStyle(androidx.fragment.app.DialogFragment.STYLE_NORMAL, R.style.AlertDialogWithTitle)
    }.show(activity.supportFragmentManager, null)
}

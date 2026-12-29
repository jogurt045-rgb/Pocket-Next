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
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.activity.addCallback
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.Vector3
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.R
import org.catrobat.catroid.databinding.ActivityPositionPickerBinding
import org.catrobat.catroid.stage.three.messageOf
import org.catrobat.catroid.three.Appearance
import org.catrobat.catroid.three.Placement
import org.catrobat.catroid.three.SceneContent
import org.catrobat.catroid.three.SceneFile
import org.catrobat.catroid.three.editor.Editor3D
import org.catrobat.catroid.three.editor.EditorState
import org.catrobat.catroid.three.model.ModelException
import org.catrobat.catroid.three.model.Shape
import org.catrobat.catroid.ui.BaseActivity
import org.catrobat.catroid.ui.SpriteActivity
import org.catrobat.catroid.utils.ToastUtil
import org.koin.android.ext.android.inject
import java.text.DecimalFormat

/** Lets the user choose the position for a brick by moving its object through the 3D world. */
open class PositionPickerActivity : BaseActivity(), WorldEditorFragment.Host {
    private val projectManager: ProjectManager by inject()
    private lateinit var binding: ActivityPositionPickerBinding
    private lateinit var position: Vector3

    override lateinit var startContent: SceneContent
        protected set
    final override lateinit var pinned: Placement
        private set
    override val editorBackground: Color
        get() = toGdx(MaterialColors.getColor(binding.root, com.google.android.material.R.attr.colorSurfaceDim))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(null)
        val scene = projectManager.currentlyEditedScene
        if (isFinishing || projectManager.currentProject == null || scene == null) {
            finish()
            return
        }
        startContent = SceneFile(scene.directory).load()
        pinned = placement()
        position = pinned.position
        binding = ActivityPositionPickerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(findViewById(R.id.toolbar))
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setTitle(R.string.three_position)
        supportActionBar?.subtitle = pinned.id
        binding.snapToGrid.addOnCheckedChangeListener { _, isChecked -> edit { it.isSnapping = isChecked } }
        binding.dropObject.setOnClickListener { edit(Editor3D::drop) }
        listOf(binding.snapToGrid, binding.dropObject).forEach { it.tooltipText = it.contentDescription }
        onBackPressedDispatcher.addCallback(this) { leave() }
        showPosition()
        showEditor()
    }

    /** The object looks like the one that was placed in the editor, unless the brick or a script says something else. */
    private fun placement(): Placement {
        val id = intent.getStringExtra(EXTRA_ID).orEmpty()
        val (x, y, z) = intent.getFloatArrayExtra(EXTRA_POSITION) ?: FloatArray(COORDINATES)
        val shape = Shape.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_SHAPE) }
        val file = intent.getStringExtra(EXTRA_FILE)
        val appearance = if (shape != null || file != null) Appearance(shape, file) else null
        val placed = startContent.objects.firstOrNull { it.id == id }
        val base = if (placed != null && (appearance == null || placed.appearance == appearance)) {
            placed
        } else {
            Placement(id, appearance ?: Appearance(Shape.CUBE))
        }
        return base.copy(position = Vector3(x, y, z))
    }

    protected open fun showEditor() {
        supportFragmentManager.beginTransaction().replace(R.id.world_container, WorldEditorFragment()).commit()
    }

    private fun edit(action: (Editor3D) -> Unit) {
        (supportFragmentManager.findFragmentById(R.id.world_container) as? WorldEditorFragment)?.edit(action)
    }

    override fun onEditorChanged(state: EditorState, content: SceneContent) = runOnUiThread {
        state.selected?.let {
            position = it.position
            showPosition()
        }
    }

    private fun showPosition() {
        val format = DecimalFormat("0.##")
        binding.position.text = listOf("x" to position.x, "y" to position.y, "z" to position.z)
            .joinToString("   ") { (name, value) -> "$name: ${format.format(value)}" }
    }

    override fun onProblem(problem: ModelException.Problem?, detail: String) = runOnUiThread {
        ToastUtil.showError(this, messageOf(this, problem, detail))
    }

    override fun exit() = Unit

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_confirm, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            android.R.id.home -> leave()
            R.id.confirm -> confirm()
            else -> return super.onOptionsItemSelected(item)
        }
        return true
    }

    private fun leave() {
        if (position == pinned.position) {
            finish()
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.formula_editor_discard_changes_dialog_title)
            .setMessage(R.string.formula_editor_discard_changes_dialog_message)
            .setPositiveButton(R.string.save) { _, _ -> confirm() }
            .setNegativeButton(R.string.discard) { _, _ -> finish() }
            .show()
    }

    private fun confirm() {
        val result = Intent()
            .putExtra(SpriteActivity.EXTRA_BRICK_HASH, intent.getIntExtra(SpriteActivity.EXTRA_BRICK_HASH, 0))
            .putExtra(EXTRA_POSITION, floatArrayOf(position.x, position.y, position.z))
        setResult(RESULT_OK, result)
        finish()
    }

    companion object {
        const val EXTRA_POSITION = "position3D"
        private const val EXTRA_ID = "id3D"
        private const val EXTRA_SHAPE = "shape3D"
        private const val EXTRA_FILE = "file3D"
        private const val COORDINATES = 3

        /** Without an [appearance] the object looks the way it was placed in the editor. */
        fun intent(context: Context, id: String, appearance: Appearance?, position: FloatArray): Intent =
            Intent(context, PositionPickerActivity::class.java)
                .putExtra(EXTRA_ID, id)
                .putExtra(EXTRA_SHAPE, appearance?.shape?.name)
                .putExtra(EXTRA_FILE, appearance?.file)
                .putExtra(EXTRA_POSITION, position)
    }
}

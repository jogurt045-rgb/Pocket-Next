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
package org.catrobat.catroid.content.bricks

import android.content.Intent
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.R
import org.catrobat.catroid.content.Scene
import org.catrobat.catroid.content.Scope
import org.catrobat.catroid.content.bricks.Brick.BrickField
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.formulaeditor.InterpretationException
import org.catrobat.catroid.three.Appearance
import org.catrobat.catroid.three.model.Shape
import org.catrobat.catroid.ui.SpriteActivity
import org.catrobat.catroid.ui.UiUtils
import org.catrobat.catroid.ui.fragment.FormulaEditorFragment
import org.catrobat.catroid.ui.world.PositionPickerActivity
import kotlin.math.roundToInt

/** A brick with a position in the 3D world, which can be chosen in the world instead of entering numbers. */
abstract class Visual3DPlacementBrick : FormulaBrick() {

    /** What the brick itself makes the object look like. */
    protected open fun appearance(): Appearance? = null

    fun hasOnlyNumbers(): Boolean = POSITION.all { getFormulaWithBrickField(it).isNumber }

    override fun showFormulaEditorToEditFormula(view: View) {
        val activity = UiUtils.getActivityFromView(view) ?: return
        val isInEditor = activity.supportFragmentManager.findFragmentById(R.id.fragment_container) is FormulaEditorFragment
        val asksHow = getBrickFieldFromTextViewId(view.id) in POSITION && hasOnlyNumbers()
        if (isInEditor || !asksHow) {
            super.showFormulaEditorToEditFormula(view)
        }
        if (!asksHow) {
            return
        }
        val options = arrayOf(R.string.brick_option_place_visually, R.string.brick_context_dialog_formula_edit_brick)
        MaterialAlertDialogBuilder(activity).setItems(options.map(activity::getString).toTypedArray()) { _, option ->
            if (option == 0) {
                placeVisually(activity)
            } else if (!isInEditor) {
                super.showFormulaEditorToEditFormula(view)
            }
        }.show()
    }

    fun placeVisually(activity: AppCompatActivity) {
        val scene = ProjectManager.getInstance().currentlyEditedScene ?: return
        if (activity is SpriteActivity) {
            activity.startActivityForResult(placementIntent(activity, scene), SpriteActivity.REQUEST_CODE_3D_PLACEMENT)
        }
    }

    fun placementIntent(activity: AppCompatActivity, scene: Scene): Intent {
        val isObject = formulaMap.containsKey(BrickField.OBJECT_3D_ID)
        val id = if (isObject) text(BrickField.OBJECT_3D_ID) else activity.getString(R.string.three_camera)
        val appearance = if (isObject) appearance() ?: appearanceInScripts(scene, id) else Appearance(Shape.SPHERE)
        val position = POSITION.map { interpret(it, 0f) { scope -> interpretFloat(scope) } }.toFloatArray()
        return PositionPickerActivity.intent(activity, id, appearance, position)
            .putExtra(SpriteActivity.EXTRA_BRICK_HASH, hashCode())
    }

    /** What the scripts of the [scene] make the object with this ID look like. */
    private fun appearanceInScripts(scene: Scene, id: String): Appearance? {
        val bricks = ArrayList<Brick>()
        scene.spriteList.flatMap { it.scriptList }.forEach { it.addToFlatList(bricks) }
        return bricks.filterIsInstance<Visual3DPlacementBrick>()
            .firstOrNull { it.appearance() != null && it.text(BrickField.OBJECT_3D_ID) == id }?.appearance()
    }

    protected fun text(field: BrickField): String = interpret(field, "") { interpretString(it).orEmpty().trim() }

    private fun <T> interpret(field: BrickField, default: T, action: Formula.(Scope) -> T): T {
        val manager = ProjectManager.getInstance()
        return try {
            getFormulaWithBrickField(field).action(Scope(manager.currentProject, manager.currentSprite, null))
        } catch (exception: InterpretationException) {
            default
        }
    }

    /** Takes over the position that was chosen in the world. */
    fun setPosition(position: FloatArray) = POSITION.zip(position.toList()).forEach { (field, value) ->
        val hundredths = (value * PRECISION).roundToInt()
        val isWhole = hundredths % PRECISION == 0
        val formula = if (isWhole) Formula(hundredths / PRECISION) else Formula(hundredths / PRECISION.toDouble())
        setFormulaWithBrickField(field, formula)
    }

    companion object {
        private const val serialVersionUID = 1L
        private const val PRECISION = 100
        private val POSITION = listOf(BrickField.X_POSITION, BrickField.Y_POSITION, BrickField.Z_POSITION)
    }
}

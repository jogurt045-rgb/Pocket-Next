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

import android.graphics.drawable.GradientDrawable
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Spinner
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.Vector3
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.catrobat.catroid.R
import org.catrobat.catroid.databinding.DialogObject3dBinding
import org.catrobat.catroid.three.Behavior
import org.catrobat.catroid.three.Placement
import org.catrobat.catroid.utils.setVisibleOrGone
import java.math.BigDecimal
import java.math.RoundingMode

/** Lets the user enter the exact ID, place, size and behavior of a 3D object. */
class Object3DDialog(
    private val activity: AppCompatActivity, private val placement: Placement, private val animations: List<String>,
    private val otherIds: List<String>, private val onSaved: (Placement) -> Unit
) {
    private val binding = DialogObject3dBinding.inflate(activity.layoutInflater)
    private var color = Color(placement.color)
    private val behaviors = listOf(
        Behavior.NONE to R.string.three_behavior_none, Behavior.SOLID to R.string.three_behavior_solid,
        Behavior.FALLING to R.string.three_behavior_falling
    )

    fun show(): AlertDialog {
        fill()
        val dialog = MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.three_object)
            .setView(binding.root)
            .setPositiveButton(R.string.ok, null)
            .setNegativeButton(R.string.cancel, null)
            .show()
        // The dialog stays open if the ID cannot be used.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if (save()) {
                dialog.dismiss()
            }
        }
        return dialog
    }

    private fun fill() {
        binding.objectId.setText(placement.id)
        binding.objectSizeLabel.hint = activity.getString(R.string.formula_editor_object_size).capitalized()
        binding.objectSize.setNumber(placement.size)
        fields(placement.position, binding.positionX, binding.positionY, binding.positionZ)
        fields(placement.rotation, binding.rotationX, binding.rotationY, binding.rotationZ)
        fill(binding.objectBehavior, behaviors.map { activity.getString(it.second) }, behaviors.indexOfFirst { it.first == placement.behavior })
        fill(
            binding.objectAnimation, listOf(activity.getString(R.string.three_no_animation)) + animations,
            animations.indexOf(placement.animation) + 1
        )
        binding.animationGroup.setVisibleOrGone(animations.isNotEmpty())
        showColor()
        binding.objectColor.setOnClickListener {
            pickColor(activity, color) {
                color.set(it.r, it.g, it.b, it.a)
                showColor()
            }
        }
    }

    private fun showColor() {
        val size = activity.resources.getDimensionPixelSize(R.dimen.choice_icon_size)
        binding.objectColor.iconTint = null
        binding.objectColor.icon = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setSize(size, size)
            setColor(toAndroid(this@Object3DDialog.color))
            setStroke(1, binding.objectColor.currentTextColor)
        }
    }

    private fun fields(vector: Vector3, x: EditText, y: EditText, z: EditText) {
        x.setNumber(vector.x)
        y.setNumber(vector.y)
        z.setNumber(vector.z)
    }

    private fun fill(spinner: Spinner, labels: List<String>, selected: Int) {
        spinner.adapter = ArrayAdapter(activity, android.R.layout.simple_spinner_item, labels).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinner.setSelection(selected)
    }

    private fun save(): Boolean {
        val id = binding.objectId.text.toString().trim()
        if (id.isEmpty() || id in otherIds) {
            binding.objectId.error = activity.getString(R.string.name_already_exists).takeIf { id.isNotEmpty() } ?: "…"
            return false
        }
        onSaved(
            placement.copy(
                id = id, color = color, size = binding.objectSize.number(placement.size),
                position = vector(placement.position, binding.positionX, binding.positionY, binding.positionZ),
                rotation = vector(placement.rotation, binding.rotationX, binding.rotationY, binding.rotationZ),
                behavior = behaviors[binding.objectBehavior.selectedItemPosition].first,
                animation = animations.getOrNull(binding.objectAnimation.selectedItemPosition - 1).orEmpty()
            )
        )
        return true
    }

    private fun vector(old: Vector3, x: EditText, y: EditText, z: EditText) =
        Vector3(x.number(old.x), y.number(old.y), z.number(old.z))

    private fun EditText.setNumber(value: Float) = setText(
        BigDecimal(value.toDouble()).setScale(DECIMALS, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
    )

    private fun EditText.number(default: Float): Float = text.toString().replace(',', '.').toFloatOrNull() ?: default

    private companion object {
        const val DECIMALS = 3
    }
}

internal fun toAndroid(color: Color): Int = Color.argb8888(color)

internal fun toGdx(color: Int): Color = Color().also { Color.argb8888ToColor(it, color) }

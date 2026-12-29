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

import android.content.Context
import android.view.View
import org.catrobat.catroid.R
import org.catrobat.catroid.content.Sprite
import org.catrobat.catroid.content.actions.ScriptSequenceAction
import org.catrobat.catroid.content.bricks.Brick.BrickField
import org.catrobat.catroid.content.bricks.brickspinner.setUpIdSpinner
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.stage.three.DEFAULT_OBJECT_3D_ID
import org.catrobat.catroid.three.Appearance
import org.catrobat.catroid.three.model.Shape

/** Adds a 3D object with a simple shape. */
class Add3DShapeBrick @JvmOverloads constructor(
    id: Formula = Formula(DEFAULT_OBJECT_3D_ID),
    x: Formula = Formula(0),
    y: Formula = Formula(0),
    z: Formula = Formula(0),
    var shape: String = Shape.CUBE.name
) : Visual3DPlacementBrick() {

    init {
        addAllowedBrickField(BrickField.OBJECT_3D_ID, R.id.brick_add_three_shape_edit_text_id)
        setFormulaWithBrickField(BrickField.OBJECT_3D_ID, id)
        addAllowedBrickField(BrickField.X_POSITION, R.id.brick_add_three_shape_edit_text_x)
        setFormulaWithBrickField(BrickField.X_POSITION, x)
        addAllowedBrickField(BrickField.Y_POSITION, R.id.brick_add_three_shape_edit_text_y)
        setFormulaWithBrickField(BrickField.Y_POSITION, y)
        addAllowedBrickField(BrickField.Z_POSITION, R.id.brick_add_three_shape_edit_text_z)
        setFormulaWithBrickField(BrickField.Z_POSITION, z)
    }

    override fun getViewResource(): Int = R.layout.brick_add_three_shape

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.OBJECT_3D_ID

    override fun getView(context: Context): View {
        super.getView(context)
        val shapeOptions = linkedMapOf(
            Shape.CUBE.name to context.getString(R.string.three_cube),
            Shape.SPHERE.name to context.getString(R.string.three_sphere),
            Shape.CYLINDER.name to context.getString(R.string.three_cylinder),
            Shape.CONE.name to context.getString(R.string.three_cone),
            Shape.GROUND.name to context.getString(R.string.three_ground)
        )
        setUpIdSpinner(R.id.brick_add_three_shape_spinner_shape, view, shapeOptions, shape) {
            shape = it
        }
        return view
    }

    override fun appearance() = Shape.entries.firstOrNull { it.name == shape }?.let(::Appearance)

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val id = getFormulaWithBrickField(BrickField.OBJECT_3D_ID)
        val x = getFormulaWithBrickField(BrickField.X_POSITION)
        val y = getFormulaWithBrickField(BrickField.Y_POSITION)
        val z = getFormulaWithBrickField(BrickField.Z_POSITION)
        sequence.addAction(sprite.actionFactory.createWorldCommandAction(sprite, sequence) {
            world.add(text(id), Appearance(Shape.valueOf(shape)))?.position?.set(number(x), number(y), number(z))
        })
    }

    companion object {
        private const val serialVersionUID = 1L
    }
}

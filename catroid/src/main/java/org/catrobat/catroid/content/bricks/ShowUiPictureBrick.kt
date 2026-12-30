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
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.R
import org.catrobat.catroid.common.LookData
import org.catrobat.catroid.common.Nameable
import org.catrobat.catroid.content.Sprite
import org.catrobat.catroid.content.actions.ScriptSequenceAction
import org.catrobat.catroid.content.bricks.Brick.BrickField
import org.catrobat.catroid.content.bricks.brickspinner.BrickSpinner
import org.catrobat.catroid.content.bricks.brickspinner.NewOption
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.stage.joystick.JoystickPictureFile
import org.catrobat.catroid.stage.ui.UiKind
import org.catrobat.catroid.ui.SpriteActivity
import org.catrobat.catroid.ui.UiUtils
import org.catrobat.catroid.ui.recyclerview.dialog.dialoginterface.NewItemInterface

/** Shows one of the looks of the object as a picture that can be tapped like a button. */
class ShowUiPictureBrick @JvmOverloads constructor(
    var look: LookData? = null,
    id: Formula = Formula("picture"),
    x: Formula = Formula(0),
    y: Formula = Formula(0)
) : VisualPlacementBrick(), BrickSpinner.OnItemSelectedListener<LookData>, NewItemInterface<LookData> {
    @Transient
    private var spinner: BrickSpinner<LookData>? = null

    init {
        addAllowedBrickField(BrickField.UI_ID, R.id.brick_show_ui_picture_edit_text_id)
        setFormulaWithBrickField(BrickField.UI_ID, id)
        addAllowedBrickField(BrickField.X_POSITION, R.id.brick_show_ui_picture_edit_text_x)
        setFormulaWithBrickField(BrickField.X_POSITION, x)
        addAllowedBrickField(BrickField.Y_POSITION, R.id.brick_show_ui_picture_edit_text_y)
        setFormulaWithBrickField(BrickField.Y_POSITION, y)
    }

    override fun clone(): Brick {
        val clone = super.clone() as ShowUiPictureBrick
        clone.spinner = null
        return clone
    }

    override fun getViewResource(): Int = R.layout.brick_show_ui_picture

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.UI_ID

    override fun getXBrickField() = BrickField.X_POSITION

    override fun getYBrickField() = BrickField.Y_POSITION

    override fun getXEditTextId(): Int = R.id.brick_show_ui_picture_edit_text_x

    override fun getYEditTextId(): Int = R.id.brick_show_ui_picture_edit_text_y

    override fun getView(context: Context): View {
        super.getView(context)
        val items = ArrayList<Nameable>()
        items.add(NewOption(context.getString(R.string.new_option)))
        items.addAll(ProjectManager.getInstance().currentSprite.lookList)
        spinner = BrickSpinner<LookData>(R.id.brick_show_ui_picture_spinner_look, view, items).also {
            it.setOnItemSelectedListener(this)
            it.setSelection(look)
        }
        return view
    }

    override fun onNewOptionSelected(spinnerId: Int?) {
        val activity = UiUtils.getActivityFromView(view) as? SpriteActivity ?: return
        activity.registerOnNewLookListener(this)
        activity.handleAddLookButton()
    }

    override fun addItem(item: LookData) {
        spinner?.add(item)
        spinner?.setSelection(item)
    }

    override fun onItemSelected(spinnerId: Int?, item: LookData?) {
        look = item
    }

    override fun onEditOptionSelected(spinnerId: Int?) = Unit

    override fun onStringOptionSelected(spinnerId: Int?, string: String?) = Unit

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val picture = look
        val id = getFormulaWithBrickField(BrickField.UI_ID)
        val x = getFormulaWithBrickField(BrickField.X_POSITION)
        val y = getFormulaWithBrickField(BrickField.Y_POSITION)
        sequence.addAction(sprite.actionFactory.createUiCommandAction(sprite, sequence) {
            if (picture != null && picture in sprite.lookList) {
                ui.show(text(id), UiKind.PICTURE, number(x), number(y)) {
                    this.picture = JoystickPictureFile(picture.file)
                }
            }
        })
    }

    companion object {
        private const val serialVersionUID = 1L
    }
}

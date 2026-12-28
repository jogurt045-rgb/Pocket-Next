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

import org.catrobat.catroid.R
import org.catrobat.catroid.content.Sprite
import org.catrobat.catroid.content.actions.ScriptSequenceAction
import org.catrobat.catroid.content.bricks.Brick.BrickField
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.projectfiles.DEFAULT_VIDEO_ID

/** Sets where a video is shown and how big it is. */
class PlaceVideoBrick @JvmOverloads constructor(
    id: Formula = Formula(DEFAULT_VIDEO_ID),
    x: Formula = Formula(0),
    y: Formula = Formula(0),
    size: Formula = Formula(DEFAULT_SIZE)
) : FormulaBrick() {

    init {
        addAllowedBrickField(BrickField.VIDEO_ID, R.id.brick_place_video_edit_text_id)
        setFormulaWithBrickField(BrickField.VIDEO_ID, id)
        addAllowedBrickField(BrickField.X_POSITION, R.id.brick_place_video_edit_text_x)
        setFormulaWithBrickField(BrickField.X_POSITION, x)
        addAllowedBrickField(BrickField.Y_POSITION, R.id.brick_place_video_edit_text_y)
        setFormulaWithBrickField(BrickField.Y_POSITION, y)
        addAllowedBrickField(BrickField.SIZE, R.id.brick_place_video_edit_text_size)
        setFormulaWithBrickField(BrickField.SIZE, size)
    }

    override fun getViewResource(): Int = R.layout.brick_place_video

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.VIDEO_ID

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val id = getFormulaWithBrickField(BrickField.VIDEO_ID)
        val x = getFormulaWithBrickField(BrickField.X_POSITION)
        val y = getFormulaWithBrickField(BrickField.Y_POSITION)
        val size = getFormulaWithBrickField(BrickField.SIZE)
        sequence.addAction(sprite.actionFactory.createVideoCommandAction(sprite, sequence, id) {
            controller.place(videoId, number(x), number(y), number(size))
        })
    }

    companion object {
        private const val serialVersionUID = 1L
        private const val DEFAULT_SIZE = 100
    }
}

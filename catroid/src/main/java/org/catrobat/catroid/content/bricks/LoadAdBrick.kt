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
import org.catrobat.catroid.ads.AdKind
import org.catrobat.catroid.ads.AdMob
import org.catrobat.catroid.ads.StageAds
import org.catrobat.catroid.content.Sprite
import org.catrobat.catroid.content.actions.ScriptSequenceAction
import org.catrobat.catroid.content.bricks.Brick.BrickField
import org.catrobat.catroid.content.bricks.brickspinner.setUpIdSpinner
import org.catrobat.catroid.formulaeditor.Formula

class LoadAdBrick @JvmOverloads constructor(
    unit: Formula = Formula(AdMob.TEST),
    var kind: String = AdKind.FULL_SCREEN.name
) : FormulaBrick() {

    init {
        addAllowedBrickField(BrickField.AD_UNIT_ID, R.id.brick_load_ad_edit_text_unit)
        setFormulaWithBrickField(BrickField.AD_UNIT_ID, unit)
    }

    override fun getViewResource(): Int = R.layout.brick_load_ad

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.AD_UNIT_ID

    override fun getView(context: Context): View {
        super.getView(context)
        val kindOptions = linkedMapOf(
            AdKind.FULL_SCREEN.name to context.getString(R.string.ad_full_screen),
            AdKind.REWARDED.name to context.getString(R.string.ad_rewarded)
        )
        setUpIdSpinner(R.id.brick_load_ad_spinner_kind, view, kindOptions, kind) { kind = it }
        return view
    }

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val unit = getFormulaWithBrickField(BrickField.AD_UNIT_ID)
        val kind = kind
        sequence.addAction(sprite.actionFactory.createStageTaskAction(sprite, sequence) {
            StageAds.controller.load(AdKind.fromId(kind), text(unit))
            null
        })
    }

    companion object {
        private const val serialVersionUID = 1L
    }
}

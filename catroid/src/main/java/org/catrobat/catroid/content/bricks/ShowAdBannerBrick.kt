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
import org.catrobat.catroid.ads.AdMob
import org.catrobat.catroid.ads.StageAds
import org.catrobat.catroid.content.Sprite
import org.catrobat.catroid.content.actions.ScriptSequenceAction
import org.catrobat.catroid.content.bricks.Brick.BrickField
import org.catrobat.catroid.content.bricks.brickspinner.setUpIdSpinner
import org.catrobat.catroid.formulaeditor.Formula

class ShowAdBannerBrick @JvmOverloads constructor(
    unit: Formula = Formula(AdMob.TEST),
    var place: String = BOTTOM
) : FormulaBrick() {

    init {
        addAllowedBrickField(BrickField.AD_UNIT_ID, R.id.brick_show_ad_banner_edit_text_unit)
        setFormulaWithBrickField(BrickField.AD_UNIT_ID, unit)
    }

    override fun getViewResource(): Int = R.layout.brick_show_ad_banner

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.AD_UNIT_ID

    override fun getView(context: Context): View {
        super.getView(context)
        val placeOptions = linkedMapOf(
            BOTTOM to context.getString(R.string.ad_bottom),
            TOP to context.getString(R.string.ad_top)
        )
        setUpIdSpinner(R.id.brick_show_ad_banner_spinner_place, view, placeOptions, place) { place = it }
        return view
    }

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val unit = getFormulaWithBrickField(BrickField.AD_UNIT_ID)
        val place = place
        sequence.addAction(sprite.actionFactory.createStageTaskAction(sprite, sequence) {
            StageAds.controller.showBanner(text(unit), place == TOP)
            null
        })
    }

    companion object {
        private const val serialVersionUID = 1L

        /** Stable IDs that projects store. */
        const val BOTTOM = "BOTTOM"
        const val TOP = "TOP"
    }
}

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
import org.catrobat.catroid.ads.AdAudience
import org.catrobat.catroid.ads.AdMob
import org.catrobat.catroid.ads.StageAds
import org.catrobat.catroid.content.Sprite
import org.catrobat.catroid.content.actions.ScriptSequenceAction
import org.catrobat.catroid.content.bricks.Brick.BrickField
import org.catrobat.catroid.content.bricks.brickspinner.setUpIdSpinner
import org.catrobat.catroid.formulaeditor.Formula

class SetUpAdMobBrick @JvmOverloads constructor(
    appId: Formula = Formula(AdMob.TEST),
    var audience: String = AdAudience.CHILDREN.name
) : FormulaBrick() {

    init {
        addAllowedBrickField(BrickField.AD_APP_ID, R.id.brick_set_up_admob_edit_text_app_id)
        setFormulaWithBrickField(BrickField.AD_APP_ID, appId)
    }

    override fun getViewResource(): Int = R.layout.brick_set_up_admob

    override fun getDefaultBrickField(): Brick.FormulaField = BrickField.AD_APP_ID

    override fun getView(context: Context): View {
        super.getView(context)
        val audienceOptions = linkedMapOf(
            AdAudience.CHILDREN.name to context.getString(R.string.ad_children),
            AdAudience.EVERYONE.name to context.getString(R.string.ad_everyone)
        )
        setUpIdSpinner(R.id.brick_set_up_admob_spinner_audience, view, audienceOptions, audience) { audience = it }
        return view
    }

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        val appId = getFormulaWithBrickField(BrickField.AD_APP_ID)
        val audience = audience
        sequence.addAction(sprite.actionFactory.createStageTaskAction(sprite, sequence) {
            StageAds.controller.setUp(text(appId), AdAudience.fromId(audience))
            StageAds.explainTestAds()
            null
        })
    }

    companion object {
        private const val serialVersionUID = 1L
    }
}

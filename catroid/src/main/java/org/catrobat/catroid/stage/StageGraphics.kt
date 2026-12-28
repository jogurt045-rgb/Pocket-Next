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
package org.catrobat.catroid.stage

import com.badlogic.gdx.Application
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import org.catrobat.catroid.content.LookShader

/**
 * Things on the graphics chip that everything on the stage can share. Creating them compiles a
 * program for the chip, which takes far longer than drawing a picture of the stage.
 */
object StageGraphics {
    private var app: Application? = null
    private var shader: LookShader? = null
    private var batch: SpriteBatch? = null

    /** The batch for pictures which formulas look at. It must not be in use at the call. */
    @JvmStatic
    fun getDetectionBatch(): SpriteBatch {
        forgetEarlierStage()
        return batch ?: SpriteBatch().also { batch = it }
    }

    /** Lets [target] draw with the [brightness] and the [hue] of a look. */
    @JvmStatic
    fun useLookShader(target: Batch, brightness: Float, hue: Float) {
        forgetEarlierStage()
        val current = shader ?: LookShader().also { shader = it }
        // What waits in the batch belongs to the values before.
        target.flush()
        current.setValues(brightness, hue)
        target.shader = current
    }

    @JvmStatic
    fun dispose(stageApp: Application?) {
        if (app !== stageApp) {
            return
        }
        shader?.dispose()
        batch?.dispose()
        shader = null
        batch = null
        app = null
    }

    private fun forgetEarlierStage() {
        if (app !== Gdx.app) {
            app = Gdx.app
            shader = null
            batch = null
        }
    }
}

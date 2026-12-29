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
package org.catrobat.catroid.test.three

import com.badlogic.gdx.Application
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Graphics
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.utils.GdxNativesLoader
import org.catrobat.catroid.three.Appearance
import org.catrobat.catroid.three.ModelSource
import org.catrobat.catroid.three.World3D
import org.catrobat.catroid.three.model.LoadedModel
import org.catrobat.catroid.three.model.ModelFiles
import org.catrobat.catroid.three.model.ModelFormats
import org.catrobat.catroid.three.model.Models
import org.junit.rules.ExternalResource
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import java.io.File

/** Models can be loaded without a display: the graphics chip just does nothing. */
class NoGraphics : ExternalResource() {
    private var gl: GL20? = null
    private var gl20: GL20? = null
    private var graphics: Graphics? = null
    private var app: Application? = null

    init {
        // Tests may create a world in their fields, before the rule is applied.
        GdxNativesLoader.load()
    }

    override fun before() {
        gl = Gdx.gl
        gl20 = Gdx.gl20
        graphics = Gdx.graphics
        app = Gdx.app
        Gdx.graphics = mock(Graphics::class.java)
        Gdx.app = mock(Application::class.java)
        `when`(Gdx.app.type).thenReturn(Application.ApplicationType.Android)
        Gdx.gl20 = mock(GL20::class.java)
        Gdx.gl = Gdx.gl20
    }

    override fun after() {
        Gdx.gl = gl
        Gdx.gl20 = gl20
        Gdx.graphics = graphics
        Gdx.app = app
    }
}

object Samples {
    private const val BONES = 48

    fun file(name: String) = File(checkNotNull(javaClass.classLoader?.getResource("three/$name")).toURI())

    fun load(name: String, bones: Int = BONES): LoadedModel =
        load(file(name), { sibling -> file(name).resolveSibling(sibling).takeIf { it.exists() }?.readBytes() }, bones)

    fun load(file: File, siblings: ModelFiles, bones: Int = BONES): LoadedModel =
        Models.load(ModelFormats.open(file.name, file, siblings), bones)

    fun world() = World3D(ModelSource(::shapeOnly))

    private fun shapeOnly(appearance: Appearance) = appearance.shape?.let(Models::create)
}

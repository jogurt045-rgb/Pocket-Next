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
package org.catrobat.catroid.stage.three

import org.catrobat.catroid.content.Project
import org.catrobat.catroid.content.bricks.Brick
import org.catrobat.catroid.content.bricks.Brick.BrickField
import org.catrobat.catroid.content.bricks.FormulaBrick
import org.catrobat.catroid.three.SceneFile

/** Whether [project] shows 3D objects, because they were placed in the editor or a brick names one. */
fun usesWorld3D(project: Project): Boolean = project.sceneList.any { scene ->
    scene.directory?.let { SceneFile(it).exists() } == true || scene.spriteList
        .flatMap { sprite -> sprite.scriptList }
        .any { script ->
            mutableListOf<Brick>().also { script.addToFlatList(it) }
                .any { it is FormulaBrick && it.formulaMap.containsKey(BrickField.OBJECT_3D_ID) }
        }
}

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

import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.content.Scene
import org.catrobat.catroid.content.Scope
import org.catrobat.catroid.content.bricks.Brick.BrickField
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.formulaeditor.InterpretationException
import org.catrobat.catroid.three.Appearance
import org.catrobat.catroid.three.SceneFile

/** What a formula of a brick stands for while the project is edited. */
internal fun <T> FormulaBrick.interpret(field: BrickField, default: T, action: Formula.(Scope) -> T): T {
    val manager = ProjectManager.getInstance()
    return try {
        getFormulaWithBrickField(field).action(Scope(manager.currentProject, manager.currentSprite, null))
    } catch (exception: InterpretationException) {
        default
    }
}

internal fun FormulaBrick.textOf(field: BrickField): String = interpret(field, "") { interpretString(it).orEmpty().trim() }

/** What the scripts of the [scene] make the object with this ID look like. */
internal fun appearancesInScripts(scene: Scene, id: String): List<Appearance> {
    val bricks = ArrayList<Brick>()
    scene.spriteList.flatMap { it.scriptList }.forEach { it.addToFlatList(bricks) }
    return bricks.filterIsInstance<Visual3DPlacementBrick>()
        .filter { it.textOf3DId() == id }.mapNotNull { it.appearance() }
}

private fun FormulaBrick.textOf3DId(): String? =
    if (formulaMap.containsKey(BrickField.OBJECT_3D_ID)) textOf(BrickField.OBJECT_3D_ID) else null

/** Everything that the object with this ID can look like: from the 3D editor, from scripts, or as a copy. */
internal fun appearancesOf(scene: Scene, id: String): Set<Appearance> {
    val bricks = ArrayList<Brick>()
    scene.spriteList.flatMap { it.scriptList }.forEach { it.addToFlatList(bricks) }
    val copies = bricks.filterIsInstance<Copy3DObjectBrick>()
        .groupBy({ it.textOf(BrickField.SECOND_OBJECT_3D_ID) }, { it.textOf(BrickField.OBJECT_3D_ID) })
    val ids = linkedSetOf(id)
    val open = ArrayDeque(ids)
    while (open.isNotEmpty()) {
        copies[open.removeFirst()].orEmpty().filter(ids::add).forEach(open::add)
    }
    val placed = SceneFile(scene.directory).load().objects.filter { it.id in ids }.map { it.appearance }
    return placed.toSet() + ids.flatMap { appearancesInScripts(scene, it) }
}

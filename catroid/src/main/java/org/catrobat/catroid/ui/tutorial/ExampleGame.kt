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
package org.catrobat.catroid.ui.tutorial

import android.content.Context
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.Vector3
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.R
import org.catrobat.catroid.common.FlavoredConstants
import org.catrobat.catroid.content.Project
import org.catrobat.catroid.content.Script
import org.catrobat.catroid.content.Sprite
import org.catrobat.catroid.content.StartScript
import org.catrobat.catroid.content.WhenTouchDownScript
import org.catrobat.catroid.content.bricks.Brick
import org.catrobat.catroid.content.bricks.ChangeVariableBrick
import org.catrobat.catroid.content.bricks.Follow3DObjectBrick
import org.catrobat.catroid.content.bricks.Jump3DObjectBrick
import org.catrobat.catroid.content.bricks.Move3DWithJoystickBrick
import org.catrobat.catroid.content.bricks.NoteBrick
import org.catrobat.catroid.content.bricks.Remove3DObjectBrick
import org.catrobat.catroid.content.bricks.Set3DGraphicsBrick
import org.catrobat.catroid.content.bricks.SetVariableBrick
import org.catrobat.catroid.content.bricks.ShowTextColorSizeAlignmentBrick
import org.catrobat.catroid.content.bricks.WaitUntilBrick
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.formulaeditor.UserVariable
import org.catrobat.catroid.io.XstreamSerializer
import org.catrobat.catroid.three.Appearance
import org.catrobat.catroid.three.Behavior
import org.catrobat.catroid.three.FollowMode
import org.catrobat.catroid.three.Placement
import org.catrobat.catroid.three.SceneContent
import org.catrobat.catroid.three.SceneFile
import org.catrobat.catroid.three.model.Shape
import org.catrobat.catroid.ui.recyclerview.util.UniqueNameProvider
import org.catrobat.catroid.utils.FileMetaDataExtractor
import java.io.File
import java.io.IOException

/** The small 3D game of the last lesson: a hero, boxes, coins and a score. It uses only what the lessons explain. */
class ExampleGame(private val context: Context) {
    private val hero = context.getString(R.string.tutorial_game_hero)

    /** Creates the game as a new project and opens it. */
    @Throws(IOException::class)
    fun create(projectManager: ProjectManager): Project {
        projectManager.createNewEmptyProject(unusedName(), true, false)
        val project = projectManager.currentProject
        val scene = project.defaultScene
        addScripts(project)
        SceneFile(scene.directory.apply { mkdirs() }).save(world())
        if (!XstreamSerializer.getInstance().saveProject(project)) {
            throw IOException("Cannot save ${project.name}")
        }
        return project
    }

    private fun unusedName(): String {
        val names = object : UniqueNameProvider() {
            override fun isUnique(newName: String) = !File(
                FlavoredConstants.DEFAULT_ROOT_DIRECTORY,
                FileMetaDataExtractor.encodeSpecialCharsForFileSystem(newName)
            ).exists()
        }
        return names.getUniqueName(context.getString(R.string.tutorial_game_name), null)
    }

    private fun coin(number: Int) = context.getString(R.string.tutorial_game_coin, number)

    internal fun world(): SceneContent {
        val ground = Placement(
            context.getString(R.string.three_ground), Appearance(Shape.GROUND), color = Color.valueOf("7CC36A"), behavior = Behavior.SOLID
        )
        val player = Placement(
            hero, Appearance(Shape.SPHERE), Vector3(0f, 0f, START), size = HERO_SIZE, color = Color.valueOf("FF7043"),
            behavior = Behavior.FALLING
        )
        val boxes = BOXES.mapIndexed { index, (position, size) ->
            Placement(
                context.getString(R.string.tutorial_game_box, index + 1), Appearance(Shape.CUBE), position, size = size,
                color = Color.valueOf("B98352"), behavior = Behavior.SOLID
            )
        }
        val coins = COINS.mapIndexed { index, position ->
            Placement(coin(index + 1), Appearance(Shape.SPHERE), position, size = COIN_SIZE, color = Color.valueOf("FFC928"))
        }
        return SceneContent(
            listOf(ground, player) + boxes + coins, Vector3(0f, CAMERA_HEIGHT, START + CAMERA_DISTANCE), Vector3(0f, 1f, START),
            Color.valueOf("87CEEB")
        )
    }

    private fun addScripts(project: Project) {
        val score = UserVariable(context.getString(R.string.tutorial_game_score), 0.0)
        project.addUserVariable(score)
        val player = Sprite(hero)
        player.addScript(
            script(
                StartScript(), NoteBrick(context.getString(R.string.tutorial_game_note_start)), Set3DGraphicsBrick(),
                Move3DWithJoystickBrick(Formula(hero), Formula(SPEED)),
                Follow3DObjectBrick(Formula(hero), Formula(CAMERA_DISTANCE), Formula(CAMERA_HEIGHT), FollowMode.SAME_SIDE.name)
            )
        )
        player.addScript(
            script(
                WhenTouchDownScript(), NoteBrick(context.getString(R.string.tutorial_game_note_jump)),
                Jump3DObjectBrick(Formula(hero), Formula(JUMP))
            )
        )
        val coins = Sprite(context.getString(R.string.tutorial_game_coins))
        val text = ShowTextColorSizeAlignmentBrick(0, SCORE_HEIGHT, SCORE_SIZE, "#FFFFFF").apply { userVariable = score }
        coins.addScript(script(StartScript(), SetVariableBrick(Formula(0), score), text))
        COINS.indices.map { coin(it + 1) }.forEach { id ->
            coins.addScript(
                script(
                    StartScript(), NoteBrick(context.getString(R.string.tutorial_game_note_coin)),
                    WaitUntilBrick(touching(hero, id)), Remove3DObjectBrick(Formula(id)), ChangeVariableBrick(Formula(1), score)
                )
            )
        }
        listOf(player, coins).forEach(project.defaultScene::addSprite)
    }

    private fun script(script: Script, vararg bricks: Brick) = script.apply { bricks.forEach(::addBrick) }

    private companion object {
        const val START = 6f
        const val HERO_SIZE = 70f
        const val COIN_SIZE = 35f
        const val SPEED = 5
        const val JUMP = 2.5
        const val CAMERA_DISTANCE = 9f
        const val CAMERA_HEIGHT = 5f
        const val SCORE_HEIGHT = 300
        const val SCORE_SIZE = 200.0

        /** Where the boxes stand and how big they are in percent. The low ones are steps to the high one. */
        val BOXES = listOf(
            Vector3(-4f, 0f, 1f) to 70f, Vector3(4f, 0f, 0f) to 70f, Vector3(0f, 0f, -4f) to 75f, Vector3(1.9f, 0f, -4f) to 130f
        )
        val COINS = listOf(
            Vector3(0f, 0.4f, 1.5f), Vector3(-4f, 1.8f, 1f), Vector3(4f, 1.8f, 0f), Vector3(1.9f, 3f, -4f), Vector3(-6f, 0.4f, -6f)
        )
    }
}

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

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import org.catrobat.catroid.R
import org.catrobat.catroid.content.bricks.Add3DFileBrick
import org.catrobat.catroid.content.bricks.Add3DShapeBrick
import org.catrobat.catroid.content.bricks.Brick
import org.catrobat.catroid.content.bricks.Follow3DObjectBrick
import org.catrobat.catroid.content.bricks.Glide3DObjectBrick
import org.catrobat.catroid.content.bricks.Jump3DObjectBrick
import org.catrobat.catroid.content.bricks.Move3DForwardBrick
import org.catrobat.catroid.content.bricks.Move3DWithJoystickBrick
import org.catrobat.catroid.content.bricks.Place3DObjectBrick
import org.catrobat.catroid.content.bricks.Play3DAnimationBrick
import org.catrobat.catroid.content.bricks.Remove3DObjectBrick
import org.catrobat.catroid.content.bricks.Set3DBehaviorBrick
import org.catrobat.catroid.content.bricks.Set3DColorBrick
import org.catrobat.catroid.content.bricks.Set3DGraphicsBrick
import org.catrobat.catroid.content.bricks.Set3DLightBrick
import org.catrobat.catroid.content.bricks.Set3DShadowsBrick
import org.catrobat.catroid.content.bricks.Set3DSizeBrick
import org.catrobat.catroid.content.bricks.Set3DSkyBrick
import org.catrobat.catroid.content.bricks.Stop3DAnimationBrick
import org.catrobat.catroid.content.bricks.TopDown3DCameraBrick
import org.catrobat.catroid.content.bricks.Turn3DCameraWithFingerBrick
import org.catrobat.catroid.content.bricks.Turn3DCameraWithJoystickBrick
import org.catrobat.catroid.content.bricks.Turn3DObjectBrick
import org.catrobat.catroid.content.bricks.Turn3DWithJoystickBrick
import org.catrobat.catroid.content.bricks.WaitUntilBrick
import org.catrobat.catroid.formulaeditor.Formula
import org.catrobat.catroid.formulaeditor.FormulaElement
import org.catrobat.catroid.formulaeditor.Functions
import org.catrobat.catroid.stage.three.DEFAULT_OBJECT_3D_ID
import org.catrobat.catroid.three.Behavior
import org.catrobat.catroid.three.Graphics3D

/** What the button at the end of a lesson does. */
enum class LessonAction(@StringRes val label: Int) {
    FILES(R.string.project_files),
    PRACTICE(R.string.tutorial_practice),
    GAME(R.string.tutorial_create_game)
}

/**
 * One step of a lesson.
 *
 * @param names texts of the app that the [text] mentions, so that it always says what is written on the buttons
 * @param highlights texts that the picture shows, for example in a menu
 * @param legend buttons of the app and what they do
 * @param bricks are shown the way they look in a script
 */
class Page(
    @StringRes val title: Int,
    @StringRes val text: Int,
    val picture: Picture? = null,
    val names: List<Int> = emptyList(),
    val highlights: List<Int> = emptyList(),
    val legend: List<Pair<Int, Int>> = emptyList(),
    val bricks: () -> List<Brick> = ::emptyList
)

class Lesson(
    val id: String,
    @StringRes val title: Int,
    @StringRes val summary: Int,
    @DrawableRes val icon: Int,
    val pages: List<Page>,
    val action: LessonAction? = null
)

private const val COIN = "coin"
private const val BIGGER = 150

/** A formula that is true as long as the two 3D objects touch. */
internal fun touching(id: String, otherId: String): Formula {
    val ids = listOf(id, otherId).map { FormulaElement(FormulaElement.ElementType.STRING, it, null) }
    return Formula(FormulaElement(FormulaElement.ElementType.FUNCTION, Functions.THREE_TOUCHES.name, null, ids[0], ids[1]))
}

/** All lessons in the order in which one learns best. */
val LESSONS: List<Lesson> = listOf(
    Lesson(
        "world", R.string.tutorial_world, R.string.tutorial_world_summary, R.drawable.ic_three_pos,
        pages = listOf(
            Page(R.string.tutorial_world_1, R.string.tutorial_world_1_text, Picture.AXES),
            Page(R.string.tutorial_world_2, R.string.tutorial_world_2_text, Picture.GRID),
            Page(
                R.string.tutorial_world_3, R.string.tutorial_world_3_text,
                Picture.MENU,
                names = listOf(R.string.project_files, R.string.three_editor, R.string.category_three),
                highlights = listOf(R.string.project_files, R.string.three_editor)
            )
        )
    ),
    Lesson(
        "files", R.string.tutorial_files, R.string.tutorial_files_summary, R.drawable.ic_folder,
        action = LessonAction.FILES,
        pages = listOf(
            Page(R.string.tutorial_files_1, R.string.tutorial_files_1_text, Picture.FILES),
            Page(
                R.string.tutorial_files_2, R.string.tutorial_files_2_text,
                Picture.MENU,
                names = listOf(R.string.project_files, R.string.project_files_add),
                highlights = listOf(R.string.project_files)
            ),
            Page(R.string.tutorial_files_3, R.string.tutorial_files_3_text, Picture.PARTS),
            Page(R.string.tutorial_files_4, R.string.tutorial_files_4_text, Picture.ID),
            Page(
                R.string.tutorial_files_5, R.string.tutorial_files_5_text,
                Picture.REPLACE,
                names = listOf(R.string.project_files_replace)
            )
        )
    ),
    Lesson(
        "editor", R.string.tutorial_editor, R.string.tutorial_editor_summary, R.drawable.ic_three_grid,
        action = LessonAction.PRACTICE,
        pages = listOf(
            Page(
                R.string.tutorial_editor_1, R.string.tutorial_editor_1_text,
                Picture.MENU,
                names = listOf(R.string.three_editor),
                highlights = listOf(R.string.three_editor)
            ),
            Page(
                R.string.tutorial_editor_2, R.string.tutorial_editor_2_text,
                Picture.ADD,
                names = listOf(
                    R.string.three_cube, R.string.three_sphere,
                    R.string.three_cylinder, R.string.three_cone,
                    R.string.three_ground
                )
            ),
            Page(R.string.tutorial_editor_3, R.string.tutorial_editor_3_text, Picture.ORBIT),
            Page(R.string.tutorial_editor_4, R.string.tutorial_editor_4_text, Picture.ZOOM),
            Page(R.string.tutorial_editor_5, R.string.tutorial_editor_5_text, Picture.SELECT)
        )
    ),
    Lesson(
        "place", R.string.tutorial_place, R.string.tutorial_place_summary, R.drawable.ic_three_move,
        action = LessonAction.PRACTICE,
        pages = listOf(
            Page(R.string.tutorial_place_1, R.string.tutorial_place_1_text, Picture.MOVE),
            Page(
                R.string.tutorial_place_2, R.string.tutorial_place_2_text,
                Picture.TURN,
                names = listOf(R.string.three_turn)
            ),
            Page(
                R.string.tutorial_place_3, R.string.tutorial_place_3_text,
                Picture.SIZE,
                names = listOf(R.string.formula_editor_object_size)
            ),
            Page(
                R.string.tutorial_place_4, R.string.tutorial_place_4_text,
                Picture.DROP,
                legend = listOf(
                    R.drawable.ic_three_grid to R.string.three_grid, R.drawable.ic_three_drop to R.string.three_drop,
                    R.drawable.ic_vector_duplicate to R.string.vector_duplicate, R.drawable.ic_vector_delete to R.string.delete,
                    R.drawable.ic_edit to R.string.tutorial_legend_exact, R.drawable.icon_undo to R.string.tutorial_legend_undo
                )
            ),
            Page(R.string.tutorial_place_5, R.string.tutorial_place_5_text, Picture.COPY)
        )
    ),
    Lesson(
        "exact", R.string.tutorial_exact, R.string.tutorial_exact_summary, R.drawable.ic_edit,
        action = LessonAction.PRACTICE,
        pages = listOf(
            Page(
                R.string.tutorial_exact_1, R.string.tutorial_exact_1_text,
                Picture.FORM,
                highlights = listOf(R.string.project_files_id, R.string.three_position, R.string.three_behavior, R.string.three_animation)
            ),
            Page(R.string.tutorial_exact_2, R.string.tutorial_exact_2_text, Picture.ID),
            Page(R.string.tutorial_exact_3, R.string.tutorial_exact_3_text, Picture.COLOR),
            Page(
                R.string.tutorial_exact_4, R.string.tutorial_exact_4_text,
                Picture.PHYSICS,
                names = listOf(R.string.three_behavior_solid, R.string.three_behavior_falling, R.string.three_behavior_none)
            )
        )
    ),
    Lesson(
        "view", R.string.tutorial_view, R.string.tutorial_view_summary, R.drawable.ic_play_circle,
        action = LessonAction.PRACTICE,
        pages = listOf(
            Page(
                R.string.tutorial_view_1, R.string.tutorial_view_1_text,
                Picture.VIEW,
                names = listOf(R.string.three_use_view, R.string.three_show_all)
            ),
            Page(
                R.string.tutorial_view_2, R.string.tutorial_view_2_text,
                Picture.SKY,
                names = listOf(R.string.three_sky)
            )
        )
    ),
    Lesson(
        "blocks", R.string.tutorial_blocks, R.string.tutorial_blocks_summary, R.drawable.ic_plus,
        pages = listOf(
            Page(
                R.string.tutorial_blocks_1, R.string.tutorial_blocks_1_text,
                Picture.BLOCKS,
                bricks = { listOf(Set3DColorBrick(), Set3DSizeBrick(Formula(DEFAULT_OBJECT_3D_ID), Formula(BIGGER))) }
            ),
            Page(
                R.string.tutorial_blocks_2, R.string.tutorial_blocks_2_text,
                bricks = { listOf(Add3DFileBrick(), Add3DShapeBrick()) }
            ),
            Page(
                R.string.tutorial_blocks_3, R.string.tutorial_blocks_3_text,
                Picture.MOVE,
                names = listOf(R.string.brick_option_place_visually),
                bricks = { listOf(Place3DObjectBrick()) }
            )
        )
    ),
    Lesson(
        "motion", R.string.tutorial_motion, R.string.tutorial_motion_summary, R.drawable.ic_play,
        pages = listOf(
            Page(
                R.string.tutorial_motion_1, R.string.tutorial_motion_1_text,
                Picture.MOTION,
                names = listOf(R.string.three_forward, R.string.three_turn),
                bricks = { listOf(Glide3DObjectBrick(), Move3DForwardBrick(), Turn3DObjectBrick()) }
            ),
            Page(
                R.string.tutorial_motion_2, R.string.tutorial_motion_2_text,
                Picture.PHYSICS,
                names = listOf(R.string.three_behavior_falling, R.string.three_behavior_solid),
                bricks = { listOf(Set3DBehaviorBrick(Formula(DEFAULT_OBJECT_3D_ID), Behavior.FALLING.name), Jump3DObjectBrick()) }
            )
        )
    ),
    Lesson(
        "joystick", R.string.tutorial_joystick, R.string.tutorial_joystick_summary, R.drawable.ic_joystick_pos,
        pages = listOf(
            Page(
                R.string.tutorial_joystick_1, R.string.tutorial_joystick_1_text,
                Picture.JOYSTICK,
                bricks = { listOf(Move3DWithJoystickBrick()) }
            ),
            Page(
                R.string.tutorial_joystick_2, R.string.tutorial_joystick_2_text,
                bricks = { listOf(Turn3DWithJoystickBrick()) }
            )
        )
    ),
    Lesson(
        "animation", R.string.tutorial_animation, R.string.tutorial_animation_summary, R.drawable.ic_three_turn,
        pages = listOf(
            Page(
                R.string.tutorial_animation_1, R.string.tutorial_animation_1_text,
                Picture.JUMP,
                bricks = { listOf(Play3DAnimationBrick(), Stop3DAnimationBrick()) }
            ),
            Page(
                R.string.tutorial_animation_2, R.string.tutorial_animation_2_text,
                names = listOf(R.string.project_files)
            )
        )
    ),
    Lesson(
        "camera", R.string.tutorial_camera, R.string.tutorial_camera_summary, R.drawable.ic_video_pos,
        pages = listOf(
            Page(
                R.string.tutorial_camera_1, R.string.tutorial_camera_1_text,
                Picture.FOLLOW,
                bricks = { listOf(Follow3DObjectBrick()) }
            ),
            Page(
                R.string.tutorial_camera_2, R.string.tutorial_camera_2_text,
                Picture.TOP,
                bricks = { listOf(TopDown3DCameraBrick()) }
            ),
            Page(
                R.string.tutorial_camera_3, R.string.tutorial_camera_3_text,
                bricks = { listOf(Turn3DCameraWithFingerBrick(), Turn3DCameraWithJoystickBrick()) }
            )
        )
    ),
    Lesson(
        "beauty", R.string.tutorial_beauty, R.string.tutorial_beauty_summary, R.drawable.ic_star_rate,
        pages = listOf(
            Page(
                R.string.tutorial_beauty_1, R.string.tutorial_beauty_1_text,
                Picture.LIGHT,
                bricks = { listOf(Set3DLightBrick(), Set3DSkyBrick()) }
            ),
            Page(
                R.string.tutorial_beauty_2, R.string.tutorial_beauty_2_text,
                names = listOf(
                    R.string.three_graphics_cartoon, R.string.three_graphics_realistic,
                    R.string.three_graphics_best
                ),
                bricks = { listOf(Set3DGraphicsBrick(), Set3DShadowsBrick()) }
            )
        )
    ),
    Lesson(
        "touch", R.string.tutorial_touch, R.string.tutorial_touch_summary, R.drawable.ic_plus,
        pages = listOf(
            Page(
                R.string.tutorial_touch_1, R.string.tutorial_touch_1_text,
                Picture.TOUCH,
                names = listOf(R.string.formula_editor_device, R.string.three_world, R.string.three_function_touches),
                bricks = { listOf(WaitUntilBrick(touching(DEFAULT_OBJECT_3D_ID, COIN)), Remove3DObjectBrick(Formula(COIN))) }
            ),
            Page(
                R.string.tutorial_touch_2, R.string.tutorial_touch_2_text,
                names = listOf(
                    R.string.three_function_distance, R.string.three_function_touched_by_finger,
                    R.string.three_function_on_ground
                )
            )
        )
    ),
    Lesson(
        "help", R.string.tutorial_help, R.string.tutorial_help_summary, R.drawable.ic_main_menu_help,
        pages = listOf(
            Page(
                R.string.tutorial_help_1, R.string.tutorial_help_1_text,
                Picture.PARTS,
                names = listOf(R.string.project_files)
            ),
            Page(
                R.string.tutorial_help_2, R.string.tutorial_help_2_text,
                Picture.PHYSICS,
                names = listOf(R.string.three_behavior_solid, R.string.three_behavior_falling)
            ),
            Page(
                R.string.tutorial_help_3, R.string.tutorial_help_3_text,
                names = listOf(R.string.three_graphics_cartoon),
                bricks = { listOf(Set3DGraphicsBrick(Graphics3D.CARTOON.name), Set3DShadowsBrick(Set3DShadowsBrick.OFF)) }
            )
        )
    ),
    Lesson(
        "game", R.string.tutorial_game, R.string.tutorial_game_summary, R.drawable.ic_play_circle,
        action = LessonAction.GAME,
        pages = listOf(
            Page(R.string.tutorial_game_1, R.string.tutorial_game_1_text, Picture.GAME),
            Page(
                R.string.tutorial_game_2, R.string.tutorial_game_2_text,
                Picture.MOVE,
                names = listOf(R.string.three_editor)
            )
        )
    )
)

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

package org.catrobat.catroid.test.robolectric.bricks;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.preference.PreferenceManager;
import android.view.View;
import android.widget.Spinner;

import org.catrobat.catroid.ProjectManager;
import org.catrobat.catroid.R;
import org.catrobat.catroid.common.Nameable;
import org.catrobat.catroid.content.Project;
import org.catrobat.catroid.content.Script;
import org.catrobat.catroid.content.Sprite;
import org.catrobat.catroid.content.StartScript;
import org.catrobat.catroid.content.bricks.Add3DShapeBrick;
import org.catrobat.catroid.content.bricks.AddItemToUserListBrick;
import org.catrobat.catroid.content.bricks.AnimateUiBrick;
import org.catrobat.catroid.content.bricks.AskBrick;
import org.catrobat.catroid.content.bricks.AskSpeechBrick;
import org.catrobat.catroid.content.bricks.Brick;
import org.catrobat.catroid.content.bricks.BroadcastBrick;
import org.catrobat.catroid.content.bricks.BroadcastReceiverBrick;
import org.catrobat.catroid.content.bricks.ChangeVariableBrick;
import org.catrobat.catroid.content.bricks.CloneBrick;
import org.catrobat.catroid.content.bricks.DeleteItemOfUserListBrick;
import org.catrobat.catroid.content.bricks.DriveWithJoystickBrick;
import org.catrobat.catroid.content.bricks.Follow3DObjectBrick;
import org.catrobat.catroid.content.bricks.GlideWithJoystickBrick;
import org.catrobat.catroid.content.bricks.HideJoystickBrick;
import org.catrobat.catroid.content.bricks.HideTextBrick;
import org.catrobat.catroid.content.bricks.InsertItemIntoUserListBrick;
import org.catrobat.catroid.content.bricks.Move3DWithJoystickBrick;
import org.catrobat.catroid.content.bricks.MoveAlongAxisWithJoystickBrick;
import org.catrobat.catroid.content.bricks.MoveJoystickKnobBrick;
import org.catrobat.catroid.content.bricks.MoveStepsWithJoystickBrick;
import org.catrobat.catroid.content.bricks.MoveWithJoystickBrick;
import org.catrobat.catroid.content.bricks.PlaceJoystickBrick;
import org.catrobat.catroid.content.bricks.Play3DAnimationBrick;
import org.catrobat.catroid.content.bricks.PlaySoundAndWaitBrick;
import org.catrobat.catroid.content.bricks.PlaySoundBrick;
import org.catrobat.catroid.content.bricks.PointWithJoystickBrick;
import org.catrobat.catroid.content.bricks.ReplaceItemInUserListBrick;
import org.catrobat.catroid.content.bricks.RemoveJoystickPicturesBrick;
import org.catrobat.catroid.content.bricks.ResetJoystickBrick;
import org.catrobat.catroid.content.bricks.SceneStartBrick;
import org.catrobat.catroid.content.bricks.SceneTransitionBrick;
import org.catrobat.catroid.content.bricks.Set3DBehaviorBrick;
import org.catrobat.catroid.content.bricks.Set3DShadowsBrick;
import org.catrobat.catroid.content.bricks.LoadAdBrick;
import org.catrobat.catroid.content.bricks.LoadFromCloudBrick;
import org.catrobat.catroid.content.bricks.RemoveUiBrick;
import org.catrobat.catroid.content.bricks.SaveInCloudBrick;
import org.catrobat.catroid.content.bricks.Set3DGraphicsBrick;
import org.catrobat.catroid.content.bricks.Set3DVisibleBrick;
import org.catrobat.catroid.content.bricks.SetUpAdMobBrick;
import org.catrobat.catroid.content.bricks.ShowAdBannerBrick;
import org.catrobat.catroid.content.bricks.ShowRewardedAdBrick;
import org.catrobat.catroid.content.bricks.ShowVideoAdBrick;
import org.catrobat.catroid.content.bricks.StoreGameJoltPlayerBrick;
import org.catrobat.catroid.content.bricks.StoreScoreBrick;
import org.catrobat.catroid.content.bricks.SetBackgroundAndWaitBrick;
import org.catrobat.catroid.content.bricks.SetBackgroundBrick;
import org.catrobat.catroid.content.bricks.SetJoystickColorBrick;
import org.catrobat.catroid.content.bricks.SetJoystickDeadZoneBrick;
import org.catrobat.catroid.content.bricks.SetJoystickDirectionsBrick;
import org.catrobat.catroid.content.bricks.SetJoystickEdgeBrick;
import org.catrobat.catroid.content.bricks.SetJoystickEnabledBrick;
import org.catrobat.catroid.content.bricks.SetJoystickKnobColorBrick;
import org.catrobat.catroid.content.bricks.SetJoystickPictureBrick;
import org.catrobat.catroid.content.bricks.SetJoystickPlacementBrick;
import org.catrobat.catroid.content.bricks.SetJoystickReleaseBrick;
import org.catrobat.catroid.content.bricks.SetJoystickSensitivityBrick;
import org.catrobat.catroid.content.bricks.SetJoystickSizeBrick;
import org.catrobat.catroid.content.bricks.SetJoystickStyleBrick;
import org.catrobat.catroid.content.bricks.SetJoystickTransparencyBrick;
import org.catrobat.catroid.content.bricks.SetJoystickVibrationBrick;
import org.catrobat.catroid.content.bricks.SetLookBrick;
import org.catrobat.catroid.content.bricks.SetUiColorBrick;
import org.catrobat.catroid.content.bricks.SetUiStyleBrick;
import org.catrobat.catroid.content.bricks.SetUiVisibleBrick;
import org.catrobat.catroid.content.bricks.SetVariableBrick;
import org.catrobat.catroid.content.bricks.SetVideoLayerBrick;
import org.catrobat.catroid.content.bricks.SetVideoRepeatBrick;
import org.catrobat.catroid.content.bricks.SetXBrick;
import org.catrobat.catroid.content.bricks.ShowJoystickBrick;
import org.catrobat.catroid.content.bricks.ShowTextBrick;
import org.catrobat.catroid.content.bricks.ShowUiBarBrick;
import org.catrobat.catroid.content.bricks.ShowUiCounterBrick;
import org.catrobat.catroid.content.bricks.ShowUiIconsBrick;
import org.catrobat.catroid.content.bricks.ShowUiMessageBrick;
import org.catrobat.catroid.content.bricks.ShowUiPictureBrick;
import org.catrobat.catroid.content.bricks.ShowUiRingBrick;
import org.catrobat.catroid.content.bricks.ShowUiSliderBrick;
import org.catrobat.catroid.content.bricks.ShowUiSwitchBrick;
import org.catrobat.catroid.content.bricks.SimulateGamepadButtonBrick;
import org.catrobat.catroid.content.bricks.StoreJoystickValueBrick;
import org.catrobat.catroid.content.bricks.StoreVideoValueBrick;
import org.catrobat.catroid.content.bricks.TopDown3DCameraBrick;
import org.catrobat.catroid.content.bricks.Turn3DWithJoystickBrick;
import org.catrobat.catroid.content.bricks.WaitUntilJoystickBrick;
import org.catrobat.catroid.content.bricks.WhenBackgroundChangesBrick;
import org.catrobat.catroid.content.bricks.WhenBounceOffBrick;
import org.catrobat.catroid.content.bricks.WhenGamepadButtonPressedBrick;
import org.catrobat.catroid.content.bricks.WhenJoystickReleasedBrick;
import org.catrobat.catroid.content.bricks.WhenUiBrick;
import org.catrobat.catroid.ui.SpriteActivity;
import org.catrobat.catroid.ui.fragment.CategoryBricksFactory;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.ParameterizedRobolectricTestRunner;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import static junit.framework.Assert.assertEquals;
import static junit.framework.TestCase.assertNotNull;

import static org.catrobat.catroid.ui.settingsfragments.SettingsFragment.SETTINGS_SHOW_AI_SPEECH_RECOGNITION_SENSORS;
import static org.catrobat.catroid.ui.settingsfragments.SettingsFragment.SETTINGS_SHOW_AI_SPEECH_SYNTHETIZATION_SENSORS;
import static org.catrobat.catroid.ui.settingsfragments.SettingsFragment.SETTINGS_SHOW_PHYSICAL_GAMEPAD_BRICKS;

@RunWith(ParameterizedRobolectricTestRunner.class)
@Config(sdk = {Build.VERSION_CODES.P})
public class BrickSpinnerDefaultValueTest {

	private CategoryBricksFactory categoryBricksFactory;
	private Sprite sprite;
	private Activity activity;

	private final List<String> speechAISettings = new ArrayList<>(Arrays.asList(
			SETTINGS_SHOW_AI_SPEECH_RECOGNITION_SENSORS,
			SETTINGS_SHOW_AI_SPEECH_SYNTHETIZATION_SENSORS));

	@ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
	public static Collection<Object[]> data() {
		return Arrays.asList(new Object[][] {
				{"BroadcastReceiverBrick - R.id.brick_broadcast_spinner", "Event", BroadcastReceiverBrick.class, R.id.brick_broadcast_spinner, "new message"},
				{"BroadcastBrick - R.id.brick_broadcast_spinner", "Event", BroadcastBrick.class, R.id.brick_broadcast_spinner, "new message"},
				{"BroadcastReceiverBrick - R.id.brick_broadcast_spinner", "Event", BroadcastReceiverBrick.class, R.id.brick_broadcast_spinner, "new message"},
				{"WhenBounceOffBrick - R.id.brick_when_bounce_off_spinner", "Event", WhenBounceOffBrick.class, R.id.brick_when_bounce_off_spinner, "\0any edge, actor, or object\0"},
				{"WhenBackgroundChangesBrick - R.id.brick_when_background_spinner", "Event", WhenBackgroundChangesBrick.class, R.id.brick_when_background_spinner, "new…"},
				{"PlaySoundBrick - R.id.brick_play_sound_spinner", "Sound", PlaySoundBrick.class, R.id.brick_play_sound_spinner, "new…"},
				{"PlaySoundAndWaitBrick - R.id.brick_play_sound_spinner", "Sound", PlaySoundAndWaitBrick.class, R.id.brick_play_sound_spinner, "new…"},
				{"AskSpeechBrick - R.id.brick_ask_speech_spinner", "Sound", AskSpeechBrick.class, R.id.brick_ask_speech_spinner, "new…"},
				{"SetLookBrick - R.id.brick_set_look_spinner", "Looks", SetLookBrick.class, R.id.brick_set_look_spinner, "new…"},
				{"AskBrick - R.id.brick_ask_spinner", "Looks", AskBrick.class, R.id.brick_ask_spinner, "new…"},
				{"WhenBackgroundChangesBrick - R.id.brick_when_background_spinner", "Looks", WhenBackgroundChangesBrick.class, R.id.brick_when_background_spinner, "new…"},
				{"SetBackgroundBrick - R.id.brick_set_look_spinner", "Looks", SetBackgroundBrick.class, R.id.brick_set_background_spinner, "new…"},
				{"SetBackgroundAndWaitBrick - R.id.brick_set_look_spinner", "Looks", SetBackgroundAndWaitBrick.class, R.id.brick_set_background_spinner, "new…"},
				{"SetVariableBrick - R.id.set_variable_spinner", "Data", SetVariableBrick.class, R.id.set_variable_spinner, "new…"},
				{"ChangeVariableBrick - R.id.change_variable_spinner", "Data", ChangeVariableBrick.class, R.id.change_variable_spinner, "new…"},
				{"ShowTextBrick - R.id.show_variable_spinner", "Data", ShowTextBrick.class, R.id.show_variable_spinner, "new…"},
				{"HideTextBrick - R.id.hide_variable_spinner", "Data", HideTextBrick.class, R.id.hide_variable_spinner, "new…"},
				{"AddItemToUserListBrick - R.id.add_item_to_userlist_spinner", "Data", AddItemToUserListBrick.class, R.id.add_item_to_userlist_spinner, "new…"},
				{"DeleteItemOfUserListBrick - R.id.delete_item_of_userlist_spinner", "Data", DeleteItemOfUserListBrick.class, R.id.delete_item_of_userlist_spinner, "new…"},
				{"InsertItemIntoUserListBrick - R.id.insert_item_into_userlist_spinner", "Data", InsertItemIntoUserListBrick.class, R.id.insert_item_into_userlist_spinner, "new…"},
				{"ReplaceItemInUserListBrick - R.id.replace_item_in_userlist_spinner", "Data", ReplaceItemInUserListBrick.class, R.id.replace_item_in_userlist_spinner, "new…"},
				{"SceneTransitionBrick - R.id.brick_scene_transition_spinner", "Control", SceneTransitionBrick.class, R.id.brick_scene_transition_spinner, "new…"},
				{"SceneStartBrick - R.id.brick_scene_start_spinner", "Control", SceneStartBrick.class, R.id.brick_scene_start_spinner, "Scene"},
				{"CloneBrick - R.id.brick_clone_spinner", "Control", CloneBrick.class, R.id.brick_clone_spinner, "yourself"},
				{"WhenGamepadButtonPressedBrick - R.id.brick_when_gamepad_button_pressed_spinner", "Device", WhenGamepadButtonPressedBrick.class, R.id.brick_when_gamepad_button_pressed_spinner, "A"},
				{"MoveWithJoystickBrick - R.id.brick_move_with_joystick_spinner", "Joystick", MoveWithJoystickBrick.class, R.id.brick_move_with_joystick_spinner, "Left"},
				{"MoveWithJoystickBrick - R.id.brick_move_with_joystick_direction_spinner", "Joystick", MoveWithJoystickBrick.class, R.id.brick_move_with_joystick_direction_spinner, "and turn to its direction"},
				{"ShowJoystickBrick - R.id.brick_show_joystick_spinner", "Joystick", ShowJoystickBrick.class, R.id.brick_show_joystick_spinner, "Left"},
				{"PlaceJoystickBrick - R.id.brick_place_joystick_spinner", "Joystick", PlaceJoystickBrick.class, R.id.brick_place_joystick_spinner, "Left"},
				{"HideJoystickBrick - R.id.brick_hide_joystick_spinner", "Joystick", HideJoystickBrick.class, R.id.brick_hide_joystick_spinner, "Left"},
				{"PointWithJoystickBrick - R.id.brick_point_with_joystick_spinner", "Joystick", PointWithJoystickBrick.class, R.id.brick_point_with_joystick_spinner, "Left"},
				{"DriveWithJoystickBrick - R.id.brick_drive_with_joystick_spinner", "Joystick", DriveWithJoystickBrick.class, R.id.brick_drive_with_joystick_spinner, "Left"},
				{"GlideWithJoystickBrick - R.id.brick_glide_with_joystick_spinner", "Joystick", GlideWithJoystickBrick.class, R.id.brick_glide_with_joystick_spinner, "Left"},
				{"GlideWithJoystickBrick - R.id.brick_glide_with_joystick_spinner_direction", "Joystick", GlideWithJoystickBrick.class, R.id.brick_glide_with_joystick_spinner_direction, "and turn to its direction"},
				{"MoveAlongAxisWithJoystickBrick - R.id.brick_move_along_axis_with_joystick_spinner", "Joystick", MoveAlongAxisWithJoystickBrick.class, R.id.brick_move_along_axis_with_joystick_spinner, "Left"},
				{"MoveAlongAxisWithJoystickBrick - R.id.brick_move_along_axis_with_joystick_spinner_axis", "Joystick", MoveAlongAxisWithJoystickBrick.class, R.id.brick_move_along_axis_with_joystick_spinner_axis, "only left and right"},
				{"MoveStepsWithJoystickBrick - R.id.brick_move_steps_with_joystick_spinner", "Joystick", MoveStepsWithJoystickBrick.class, R.id.brick_move_steps_with_joystick_spinner, "Left"},
				{"SetJoystickEdgeBrick - R.id.brick_set_joystick_edge_spinner_edge", "Joystick", SetJoystickEdgeBrick.class, R.id.brick_set_joystick_edge_spinner_edge, "stops"},
				{"WaitUntilJoystickBrick - R.id.brick_wait_until_joystick_spinner", "Joystick", WaitUntilJoystickBrick.class, R.id.brick_wait_until_joystick_spinner, "Left"},
				{"WaitUntilJoystickBrick - R.id.brick_wait_until_joystick_spinner_state", "Joystick", WaitUntilJoystickBrick.class, R.id.brick_wait_until_joystick_spinner_state, "is touched"},
				{"StoreJoystickValueBrick - R.id.brick_store_joystick_value_spinner", "Joystick", StoreJoystickValueBrick.class, R.id.brick_store_joystick_value_spinner, "Left"},
				{"StoreJoystickValueBrick - R.id.brick_store_joystick_value_spinner_value", "Joystick", StoreJoystickValueBrick.class, R.id.brick_store_joystick_value_spinner_value, "horizontal position"},
				{"StoreJoystickValueBrick - R.id.brick_store_joystick_value_spinner_variable", "Joystick", StoreJoystickValueBrick.class, R.id.brick_store_joystick_value_spinner_variable, "new…"},
				{"SetJoystickPlacementBrick - R.id.brick_set_joystick_placement_spinner", "Joystick", SetJoystickPlacementBrick.class, R.id.brick_set_joystick_placement_spinner, "Left"},
				{"SetJoystickPlacementBrick - R.id.brick_set_joystick_placement_spinner_placement", "Joystick", SetJoystickPlacementBrick.class, R.id.brick_set_joystick_placement_spinner_placement, "jumps to the finger"},
				{"SetJoystickReleaseBrick - R.id.brick_set_joystick_release_spinner", "Joystick", SetJoystickReleaseBrick.class, R.id.brick_set_joystick_release_spinner, "Left"},
				{"SetJoystickReleaseBrick - R.id.brick_set_joystick_release_spinner_knob", "Joystick", SetJoystickReleaseBrick.class, R.id.brick_set_joystick_release_spinner_knob, "stays where it is"},
				{"SetJoystickDirectionsBrick - R.id.brick_set_joystick_directions_spinner", "Joystick", SetJoystickDirectionsBrick.class, R.id.brick_set_joystick_directions_spinner, "Left"},
				{"SetJoystickDirectionsBrick - R.id.brick_set_joystick_directions_spinner_directions", "Joystick", SetJoystickDirectionsBrick.class, R.id.brick_set_joystick_directions_spinner_directions, "all directions"},
				{"SetJoystickDeadZoneBrick - R.id.brick_set_joystick_dead_zone_spinner", "Joystick", SetJoystickDeadZoneBrick.class, R.id.brick_set_joystick_dead_zone_spinner, "Left"},
				{"SetJoystickSensitivityBrick - R.id.brick_set_joystick_sensitivity_spinner", "Joystick", SetJoystickSensitivityBrick.class, R.id.brick_set_joystick_sensitivity_spinner, "Left"},
				{"SetJoystickEnabledBrick - R.id.brick_set_joystick_enabled_spinner", "Joystick", SetJoystickEnabledBrick.class, R.id.brick_set_joystick_enabled_spinner, "Left"},
				{"SetJoystickEnabledBrick - R.id.brick_set_joystick_enabled_spinner_state", "Joystick", SetJoystickEnabledBrick.class, R.id.brick_set_joystick_enabled_spinner_state, "on"},
				{"SetJoystickVibrationBrick - R.id.brick_set_joystick_vibration_spinner", "Joystick", SetJoystickVibrationBrick.class, R.id.brick_set_joystick_vibration_spinner, "Left"},
				{"SetJoystickVibrationBrick - R.id.brick_set_joystick_vibration_spinner_state", "Joystick", SetJoystickVibrationBrick.class, R.id.brick_set_joystick_vibration_spinner_state, "on"},
				{"MoveJoystickKnobBrick - R.id.brick_move_joystick_knob_spinner", "Joystick", MoveJoystickKnobBrick.class, R.id.brick_move_joystick_knob_spinner, "Left"},
				{"SetJoystickSizeBrick - R.id.brick_set_joystick_size_spinner", "Joystick", SetJoystickSizeBrick.class, R.id.brick_set_joystick_size_spinner, "Left"},
				{"SetJoystickTransparencyBrick - R.id.brick_set_joystick_transparency_spinner", "Joystick", SetJoystickTransparencyBrick.class, R.id.brick_set_joystick_transparency_spinner, "Left"},
				{"SetJoystickColorBrick - R.id.brick_set_joystick_color_spinner", "Joystick", SetJoystickColorBrick.class, R.id.brick_set_joystick_color_spinner, "Left"},
				{"SetJoystickKnobColorBrick - R.id.brick_set_joystick_knob_color_spinner", "Joystick", SetJoystickKnobColorBrick.class, R.id.brick_set_joystick_knob_color_spinner, "Left"},
				{"SetJoystickStyleBrick - R.id.brick_set_joystick_style_spinner", "Joystick", SetJoystickStyleBrick.class, R.id.brick_set_joystick_style_spinner, "Left"},
				{"SetJoystickStyleBrick - R.id.brick_set_joystick_style_spinner_style", "Joystick", SetJoystickStyleBrick.class, R.id.brick_set_joystick_style_spinner_style, "with arrows"},
				{"SetJoystickPictureBrick - R.id.brick_set_joystick_picture_spinner", "Joystick", SetJoystickPictureBrick.class, R.id.brick_set_joystick_picture_spinner, "Left"},
				{"SetJoystickPictureBrick - R.id.brick_set_joystick_picture_spinner_part", "Joystick", SetJoystickPictureBrick.class, R.id.brick_set_joystick_picture_spinner_part, "knob"},
				{"SetJoystickPictureBrick - R.id.brick_set_look_spinner", "Joystick", SetJoystickPictureBrick.class, R.id.brick_set_look_spinner, "new…"},
				{"RemoveJoystickPicturesBrick - R.id.brick_remove_joystick_pictures_spinner", "Joystick", RemoveJoystickPicturesBrick.class, R.id.brick_remove_joystick_pictures_spinner, "Left"},
				{"WhenJoystickReleasedBrick - R.id.brick_when_joystick_released_spinner", "Joystick", WhenJoystickReleasedBrick.class, R.id.brick_when_joystick_released_spinner, "Left"},
				{"ResetJoystickBrick - R.id.brick_reset_joystick_spinner", "Joystick", ResetJoystickBrick.class, R.id.brick_reset_joystick_spinner, "Left"},
				{"SetVideoLayerBrick - R.id.brick_set_video_layer_spinner_layer", "Video", SetVideoLayerBrick.class, R.id.brick_set_video_layer_spinner_layer, "in front of the objects"},
				{"SetVideoRepeatBrick - R.id.brick_set_video_repeat_spinner_state", "Video", SetVideoRepeatBrick.class, R.id.brick_set_video_repeat_spinner_state, "on"},
				{"StoreVideoValueBrick - R.id.brick_store_video_value_spinner_value", "Video", StoreVideoValueBrick.class, R.id.brick_store_video_value_spinner_value, "position in seconds"},
				{"StoreVideoValueBrick - R.id.brick_store_video_value_spinner_variable", "Video", StoreVideoValueBrick.class, R.id.brick_store_video_value_spinner_variable, "new…"},
				{"Add3DShapeBrick - R.id.brick_add_three_shape_spinner_shape", "3D", Add3DShapeBrick.class, R.id.brick_add_three_shape_spinner_shape, "cube"},
				{"TopDown3DCameraBrick - R.id.brick_top_down_three_camera_spinner_turning", "3D", TopDown3DCameraBrick.class, R.id.brick_top_down_three_camera_spinner_turning, "does not turn"},
				{"Follow3DObjectBrick - R.id.brick_follow_three_object_spinner_mode", "3D", Follow3DObjectBrick.class, R.id.brick_follow_three_object_spinner_mode, "from behind"},
				{"Turn3DWithJoystickBrick - R.id.brick_turn_three_with_joystick_spinner", "3D", Turn3DWithJoystickBrick.class, R.id.brick_turn_three_with_joystick_spinner, "Right"},
				{"Turn3DWithJoystickBrick - R.id.brick_turn_three_with_joystick_spinner_way", "3D", Turn3DWithJoystickBrick.class, R.id.brick_turn_three_with_joystick_spinner_way, "all directions"},
				{"Move3DWithJoystickBrick - R.id.brick_move_three_with_joystick_spinner", "3D", Move3DWithJoystickBrick.class, R.id.brick_move_three_with_joystick_spinner, "Left"},
				{"Play3DAnimationBrick - R.id.brick_play_three_animation_spinner_repeats", "3D", Play3DAnimationBrick.class, R.id.brick_play_three_animation_spinner_repeats, "Forever"},
				{"Set3DBehaviorBrick - R.id.brick_set_three_behavior_spinner_behavior", "3D", Set3DBehaviorBrick.class, R.id.brick_set_three_behavior_spinner_behavior, "solid"},
				{"Set3DShadowsBrick - R.id.brick_set_three_shadows_spinner_state", "3D", Set3DShadowsBrick.class, R.id.brick_set_three_shadows_spinner_state, "on"},
				{"Set3DVisibleBrick - R.id.brick_set_three_visible_spinner_visibility", "3D", Set3DVisibleBrick.class, R.id.brick_set_three_visible_spinner_visibility, "Show"},
				{"ShowVideoAdBrick - R.id.brick_show_video_ad_spinner_seconds", "Ads", ShowVideoAdBrick.class, R.id.brick_show_video_ad_spinner_seconds, "5"},
				{"SetUpAdMobBrick - R.id.brick_set_up_admob_spinner_audience", "Ads", SetUpAdMobBrick.class, R.id.brick_set_up_admob_spinner_audience, "for children"},
				{"ShowAdBannerBrick - R.id.brick_show_ad_banner_spinner_place", "Ads", ShowAdBannerBrick.class, R.id.brick_show_ad_banner_spinner_place, "at the bottom"},
				{"LoadAdBrick - R.id.brick_load_ad_spinner_kind", "Ads", LoadAdBrick.class, R.id.brick_load_ad_spinner_kind, "full screen"},
				{"ShowRewardedAdBrick - R.id.brick_show_rewarded_ad_spinner_variable", "Ads", ShowRewardedAdBrick.class, R.id.brick_show_rewarded_ad_spinner_variable, "new…"},
				{"StoreGameJoltPlayerBrick - R.id.brick_store_game_jolt_player_spinner_variable", "Game Jolt", StoreGameJoltPlayerBrick.class, R.id.brick_store_game_jolt_player_spinner_variable, "new…"},
				{"StoreScoreBrick - R.id.brick_store_score_spinner_part", "Game Jolt", StoreScoreBrick.class, R.id.brick_store_score_spinner_part, "score"},
				{"StoreScoreBrick - R.id.brick_store_score_spinner_variable", "Game Jolt", StoreScoreBrick.class, R.id.brick_store_score_spinner_variable, "new…"},
				{"SaveInCloudBrick - R.id.brick_save_in_cloud_spinner_owner", "Game Jolt", SaveInCloudBrick.class, R.id.brick_save_in_cloud_spinner_owner, "for this player"},
				{"LoadFromCloudBrick - R.id.brick_load_from_cloud_spinner_owner", "Game Jolt", LoadFromCloudBrick.class, R.id.brick_load_from_cloud_spinner_owner, "for this player"},
				{"LoadFromCloudBrick - R.id.brick_load_from_cloud_spinner_variable", "Game Jolt", LoadFromCloudBrick.class, R.id.brick_load_from_cloud_spinner_variable, "new…"},
				{"ShowUiBarBrick - R.id.brick_show_ui_bar_spinner_numbers", "UI", ShowUiBarBrick.class, R.id.brick_show_ui_bar_spinner_numbers, "no text"},
				{"ShowUiRingBrick - R.id.brick_show_ui_ring_spinner_numbers", "UI", ShowUiRingBrick.class, R.id.brick_show_ui_ring_spinner_numbers, "percent"},
				{"ShowUiIconsBrick - R.id.brick_show_ui_icons_spinner_icon", "UI", ShowUiIconsBrick.class, R.id.brick_show_ui_icons_spinner_icon, "hearts"},
				{"ShowUiCounterBrick - R.id.brick_show_ui_counter_spinner_icon", "UI", ShowUiCounterBrick.class, R.id.brick_show_ui_counter_spinner_icon, "coins"},
				{"ShowUiSwitchBrick - R.id.brick_show_ui_switch_spinner_variable", "UI", ShowUiSwitchBrick.class, R.id.brick_show_ui_switch_spinner_variable, "new…"},
				{"ShowUiSliderBrick - R.id.brick_show_ui_slider_spinner_variable", "UI", ShowUiSliderBrick.class, R.id.brick_show_ui_slider_spinner_variable, "new…"},
				{"ShowUiPictureBrick - R.id.brick_show_ui_picture_spinner_look", "UI", ShowUiPictureBrick.class, R.id.brick_show_ui_picture_spinner_look, "new…"},
				{"ShowUiMessageBrick - R.id.brick_show_ui_message_spinner_place", "UI", ShowUiMessageBrick.class, R.id.brick_show_ui_message_spinner_place, "at the top"},
				{"SetUiColorBrick - R.id.brick_set_ui_color_spinner_part", "UI", SetUiColorBrick.class, R.id.brick_set_ui_color_spinner_part, "main color"},
				{"SetUiStyleBrick - R.id.brick_set_ui_style_spinner_style", "UI", SetUiStyleBrick.class, R.id.brick_set_ui_style_spinner_style, "round"},
				{"AnimateUiBrick - R.id.brick_animate_ui_spinner_animation", "UI", AnimateUiBrick.class, R.id.brick_animate_ui_spinner_animation, "pulses"},
				{"SetUiVisibleBrick - R.id.brick_set_ui_visible_spinner_visibility", "UI", SetUiVisibleBrick.class, R.id.brick_set_ui_visible_spinner_visibility, "Hide"},
				{"RemoveUiBrick - R.id.brick_remove_ui_spinner_target", "UI", RemoveUiBrick.class, R.id.brick_remove_ui_spinner_target, "only this element"},
				{"WhenUiBrick - R.id.brick_when_ui_spinner_event", "UI", WhenUiBrick.class, R.id.brick_when_ui_spinner_event, "is tapped"},
				{"Set3DGraphicsBrick - R.id.brick_set_three_graphics_spinner_graphics", "3D", Set3DGraphicsBrick.class, R.id.brick_set_three_graphics_spinner_graphics, "realistic"},
				{"SimulateGamepadButtonBrick - R.id.brick_simulate_gamepad_button_spinner", "Testing", SimulateGamepadButtonBrick.class, R.id.brick_simulate_gamepad_button_spinner, "A"},
				{"SimulateGamepadButtonBrick - R.id.brick_simulate_gamepad_button_state_spinner", "Testing", SimulateGamepadButtonBrick.class, R.id.brick_simulate_gamepad_button_state_spinner, "pressed"},
		});
	}

	@SuppressWarnings("PMD.UnusedPrivateField")
	public String name;

	public String category;

	public Class brickClazz;

	public int spinnerId;

	public String expected;

	public BrickSpinnerDefaultValueTest(String name, String category, Class brickClazz, int formulaTextFieldId, String expected) {
		this.name = name;
		this.category = category;
		this.brickClazz = brickClazz;
		this.spinnerId = formulaTextFieldId;
		this.expected = expected;
	}

	@Before
	public void setUp() throws Exception {
		ActivityController<SpriteActivity> activityController = Robolectric.buildActivity(SpriteActivity.class);
		activity = activityController.get();

		SharedPreferences.Editor sharedPreferencesEditor = PreferenceManager
				.getDefaultSharedPreferences(activity.getApplicationContext()).edit();
		for (String setting : speechAISettings) {
			sharedPreferencesEditor.putBoolean(setting, true);
		}
		sharedPreferencesEditor.putBoolean(SETTINGS_SHOW_PHYSICAL_GAMEPAD_BRICKS, true);
		sharedPreferencesEditor.commit();

		createProject(activity);
		activityController.create().resume();
		categoryBricksFactory = new CategoryBricksFactory();
	}

	@After
	public void tearDown() {
		SharedPreferences.Editor sharedPreferencesEditor = PreferenceManager
				.getDefaultSharedPreferences(activity.getApplicationContext()).edit();
		sharedPreferencesEditor.clear().commit();
		ProjectManager.getInstance().resetProjectManager();
	}

	public void createProject(Context context) {
		Project project = new Project(context, getClass().getSimpleName());
		sprite = new Sprite("testSprite");
		Script script = new StartScript();
		script.addBrick(new SetXBrick());
		sprite.addScript(script);
		project.getDefaultScene().addSprite(sprite);
		ProjectManager.getInstance().setCurrentProject(project);
		ProjectManager.getInstance().setCurrentSprite(sprite);
		ProjectManager.getInstance().setCurrentlyEditedScene(project.getDefaultScene());
	}

	private Brick getBrickFromCategoryBricksFactory() {
		List<Brick> categoryBricks = categoryBricksFactory.getBricks(category, false, activity);

		Brick brickInAdapter = null;
		for (Brick brick : categoryBricks) {
			if (brickClazz.isInstance(brick)) {
				brickInAdapter = brick;
				break;
			}
		}
		assertNotNull(brickInAdapter);
		return brickInAdapter;
	}

	@Test
	public void testDefaultSpinnerSelection() {
		Brick brick = getBrickFromCategoryBricksFactory();
		View brickView = brick.getView(activity);
		assertNotNull(brickView);

		Spinner brickSpinner = brickView.findViewById(spinnerId);
		assertNotNull(brickSpinner);

		assertEquals(expected, ((Nameable) brickSpinner.getSelectedItem()).getName());
	}
}

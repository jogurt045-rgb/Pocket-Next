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

package org.catrobat.catroid.test.content.bricks;

import android.content.Context;
import android.preference.PreferenceManager;

import org.catrobat.catroid.ProjectManager;
import org.catrobat.catroid.content.Project;
import org.catrobat.catroid.content.Script;
import org.catrobat.catroid.content.Sprite;
import org.catrobat.catroid.content.StartScript;
import org.catrobat.catroid.content.bricks.Add3DFileBrick;
import org.catrobat.catroid.content.bricks.Add3DShapeBrick;
import org.catrobat.catroid.content.bricks.AddItemToUserListBrick;
import org.catrobat.catroid.content.bricks.ArcBrick;
import org.catrobat.catroid.content.bricks.ArduinoSendDigitalValueBrick;
import org.catrobat.catroid.content.bricks.ArduinoSendPWMValueBrick;
import org.catrobat.catroid.content.bricks.AskBrick;
import org.catrobat.catroid.content.bricks.AskSpeechBrick;
import org.catrobat.catroid.content.bricks.AssertEqualsBrick;
import org.catrobat.catroid.content.bricks.AssertUserListsBrick;
import org.catrobat.catroid.content.bricks.Brick;
import org.catrobat.catroid.content.bricks.BroadcastBrick;
import org.catrobat.catroid.content.bricks.BroadcastReceiverBrick;
import org.catrobat.catroid.content.bricks.BroadcastWaitBrick;
import org.catrobat.catroid.content.bricks.CameraBrick;
import org.catrobat.catroid.content.bricks.Change3DPositionBrick;
import org.catrobat.catroid.content.bricks.ChangeBrightnessByNBrick;
import org.catrobat.catroid.content.bricks.ChangeColorByNBrick;
import org.catrobat.catroid.content.bricks.ChangeJoystickSpeedBrick;
import org.catrobat.catroid.content.bricks.ChangeSizeByNBrick;
import org.catrobat.catroid.content.bricks.ChangeTempoByNBrick;
import org.catrobat.catroid.content.bricks.ChangeTransparencyByNBrick;
import org.catrobat.catroid.content.bricks.ChangeVariableBrick;
import org.catrobat.catroid.content.bricks.ChangeVolumeByNBrick;
import org.catrobat.catroid.content.bricks.ChangeXByNBrick;
import org.catrobat.catroid.content.bricks.ChangeYByNBrick;
import org.catrobat.catroid.content.bricks.ChooseCameraBrick;
import org.catrobat.catroid.content.bricks.ClearBackgroundBrick;
import org.catrobat.catroid.content.bricks.ClearGraphicEffectBrick;
import org.catrobat.catroid.content.bricks.ClearUserListBrick;
import org.catrobat.catroid.content.bricks.CloneBrick;
import org.catrobat.catroid.content.bricks.ComeToFrontBrick;
import org.catrobat.catroid.content.bricks.Copy3DObjectBrick;
import org.catrobat.catroid.content.bricks.CopyLookBrick;
import org.catrobat.catroid.content.bricks.DeleteItemOfUserListBrick;
import org.catrobat.catroid.content.bricks.DeleteLookBrick;
import org.catrobat.catroid.content.bricks.DeleteThisCloneBrick;
import org.catrobat.catroid.content.bricks.DriveWithJoystickBrick;
import org.catrobat.catroid.content.bricks.DroneEmergencyBrick;
import org.catrobat.catroid.content.bricks.DroneFlipBrick;
import org.catrobat.catroid.content.bricks.DroneMoveBackwardBrick;
import org.catrobat.catroid.content.bricks.DroneMoveDownBrick;
import org.catrobat.catroid.content.bricks.DroneMoveForwardBrick;
import org.catrobat.catroid.content.bricks.DroneMoveLeftBrick;
import org.catrobat.catroid.content.bricks.DroneMoveRightBrick;
import org.catrobat.catroid.content.bricks.DroneMoveUpBrick;
import org.catrobat.catroid.content.bricks.DronePlayLedAnimationBrick;
import org.catrobat.catroid.content.bricks.DroneSwitchCameraBrick;
import org.catrobat.catroid.content.bricks.DroneTakeOffLandBrick;
import org.catrobat.catroid.content.bricks.DroneTurnLeftBrick;
import org.catrobat.catroid.content.bricks.DroneTurnRightBrick;
import org.catrobat.catroid.content.bricks.EditLookBrick;
import org.catrobat.catroid.content.bricks.ExitStageBrick;
import org.catrobat.catroid.content.bricks.FadeParticleEffectBrick;
import org.catrobat.catroid.content.bricks.FinishStageBrick;
import org.catrobat.catroid.content.bricks.FlashBrick;
import org.catrobat.catroid.content.bricks.Follow3DObjectBrick;
import org.catrobat.catroid.content.bricks.ForItemInUserListBrick;
import org.catrobat.catroid.content.bricks.ForVariableFromToBrick;
import org.catrobat.catroid.content.bricks.ForeverBrick;
import org.catrobat.catroid.content.bricks.Glide3DObjectBrick;
import org.catrobat.catroid.content.bricks.GlideToBrick;
import org.catrobat.catroid.content.bricks.GlideWithJoystickBrick;
import org.catrobat.catroid.content.bricks.GoNStepsBackBrick;
import org.catrobat.catroid.content.bricks.GoThroughBrick;
import org.catrobat.catroid.content.bricks.GoToBrick;
import org.catrobat.catroid.content.bricks.HideAllJoysticksBrick;
import org.catrobat.catroid.content.bricks.HideBrick;
import org.catrobat.catroid.content.bricks.HideJoystickBrick;
import org.catrobat.catroid.content.bricks.HideTextBrick;
import org.catrobat.catroid.content.bricks.IfLogicBeginBrick;
import org.catrobat.catroid.content.bricks.IfOnEdgeBounceBrick;
import org.catrobat.catroid.content.bricks.IfThenLogicBeginBrick;
import org.catrobat.catroid.content.bricks.InsertItemIntoUserListBrick;
import org.catrobat.catroid.content.bricks.Jump3DObjectBrick;
import org.catrobat.catroid.content.bricks.JumpInVideoBrick;
import org.catrobat.catroid.content.bricks.JumpingSumoAnimationsBrick;
import org.catrobat.catroid.content.bricks.JumpingSumoJumpHighBrick;
import org.catrobat.catroid.content.bricks.JumpingSumoJumpLongBrick;
import org.catrobat.catroid.content.bricks.JumpingSumoMoveBackwardBrick;
import org.catrobat.catroid.content.bricks.JumpingSumoMoveForwardBrick;
import org.catrobat.catroid.content.bricks.JumpingSumoNoSoundBrick;
import org.catrobat.catroid.content.bricks.JumpingSumoRotateLeftBrick;
import org.catrobat.catroid.content.bricks.JumpingSumoRotateRightBrick;
import org.catrobat.catroid.content.bricks.JumpingSumoSoundBrick;
import org.catrobat.catroid.content.bricks.JumpingSumoTakingPictureBrick;
import org.catrobat.catroid.content.bricks.JumpingSumoTurnBrick;
import org.catrobat.catroid.content.bricks.LegoEv3MotorMoveBrick;
import org.catrobat.catroid.content.bricks.LegoEv3MotorStopBrick;
import org.catrobat.catroid.content.bricks.LegoEv3MotorTurnAngleBrick;
import org.catrobat.catroid.content.bricks.LegoEv3PlayToneBrick;
import org.catrobat.catroid.content.bricks.LegoEv3SetLedBrick;
import org.catrobat.catroid.content.bricks.LegoNxtMotorMoveBrick;
import org.catrobat.catroid.content.bricks.LegoNxtMotorStopBrick;
import org.catrobat.catroid.content.bricks.LegoNxtMotorTurnAngleBrick;
import org.catrobat.catroid.content.bricks.LegoNxtPlayToneBrick;
import org.catrobat.catroid.content.bricks.LookRequestBrick;
import org.catrobat.catroid.content.bricks.Move3DForwardBrick;
import org.catrobat.catroid.content.bricks.Move3DWithJoystickBrick;
import org.catrobat.catroid.content.bricks.MoveAlongAxisWithJoystickBrick;
import org.catrobat.catroid.content.bricks.MoveJoystickKnobBrick;
import org.catrobat.catroid.content.bricks.MoveNStepsBrick;
import org.catrobat.catroid.content.bricks.MoveStepsWithJoystickBrick;
import org.catrobat.catroid.content.bricks.MoveWithJoystickBrick;
import org.catrobat.catroid.content.bricks.NextLookBrick;
import org.catrobat.catroid.content.bricks.NoteBrick;
import org.catrobat.catroid.content.bricks.OpenUrlBrick;
import org.catrobat.catroid.content.bricks.PaintNewLookBrick;
import org.catrobat.catroid.content.bricks.ParameterizedBrick;
import org.catrobat.catroid.content.bricks.ParticleEffectAdditivityBrick;
import org.catrobat.catroid.content.bricks.PauseForBeatsBrick;
import org.catrobat.catroid.content.bricks.PauseVideoBrick;
import org.catrobat.catroid.content.bricks.PenDownBrick;
import org.catrobat.catroid.content.bricks.PenUpBrick;
import org.catrobat.catroid.content.bricks.PhiroIfLogicBeginBrick;
import org.catrobat.catroid.content.bricks.PhiroMotorMoveBackwardBrick;
import org.catrobat.catroid.content.bricks.PhiroMotorMoveForwardBrick;
import org.catrobat.catroid.content.bricks.PhiroMotorStopBrick;
import org.catrobat.catroid.content.bricks.PhiroPlayToneBrick;
import org.catrobat.catroid.content.bricks.PhiroRGBLightBrick;
import org.catrobat.catroid.content.bricks.Place3DCameraBrick;
import org.catrobat.catroid.content.bricks.Place3DObjectBrick;
import org.catrobat.catroid.content.bricks.PlaceAtBrick;
import org.catrobat.catroid.content.bricks.PlaceJoystickBrick;
import org.catrobat.catroid.content.bricks.PlaceVideoBrick;
import org.catrobat.catroid.content.bricks.Play3DAnimationBrick;
import org.catrobat.catroid.content.bricks.PlayDrumForBeatsBrick;
import org.catrobat.catroid.content.bricks.PlayNoteForBeatsBrick;
import org.catrobat.catroid.content.bricks.PlaySoundAndWaitBrick;
import org.catrobat.catroid.content.bricks.PlaySoundAtBrick;
import org.catrobat.catroid.content.bricks.PlaySoundBrick;
import org.catrobat.catroid.content.bricks.PlayVideoAndWaitBrick;
import org.catrobat.catroid.content.bricks.PlayVideoBrick;
import org.catrobat.catroid.content.bricks.Point3DCameraBrick;
import org.catrobat.catroid.content.bricks.Point3DObjectBrick;
import org.catrobat.catroid.content.bricks.PointInDirectionBrick;
import org.catrobat.catroid.content.bricks.PointToBrick;
import org.catrobat.catroid.content.bricks.PointWithJoystickBrick;
import org.catrobat.catroid.content.bricks.PreviousLookBrick;
import org.catrobat.catroid.content.bricks.RaspiIfLogicBeginBrick;
import org.catrobat.catroid.content.bricks.RaspiPwmBrick;
import org.catrobat.catroid.content.bricks.RaspiSendDigitalValueBrick;
import org.catrobat.catroid.content.bricks.ReadListFromDeviceBrick;
import org.catrobat.catroid.content.bricks.ReadVariableFromDeviceBrick;
import org.catrobat.catroid.content.bricks.ReadVariableFromFileBrick;
import org.catrobat.catroid.content.bricks.Remove3DObjectBrick;
import org.catrobat.catroid.content.bricks.RemoveAll3DObjectsBrick;
import org.catrobat.catroid.content.bricks.RepeatBrick;
import org.catrobat.catroid.content.bricks.RepeatUntilBrick;
import org.catrobat.catroid.content.bricks.ReplaceItemInUserListBrick;
import org.catrobat.catroid.content.bricks.AddScoreBrick;
import org.catrobat.catroid.content.bricks.AnimateUiBrick;
import org.catrobat.catroid.content.bricks.GlideUiBrick;
import org.catrobat.catroid.content.bricks.HideAdBannerBrick;
import org.catrobat.catroid.content.bricks.Keep3DObjectBrick;
import org.catrobat.catroid.content.bricks.LoadAdBrick;
import org.catrobat.catroid.content.bricks.LoadFromCloudBrick;
import org.catrobat.catroid.content.bricks.LogInGameJoltBrick;
import org.catrobat.catroid.content.bricks.LogOutGameJoltBrick;
import org.catrobat.catroid.content.bricks.Reset3DWorldBrick;
import org.catrobat.catroid.content.bricks.SaveInCloudBrick;
import org.catrobat.catroid.content.bricks.SetUpAdMobBrick;
import org.catrobat.catroid.content.bricks.SetUpGameJoltBrick;
import org.catrobat.catroid.content.bricks.ShowAdBannerBrick;
import org.catrobat.catroid.content.bricks.ShowAdPrivacyBrick;
import org.catrobat.catroid.content.bricks.ShowFullScreenAdBrick;
import org.catrobat.catroid.content.bricks.ShowGameJoltLoginBrick;
import org.catrobat.catroid.content.bricks.ShowLeaderboardBrick;
import org.catrobat.catroid.content.bricks.ShowRewardedAdBrick;
import org.catrobat.catroid.content.bricks.ShowTrophiesBrick;
import org.catrobat.catroid.content.bricks.ShowVideoAdBrick;
import org.catrobat.catroid.content.bricks.StoreGameJoltPlayerBrick;
import org.catrobat.catroid.content.bricks.StoreScoreBrick;
import org.catrobat.catroid.content.bricks.TakeBackTrophyBrick;
import org.catrobat.catroid.content.bricks.UnlockTrophyBrick;
import org.catrobat.catroid.content.bricks.RemoveJoystickPicturesBrick;
import org.catrobat.catroid.content.bricks.RemoveUiBrick;
import org.catrobat.catroid.content.bricks.ResetJoystickBrick;
import org.catrobat.catroid.content.bricks.ResetTimerBrick;
import org.catrobat.catroid.content.bricks.ResumeVideoBrick;
import org.catrobat.catroid.content.bricks.RunningStitchBrick;
import org.catrobat.catroid.content.bricks.SaveLaserBrick;
import org.catrobat.catroid.content.bricks.SavePlotBrick;
import org.catrobat.catroid.content.bricks.SayBubbleBrick;
import org.catrobat.catroid.content.bricks.SayForBubbleBrick;
import org.catrobat.catroid.content.bricks.SceneStartBrick;
import org.catrobat.catroid.content.bricks.SceneTransitionBrick;
import org.catrobat.catroid.content.bricks.Set3DBehaviorBrick;
import org.catrobat.catroid.content.bricks.Set3DColorBrick;
import org.catrobat.catroid.content.bricks.Set3DGraphicsBrick;
import org.catrobat.catroid.content.bricks.Set3DGravityBrick;
import org.catrobat.catroid.content.bricks.Set3DLightBrick;
import org.catrobat.catroid.content.bricks.Set3DRotationBrick;
import org.catrobat.catroid.content.bricks.Set3DShadowsBrick;
import org.catrobat.catroid.content.bricks.Set3DSizeBrick;
import org.catrobat.catroid.content.bricks.Set3DSkyBrick;
import org.catrobat.catroid.content.bricks.Set3DTransparencyBrick;
import org.catrobat.catroid.content.bricks.Set3DVelocityBrick;
import org.catrobat.catroid.content.bricks.Set3DViewAngleBrick;
import org.catrobat.catroid.content.bricks.Set3DVisibleBrick;
import org.catrobat.catroid.content.bricks.SetBackgroundAndWaitBrick;
import org.catrobat.catroid.content.bricks.SetBackgroundBrick;
import org.catrobat.catroid.content.bricks.SetBackgroundByIndexAndWaitBrick;
import org.catrobat.catroid.content.bricks.SetBackgroundByIndexBrick;
import org.catrobat.catroid.content.bricks.SetBounceBrick;
import org.catrobat.catroid.content.bricks.SetBrightnessBrick;
import org.catrobat.catroid.content.bricks.SetCameraFocusPointBrick;
import org.catrobat.catroid.content.bricks.SetColorBrick;
import org.catrobat.catroid.content.bricks.SetFrictionBrick;
import org.catrobat.catroid.content.bricks.SetGravityBrick;
import org.catrobat.catroid.content.bricks.SetInstrumentBrick;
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
import org.catrobat.catroid.content.bricks.SetJoystickSpeedBrick;
import org.catrobat.catroid.content.bricks.SetJoystickStyleBrick;
import org.catrobat.catroid.content.bricks.SetJoystickTransparencyBrick;
import org.catrobat.catroid.content.bricks.SetJoystickVibrationBrick;
import org.catrobat.catroid.content.bricks.SetListeningLanguageBrick;
import org.catrobat.catroid.content.bricks.SetLookBrick;
import org.catrobat.catroid.content.bricks.SetLookByIndexBrick;
import org.catrobat.catroid.content.bricks.SetMassBrick;
import org.catrobat.catroid.content.bricks.SetParticleColorBrick;
import org.catrobat.catroid.content.bricks.SetPenColorBrick;
import org.catrobat.catroid.content.bricks.SetPenSizeBrick;
import org.catrobat.catroid.content.bricks.SetPhysicsObjectTypeBrick;
import org.catrobat.catroid.content.bricks.SetRotationStyleBrick;
import org.catrobat.catroid.content.bricks.SetSizeToBrick;
import org.catrobat.catroid.content.bricks.SetTempoBrick;
import org.catrobat.catroid.content.bricks.SetThreadColorBrick;
import org.catrobat.catroid.content.bricks.SetTransparencyBrick;
import org.catrobat.catroid.content.bricks.SetUiColorBrick;
import org.catrobat.catroid.content.bricks.SetUiSizeBrick;
import org.catrobat.catroid.content.bricks.SetUiStyleBrick;
import org.catrobat.catroid.content.bricks.SetUiVisibleBrick;
import org.catrobat.catroid.content.bricks.SetVariableBrick;
import org.catrobat.catroid.content.bricks.SetVelocityBrick;
import org.catrobat.catroid.content.bricks.SetVideoLayerBrick;
import org.catrobat.catroid.content.bricks.SetVideoRepeatBrick;
import org.catrobat.catroid.content.bricks.SetVideoSpeedBrick;
import org.catrobat.catroid.content.bricks.SetVideoTransparencyBrick;
import org.catrobat.catroid.content.bricks.SetVideoVolumeBrick;
import org.catrobat.catroid.content.bricks.SetVolumeToBrick;
import org.catrobat.catroid.content.bricks.SetXBrick;
import org.catrobat.catroid.content.bricks.SetYBrick;
import org.catrobat.catroid.content.bricks.SewUpBrick;
import org.catrobat.catroid.content.bricks.ShareLaserBrick;
import org.catrobat.catroid.content.bricks.SharePlotBrick;
import org.catrobat.catroid.content.bricks.ShowBrick;
import org.catrobat.catroid.content.bricks.ShowJoystickBrick;
import org.catrobat.catroid.content.bricks.ShowTextBrick;
import org.catrobat.catroid.content.bricks.ShowTextColorSizeAlignmentBrick;
import org.catrobat.catroid.content.bricks.ShowToastBrick;
import org.catrobat.catroid.content.bricks.ShowUiBarBrick;
import org.catrobat.catroid.content.bricks.ShowUiButtonBrick;
import org.catrobat.catroid.content.bricks.ShowUiCounterBrick;
import org.catrobat.catroid.content.bricks.ShowUiIconsBrick;
import org.catrobat.catroid.content.bricks.ShowUiMessageBrick;
import org.catrobat.catroid.content.bricks.ShowUiPanelBrick;
import org.catrobat.catroid.content.bricks.ShowUiPictureBrick;
import org.catrobat.catroid.content.bricks.ShowUiRingBrick;
import org.catrobat.catroid.content.bricks.ShowUiSliderBrick;
import org.catrobat.catroid.content.bricks.ShowUiSwitchBrick;
import org.catrobat.catroid.content.bricks.ShowUiTextBrick;
import org.catrobat.catroid.content.bricks.ShowUiTimerBrick;
import org.catrobat.catroid.content.bricks.SimulateGamepadButtonBrick;
import org.catrobat.catroid.content.bricks.SimulateGamepadStickBrick;
import org.catrobat.catroid.content.bricks.SpeakAndWaitBrick;
import org.catrobat.catroid.content.bricks.SpeakBrick;
import org.catrobat.catroid.content.bricks.StampBrick;
import org.catrobat.catroid.content.bricks.StartCutBrick;
import org.catrobat.catroid.content.bricks.StartEngraveBrick;
import org.catrobat.catroid.content.bricks.StartListeningBrick;
import org.catrobat.catroid.content.bricks.StartPlotBrick;
import org.catrobat.catroid.content.bricks.StitchBrick;
import org.catrobat.catroid.content.bricks.Stop3DAnimationBrick;
import org.catrobat.catroid.content.bricks.StopAllSoundsBrick;
import org.catrobat.catroid.content.bricks.StopAllVideosBrick;
import org.catrobat.catroid.content.bricks.StopCutBrick;
import org.catrobat.catroid.content.bricks.StopEngraveBrick;
import org.catrobat.catroid.content.bricks.StopMovingWithJoystickBrick;
import org.catrobat.catroid.content.bricks.StopPlotBrick;
import org.catrobat.catroid.content.bricks.StopRunningStitchBrick;
import org.catrobat.catroid.content.bricks.StopScriptBrick;
import org.catrobat.catroid.content.bricks.StopSoundBrick;
import org.catrobat.catroid.content.bricks.StopVideoBrick;
import org.catrobat.catroid.content.bricks.StoreCSVIntoUserListBrick;
import org.catrobat.catroid.content.bricks.StoreJoystickValueBrick;
import org.catrobat.catroid.content.bricks.StoreVideoValueBrick;
import org.catrobat.catroid.content.bricks.TapAtBrick;
import org.catrobat.catroid.content.bricks.TapForBrick;
import org.catrobat.catroid.content.bricks.ThinkBubbleBrick;
import org.catrobat.catroid.content.bricks.ThinkForBubbleBrick;
import org.catrobat.catroid.content.bricks.TopDown3DCameraBrick;
import org.catrobat.catroid.content.bricks.TouchAndSlideBrick;
import org.catrobat.catroid.content.bricks.TripleStitchBrick;
import org.catrobat.catroid.content.bricks.Turn3DCameraBrick;
import org.catrobat.catroid.content.bricks.Turn3DCameraWithFingerBrick;
import org.catrobat.catroid.content.bricks.Turn3DCameraWithJoystickBrick;
import org.catrobat.catroid.content.bricks.Turn3DObjectBrick;
import org.catrobat.catroid.content.bricks.Turn3DWithJoystickBrick;
import org.catrobat.catroid.content.bricks.TurnLeftBrick;
import org.catrobat.catroid.content.bricks.TurnLeftSpeedBrick;
import org.catrobat.catroid.content.bricks.TurnRightBrick;
import org.catrobat.catroid.content.bricks.TurnRightSpeedBrick;
import org.catrobat.catroid.content.bricks.VibrationBrick;
import org.catrobat.catroid.content.bricks.WaitBrick;
import org.catrobat.catroid.content.bricks.WaitTillIdleBrick;
import org.catrobat.catroid.content.bricks.WaitUntilBrick;
import org.catrobat.catroid.content.bricks.WaitUntilJoystickBrick;
import org.catrobat.catroid.content.bricks.WebRequestBrick;
import org.catrobat.catroid.content.bricks.WhenBackgroundChangesBrick;
import org.catrobat.catroid.content.bricks.WhenBounceOffBrick;
import org.catrobat.catroid.content.bricks.WhenBrick;
import org.catrobat.catroid.content.bricks.WhenClonedBrick;
import org.catrobat.catroid.content.bricks.WhenConditionBrick;
import org.catrobat.catroid.content.bricks.WhenGamepadButtonBrick;
import org.catrobat.catroid.content.bricks.WhenGamepadButtonPressedBrick;
import org.catrobat.catroid.content.bricks.WhenJoystickReleasedBrick;
import org.catrobat.catroid.content.bricks.WhenRaspiPinChangedBrick;
import org.catrobat.catroid.content.bricks.WhenStageExitedBrick;
import org.catrobat.catroid.content.bricks.WhenStartedBrick;
import org.catrobat.catroid.content.bricks.WhenTouchDownBrick;
import org.catrobat.catroid.content.bricks.WhenUiBrick;
import org.catrobat.catroid.content.bricks.WriteEmbroideryToFileBrick;
import org.catrobat.catroid.content.bricks.WriteListOnDeviceBrick;
import org.catrobat.catroid.content.bricks.WriteVariableOnDeviceBrick;
import org.catrobat.catroid.content.bricks.WriteVariableToFileBrick;
import org.catrobat.catroid.content.bricks.ZigZagStitchBrick;
import org.catrobat.catroid.ui.fragment.CategoryBricksFactory;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import androidx.test.core.app.ApplicationProvider;

import static android.content.SharedPreferences.Editor;

import static junit.framework.Assert.assertEquals;

import static org.catrobat.catroid.ui.settingsfragments.SettingsFragment.SETTINGS_SHOW_AI_SPEECH_RECOGNITION_SENSORS;
import static org.catrobat.catroid.ui.settingsfragments.SettingsFragment.SETTINGS_SHOW_AI_SPEECH_SYNTHETIZATION_SENSORS;
import static org.catrobat.catroid.ui.settingsfragments.SettingsFragment.SETTINGS_SHOW_PHYSICAL_GAMEPAD_BRICKS;

@RunWith(Parameterized.class)
public class BrickCategoryTest {

	private final List<String> speechAISettings = new ArrayList<>(Arrays.asList(
			SETTINGS_SHOW_AI_SPEECH_RECOGNITION_SENSORS,
			SETTINGS_SHOW_AI_SPEECH_SYNTHETIZATION_SENSORS));

	@Parameterized.Parameters(name = "{0}")
	public static Collection<Object[]> data() {
		return Arrays.asList(new Object[][] {
				{"Motion", Arrays.asList(PlaceAtBrick.class,
						SetXBrick.class,
						SetYBrick.class,
						ChangeXByNBrick.class,
						ChangeYByNBrick.class,
						GoToBrick.class,
						IfOnEdgeBounceBrick.class,
						MoveNStepsBrick.class,
						TurnLeftBrick.class,
						TurnRightBrick.class,
						PointInDirectionBrick.class,
						PointToBrick.class,
						ArcBrick.class,
						GoThroughBrick.class,
						SetRotationStyleBrick.class,
						GlideToBrick.class,
						GoNStepsBackBrick.class,
						ComeToFrontBrick.class,
						SetCameraFocusPointBrick.class,
						VibrationBrick.class,
						SetPhysicsObjectTypeBrick.class,
						WhenBounceOffBrick.class,
						SetVelocityBrick.class,
						TurnLeftSpeedBrick.class,
						TurnRightSpeedBrick.class,
						SetGravityBrick.class,
						SetMassBrick.class,
						SetBounceBrick.class,
						SetFrictionBrick.class,
						FadeParticleEffectBrick.class)},
				{"Embroidery", Arrays.asList(StitchBrick.class,
						SetThreadColorBrick.class,
						RunningStitchBrick.class,
						ZigZagStitchBrick.class,
						TripleStitchBrick.class,
						SewUpBrick.class,
						StopRunningStitchBrick.class,
						WriteEmbroideryToFileBrick.class,
						PlaceAtBrick.class,
						SetXBrick.class,
						SetYBrick.class,
						ChangeXByNBrick.class,
						ChangeYByNBrick.class,
						MoveNStepsBrick.class,
						TurnLeftBrick.class,
						TurnRightBrick.class,
						PointInDirectionBrick.class,
						ArcBrick.class,
						GoThroughBrick.class)},
				{"Laser Cutter", Arrays.asList(StartEngraveBrick.class,
						StopEngraveBrick.class,
						StartCutBrick.class,
						StopCutBrick.class,
						SaveLaserBrick.class,
						ShareLaserBrick.class,
						PlaceAtBrick.class,
						SetXBrick.class,
						SetYBrick.class,
						ChangeXByNBrick.class,
						ChangeYByNBrick.class,
						MoveNStepsBrick.class,
						TurnLeftBrick.class,
						TurnRightBrick.class,
						PointInDirectionBrick.class,
						ArcBrick.class,
						GoThroughBrick.class)},
				{"Plot", Arrays.asList(StartPlotBrick.class,
						StopPlotBrick.class,
						SavePlotBrick.class,
						SharePlotBrick.class,
						PlaceAtBrick.class,
						SetXBrick.class,
						SetYBrick.class,
						ChangeXByNBrick.class,
						ChangeYByNBrick.class,
						MoveNStepsBrick.class,
						TurnLeftBrick.class,
						TurnRightBrick.class,
						PointInDirectionBrick.class,
						ArcBrick.class,
						GoThroughBrick.class)},
				{"Event", Arrays.asList(WhenStartedBrick.class,
						WhenBrick.class,
						WhenTouchDownBrick.class,
						WhenJoystickReleasedBrick.class,
						WhenUiBrick.class,
						BroadcastReceiverBrick.class,
						BroadcastBrick.class,
						BroadcastWaitBrick.class,
						WhenConditionBrick.class,
						WhenBounceOffBrick.class,
						WhenBackgroundChangesBrick.class,
						WhenClonedBrick.class,
						CloneBrick.class,
						DeleteThisCloneBrick.class,
						WhenStageExitedBrick.class,
						WhenGamepadButtonPressedBrick.class)},
				{"Looks", Arrays.asList(SetLookBrick.class,
						SetLookByIndexBrick.class,
						NextLookBrick.class,
						PreviousLookBrick.class,
						SetSizeToBrick.class,
						ChangeSizeByNBrick.class,
						HideBrick.class,
						ShowBrick.class,
						AskBrick.class,
						SayBubbleBrick.class,
						SayForBubbleBrick.class,
						ThinkBubbleBrick.class,
						ThinkForBubbleBrick.class,
						ShowTextBrick.class,
						ShowTextColorSizeAlignmentBrick.class,
						ShowToastBrick.class,
						SetTransparencyBrick.class,
						ChangeTransparencyByNBrick.class,
						SetBrightnessBrick.class,
						ChangeBrightnessByNBrick.class,
						SetColorBrick.class,
						ChangeColorByNBrick.class,
						FadeParticleEffectBrick.class,
						ParticleEffectAdditivityBrick.class,
						SetParticleColorBrick.class,
						ClearGraphicEffectBrick.class,
						SetCameraFocusPointBrick.class,
						WhenBackgroundChangesBrick.class,
						SetBackgroundBrick.class,
						SetBackgroundByIndexBrick.class,
						SetBackgroundAndWaitBrick.class,
						SetBackgroundByIndexAndWaitBrick.class,
						CameraBrick.class,
						ChooseCameraBrick.class,
						FlashBrick.class,
						LookRequestBrick.class,
						PaintNewLookBrick.class,
						EditLookBrick.class,
						CopyLookBrick.class,
						DeleteLookBrick.class,
						OpenUrlBrick.class)},
				{"Pen", Arrays.asList(PenDownBrick.class,
						PenUpBrick.class,
						SetPenSizeBrick.class,
						SetPenColorBrick.class,
						StampBrick.class,
						ClearBackgroundBrick.class)},
				{"Joystick", Arrays.asList(WhenJoystickReleasedBrick.class,
						MoveWithJoystickBrick.class,
						MoveAlongAxisWithJoystickBrick.class,
						GlideWithJoystickBrick.class,
						DriveWithJoystickBrick.class,
						PointWithJoystickBrick.class,
						MoveStepsWithJoystickBrick.class,
						SetJoystickSpeedBrick.class,
						ChangeJoystickSpeedBrick.class,
						SetJoystickEdgeBrick.class,
						StopMovingWithJoystickBrick.class,
						ShowJoystickBrick.class,
						PlaceJoystickBrick.class,
						HideJoystickBrick.class,
						HideAllJoysticksBrick.class,
						WaitUntilJoystickBrick.class,
						StoreJoystickValueBrick.class,
						SetJoystickPlacementBrick.class,
						SetJoystickReleaseBrick.class,
						SetJoystickDirectionsBrick.class,
						SetJoystickDeadZoneBrick.class,
						SetJoystickSensitivityBrick.class,
						SetJoystickEnabledBrick.class,
						SetJoystickVibrationBrick.class,
						MoveJoystickKnobBrick.class,
						SetJoystickSizeBrick.class,
						SetJoystickTransparencyBrick.class,
						SetJoystickColorBrick.class,
						SetJoystickKnobColorBrick.class,
						SetJoystickStyleBrick.class,
						SetJoystickPictureBrick.class,
						RemoveJoystickPicturesBrick.class,
						ResetJoystickBrick.class)},
				{"Video", Arrays.asList(PlayVideoBrick.class,
						PlayVideoAndWaitBrick.class,
						StopVideoBrick.class,
						PauseVideoBrick.class,
						ResumeVideoBrick.class,
						StopAllVideosBrick.class,
						PlaceVideoBrick.class,
						SetVideoLayerBrick.class,
						SetVideoTransparencyBrick.class,
						SetVideoVolumeBrick.class,
						SetVideoSpeedBrick.class,
						SetVideoRepeatBrick.class,
						JumpInVideoBrick.class,
						StoreVideoValueBrick.class)},
				{"3D", Arrays.asList(Add3DFileBrick.class,
						Add3DShapeBrick.class,
						Copy3DObjectBrick.class,
						Remove3DObjectBrick.class,
						RemoveAll3DObjectsBrick.class,
						Set3DVisibleBrick.class,
						Place3DObjectBrick.class,
						Keep3DObjectBrick.class,
						Change3DPositionBrick.class,
						Glide3DObjectBrick.class,
						Move3DForwardBrick.class,
						Set3DRotationBrick.class,
						Turn3DObjectBrick.class,
						Point3DObjectBrick.class,
						Set3DSizeBrick.class,
						Set3DColorBrick.class,
						Set3DTransparencyBrick.class,
						Play3DAnimationBrick.class,
						Stop3DAnimationBrick.class,
						Set3DBehaviorBrick.class,
						Jump3DObjectBrick.class,
						Set3DVelocityBrick.class,
						Move3DWithJoystickBrick.class,
						Turn3DWithJoystickBrick.class,
						Place3DCameraBrick.class,
						Point3DCameraBrick.class,
						Follow3DObjectBrick.class,
						TopDown3DCameraBrick.class,
						Turn3DCameraBrick.class,
						Turn3DCameraWithFingerBrick.class,
						Turn3DCameraWithJoystickBrick.class,
						Set3DViewAngleBrick.class,
						Set3DSkyBrick.class,
						Set3DLightBrick.class,
						Set3DShadowsBrick.class,
						Set3DGraphicsBrick.class,
						Set3DGravityBrick.class,
						Reset3DWorldBrick.class)},
				{"Ads", Arrays.asList(ShowVideoAdBrick.class,
						SetUpAdMobBrick.class,
						ShowAdBannerBrick.class,
						HideAdBannerBrick.class,
						LoadAdBrick.class,
						ShowFullScreenAdBrick.class,
						ShowRewardedAdBrick.class,
						ShowAdPrivacyBrick.class)},
				{"UI", Arrays.asList(WhenUiBrick.class,
						ShowUiBarBrick.class,
						ShowUiRingBrick.class,
						ShowUiIconsBrick.class,
						ShowUiTextBrick.class,
						ShowUiCounterBrick.class,
						ShowUiTimerBrick.class,
						ShowUiButtonBrick.class,
						ShowUiSwitchBrick.class,
						ShowUiSliderBrick.class,
						ShowUiPanelBrick.class,
						ShowUiPictureBrick.class,
						ShowUiMessageBrick.class,
						SetUiSizeBrick.class,
						GlideUiBrick.class,
						SetUiColorBrick.class,
						SetUiStyleBrick.class,
						AnimateUiBrick.class,
						SetUiVisibleBrick.class,
						RemoveUiBrick.class)},
				{"Game Jolt", Arrays.asList(SetUpGameJoltBrick.class,
						ShowGameJoltLoginBrick.class,
						LogInGameJoltBrick.class,
						LogOutGameJoltBrick.class,
						StoreGameJoltPlayerBrick.class,
						UnlockTrophyBrick.class,
						TakeBackTrophyBrick.class,
						ShowTrophiesBrick.class,
						AddScoreBrick.class,
						ShowLeaderboardBrick.class,
						StoreScoreBrick.class,
						SaveInCloudBrick.class,
						LoadFromCloudBrick.class)},
				{"Sound", Arrays.asList(PlaySoundBrick.class,
						PlaySoundAndWaitBrick.class,
						PlaySoundAtBrick.class,
						StopSoundBrick.class,
						StopAllSoundsBrick.class,
						SetVolumeToBrick.class,
						ChangeVolumeByNBrick.class,
						SpeakBrick.class,
						SpeakAndWaitBrick.class,
						AskSpeechBrick.class,
						StartListeningBrick.class,
						SetListeningLanguageBrick.class,
						SetInstrumentBrick.class,
						PlayNoteForBeatsBrick.class,
						PlayDrumForBeatsBrick.class,
						SetTempoBrick.class,
						ChangeTempoByNBrick.class,
						PauseForBeatsBrick.class)},
				{"Control", Arrays.asList(WaitBrick.class,
						NoteBrick.class,
						ForeverBrick.class,
						IfLogicBeginBrick.class,
						IfThenLogicBeginBrick.class,
						WaitUntilBrick.class,
						RepeatBrick.class,
						RepeatUntilBrick.class,
						ForVariableFromToBrick.class,
						ForItemInUserListBrick.class,
						SceneTransitionBrick.class,
						SceneStartBrick.class,
						ExitStageBrick.class,
						StopScriptBrick.class,
						WaitTillIdleBrick.class,
						WhenClonedBrick.class,
						CloneBrick.class,
						DeleteThisCloneBrick.class,
						BroadcastReceiverBrick.class,
						BroadcastBrick.class,
						BroadcastWaitBrick.class,
						TapAtBrick.class,
						TapForBrick.class,
						TouchAndSlideBrick.class,
						OpenUrlBrick.class)},
				{"Data", Arrays.asList(SetVariableBrick.class,
						ChangeVariableBrick.class,
						ShowTextBrick.class,
						ShowTextColorSizeAlignmentBrick.class,
						HideTextBrick.class,
						WriteVariableOnDeviceBrick.class,
						ReadVariableFromDeviceBrick.class,
						WriteVariableToFileBrick.class,
						ReadVariableFromFileBrick.class,
						AddItemToUserListBrick.class,
						DeleteItemOfUserListBrick.class,
						ClearUserListBrick.class,
						InsertItemIntoUserListBrick.class,
						ReplaceItemInUserListBrick.class,
						WriteListOnDeviceBrick.class,
						ReadListFromDeviceBrick.class,
						StoreCSVIntoUserListBrick.class,
						WebRequestBrick.class,
						LookRequestBrick.class,
						AskBrick.class,
						AskSpeechBrick.class,
						StartListeningBrick.class)},
				{"Device", Arrays.asList(
						ResetTimerBrick.class,
						ShowToastBrick.class,
						WhenBrick.class,
						WhenTouchDownBrick.class,
						WhenGamepadButtonPressedBrick.class,
						WebRequestBrick.class,
						LookRequestBrick.class,
						OpenUrlBrick.class,
						VibrationBrick.class,
						SpeakBrick.class,
						SpeakAndWaitBrick.class,
						AskSpeechBrick.class,
						StartListeningBrick.class,
						CameraBrick.class,
						ChooseCameraBrick.class,
						FlashBrick.class,
						WriteVariableOnDeviceBrick.class,
						ReadVariableFromDeviceBrick.class,
						WriteVariableToFileBrick.class,
						ReadVariableFromFileBrick.class,
						WriteListOnDeviceBrick.class,
						ReadListFromDeviceBrick.class,
						TapAtBrick.class,
						TapForBrick.class,
						TouchAndSlideBrick.class)
				},
				{"Lego NXT", Arrays.asList(LegoNxtMotorTurnAngleBrick.class,
						LegoNxtMotorStopBrick.class,
						LegoNxtMotorMoveBrick.class,
						LegoNxtPlayToneBrick.class)},
				{"Lego EV3", Arrays.asList(LegoEv3MotorTurnAngleBrick.class,
						LegoEv3MotorMoveBrick.class,
						LegoEv3MotorStopBrick.class,
						LegoEv3PlayToneBrick.class,
						LegoEv3SetLedBrick.class)},
				{"AR.Drone 2.0", Arrays.asList(DroneTakeOffLandBrick.class,
						DroneEmergencyBrick.class,
						DroneMoveUpBrick.class,
						DroneMoveDownBrick.class,
						DroneMoveLeftBrick.class,
						DroneMoveRightBrick.class,
						DroneMoveForwardBrick.class,
						DroneMoveBackwardBrick.class,
						DroneTurnLeftBrick.class,
						DroneTurnRightBrick.class,
						DroneFlipBrick.class,
						DronePlayLedAnimationBrick.class,
						DroneSwitchCameraBrick.class)},
				{"Jumping Sumo", Arrays.asList(JumpingSumoMoveForwardBrick.class,
						JumpingSumoMoveBackwardBrick.class,
						JumpingSumoAnimationsBrick.class,
						JumpingSumoSoundBrick.class,
						JumpingSumoNoSoundBrick.class,
						JumpingSumoJumpLongBrick.class,
						JumpingSumoJumpHighBrick.class,
						JumpingSumoRotateLeftBrick.class,
						JumpingSumoRotateRightBrick.class,
						JumpingSumoTurnBrick.class,
						JumpingSumoTakingPictureBrick.class)},
				{"Phiro", Arrays.asList(PhiroMotorMoveForwardBrick.class,
						PhiroMotorMoveBackwardBrick.class,
						PhiroMotorStopBrick.class,
						PhiroPlayToneBrick.class,
						PhiroRGBLightBrick.class,
						PhiroIfLogicBeginBrick.class,
						SetVariableBrick.class,
						SetVariableBrick.class,
						SetVariableBrick.class,
						SetVariableBrick.class,
						SetVariableBrick.class,
						SetVariableBrick.class)},
				{"Arduino", Arrays.asList(ArduinoSendDigitalValueBrick.class,
						ArduinoSendPWMValueBrick.class)},
				{"Chromecast", Arrays.asList(WhenGamepadButtonBrick.class)},
				{"Raspberry Pi", Arrays.asList(WhenRaspiPinChangedBrick.class,
						RaspiIfLogicBeginBrick.class,
						RaspiSendDigitalValueBrick.class,
						RaspiPwmBrick.class)},
				{"Testing", Arrays.asList(AssertEqualsBrick.class,
						AssertUserListsBrick.class,
						ParameterizedBrick.class,
						WaitTillIdleBrick.class,
						TapAtBrick.class,
						TapForBrick.class,
						TouchAndSlideBrick.class,
						SimulateGamepadButtonBrick.class,
						SimulateGamepadStickBrick.class,
						FinishStageBrick.class,
						WhenStageExitedBrick.class,
						StoreCSVIntoUserListBrick.class,
						WebRequestBrick.class)},
		});
	}

	@Parameterized.Parameter
	public String category;

	@Parameterized.Parameter(1)
	public List<Class> expectedClasses;

	private CategoryBricksFactory categoryBricksFactory;

	@Before
	public void setUp() throws Exception {
		Editor sharedPreferencesEditor = PreferenceManager
				.getDefaultSharedPreferences(ApplicationProvider.getApplicationContext()).edit();

		sharedPreferencesEditor.clear();
		// The speech AI settings have to be activated here, because these bricks have no own
		// brick category.
		for (String setting : speechAISettings) {
			sharedPreferencesEditor.putBoolean(setting, true);
		}
		// The physical gamepad bricks have no own brick category either, so their setting is
		// activated as well. It adds the event brick to the Device and Event categories and the
		// Simulate gamepad button brick to the Testing category.
		sharedPreferencesEditor.putBoolean(SETTINGS_SHOW_PHYSICAL_GAMEPAD_BRICKS, true);
		sharedPreferencesEditor.commit();

		createProject(ApplicationProvider.getApplicationContext());
		categoryBricksFactory = new CategoryBricksFactory();
	}

	@After
	public void tearDown() {
		Editor sharedPreferencesEditor = PreferenceManager
				.getDefaultSharedPreferences(ApplicationProvider.getApplicationContext()).edit();
		sharedPreferencesEditor.clear().commit();
	}

	public void createProject(Context context) {
		Project project = new Project(context, getClass().getSimpleName());
		Sprite sprite = new Sprite("testSprite");
		Script script = new StartScript();
		script.addBrick(new SetXBrick());
		sprite.addScript(script);
		project.getDefaultScene().addSprite(sprite);
		ProjectManager.getInstance().setCurrentProject(project);
		ProjectManager.getInstance().setCurrentSprite(sprite);
		ProjectManager.getInstance().setCurrentlyEditedScene(project.getDefaultScene());
	}

	@Test
	public void testBrickCategory() {
		List<Brick> categoryBricks = categoryBricksFactory.getBricks(category, false,
				ApplicationProvider.getApplicationContext());

		List<Class> brickClasses = new ArrayList<>();
		for (Brick brick : categoryBricks) {
			brickClasses.add(brick.getClass());
		}

		assertEquals(expectedClasses, brickClasses);
	}
}

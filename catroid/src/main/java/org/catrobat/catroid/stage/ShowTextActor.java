/*
 * Catroid: An on-device visual programming system for Android devices
 * Copyright (C) 2010-2025 The Catrobat Team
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

package org.catrobat.catroid.stage;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.opengl.GLES20;
import android.opengl.GLUtils;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;

import org.catrobat.catroid.CatroidApplication;
import org.catrobat.catroid.ProjectManager;
import org.catrobat.catroid.R;
import org.catrobat.catroid.common.ScreenValues;
import org.catrobat.catroid.content.Sprite;
import org.catrobat.catroid.formulaeditor.UserVariable;
import org.catrobat.catroid.utils.ShowTextUtils.AndroidStringProvider;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

import static org.catrobat.catroid.utils.ShowTextUtils.ALIGNMENT_STYLE_CENTERED;
import static org.catrobat.catroid.utils.ShowTextUtils.DEFAULT_TEXT_SIZE;
import static org.catrobat.catroid.utils.ShowTextUtils.DEFAULT_X_OFFSET;
import static org.catrobat.catroid.utils.ShowTextUtils.calculateAlignmentValuesForText;
import static org.catrobat.catroid.utils.ShowTextUtils.calculateColorRGBs;
import static org.catrobat.catroid.utils.ShowTextUtils.getStringAsInteger;
import static org.catrobat.catroid.utils.ShowTextUtils.isNumberAndInteger;
import static org.catrobat.catroid.utils.ShowTextUtils.isValidColorString;
import static org.catrobat.catroid.utils.ShowTextUtils.sanitizeTextSize;

public class ShowTextActor extends Actor {

	private static final int VARIABLE_LISTS = 3;
	private static final int DEFAULT_ALIGNMENT = ALIGNMENT_STYLE_CENTERED;
	private float textSize;
	private int xPosition;
	private int yPosition;
	private String color;
	private UserVariable variableToShow;
	private String variableNameToCompare;
	private int alignment;
	private Sprite sprite;
	private AndroidStringProvider androidStringProvider;
	private final TextPicture[] pictures = new TextPicture[VARIABLE_LISTS];

	public ShowTextActor(UserVariable userVariable, int xPosition, int yPosition, float relativeSize,
			String color, Sprite sprite, int alignment, AndroidStringProvider androidStringProvider) {
		this.variableToShow = userVariable;
		this.variableNameToCompare = variableToShow.getName();
		this.xPosition = xPosition;
		this.yPosition = yPosition;
		this.textSize = DEFAULT_TEXT_SIZE * relativeSize;
		this.color = color;
		this.sprite = sprite;
		this.alignment = alignment;
		this.androidStringProvider = androidStringProvider;
	}

	public ShowTextActor(UserVariable userVariable, int xPosition, int yPosition, float relativeSize,
			String color, Sprite sprite, AndroidStringProvider androidStringProvider) {
		this.variableToShow = userVariable;
		this.variableNameToCompare = variableToShow.getName();
		this.xPosition = xPosition;
		this.yPosition = yPosition;
		this.textSize = DEFAULT_TEXT_SIZE * relativeSize;
		this.color = color;
		this.sprite = sprite;
		this.alignment = DEFAULT_ALIGNMENT;
		this.androidStringProvider = androidStringProvider;
	}

	@Override
	public void draw(Batch batch, float parentAlpha) {
		drawVariables(ProjectManager.getInstance().getCurrentProject().getUserVariables(), batch, 0);
		drawVariables(ProjectManager.getInstance().getCurrentProject().getMultiplayerVariables(), batch, 1);
		drawVariables(sprite.getUserVariables(), batch, 2);
	}

	private void drawVariables(List<UserVariable> variableList, Batch batch, int slot) {
		if (variableList == null) {
			return;
		}

		if (variableToShow.isDummy()) {
			drawText(batch, slot,
					CatroidApplication.getAppContext().getString(R.string.no_variable_selected),
					xPosition, yPosition, color);
		} else {
			for (UserVariable variable : variableList) {
				if (variable.getName().equals(variableToShow.getName())) {
					String variableValueString;
					Object value = variable.getValue();
					if (value instanceof Boolean) {
						variableValueString = androidStringProvider.getTrueOrFalse((Boolean) value);
					} else {
						variableValueString = variable.getValue().toString();
					}
					if (variableValueString.isEmpty()) {
						continue;
					}
					if (variable.getVisible()) {
						if (isNumberAndInteger(variableValueString)) {
							drawText(batch, slot, getStringAsInteger(variableValueString), xPosition, yPosition, color);
						} else {
							drawText(batch, slot, variableValueString, xPosition, yPosition, color);
						}
					}
					break;
				}
			}
		}
	}

	private void drawText(Batch batch, int slot, String text, float posX, float posY, String color) {
		if (isValidColorString(color)) {
			int[] rgb = calculateColorRGBs(color.toUpperCase(Locale.getDefault()));
			batch.setColor((float) rgb[0] / 255, (float) rgb[1] / 255, (float) rgb[2] / 255, 1);
		}
		int availableWidth = (int) Math.ceil(ScreenValues.currentScreenResolution.getWidth() + 2 * Math.abs(posX));
		TextPicture picture = pictures[slot];
		if (picture == null || !picture.shows(text, color, textSize, availableWidth)) {
			if (picture != null) {
				// The batch may still have to draw the old picture.
				batch.flush();
				picture.texture.dispose();
			}
			picture = new TextPicture(text, color, textSize, availableWidth, alignment);
			pictures[slot] = picture;
		}
		batch.draw(picture.texture, posX - DEFAULT_X_OFFSET - picture.textStart, posY - sanitizeTextSize(textSize));
	}

	@Override
	protected void setStage(Stage stage) {
		super.setStage(stage);
		if (stage == null) {
			for (int slot = 0; slot < pictures.length; slot++) {
				if (pictures[slot] != null) {
					pictures[slot].texture.dispose();
					pictures[slot] = null;
				}
			}
		}
	}

	/** Drawing a text is slow, so its picture is kept until the text changes. */
	private static final class TextPicture {
		private final String text;
		private final String color;
		private final float textSize;
		private final int fullWidth;
		private final int width;
		private final int textStart;
		private final Texture texture;

		TextPicture(String text, String color, float textSize, int availableWidth, int alignment) {
			this.text = text;
			this.color = color;
			this.textSize = textSize;

			Paint paint = new Paint();
			paint.setTextSize(sanitizeTextSize(textSize));
			if (isValidColorString(color)) {
				int[] rgb = calculateColorRGBs(color.toUpperCase(Locale.getDefault()));
				paint.setColor((0xFF000000) | (rgb[0] << 16) | (rgb[1] << 8) | (rgb[2]));
			} else {
				paint.setColor(Color.BLACK);
			}
			float baseline = -paint.ascent();
			paint.setAntiAlias(true);

			fullWidth = (int) paint.measureText(text);
			width = Math.min(availableWidth, fullWidth);
			textStart = calculateAlignmentValuesForText(paint, width, alignment);
			int height = (int) (baseline + paint.descent());

			Bitmap bitmap = Bitmap.createBitmap(Math.max(1, width), Math.max(1, height), Bitmap.Config.ARGB_8888);
			new Canvas(bitmap).drawText(text, textStart, baseline, paint);
			texture = new Texture(bitmap.getWidth(), bitmap.getHeight(), Pixmap.Format.RGBA8888);
			GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture.getTextureObjectHandle());
			GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0);
			GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0);
			bitmap.recycle();
		}

		boolean shows(String text, String color, float textSize, int availableWidth) {
			return this.text.equals(text) && Objects.equals(this.color, color) && this.textSize == textSize
					&& width == Math.min(availableWidth, fullWidth);
		}
	}

	public void setPositionX(int xPosition) {
		this.xPosition = xPosition;
	}

	public void setPositionY(int yPosition) {
		this.yPosition = yPosition;
	}

	public String getVariableNameToCompare() {
		return variableNameToCompare;
	}

	public Sprite getSprite() {
		return sprite;
	}
}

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

import android.content.res.Resources;
import android.util.DisplayMetrics;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.scenes.scene2d.Actor;

import org.catrobat.catroid.ProjectManager;
import org.catrobat.catroid.content.PenConfiguration;
import org.catrobat.catroid.content.Sprite;
import org.catrobat.catroid.content.XmlHeader;

public class PenActor extends Actor {
	private FrameBuffer buffer;
	private Batch bufferBatch;
	private final float screenRatio;

	private TextureRegion region;
	private final int width;
	private final int height;
	private boolean isEmpty = true;

	public PenActor() {
		XmlHeader header = ProjectManager.getInstance().getCurrentProject().getXmlHeader();
		width = header.virtualScreenWidth;
		height = header.virtualScreenHeight;
		screenRatio = calculateScreenRatio();
	}

	@Override
	public void draw(Batch batch, float parentAlpha) {
		if (hasLinesToDraw()) {
			// The lines use another program on the graphics chip than the batch.
			batch.end();
			drawLines();
			batch.begin();
		}
		if (!isEmpty) {
			batch.setColor(1f, 1f, 1f, parentAlpha);
			batch.draw(region, -width / 2, -height / 2);
		}
	}

	private boolean hasLinesToDraw() {
		for (Sprite sprite : StageActivity.stageListener.getSpritesFromStage()) {
			if (sprite.penConfiguration.hasLinesToDraw()) {
				return true;
			}
		}
		return false;
	}

	private void drawLines() {
		beginBuffer();
		Gdx.gl20.glEnable(GL20.GL_BLEND);
		Gdx.gl20.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
		for (Sprite sprite : StageActivity.stageListener.getSpritesFromStage()) {
			PenConfiguration pen = sprite.penConfiguration;
			if (pen.hasLinesToDraw()) {
				pen.drawLinesForSprite(screenRatio, getStage().getViewport().getCamera());
			}
		}
		buffer.end();
	}

	/** Most programs never draw with the pen, so the picture for it is only created when needed. */
	private void beginBuffer() {
		if (buffer == null) {
			buffer = new FrameBuffer(Pixmap.Format.RGBA8888, width, height, false);
			region = new TextureRegion(buffer.getColorBufferTexture());
			region.flip(false, true);
			buffer.begin();
			clearBuffer();
		} else {
			buffer.begin();
		}
		isEmpty = false;
	}

	private void clearBuffer() {
		Gdx.gl20.glClearColor(0f, 0f, 0f, 0f);
		Gdx.gl20.glClear(GL20.GL_COLOR_BUFFER_BIT);
	}

	public void reset() {
		if (isEmpty) {
			return;
		}
		buffer.begin();
		clearBuffer();
		buffer.end();
		isEmpty = true;
	}

	public void stampToFrameBuffer() {
		if (bufferBatch == null) {
			bufferBatch = new SpriteBatch();
			bufferBatch.setProjectionMatrix(new OrthographicCamera(width, height).combined);
		}
		beginBuffer();
		bufferBatch.begin();
		for (Sprite sprite : StageActivity.stageListener.getSpritesFromStage()) {
			PenConfiguration pen = sprite.penConfiguration;
			if (pen.hasStamp()) {
				sprite.look.draw(bufferBatch, 1.0f);
				pen.setStamp(false);
			}
		}
		bufferBatch.end();
		buffer.end();
	}

	public void dispose() {
		if (buffer != null) {
			buffer.dispose();
			buffer = null;
			region = null;
			isEmpty = true;
		}
		if (bufferBatch != null) {
			bufferBatch.dispose();
			bufferBatch = null;
		}
	}

	private float calculateScreenRatio() {
		DisplayMetrics metrics = Resources.getSystem().getDisplayMetrics();
		float deviceDiagonalPixel = (float) Math.sqrt(Math.pow(metrics.widthPixels, 2) + Math.pow(metrics.heightPixels, 2));

		XmlHeader header = ProjectManager.getInstance().getCurrentProject().getXmlHeader();
		float creatorDiagonalPixel = (float) Math.sqrt(Math.pow(header.getVirtualScreenWidth(), 2)
				+ Math.pow(header.getVirtualScreenHeight(), 2));
		return creatorDiagonalPixel / deviceDiagonalPixel;
	}
}

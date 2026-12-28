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
package org.catrobat.catroid.io;

import android.app.Activity;
import android.graphics.Bitmap;
import android.util.Log;
import android.util.LruCache;
import android.widget.ImageView;

import org.catrobat.catroid.ProjectManager;
import org.catrobat.catroid.R;
import org.catrobat.catroid.ui.UiUtils;
import org.catrobat.catroid.ui.controller.BackpackListManager;
import org.catrobat.catroid.utils.ImageEditing;

import java.io.File;
import java.io.FilenameFilter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.catrobat.catroid.common.Constants.DEFAULT_IMAGE_EXTENSION;
import static org.catrobat.catroid.common.Constants.SCREENSHOT_AUTOMATIC_FILE_NAME;
import static org.catrobat.catroid.common.Constants.SCREENSHOT_MANUAL_FILE_NAME;
import static org.catrobat.catroid.common.FlavoredConstants.DEFAULT_ROOT_DIRECTORY;

public class ProjectAndSceneScreenshotLoader {

	private class ScreenshotData {
		public String projectName;
		public String sceneName;
		public boolean isBackpackScene;
		public ImageView imageView;

		ScreenshotData(String projectName, String sceneName, boolean isBackpackScene, ImageView imageView) {
			this.projectName = projectName;
			this.sceneName = sceneName;
			this.isBackpackScene = isBackpackScene;
			this.imageView = imageView;
		}
	}

	private static final int POOL_SIZE = 3;
	private static final int CACHE_MAX_SIZE = 40;

	private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(POOL_SIZE, runnable -> {
		Thread thread = new Thread(runnable, "Screenshots");
		thread.setDaemon(true);
		return thread;
	});

	/** The shown pictures of all lists. A list shows them at once and looks for a newer file afterwards. */
	private static final LruCache<String, Screenshot> CACHE = new LruCache<>(CACHE_MAX_SIZE);

	private static final Map<ImageView, String> IMAGE_VIEWS =
			Collections.synchronizedMap(new WeakHashMap<ImageView, String>());

	private static class Screenshot {
		final Bitmap bitmap;
		final String version;

		Screenshot(Bitmap bitmap, String version) {
			this.bitmap = bitmap;
			this.version = version;
		}
	}

	private final int thumbnailWidth;
	private final int thumbnailHeight;

	private static int[] placeholderImages = {R.drawable.catrobat, R.drawable.elephant, R.drawable.lynx,
			R.drawable.panda, R.drawable.pingu, R.drawable.racoon};

	public ProjectAndSceneScreenshotLoader(int thumbnailWidth, int thumbnailHeight) {
		this.thumbnailWidth = thumbnailWidth;
		this.thumbnailHeight = thumbnailHeight;
	}

	public void loadAndShowScreenshot(String projectName, String sceneName, boolean isBackpackScene, ImageView
			imageView) {
		ScreenshotData screenshotData = new ScreenshotData(projectName, sceneName, isBackpackScene, imageView);
		String key = getKey(screenshotData);
		IMAGE_VIEWS.put(imageView, key);
		Screenshot screenshot = CACHE.get(key);
		imageView.setImageBitmap(screenshot == null ? null : screenshot.bitmap);
		EXECUTOR.execute(new ScreenshotLoader(screenshotData));
	}

	private String getKey(ScreenshotData data) {
		return data.projectName + "/" + data.sceneName + "/" + data.isBackpackScene + "/" + thumbnailWidth + "x"
				+ thumbnailHeight;
	}

	public File getScreenshotFile(String projectName, String sceneName, boolean isBackpackScene) {
		ScreenshotData screenshotData = new ScreenshotData(projectName, sceneName, isBackpackScene, null);
		ScreenshotLoader screenshotLoader = new ScreenshotLoader(screenshotData);
		return screenshotLoader.getScreenshotFile();
	}

	public String getScreenshotSceneName(File projectDir) {
		FilenameFilter filter = new FilenameFilter() {

			public boolean accept(File f, String name) {
				return name.endsWith(DEFAULT_IMAGE_EXTENSION);
			}
		};
		File[] projectScreenshots = projectDir.listFiles(filter);
		if (projectScreenshots == null || projectScreenshots.length != 0) {
			return null;
		}
		List<File> screenshots = new ArrayList<>();
		for (File scene : projectDir.listFiles()) {
			File[] sceneScreenshots = scene.listFiles(filter);
			if (sceneScreenshots != null && sceneScreenshots.length > 0) {
				screenshots.addAll(Arrays.asList(sceneScreenshots));
			}
		}
		if (screenshots.isEmpty()) {
			return null;
		}
		Collections.sort(screenshots, new Comparator<File>() {
			@Override
			public int compare(File screenshot2, File screenshot1) {
				return Long.compare(screenshot1.lastModified(), screenshot2.lastModified());
			}
		});
		for (File screenshot : screenshots) {
			if (screenshot.getName().equals(SCREENSHOT_MANUAL_FILE_NAME)) {
				return screenshot.getParentFile().getName();
			}
		}
		return screenshots.get(0).getParentFile().getName();
	}

	class ScreenshotLoader implements Runnable {
		ScreenshotData projectAndSceneScreenshotData;

		ScreenshotLoader(ScreenshotData screenshotData) {
			this.projectAndSceneScreenshotData = screenshotData;
		}

		@Override
		public void run() {
			if (imageViewReused(projectAndSceneScreenshotData)) {
				return;
			}

			File file = getScreenshotFile();
			String key = getKey(projectAndSceneScreenshotData);
			String version = file.getPath() + "/" + file.lastModified() + "/" + file.length();
			Screenshot cached = CACHE.get(key);
			if (cached != null && cached.version.equals(version)) {
				return;
			}

			String path = file.getAbsolutePath();
			Bitmap bitmap = !file.exists() || ImageEditing.getImageDimensions(path)[0] < 0 ? null
					: ImageEditing.getScaledBitmapFromPath(path, thumbnailWidth, thumbnailHeight,
							ImageEditing.ResizeType.FILL_RECTANGLE_WITH_SAME_ASPECT_RATIO, true);
			if (bitmap == null) {
				CACHE.remove(key);
			} else {
				CACHE.put(key, new Screenshot(bitmap, version));
			}

			Activity uiActivity = UiUtils.getActivityFromView(projectAndSceneScreenshotData.imageView);
			if (uiActivity != null) {
				uiActivity.runOnUiThread(() -> {
					if (!imageViewReused(projectAndSceneScreenshotData)) {
						projectAndSceneScreenshotData.imageView.setImageBitmap(bitmap);
					}
				});
			}
		}

		File getScreenshotFile() {
			File manualScreenshotFile;
			File automaticScreenShotFile;
			if (projectAndSceneScreenshotData.sceneName != null) {
				if (projectAndSceneScreenshotData.isBackpackScene) {
					File sceneDir =
							new File(BackpackListManager.getInstance().backpackSceneDirectory,
							projectAndSceneScreenshotData.sceneName);
					manualScreenshotFile = new File(sceneDir, SCREENSHOT_MANUAL_FILE_NAME);
					automaticScreenShotFile = new File(sceneDir, SCREENSHOT_AUTOMATIC_FILE_NAME);
				} else {
					File sceneDir = new File(new File(DEFAULT_ROOT_DIRECTORY,
							projectAndSceneScreenshotData.projectName), projectAndSceneScreenshotData.sceneName);
					manualScreenshotFile = new File(sceneDir, SCREENSHOT_MANUAL_FILE_NAME);
					automaticScreenShotFile = new File(sceneDir, SCREENSHOT_AUTOMATIC_FILE_NAME);
				}
			} else {
				File projectDir = new File(DEFAULT_ROOT_DIRECTORY, projectAndSceneScreenshotData.projectName);
				manualScreenshotFile = new File(projectDir, SCREENSHOT_MANUAL_FILE_NAME);
				automaticScreenShotFile = new File(projectDir, SCREENSHOT_AUTOMATIC_FILE_NAME);
				if (!automaticScreenShotFile.exists() && !manualScreenshotFile.exists()) {
					int random = new Random().nextInt(placeholderImages.length);
					try {
						ResourceImporter.createImageFileFromResourcesInDirectory(ProjectManager.getInstance().getApplicationContext().getResources(),
								placeholderImages[random],
								projectDir,
								SCREENSHOT_AUTOMATIC_FILE_NAME,
								1);
					} catch (IOException e) {
						Log.e(ProjectAndSceneScreenshotLoader.class.getSimpleName(),
								"Cannot create placeholder image for project" + projectDir.getAbsolutePath(), e);
					}
					automaticScreenShotFile = new File(projectDir, SCREENSHOT_AUTOMATIC_FILE_NAME);
				}
			}

			if (manualScreenshotFile.exists() && manualScreenshotFile.length() > 0) {
				automaticScreenShotFile.delete();
				return manualScreenshotFile;
			} else {
				manualScreenshotFile.delete();
				return automaticScreenShotFile;
			}
		}
	}

	private boolean imageViewReused(ScreenshotData data) {
		return !getKey(data).equals(IMAGE_VIEWS.get(data.imageView));
	}
}

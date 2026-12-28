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
package org.catrobat.catroid.ui;

import android.annotation.SuppressLint;
import android.app.ProgressDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.KeyEvent;
import android.webkit.URLUtil;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.catrobat.catroid.R;
import org.catrobat.catroid.utils.MediaDownloader;
import org.catrobat.catroid.utils.ToastUtil;
import org.catrobat.catroid.utils.Utils;
import org.catrobat.catroid.web.CatrobatWebClient;

import java.io.File;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import androidx.annotation.VisibleForTesting;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.res.ResourcesCompat;

import static org.catrobat.catroid.common.Constants.MEDIA_LIBRARY_CACHE_DIRECTORY;
import static org.catrobat.catroid.common.FlavoredConstants.CATROBAT_CONTENT_DOWNLOAD_URL;
import static org.catrobat.catroid.common.FlavoredConstants.LIBRARY_BASE_URL;

/** Shows the media library, where looks and sounds can be picked. It cannot leave the library. */
@SuppressLint("SetJavaScriptEnabled")
public class WebViewActivity extends AppCompatActivity {

	private static final String TAG = WebViewActivity.class.getSimpleName();

	public static final String INTENT_PARAMETER_URL = "url";
	public static final String MEDIA_FILE_PATH = "media_file_path";
	public static final String MEDIA_FILE_PATHS = "media_file_paths";

	private WebView webView;
	private ProgressDialog webViewLoadingDialog;
	private final Intent resultIntent = new Intent();
	private final ArrayList<String> downloadedMediaPaths = new ArrayList<>();

	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setContentView(R.layout.activity_webview);

		String url = getIntent().getStringExtra(INTENT_PARAMETER_URL);
		if (!isLibraryUrl(url)) {
			url = LIBRARY_BASE_URL;
		}

		webView = findViewById(R.id.webView);
		webView.setBackgroundColor(ResourcesCompat.getColor(getResources(), R.color.app_background, null));
		webView.setWebViewClient(new LibraryWebViewClient());
		webView.getSettings().setJavaScriptEnabled(true);
		webView.getSettings().setDomStorageEnabled(true);
		webView.getSettings().setUserAgentString(CatrobatWebClient.USER_AGENT);
		webView.setDownloadListener((downloadUrl, userAgent, contentDisposition, mimetype, contentLength) ->
				downloadMedia(downloadUrl, contentDisposition, mimetype));
		webView.loadUrl(url);
	}

	private void downloadMedia(String url, String contentDisposition, String mimetype) {
		if (url == null || !isMediaUrl(url)) {
			return;
		}
		MEDIA_LIBRARY_CACHE_DIRECTORY.mkdirs();
		if (!MEDIA_LIBRARY_CACHE_DIRECTORY.isDirectory()) {
			Log.e(TAG, "Cannot create " + MEDIA_LIBRARY_CACHE_DIRECTORY);
			return;
		}
		String fileName = getFilenameFromContentDisposition(contentDisposition, url, mimetype);
		File file = new File(MEDIA_LIBRARY_CACHE_DIRECTORY, fileName);
		new MediaDownloader(this).startDownload(this, url, fileName, file.getAbsolutePath());
	}

	private static boolean isMediaUrl(String url) {
		return url.startsWith(CATROBAT_CONTENT_DOWNLOAD_URL)
				|| url.contains("/resources/media/")
				|| url.contains("/api/media/assets/");
	}

	/** True for the media library's own pages, and for nothing else on that server or any other. */
	@VisibleForTesting
	public static boolean isLibraryUrl(String url) {
		if (url == null) {
			return false;
		}
		Uri uri = Uri.parse(url);
		Uri library = Uri.parse(LIBRARY_BASE_URL);
		String path = uri.getPath();
		return library.getScheme().equalsIgnoreCase(uri.getScheme())
				&& library.getAuthority().equalsIgnoreCase(uri.getAuthority())
				&& path != null
				&& !path.contains("..")
				&& (path.equals(library.getPath()) || path.startsWith(library.getPath() + "/"));
	}

	@Override
	public boolean onKeyDown(int keyCode, KeyEvent event) {
		if (keyCode == KeyEvent.KEYCODE_BACK && webView.canGoBack()) {
			webView.goBack();
			return true;
		}
		return super.onKeyDown(keyCode, event);
	}

	private void dismissLoadingDialog() {
		if (webViewLoadingDialog != null) {
			webViewLoadingDialog.dismiss();
			webViewLoadingDialog = null;
		}
	}

	private final class LibraryWebViewClient extends WebViewClient {
		@Override
		public void onPageStarted(WebView view, String url, Bitmap favicon) {
			if (webViewLoadingDialog == null && !isFinishing()) {
				webViewLoadingDialog = new ProgressDialog(view.getContext(), R.style.WebViewLoadingCircle);
				webViewLoadingDialog.setCancelable(true);
				webViewLoadingDialog.setCanceledOnTouchOutside(false);
				webViewLoadingDialog.setProgressStyle(android.R.style.Widget_ProgressBar_Small);
				webViewLoadingDialog.show();
			}
		}

		@Override
		public void onPageFinished(WebView view, String url) {
			dismissLoadingDialog();
		}

		@Override
		public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
			String url = request.getUrl().toString();
			return !isLibraryUrl(url) && !isMediaUrl(url);
		}

		@Override
		public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
			if (!request.isForMainFrame()) {
				return;
			}
			Log.e(TAG, "Media library failed: " + error.getDescription() + " : " + error.getErrorCode());
			dismissLoadingDialog();
			if (Utils.checkIsNetworkAvailableAndShowErrorMessage(WebViewActivity.this)) {
				ToastUtil.showError(getBaseContext(), R.string.error_unknown_error);
			}
			setContentView(R.layout.activity_network_error);
			setSupportActionBar(findViewById(R.id.toolbar));
			getSupportActionBar().setIcon(R.drawable.pc_toolbar_icon);
			getSupportActionBar().setTitle(R.string.app_name);
		}
	}

	/**
	 * Called once a media library file is completely on disk. Only such files are handed back to
	 * the caller, so a failed or unfinished download is never imported.
	 */
	public void onMediaDownloaded(String filePath) {
		downloadedMediaPaths.add(filePath);
		resultIntent.putExtra(MEDIA_FILE_PATH, filePath);
		resultIntent.putStringArrayListExtra(MEDIA_FILE_PATHS, downloadedMediaPaths);
		setResult(RESULT_OK, resultIntent);
	}

	/** The file name the server suggests, reduced to a plain name so it cannot point into another folder. */
	@VisibleForTesting
	public static String getFilenameFromContentDisposition(String contentDisposition, String url, String mimetype) {
		String name = new File(getSuggestedFilename(contentDisposition, url, mimetype)).getName();
		if (name.isEmpty() || ".".equals(name) || "..".equals(name)) {
			return URLUtil.guessFileName(url, null, mimetype);
		}
		return name;
	}

	private static String getSuggestedFilename(String contentDisposition, String url, String mimetype) {
		if (contentDisposition != null) {
			Matcher starMatcher = CONTENT_DISPOSITION_FILENAME_STAR.matcher(contentDisposition);
			if (starMatcher.find()) {
				try {
					return URLDecoder.decode(starMatcher.group(1), StandardCharsets.UTF_8.name());
				} catch (Exception ignored) {
					Log.w(TAG, "Failed to decode filename from Content-Disposition", ignored);
				}
			}
			Matcher quotedMatcher = CONTENT_DISPOSITION_FILENAME_QUOTED.matcher(contentDisposition);
			if (quotedMatcher.find()) {
				return quotedMatcher.group(1);
			}
		}
		return URLUtil.guessFileName(url, null, mimetype);
	}

	private static final Pattern CONTENT_DISPOSITION_FILENAME_STAR =
			Pattern.compile("filename\\*\\s*=\\s*utf-8''(.+?)(?:;|$)", Pattern.CASE_INSENSITIVE);
	private static final Pattern CONTENT_DISPOSITION_FILENAME_QUOTED =
			Pattern.compile("filename\\s*=\\s*\"([^\"]+)\"", Pattern.CASE_INSENSITIVE);

	@Override
	protected void onDestroy() {
		dismissLoadingDialog();
		webView.setDownloadListener(null);
		webView.destroy();
		super.onDestroy();
	}
}

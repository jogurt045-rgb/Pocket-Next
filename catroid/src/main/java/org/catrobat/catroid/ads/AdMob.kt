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
package org.catrobat.catroid.ads

import android.app.Activity
import android.content.Context
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AgeRestrictedTreatment
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.common.RequestConfiguration
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlin.concurrent.thread

/**
 * Google AdMob.
 *
 * @param isReal whether to show ads that earn money. AdMob closes the accounts of people who look at
 * their own ads all the time, so this is only for built games. All others get the test ads of Google.
 */
class AdMob(private val isReal: Boolean) : AdNetwork {
    private var banner: AdView? = null

    override fun setUp(activity: Activity, appId: String, audience: AdAudience, onReady: (problem: String?) -> Unit) {
        if (!isReal || appId.isEmpty() || appId == TEST) {
            start(activity, TEST_APP, audience, onReady)
            return
        }
        if (!APP_ID.matches(appId)) {
            onReady(appId)
            return
        }
        val consent = UserMessagingPlatform.getConsentInformation(activity)
        val parameters = ConsentRequestParameters.Builder().setAdMobAppId(appId)
            .setTagForUnderAgeOfConsent(audience == AdAudience.CHILDREN).build()
        fun startIfAllowed(problem: String?) = if (consent.canRequestAds()) {
            start(activity, appId, audience, onReady)
        } else {
            onReady(problem ?: NO_CONSENT)
        }
        consent.requestConsentInfoUpdate(activity, parameters, {
            if (activity.isFinishing || activity.isDestroyed) {
                onReady(NO_CONSENT)
            } else {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { startIfAllowed(it?.message) }
            }
        }, { startIfAllowed(it.message) })
    }

    private fun start(context: Context, appId: String, audience: AdAudience, onReady: (problem: String?) -> Unit) {
        val forChildren = audience == AdAudience.CHILDREN
        val configuration = RequestConfiguration.Builder()
            .setAgeRestrictedTreatment(
                if (forChildren) AgeRestrictedTreatment.CHILD else AgeRestrictedTreatment.UNSPECIFIED
            )
            .setMaxAdContentRating(
                if (forChildren) {
                    RequestConfiguration.MaxAdContentRating.MAX_AD_CONTENT_RATING_G
                } else {
                    RequestConfiguration.MaxAdContentRating.MAX_AD_CONTENT_RATING_UNSPECIFIED
                }
            )
            .setCoarseLocationCollectionEnabled(false)
            .build()
        if (MobileAds.isInitialized) {
            MobileAds.setRequestConfiguration(configuration)
            onReady(null)
            return
        }
        val initialization = InitializationConfig.Builder(appId).setRequestConfiguration(configuration).build()
        val application = context.applicationContext
        // The SDK reads files here, which would stop the picture for a moment.
        thread(name = "AdMob") { MobileAds.initialize(application, initialization) { onReady(null) } }
    }

    /** The ad unit to ask for, or `null` if [unit] is not one. */
    private fun unitFor(unit: String, testUnit: String): String? = when {
        !isReal || unit.isEmpty() || unit == TEST -> testUnit
        AD_UNIT.matches(unit) -> unit
        else -> null
    }

    override fun load(
        kind: AdKind, unit: String, onLoaded: (LoadedAd) -> Unit, onFailed: (problem: String) -> Unit
    ) {
        val testUnit = if (kind == AdKind.REWARDED) TEST_REWARDED else TEST_FULL_SCREEN
        val adUnit = unitFor(unit, testUnit) ?: return onFailed(unit)
        val request = AdRequest.Builder(adUnit).build()
        when (kind) {
            AdKind.FULL_SCREEN -> InterstitialAd.load(request, object : AdLoadCallback<InterstitialAd> {
                override fun onAdLoaded(ad: InterstitialAd) = onLoaded(fullScreen(ad))

                override fun onAdFailedToLoad(adError: LoadAdError) = onFailed(adError.message)
            })
            AdKind.REWARDED -> RewardedAd.load(request, object : AdLoadCallback<RewardedAd> {
                override fun onAdLoaded(ad: RewardedAd) = onLoaded(rewarded(ad))

                override fun onAdFailedToLoad(adError: LoadAdError) = onFailed(adError.message)
            })
        }
    }

    private fun fullScreen(ad: InterstitialAd) = LoadedAd { activity, _, onClosed ->
        ad.adEventCallback = object : InterstitialAdEventCallback {
            override fun onAdDismissedFullScreenContent() = onClosed(null)

            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) =
                onClosed(fullScreenContentError.message)
        }
        ad.show(activity)
    }

    private fun rewarded(ad: RewardedAd) = LoadedAd { activity, onReward, onClosed ->
        ad.adEventCallback = object : RewardedAdEventCallback {
            override fun onAdDismissedFullScreenContent() = onClosed(null)

            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) =
                onClosed(fullScreenContentError.message)
        }
        ad.show(activity) { onReward() }
    }

    override fun showBanner(activity: Activity, unit: String, atTop: Boolean, onFailed: (problem: String) -> Unit) {
        hideBanner()
        val adUnit = unitFor(unit, TEST_BANNER) ?: return onFailed(unit)
        val metrics = activity.resources.displayMetrics
        val width = (activity.window.decorView.width.takeIf { it > 0 } ?: metrics.widthPixels) / metrics.density
        val size = AdSize.getLargeAnchoredAdaptiveBannerAdSize(activity, width.toInt())
        val view = AdView(activity)
        banner = view
        activity.addContentView(
            view,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_HORIZONTAL or if (atTop) Gravity.TOP else Gravity.BOTTOM
            )
        )
        ViewCompat.setOnApplyWindowInsetsListener(view) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                topMargin = if (atTop) bars.top else 0
                bottomMargin = if (atTop) 0 else bars.bottom
            }
            insets
        }
        ViewCompat.requestApplyInsets(view)
        view.loadAd(BannerAdRequest.Builder(adUnit, size).build(), object : AdLoadCallback<BannerAd> {
            override fun onAdFailedToLoad(adError: LoadAdError) = onFailed(adError.message)
        })
    }

    override fun hideBanner() {
        banner?.let {
            (it.parent as? ViewGroup)?.removeView(it)
            it.destroy()
        }
        banner = null
    }

    override fun showPrivacySettings(activity: Activity, onFailed: (problem: String) -> Unit) {
        if (isReal) {
            UserMessagingPlatform.showPrivacyOptionsForm(activity) { error -> error?.let { onFailed(it.message) } }
        }
    }

    companion object {
        /** What the blocks use instead of an ID to get the test ads of Google, also in a built game. */
        const val TEST = "test"

        private val APP_ID = Regex("ca-app-pub-\\d+~\\d+")
        private val AD_UNIT = Regex("ca-app-pub-\\d+/\\d+")
        private const val NO_CONSENT = "AdMob: no consent"

        private const val TEST_APP = "ca-app-pub-3940256099942544~3347511713"
        private const val TEST_BANNER = "ca-app-pub-3940256099942544/9214589741"
        private const val TEST_FULL_SCREEN = "ca-app-pub-3940256099942544/1033173712"
        private const val TEST_REWARDED = "ca-app-pub-3940256099942544/5224354917"
    }
}

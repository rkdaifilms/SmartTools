package com.smarttools.calendar

import android.app.Activity
import android.os.SystemClock
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

private const val SMARTTOOLS_BANNER_UNIT_ID = "ca-app-pub-4754305181729175/7370884165"
private const val SMARTTOOLS_INTERSTITIAL_UNIT_ID = "ca-app-pub-4754305181729175/3758942217"
private const val INTERSTITIAL_COOLDOWN_MS = 5 * 60 * 1000L

@Composable
internal fun SmartToolsBannerAd() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val adView = remember {
        AdView(context).apply {
            adUnitId = SMARTTOOLS_BANNER_UNIT_ID
            setAdSize(
                AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(
                    context,
                    (context.resources.displayMetrics.widthPixels /
                        context.resources.displayMetrics.density).toInt()
                )
            )
            loadAd(AdRequest.Builder().build())
        }
    }

    DisposableEffect(lifecycleOwner, adView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> adView.pause()
                Lifecycle.Event.ON_RESUME -> adView.resume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            adView.destroy()
        }
    }

    AndroidView(
        factory = { adView },
        modifier = Modifier.fillMaxWidth().wrapContentHeight()
    )
}

/**
 * Loads the supplied interstitial unit and exposes a rate-limited show action.
 * Ads are only shown at an explicit navigation transition, never on app launch.
 */
@Composable
internal fun rememberSmartToolsInterstitialShow(): () -> Unit {
    val context = LocalContext.current
    val activity = context as? Activity
    var interstitial by remember { mutableStateOf<InterstitialAd?>(null) }
    var lastShownAt by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }

    DisposableEffect(context) {
        var disposed = false
        fun loadNext() {
            InterstitialAd.load(
                context,
                SMARTTOOLS_INTERSTITIAL_UNIT_ID,
                AdRequest.Builder().build(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        if (!disposed) interstitial = ad
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        if (!disposed) interstitial = null
                    }
                }
            )
        }
        loadNext()
        onDispose {
            disposed = true
            interstitial = null
        }
    }

    return remember(interstitial, activity) {
        {
            val now = SystemClock.elapsedRealtime()
            val readyAd = interstitial
            if (readyAd != null && activity != null &&
                now - lastShownAt >= INTERSTITIAL_COOLDOWN_MS
            ) {
                lastShownAt = now
                interstitial = null
                readyAd.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() {
                        InterstitialAd.load(
                            context,
                            SMARTTOOLS_INTERSTITIAL_UNIT_ID,
                            AdRequest.Builder().build(),
                            object : InterstitialAdLoadCallback() {
                                override fun onAdLoaded(ad: InterstitialAd) {
                                    interstitial = ad
                                }

                                override fun onAdFailedToLoad(error: LoadAdError) {
                                    interstitial = null
                                }
                            }
                        )
                    }

                    override fun onAdFailedToShowFullScreenContent(error: AdError) {
                        interstitial = null
                    }
                }
                readyAd.show(activity)
            }
        }
    }
}

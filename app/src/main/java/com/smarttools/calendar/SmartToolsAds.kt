package com.smarttools.calendar

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView

/**
 * Persistent adaptive banner for the SmartTools main scaffold.
 * The configured unit must be a Banner-format AdMob unit.
 */
@Composable
internal fun SmartToolsBannerAd() {
    val context = LocalContext.current
    val adView = remember {
        AdView(context).apply {
            adUnitId = "ca-app-pub-4754305181729175/7370884165"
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
    AndroidView(
        factory = { adView },
        modifier = Modifier.fillMaxWidth().wrapContentHeight()
    )
}

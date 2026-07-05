package com.deepshare.app.ui

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.deepshare.app.data.Plan
import com.deepshare.app.data.Session
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

/** ID iklan TEST resmi Google — ganti dengan unit iklan milik Anda saat rilis. */
object AdIds {
    const val BANNER = "ca-app-pub-3940256099942544/6300978111"
    const val INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712"
}

/**
 * Kebijakan iklan sesuai paket:
 * FREE      -> semua iklan tampil
 * STANDARD  -> 1 iklan per hari dihapus
 * MODEL     -> 3 iklan per jam dihapus
 * PRO/RICH  -> tanpa iklan
 */
fun shouldShowAd(plan: Plan, session: Session): Boolean {
    if (plan.adsRemoved) return false
    if (plan == Plan.STANDARD && session.adRemovedCountToday() < 1) {
        session.recordAdRemoved(); return false
    }
    if (plan == Plan.MODEL && session.adRemovedCountThisHour() < 3) {
        session.recordAdRemoved(); return false
    }
    return true
}

@Composable
fun BannerAd(modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            AdView(ctx).apply {
                setAdSize(AdSize.BANNER)
                adUnitId = AdIds.BANNER
                loadAd(AdRequest.Builder().build())
            }
        },
    )
}

fun showInterstitial(activity: Activity, plan: Plan, session: Session) {
    if (!shouldShowAd(plan, session)) return
    InterstitialAd.load(
        activity, AdIds.INTERSTITIAL, AdRequest.Builder().build(),
        object : InterstitialAdLoadCallback() {
            override fun onAdLoaded(ad: InterstitialAd) {
                ad.show(activity)
            }
        },
    )
}

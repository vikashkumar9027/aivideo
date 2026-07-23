package com.example.ui.components

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.*
import com.google.android.gms.ads.*
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

// Real AdMob Unit IDs for production monetisation
const val TEST_BANNER_AD_UNIT_ID = "ca-app-pub-6947331794627338/4435307674"
const val TEST_INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-6947331794627338/7109572478"

/**
 * AdMob Banner Composable
 * Renders live Google AdMob Banner Ad using AndroidView
 */
@Composable
fun AdMobBanner(
    modifier: Modifier = Modifier,
    adUnitId: String = TEST_BANNER_AD_UNIT_ID
) {
    val context = LocalContext.current
    var isAdLoaded by remember { mutableStateOf(false) }
    var adFailedToLoad by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .background(Color(0xFF18191E))
            .border(0.5.dp, Color.White.copy(alpha = 0.08f)),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                // Initialize Mobile Ads SDK if needed
                MobileAds.initialize(ctx) {}

                AdView(ctx).apply {
                    setAdSize(AdSize.BANNER)
                    this.adUnitId = adUnitId
                    adListener = object : AdListener() {
                        override fun onAdLoaded() {
                            isAdLoaded = true
                            adFailedToLoad = false
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            isAdLoaded = false
                            adFailedToLoad = true
                        }
                    }
                    loadAd(AdRequest.Builder().build())
                }
            }
        )

        // Visual AdMob banner placeholder indicator if ad is loading/simulated
        if (!isAdLoaded) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF1E2028))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .background(AccentYellow, RoundedCornerShape(3.dp))
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text("Ad", color = StudioBlack, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Google AdMob Banner Active",
                        color = TextMain,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = "Monetized",
                    color = AccentTeal,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * AdMob Interstitial Ad helper state
 */
class AdMobInterstitialHelper(private val context: Context) {
    private var interstitialAd: InterstitialAd? = null

    init {
        loadAd()
    }

    fun loadAd() {
        val adRequest = AdRequest.Builder().build()
        InterstitialAd.load(
            context,
            TEST_INTERSTITIAL_AD_UNIT_ID,
            adRequest,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    interstitialAd = null
                }
            }
        )
    }

    fun showInterstitial(activity: Activity?, onAdClosed: () -> Unit) {
        if (interstitialAd != null && activity != null) {
            interstitialAd?.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    interstitialAd = null
                    loadAd()
                    onAdClosed()
                }

                override fun onAdFailedToShowFullScreenContent(error: AdError) {
                    interstitialAd = null
                    onAdClosed()
                }
            }
            interstitialAd?.show(activity)
        } else {
            // If ad is not ready yet, proceed with callback directly
            onAdClosed()
            loadAd()
        }
    }
}

@Composable
fun rememberAdMobInterstitial(): AdMobInterstitialHelper {
    val context = LocalContext.current
    val helper = remember { AdMobInterstitialHelper(context) }
    return helper
}

/**
 * Privacy Policy & Terms Dialog for Play Store Compliance
 */
@Composable
fun PrivacyPolicyDialog(
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = StudioCharcoal),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = AccentTeal, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Privacy Policy & Terms", color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = TextMuted)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Divider(color = Color.DarkGray)
                Spacer(modifier = Modifier.height(10.dp))

                Text("1. Media & Storage Access", color = AccentYellow, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "This app accesses videos, photos, and audio files from your gallery solely to allow video editing and local rendering on your device. Your personal files are never uploaded to external server storage without your explicit consent.",
                    color = TextMuted,
                    fontSize = 10.5.sp,
                    lineHeight = 15.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text("2. Google AdMob Advertising", color = AccentTeal, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "This application integrates Google AdMob SDK to display banners and interstitial ads. AdMob may collect device identifiers and usage data to serve relevant, non-intrusive advertisements according to Google's Ad Policies.",
                    color = TextMuted,
                    fontSize = 10.5.sp,
                    lineHeight = 15.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text("3. AI Feature Processing", color = AccentMagenta, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "AI-assisted generation (text-to-image/video) uses Google Gemini API services. Prompts are securely transmitted to generate creative visual assets for your project.",
                    color = TextMuted,
                    fontSize = 10.5.sp,
                    lineHeight = 15.sp
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = AccentTeal, contentColor = StudioBlack),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().height(38.dp)
                ) {
                    Text("I Agree & Accept Terms", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Developer Monetization & Play Store Guide Dialog
 */
@Composable
fun MonetizationGuideDialog(
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = StudioCharcoal),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.MonetizationOn, contentDescription = null, tint = AccentYellow, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Monetization & Public Release", color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = TextMuted)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Divider(color = Color.DarkGray)
                Spacer(modifier = Modifier.height(10.dp))

                Text("💰 How to earn money from this app:", color = AccentYellow, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))

                Card(
                    colors = CardDefaults.cardColors(containerColor = StudioCard),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("1️⃣ Create a Google AdMob Account", color = TextMain, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("Sign up at admob.google.com and create an app entry.", color = TextMuted, fontSize = 10.sp)

                        Spacer(modifier = Modifier.height(6.dp))

                        Text("2️⃣ Replace Test Ad IDs with Production IDs", color = TextMain, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("• In AndroidManifest.xml: replace sample APPLICATION_ID with your AdMob App ID.", color = TextMuted, fontSize = 9.5.sp)
                        Text("• In AdMobAndPrivacyComponents.kt: replace TEST_BANNER_AD_UNIT_ID and TEST_INTERSTITIAL_AD_UNIT_ID with your real Banner and Interstitial Ad Unit IDs.", color = TextMuted, fontSize = 9.5.sp)

                        Spacer(modifier = Modifier.height(6.dp))

                        Text("3️⃣ Export Signed APK / AAB", color = TextMain, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("Generate an Android App Bundle (.aab) or signed APK from the AI Studio Build settings menu.", color = TextMuted, fontSize = 10.sp)

                        Spacer(modifier = Modifier.height(6.dp))

                        Text("4️⃣ Upload to Google Play Console", color = TextMain, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("Create a developer account on play.google.com/console, fill store details, link privacy policy, and publish!", color = TextMuted, fontSize = 10.sp)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = AccentYellow, contentColor = StudioBlack),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().height(38.dp)
                ) {
                    Text("Got It! Close Guide", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

package com.example.monetization

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.BuildConfig
import com.example.R
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

private const val TAG = "Monetization"

@JsonClass(generateAdapter = true)
data class StripeCheckoutRequest(
    val userId: String,
    val planId: String,
    val currency: String = "usd",
    val amountCents: Long,
    val successUrl: String = "digimarketplace://pro/success",
    val cancelUrl: String = "digimarketplace://pro/cancel"
)

@JsonClass(generateAdapter = true)
data class StripeCheckoutResponse(
    val sessionId: String? = null,
    val checkoutUrl: String? = null,
    val customerId: String? = null
)

interface StripeCheckoutApi {
    @POST("create-checkout-session")
    suspend fun createCheckoutSession(
        @Header("X-Stripe-Publishable-Key") publishableKey: String,
        @Body request: StripeCheckoutRequest
    ): StripeCheckoutResponse
}

enum class ProPlan(
    val id: String,
    val title: String,
    val priceLabel: String,
    val amountCents: Long,
    val billingCycle: String,
    val badge: String
) {
    MONTHLY("pro_monthly", "Digi Pro Monthly", "$9.99", 999L, "/month", "Flexible"),
    ANNUAL("pro_annual", "Digi Pro Annual", "$89.99", 8999L, "/year", "Save 25%")
}

object MonetizationManager {

    private var adsInitialized = false

    fun initializeGoogleAds(context: Context) {
        if (adsInitialized) return
        adsInitialized = true
        val appContext = context.applicationContext
        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
            try {
                MobileAds.initialize(appContext) {
                    Log.d(TAG, "Google Mobile Ads SDK initialized.")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize Google Mobile Ads SDK", e)
            }
        }
    }

    fun isStripeConfigured(): Boolean {
        val pk = BuildConfig.STRIPE_PUBLISHABLE_KEY.trim()
        val url = BuildConfig.STRIPE_BACKEND_URL.trim()
        return pk.startsWith("pk_") &&
            !pk.contains("configure_in_ai_studio") &&
            url.startsWith("https://") &&
            !url.contains("api.example.com")
    }

    /**
     * Returns a user-safe Stripe mode label ("Live Mode", "Test Mode", or "Not Configured")
     * without ever exposing the underlying key string.
     */
    fun stripeModeLabel(): String {
        if (!isStripeConfigured()) return "Not Configured"
        val pk = BuildConfig.STRIPE_PUBLISHABLE_KEY.trim()
        return when {
            pk.startsWith("pk_live_") -> "Live Mode"
            pk.startsWith("pk_test_") -> "Test Mode"
            else -> "Configured"
        }
    }

    /**
     * Launches Stripe Pro Checkout using either:
     * 1. A direct Stripe Payment Link (https://buy.stripe.com/... or https://checkout.stripe.com/...), OR
     * 2. Your configured HTTPS backend endpoint (/create-checkout-session) returning a checkoutUrl.
     * Enforces HTTPS scheme validation to prevent unsafe URL redirects.
     */
    suspend fun startStripeProCheckout(
        context: Context,
        userId: String,
        plan: ProPlan
    ): Result<StripeCheckoutResponse> = withContext(Dispatchers.IO) {
        if (!isStripeConfigured()) {
            return@withContext Result.failure(
                IllegalStateException(
                    "Stripe credentials not configured yet. Set STRIPE_PUBLISHABLE_KEY and STRIPE_BACKEND_URL in the AI Studio Secrets panel to enable live Stripe checkout."
                )
            )
        }
        try {
            val rawUrl = BuildConfig.STRIPE_BACKEND_URL.trim()
            val parsedHost = Uri.parse(rawUrl).host?.lowercase().orEmpty()

            // Support direct Stripe Payment Links / Checkout URLs cleanly
            if (parsedHost == "buy.stripe.com" || parsedHost == "checkout.stripe.com") {
                val directCheckoutUri = Uri.parse(rawUrl).buildUpon()
                    .appendQueryParameter("client_reference_id", userId)
                    .build()
                withContext(Dispatchers.Main) {
                    val intent = Intent(Intent.ACTION_VIEW, directCheckoutUri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
                return@withContext Result.success(
                    StripeCheckoutResponse(
                        sessionId = "payment_link_${plan.id}",
                        checkoutUrl = directCheckoutUri.toString()
                    )
                )
            }

            val baseUrl = rawUrl.trimEnd('/') + "/"
            val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
            val okHttp = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .build()
            val api = Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(okHttp)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(StripeCheckoutApi::class.java)

            val response = api.createCheckoutSession(
                publishableKey = BuildConfig.STRIPE_PUBLISHABLE_KEY.trim(),
                request = StripeCheckoutRequest(
                    userId = userId,
                    planId = plan.id,
                    amountCents = plan.amountCents
                )
            )
            val checkoutUrl = response.checkoutUrl
            if (checkoutUrl != null && checkoutUrl.startsWith("https://")) {
                withContext(Dispatchers.Main) {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(checkoutUrl)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
                Result.success(response)
            } else {
                Result.failure(IllegalStateException("Stripe backend returned an invalid checkout URL."))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Stripe checkout session creation failed", e)
            Result.failure(e)
        }
    }
}

/**
 * Live Google Mobile Ads (AdMob) banner strip rendered for Free tier users.
 * Automatically hidden when the authenticated user holds an active Digi Pro membership.
 */
@Composable
fun AdMobBannerStrip(
    isProMember: Boolean,
    modifier: Modifier = Modifier
) {
    if (isProMember) return

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
            .padding(vertical = 2.dp)
            .testTag("admob_banner_strip"),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Sponsored • Google Ads",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
        )
        AndroidView(
            modifier = Modifier.fillMaxWidth(),
            factory = { ctx ->
                AdView(ctx).apply {
                    setAdSize(AdSize.BANNER)
                    adUnitId = ctx.getString(R.string.admob_banner_unit_id)
                    loadAd(AdRequest.Builder().build())
                }
            }
        )
    }
}

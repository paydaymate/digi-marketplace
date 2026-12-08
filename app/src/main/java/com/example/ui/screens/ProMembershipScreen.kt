package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdsClick
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.monetization.MonetizationManager
import com.example.monetization.ProPlan
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberGoldGloss
import com.example.ui.theme.CobaltGloss
import com.example.ui.theme.EmeraldGloss
import com.example.ui.viewmodel.MarketplaceViewModel
import com.example.ui.viewmodel.UiState

@Composable
fun ProMembershipScreen(
    viewModel: MarketplaceViewModel
) {
    val context = LocalContext.current
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val stripeLoading by viewModel.stripeLoading.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data
    val isPro = profile?.proActive == true
    val stripeReady = remember { MonetizationManager.isStripeConfigured() }

    var selectedPlan by remember { mutableStateOf(ProPlan.ANNUAL) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("pro_membership_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Luxury Pro Hero Banner
        item {
            Card(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.fillMaxWidth().height(172.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.img_pro_membership_1796684055394),
                        contentDescription = "Digi Pro Premium Membership",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.horizontalGradient(listOf(Color(0xE80B0F17), Color(0x660B0F17))))
                    )
                    Column(
                        modifier = Modifier.fillMaxSize().padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = AmberBright)
                            Text("DIGI PRO MEMBERSHIP", style = MaterialTheme.typography.labelMedium, color = AmberBright)
                        }
                        Column {
                            Text(
                                text = if (isPro) "Digi Pro Active" else "Go Ad-Free & Zero Seller Fees",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Powered by Stripe Subscriptions • Instant Google Ads removal",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD1D5DB)
                            )
                        }
                    }
                }
            }
        }

        // Pro Perks List
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Included With Digi Pro", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    ProPerkRow(Icons.Filled.AdsClick, "Zero Google Ads across Explore, Studio & Swaps")
                    ProPerkRow(Icons.Filled.AutoAwesome, "Priority AI Prompt, Album Cover & 2D/3D Game synthesis")
                    ProPerkRow(Icons.Filled.Verified, "Verified Gold Storefront badge & 0% P2P marketplace fee")
                    ProPerkRow(Icons.Filled.CheckCircle, "Unlimited active auctions & swap proposals")
                }
            }
        }

        // Plan Selector Cards
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                ProPlan.entries.forEach { plan ->
                    val picked = selectedPlan == plan
                    Surface(
                        onClick = { selectedPlan = plan },
                        shape = RoundedCornerShape(18.dp),
                        color = if (picked) AmberGoldGloss.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            2.dp,
                            if (picked) AmberGoldGloss else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pro_plan_${plan.id}")
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (picked) AmberGoldGloss else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = plan.badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (picked) Color(0xFF1F1300) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(plan.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(plan.priceLabel, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = EmeraldGloss)
                                Text(plan.billingCycle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Stripe Checkout Button
        item {
            Button(
                onClick = { viewModel.launchStripeCheckout(context, selectedPlan) },
                enabled = !stripeLoading && !isPro,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CobaltGloss, contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("stripe_checkout_button")
            ) {
                if (stripeLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Connecting to Stripe...")
                } else {
                    Icon(Icons.Filled.CreditCard, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isPro) "Digi Pro Active" else "Subscribe via Stripe (${selectedPlan.priceLabel}${selectedPlan.billingCycle})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Live Monetization Integration Status Card
        item {
            val stripeMode = remember { MonetizationManager.stripeModeLabel() }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Monetization Integration Status",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (stripeReady) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = EmeraldGloss.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = "Stripe • $stripeMode",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldGloss,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "• Google AdMob SDK: Active (banner displayed for Free tier; auto-hidden for Pro members).",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = if (stripeReady) {
                            "• Stripe Checkout ($stripeMode): Connected via AI Studio Secrets with digimarketplace://pro return callback."
                        } else {
                            "• Stripe Checkout: Set STRIPE_PUBLISHABLE_KEY and STRIPE_BACKEND_URL in the AI Studio Secrets panel to enable live checkout sessions."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun ProPerkRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, contentDescription = null, tint = EmeraldGloss, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

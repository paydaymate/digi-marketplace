package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.SwapLogicEngine
import com.example.media.WatermarkEngine
import com.example.model.AssetCategory
import com.example.model.DigitalListing
import com.example.model.ListingVisibility
import com.example.model.TradeMode
import com.example.model.formatCents
import com.example.ui.components.DigiBrandHeader
import com.example.ui.components.GlossyCategoryIcon
import com.example.ui.components.PlayableGamePreviewDialog
import com.example.ui.components.ThirtySecondAudioPlayer
import com.example.ui.components.WatermarkedBitmapCard
import com.example.ui.theme.AmberGoldGloss
import com.example.ui.theme.CobaltGloss
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldGloss
import com.example.ui.viewmodel.MarketplaceViewModel
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    viewModel: MarketplaceViewModel,
    onNavigateToStudio: () -> Unit
) {
    val publicListingsState by viewModel.publicListingsState.collectAsStateWithLifecycle()
    val myListingsState by viewModel.myListingsState.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<AssetCategory?>(null) }
    var selectedTradeFilter by remember { mutableStateOf<TradeMode?>(null) }
    var activeListing by remember { mutableStateOf<DigitalListing?>(null) }
    var quickBuyListing by remember { mutableStateOf<DigitalListing?>(null) }
    var swapTargetListing by remember { mutableStateOf<DigitalListing?>(null) }
    var playableGameListing by remember { mutableStateOf<DigitalListing?>(null) }

    val myActiveListings = remember(myListingsState) {
        (myListingsState as? UiState.Success)?.data
            ?.filter { it.visibilityEnum == ListingVisibility.PUBLIC }
            .orEmpty()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("explore_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            DigiBrandHeader(subtitle = "P2P Digital Store & AI Prompt Marketplace")
        }

        // Hero Banner Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(164.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_marketplace_1796684053951),
                        contentDescription = "Digi Marketplace featured hero banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0xE80B0F17), Color(0x990B0F17), Color.Transparent)
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "CREATE • SELL • AUCTION • SWAP",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldBright
                            )
                            Text(
                                text = "Turn AI Prompts & Media Into Tradeable Assets",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                maxLines = 2
                            )
                        }
                        Button(
                            onClick = onNavigateToStudio,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldGloss,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.testTag("hero_open_studio_button")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Open AI Studio & Upload")
                        }
                    }
                }
            }
        }

        // Search input
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search music, PDFs, 2D/3D games, prompts...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("explore_search_input")
            )
        }

        // Glossy Category Icons Row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    onClick = { selectedCategory = null },
                    shape = RoundedCornerShape(16.dp),
                    color = if (selectedCategory == null) EmeraldGloss.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.5.dp,
                        if (selectedCategory == null) EmeraldGloss else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.testTag("category_chip_all")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            modifier = Modifier.size(42.dp),
                            shape = RoundedCornerShape(13.dp),
                            color = Color.White,
                            shadowElevation = 3.dp
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_digi_logo_1796684177477),
                                contentDescription = "All categories",
                                contentScale = ContentScale.Crop
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("All", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }

                AssetCategory.entries.forEach { category ->
                    val isSelected = selectedCategory == category
                    Surface(
                        onClick = { selectedCategory = if (isSelected) null else category },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.5.dp,
                            if (isSelected) EmeraldGloss else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.testTag("category_chip_${category.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            GlossyCategoryIcon(category = category, size = 42.dp)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = category.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // Trade Mode Filter Pills
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedTradeFilter == null,
                    onClick = { selectedTradeFilter = null },
                    label = { Text("All Modes") }
                )
                TradeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = selectedTradeFilter == mode,
                        onClick = { selectedTradeFilter = if (selectedTradeFilter == mode) null else mode },
                        label = { Text(mode.displayName) }
                    )
                }
            }
        }

        // Listings Feed
        when (val state = publicListingsState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = EmeraldGloss)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
            is UiState.Success -> {
                val filtered = state.data.filter { item ->
                    val matchCat = selectedCategory == null || item.categoryEnum == selectedCategory
                    val matchTrade = selectedTradeFilter == null || item.tradeModeEnum == selectedTradeFilter
                    val q = searchQuery.trim()
                    val matchQuery = q.isEmpty() ||
                        item.title.contains(q, ignoreCase = true) ||
                        item.description.contains(q, ignoreCase = true) ||
                        item.sellerStoreName.contains(q, ignoreCase = true)
                    matchCat && matchTrade && matchQuery
                }

                if (filtered.isEmpty()) {
                    item {
                        EmptyMarketplaceCard(onNavigateToStudio = onNavigateToStudio)
                    }
                } else {
                    items(filtered, key = { it.id }) { listing ->
                        MarketplaceListingCard(
                            listing = listing,
                            isOwner = listing.sellerId == viewModel.currentUserId,
                            onClick = { activeListing = listing },
                            onBuyItNowClick = { quickBuyListing = listing }
                        )
                    }
                }
            }
        }
    }

    // Quick Buy It Now Confirmation Dialog
    val buyConfirmTarget = quickBuyListing
    if (buyConfirmTarget != null) {
        AlertDialog(
            onDismissRequest = { quickBuyListing = null },
            title = { Text("Confirm Buy It Now") },
            text = {
                Text(
                    "Purchase \"${buyConfirmTarget.title}\" for ${formatCents(buyConfirmTarget.priceCents)} and immediately unlock the full digital asset in your Vault?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.buyListingNow(buyConfirmTarget) { quickBuyListing = null }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGloss, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_buy_it_now_button")
                ) {
                    Text("Buy It Now — ${formatCents(buyConfirmTarget.priceCents)}")
                }
            },
            dismissButton = {
                TextButton(onClick = { quickBuyListing = null }) { Text("Cancel") }
            }
        )
    }

    // Detail Bottom Sheet
    val detailListing = activeListing
    if (detailListing != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeListing = null },
            sheetState = sheetState
        ) {
            ListingDetailSheetContent(
                listing = detailListing,
                viewModel = viewModel,
                onOpenSwapDialog = {
                    swapTargetListing = detailListing
                },
                onPlayGame = {
                    playableGameListing = detailListing
                },
                onDismiss = { activeListing = null }
            )
        }
    }

    // P2P Swap Proposal Dialog
    val targetForSwap = swapTargetListing
    if (targetForSwap != null) {
        ProposeSwapDialog(
            targetListing = targetForSwap,
            myActiveListings = myActiveListings.filter { it.id != targetForSwap.id },
            onDismiss = { swapTargetListing = null },
            onSubmit = { offered, cashDiffText, msg ->
                viewModel.proposeSwap(targetForSwap, offered, cashDiffText, msg) {
                    swapTargetListing = null
                    activeListing = null
                }
            },
            onGoCreateAsset = {
                swapTargetListing = null
                activeListing = null
                onNavigateToStudio()
            }
        )
    }

    // Playable 2D/3D Game Sandbox Dialog
    val gameListing = playableGameListing
    if (gameListing != null) {
        PlayableGamePreviewDialog(
            title = gameListing.title,
            htmlContent = gameListing.fullContent,
            onDismiss = { playableGameListing = null }
        )
    }
}

@Composable
private fun MarketplaceListingCard(
    listing: DigitalListing,
    isOwner: Boolean,
    onClick: () -> Unit,
    onBuyItNowClick: () -> Unit
) {
    val coverBitmap = remember(listing.coverArtBase64) {
        WatermarkEngine.decodeBase64ToBitmap(listing.coverArtBase64)
    }
    val supportsBuyItNow = listing.tradeModeEnum == TradeMode.BUY_NOW || listing.tradeModeEnum == TradeMode.HYBRID

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("listing_card_${listing.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box {
                WatermarkedBitmapCard(
                    bitmap = coverBitmap,
                    category = listing.categoryEnum,
                    watermarked = listing.watermarked,
                    height = 166.dp
                )
                // Top-left category badge + AI badge
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlossyCategoryIcon(category = listing.categoryEnum, size = 34.dp)
                    if (listing.aiGenerated) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xD90B0F17)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = EmeraldBright, modifier = Modifier.size(13.dp))
                                Text("AI Prompt", style = MaterialTheme.typography.labelSmall, color = Color.White)
                            }
                        }
                    }
                    if (listing.previewDurationSec > 0) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xD91E3A8A)
                        ) {
                            Text(
                                text = "${listing.previewDurationSec}s Preview",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = listing.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EmeraldGloss.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = if (listing.tradeModeEnum == TradeMode.AUCTION) {
                                val bid = if (listing.currentBidCents > 0) listing.currentBidCents else listing.minBidCents
                                "Bid ${formatCents(bid)}"
                            } else {
                                formatCents(listing.priceCents)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldGloss,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Text(
                    text = listing.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Storefront,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isOwner) "${listing.sellerStoreName} (You)" else listing.sellerStoreName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = when (listing.tradeModeEnum) {
                        TradeMode.AUCTION -> AmberGoldGloss.copy(alpha = 0.16f)
                        TradeMode.SWAP -> CobaltGloss.copy(alpha = 0.16f)
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Text(
                        text = listing.tradeModeEnum.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = when (listing.tradeModeEnum) {
                            TradeMode.AUCTION -> AmberGoldGloss
                            TradeMode.SWAP -> CobaltGloss
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            if (supportsBuyItNow && !isOwner) {
                Button(
                    onClick = onBuyItNowClick,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldGloss,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("card_buy_it_now_${listing.id}")
                ) {
                    Icon(Icons.Filled.ShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Buy It Now — ${formatCents(listing.priceCents)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ListingDetailSheetContent(
    listing: DigitalListing,
    viewModel: MarketplaceViewModel,
    onOpenSwapDialog: () -> Unit,
    onPlayGame: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isOwner = listing.sellerId == viewModel.currentUserId
    val bids by remember(listing.id) { viewModel.observeBidsForListing(listing.id) }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val coverBitmap = remember(listing.coverArtBase64) {
        WatermarkEngine.decodeBase64ToBitmap(listing.coverArtBase64)
    }

    var bidInput by remember(listing.id, listing.currentBidCents) {
        val suggested = maxOf(listing.minBidCents, listing.currentBidCents + 100L)
        mutableStateOf(String.format(Locale.US, "%.2f", suggested / 100.0))
    }
    var previewAudioPath by remember(listing.id) { mutableStateOf<String?>(null) }
    var preparingAudio by remember(listing.id) { mutableStateOf(false) }

    LaunchedEffect(listing.id) {
        if (listing.categoryEnum == AssetCategory.MUSIC && previewAudioPath == null) {
            preparingAudio = true
            val wav = viewModel.synthesizeTrackForPreview(context, listing.title)
            previewAudioPath = wav.absolutePath
            preparingAudio = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        WatermarkedBitmapCard(
            bitmap = coverBitmap,
            category = listing.categoryEnum,
            watermarked = listing.watermarked,
            height = 200.dp
        )

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlossyCategoryIcon(category = listing.categoryEnum, size = 40.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(listing.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    text = "by ${listing.sellerName} • ${listing.sellerStoreName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Metadata badges
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            MetaBadge(icon = Icons.Filled.ShoppingCart, text = "Value: ${formatCents(listing.priceCents)}")
            if (listing.watermarked) MetaBadge(icon = Icons.Filled.WaterDrop, text = "Digi Watermark")
            if (listing.previewDurationSec > 0) MetaBadge(icon = Icons.Filled.Timer, text = "${listing.previewDurationSec}s Preview")
            if (listing.aiGenerated) MetaBadge(icon = Icons.Filled.AutoAwesome, text = "AI Generated")
        }

        Text(listing.description, style = MaterialTheme.typography.bodyMedium)

        // Interactive 30-second audio preview for MUSIC listings
        if (listing.categoryEnum == AssetCategory.MUSIC) {
            if (preparingAudio) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("Preparing 30-second audio preview...", style = MaterialTheme.typography.bodySmall)
                }
            } else if (previewAudioPath != null) {
                ThirtySecondAudioPlayer(
                    audioFilePath = previewAudioPath!!,
                    trackTitle = "${listing.title} (30s Sample)"
                )
            }
        }

        // Preview Excerpt / Storyboard / Prompt Teaser
        if (listing.previewSummary.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = when (listing.categoryEnum) {
                            AssetCategory.VIDEO -> "30-Second Storyboard Preview (Watermarked)"
                            AssetCategory.DOCUMENT -> "Document / Essay Preview Excerpt"
                            AssetCategory.AI_PROMPT -> "Prompt Pack Teaser"
                            AssetCategory.GAME_2D, AssetCategory.GAME_3D -> "Gameplay Overview"
                            else -> "Asset Preview Notes"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = CobaltGloss
                    )
                    Text(listing.previewSummary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // Playable 2D/3D game test button
        if (listing.categoryEnum == AssetCategory.GAME_2D || listing.categoryEnum == AssetCategory.GAME_3D) {
            OutlinedButton(
                onClick = onPlayGame,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("play_game_preview_button")
            ) {
                Icon(Icons.Filled.SportsEsports, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Play Interactive ${listing.categoryEnum.shortLabel} Demo")
            }
        }

        if (listing.swapPreferences.isNotBlank()) {
            Text(
                text = "Swap Preferences: ${listing.swapPreferences}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        HorizontalDivider()

        // Transaction Actions (Buy Now / Live Auction / P2P Swap)
        if (!isOwner) {
            if (listing.tradeModeEnum == TradeMode.BUY_NOW || listing.tradeModeEnum == TradeMode.HYBRID) {
                Button(
                    onClick = { viewModel.buyListingNow(listing, onDismiss) },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGloss, contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("buy_now_button")
                ) {
                    Icon(Icons.Filled.ShoppingCart, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Buy It Now & Unlock — ${formatCents(listing.priceCents)}", fontWeight = FontWeight.Bold)
                }
            }

            if (listing.tradeModeEnum == TradeMode.AUCTION || listing.tradeModeEnum == TradeMode.HYBRID) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = AmberGoldGloss.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, AmberGoldGloss.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Live Auction", style = MaterialTheme.typography.titleSmall, color = AmberGoldGloss)
                            Text(
                                text = "${listing.bidCount} bids • High: ${formatCents(maxOf(listing.currentBidCents, listing.minBidCents))}",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = bidInput,
                                onValueChange = { bidInput = it },
                                label = { Text("Your Bid ($)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("auction_bid_input")
                            )
                            Button(
                                onClick = { viewModel.placeBid(listing, bidInput, onDismiss) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AmberGoldGloss, contentColor = Color(0xFF1F1300)),
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("place_bid_button")
                            ) {
                                Icon(Icons.Filled.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Bid", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (listing.tradeModeEnum == TradeMode.SWAP || listing.tradeModeEnum == TradeMode.HYBRID) {
                OutlinedButton(
                    onClick = onOpenSwapDialog,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, CobaltGloss),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("propose_swap_button")
                ) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = CobaltGloss)
                    Spacer(Modifier.width(8.dp))
                    Text("Propose P2P Swap (Equal / Higher / Lower Value)", color = CobaltGloss, fontWeight = FontWeight.Bold)
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "You own this listing. Manage or delete it from the My Store tab.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        // Transparent Bid Audit Trail
        if (bids.isNotEmpty()) {
            Text("Live Bid History", style = MaterialTheme.typography.titleSmall)
            bids.take(5).forEach { bid ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(bid.bidderName, style = MaterialTheme.typography.bodySmall)
                    Text(formatCents(bid.amountCents), style = MaterialTheme.typography.labelMedium, color = EmeraldGloss)
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ProposeSwapDialog(
    targetListing: DigitalListing,
    myActiveListings: List<DigitalListing>,
    onDismiss: () -> Unit,
    onSubmit: (DigitalListing, String, String) -> Unit,
    onGoCreateAsset: () -> Unit
) {
    var selectedOffered by remember(myActiveListings) { mutableStateOf(myActiveListings.firstOrNull()) }
    val evaluation = remember(selectedOffered, targetListing) {
        selectedOffered?.let { SwapLogicEngine.evaluateSwap(it, targetListing) }
    }
    var cashDiffText by remember(evaluation) {
        val suggested = evaluation?.suggestedCashBalanceCents ?: 0L
        mutableStateOf(String.format(Locale.US, "%.2f", suggested / 100.0))
    }
    var message by remember { mutableStateOf("Interested in swapping my digital asset for yours!") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Propose P2P Swap") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Target: ${targetListing.title} (${formatCents(targetListing.priceCents)})",
                    style = MaterialTheme.typography.titleSmall,
                    color = EmeraldGloss
                )

                if (myActiveListings.isEmpty()) {
                    Text(
                        text = "You need at least one active listing in your store to offer in a swap. Create or upload an asset in AI Studio first!",
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    Text("Select your item to trade:", style = MaterialTheme.typography.labelMedium)
                    myActiveListings.forEach { mine ->
                        val picked = selectedOffered?.id == mine.id
                        Surface(
                            onClick = { selectedOffered = mine },
                            shape = RoundedCornerShape(12.dp),
                            color = if (picked) EmeraldGloss.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, if (picked) EmeraldGloss else Color.Transparent),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(mine.title, style = MaterialTheme.typography.bodySmall, maxLines = 1, modifier = Modifier.weight(1f))
                                Text(formatCents(mine.priceCents), style = MaterialTheme.typography.labelMedium, color = EmeraldGloss)
                            }
                        }
                    }

                    if (evaluation != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CobaltGloss.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = evaluation.comparison.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CobaltGloss,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(evaluation.fairnessSummary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = cashDiffText,
                        onValueChange = { cashDiffText = it },
                        label = { Text("Cash Balance ($) (+you pay / -they pay)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text("Message to seller") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            if (myActiveListings.isEmpty()) {
                Button(onClick = onGoCreateAsset) {
                    Text("Go to AI Studio")
                }
            } else {
                Button(
                    onClick = { selectedOffered?.let { onSubmit(it, cashDiffText, message) } },
                    enabled = selectedOffered != null,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGloss, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_swap_offer_button")
                ) {
                    Text("Send Swap Offer")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun MetaBadge(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = EmeraldGloss)
            Text(text, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun EmptyMarketplaceCard(onNavigateToStudio: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Headphones,
                contentDescription = null,
                tint = EmeraldGloss,
                modifier = Modifier.size(44.dp)
            )
            Text("Be the First Creator on the Floor", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = "Generate original music, watermarked art, PDFs, videos, or playable 2D/3D games with AI — or upload your own files to sell, auction, or swap!",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onNavigateToStudio,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldGloss, contentColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("empty_create_first_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Create First Listing")
            }
        }
    }
}

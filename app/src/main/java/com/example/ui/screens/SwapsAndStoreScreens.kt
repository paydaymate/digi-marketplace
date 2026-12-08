package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AssetCategory
import com.example.model.ListingVisibility
import com.example.model.SwapOffer
import com.example.model.SwapOfferStatus
import com.example.model.VaultItem
import com.example.model.formatCents
import com.example.ui.components.GlossyCategoryIcon
import com.example.ui.components.PlayableGamePreviewDialog
import com.example.ui.theme.AmberGoldGloss
import com.example.ui.theme.CobaltGloss
import com.example.ui.theme.CoralRedGloss
import com.example.ui.theme.EmeraldGloss
import com.example.ui.viewmodel.MarketplaceViewModel
import com.example.ui.viewmodel.UiState
import java.util.Locale

@Composable
fun SwapsScreen(
    viewModel: MarketplaceViewModel
) {
    val swapOffersState by viewModel.swapOffersState.collectAsStateWithLifecycle()
    var counterOfferTarget by remember { mutableStateOf<SwapOffer?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("swaps_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("P2P Swap Hub", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Negotiate equal, higher, or lower value item trades with atomic Firestore settlement.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        when (val state = swapOffersState) {
            is UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = EmeraldGloss)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                if (state.data.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = CobaltGloss, modifier = Modifier.size(40.dp))
                                Text("No P2P Swap Proposals Yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Browse Explore and tap \"Propose P2P Swap\" on any item to trade your digital assets!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(state.data, key = { it.id }) { offer ->
                        SwapOfferCard(
                            offer = offer,
                            currentUserId = viewModel.currentUserId,
                            onAccept = { viewModel.acceptSwap(offer) },
                            onDecline = { viewModel.declineSwap(offer.id) },
                            onCancel = { viewModel.cancelSwap(offer.id) },
                            onCounter = { counterOfferTarget = offer }
                        )
                    }
                }
            }
        }
    }

    val counterTarget = counterOfferTarget
    if (counterTarget != null) {
        var cashText by remember(counterTarget.id) {
            mutableStateOf(String.format(Locale.US, "%.2f", counterTarget.cashDifferenceCents / 100.0))
        }
        var note by remember(counterTarget.id) { mutableStateOf("Counter-offer: adjusted cash balance.") }
        AlertDialog(
            onDismissRequest = { counterOfferTarget = null },
            title = { Text("Counter Swap Offer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = cashText,
                        onValueChange = { cashText = it },
                        label = { Text("Cash Difference ($)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Counter message") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.counterSwap(counterTarget.id, cashText, note)
                        counterOfferTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CobaltGloss, contentColor = Color.White)
                ) {
                    Text("Send Counter")
                }
            },
            dismissButton = {
                TextButton(onClick = { counterOfferTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SwapOfferCard(
    offer: SwapOffer,
    currentUserId: String,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onCancel: () -> Unit,
    onCounter: () -> Unit
) {
    val isIncoming = offer.recipientId == currentUserId
    val status = offer.statusEnum
    val isActionable = status == SwapOfferStatus.PENDING || status == SwapOfferStatus.COUNTERED

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (isIncoming) "Incoming from ${offer.proposerName}" else "Sent to ${offer.recipientName}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = when (status) {
                        SwapOfferStatus.ACCEPTED -> EmeraldGloss.copy(alpha = 0.16f)
                        SwapOfferStatus.DECLINED, SwapOfferStatus.CANCELLED -> CoralRedGloss.copy(alpha = 0.14f)
                        else -> AmberGoldGloss.copy(alpha = 0.18f)
                    }
                ) {
                    Text(
                        text = status.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = when (status) {
                            SwapOfferStatus.ACCEPTED -> EmeraldGloss
                            SwapOfferStatus.DECLINED, SwapOfferStatus.CANCELLED -> CoralRedGloss
                            else -> AmberGoldGloss
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Offered: ${offer.offeredListingTitle} (${formatCents(offer.offeredValueCents)})", style = MaterialTheme.typography.bodySmall)
                    Text("For: ${offer.targetListingTitle} (${formatCents(offer.targetValueCents)})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(offer.comparisonEnum.label, style = MaterialTheme.typography.labelSmall, color = CobaltGloss)
                        val balanceText = when {
                            offer.cashDifferenceCents > 0 -> "+${formatCents(offer.cashDifferenceCents)} from proposer"
                            offer.cashDifferenceCents < 0 -> "+${formatCents(-offer.cashDifferenceCents)} from recipient"
                            else -> "Straight swap ($0.00)"
                        }
                        Text("• $balanceText", style = MaterialTheme.typography.labelSmall, color = EmeraldGloss)
                    }
                }
            }

            if (offer.message.isNotBlank()) {
                Text("\"${offer.message}\"", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            if (isActionable) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (isIncoming || status == SwapOfferStatus.COUNTERED) {
                        Button(
                            onClick = onAccept,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldGloss, contentColor = Color.White),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Accept")
                        }
                    }
                    if (isIncoming) {
                        OutlinedButton(onClick = onCounter, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                            Text("Counter")
                        }
                        OutlinedButton(onClick = onDecline, shape = RoundedCornerShape(12.dp)) {
                            Text("Decline", color = CoralRedGloss)
                        }
                    } else {
                        OutlinedButton(onClick = onCancel, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                            Text("Cancel Offer", color = CoralRedGloss)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MyStoreScreen(
    viewModel: MarketplaceViewModel,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val myListingsState by viewModel.myListingsState.collectAsStateWithLifecycle()
    val vaultItemsState by viewModel.vaultItemsState.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showEditDialog by remember { mutableStateOf(false) }
    var playableVaultGame by remember { mutableStateOf<VaultItem?>(null) }

    val profile = (profileState as? UiState.Success)?.data

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("my_store_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Storefront Header Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Storefront, contentDescription = null, tint = EmeraldGloss, modifier = Modifier.size(32.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = profile?.storeName?.ifBlank { "My Digi Store" } ?: "My Digi Store",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (profile?.proActive == true) {
                                        Icon(Icons.Filled.Verified, contentDescription = "Digi Pro Store", tint = AmberGoldGloss, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Text(
                                    text = "${profile?.displayName ?: "Creator"} • ${profile?.membershipTier ?: "FREE"} Tier",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldGloss
                                )
                            }
                        }
                        Row {
                            IconButton(onClick = { showEditDialog = true }, modifier = Modifier.testTag("edit_store_button")) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit storefront")
                            }
                            IconButton(onClick = onSignOut, modifier = Modifier.testTag("sign_out_button")) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out", tint = CoralRedGloss)
                            }
                        }
                    }
                    if (!profile?.bio.isNullOrBlank()) {
                        Text(profile!!.bio, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Segmented Tabs: My Listings vs Unlocked Vault
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) { Text("My Listings") }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) { Text("Unlocked Vault") }
            }
        }

        if (selectedTab == 0) {
            when (val state = myListingsState) {
                is UiState.Loading -> item { CircularProgressIndicator(color = EmeraldGloss) }
                is UiState.Error -> item { Text(state.message, color = MaterialTheme.colorScheme.error) }
                is UiState.Success -> {
                    if (state.data.isEmpty()) {
                        item {
                            Text(
                                "No listings in your personal store yet. Create one in AI Studio!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(state.data, key = { it.id }) { item ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    GlossyCategoryIcon(category = item.categoryEnum, size = 42.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${item.visibility} • ${formatCents(item.priceCents)} • ${item.tradeModeEnum.displayName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (item.visibilityEnum == ListingVisibility.PUBLIC || item.visibilityEnum == ListingVisibility.DRAFT) {
                                        IconButton(onClick = { viewModel.deleteListing(item.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete listing", tint = CoralRedGloss)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            when (val state = vaultItemsState) {
                is UiState.Loading -> item { CircularProgressIndicator(color = EmeraldGloss) }
                is UiState.Error -> item { Text(state.message, color = MaterialTheme.colorScheme.error) }
                is UiState.Success -> {
                    if (state.data.isEmpty()) {
                        item {
                            Text(
                                "Your unlocked digital vault is empty. Purchase, win an auction, swap, or create assets to unlock full deliverables here!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(state.data, key = { it.id }) { vaultItem ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        GlossyCategoryIcon(category = vaultItem.categoryEnum, size = 40.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(vaultItem.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                "Unlocked via ${vaultItem.acquiredVia} • ${vaultItem.mediaFileName}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EmeraldGloss
                                            )
                                        }
                                    }
                                    Text(
                                        vaultItem.fullContent.take(240),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (vaultItem.categoryEnum == AssetCategory.DOCUMENT || vaultItem.categoryEnum == AssetCategory.AI_PROMPT) {
                                            OutlinedButton(
                                                onClick = {
                                                    val pdf = viewModel.exportDocumentToPdf(context, vaultItem.title, vaultItem.fullContent)
                                                    if (pdf != null) {
                                                        val uri = FileProvider.getUriForFile(
                                                            context,
                                                            "${context.packageName}.fileprovider",
                                                            pdf
                                                        )
                                                        val share = Intent(Intent.ACTION_SEND).apply {
                                                            type = "application/pdf"
                                                            putExtra(Intent.EXTRA_STREAM, uri)
                                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                        }
                                                        context.startActivity(Intent.createChooser(share, "Share PDF"))
                                                    }
                                                },
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Export PDF")
                                            }
                                        }
                                        if (vaultItem.categoryEnum == AssetCategory.GAME_2D || vaultItem.categoryEnum == AssetCategory.GAME_3D) {
                                            Button(
                                                onClick = { playableVaultGame = vaultItem },
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = CobaltGloss, contentColor = Color.White)
                                            ) {
                                                Icon(Icons.Filled.SportsEsports, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Play Full Game")
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val send = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_SUBJECT, vaultItem.title)
                                                    putExtra(Intent.EXTRA_TEXT, vaultItem.fullContent)
                                                }
                                                context.startActivity(Intent.createChooser(send, "Share Deliverable"))
                                            },
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(Icons.Filled.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Share")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        var displayName by remember(profile) { mutableStateOf(profile?.displayName.orEmpty()) }
        var storeName by remember(profile) { mutableStateOf(profile?.storeName.orEmpty()) }
        var bio by remember(profile) { mutableStateOf(profile?.bio.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Personal Storefront") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Display Name") }, singleLine = true)
                    OutlinedTextField(value = storeName, onValueChange = { storeName = it }, label = { Text("Store Name") }, singleLine = true)
                    OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Bio") }, maxLines = 3)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateStorefront(displayName, storeName, bio)
                        showEditDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGloss, contentColor = Color.White)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel") }
            }
        )
    }

    val vaultGame = playableVaultGame
    if (vaultGame != null) {
        PlayableGamePreviewDialog(
            title = vaultGame.title,
            htmlContent = vaultGame.fullContent,
            onDismiss = { playableVaultGame = null }
        )
    }
}

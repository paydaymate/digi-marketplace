package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.AssetCategory
import com.example.model.TradeMode
import com.example.ui.components.GlossyCategoryIcon
import com.example.ui.components.PlayableGamePreviewDialog
import com.example.ui.components.ThirtySecondAudioPlayer
import com.example.ui.components.WatermarkedBitmapCard
import com.example.ui.components.WatermarkedVideoPreviewPlayer
import com.example.ui.theme.CobaltGloss
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldGloss
import com.example.ui.viewmodel.MarketplaceViewModel

@Composable
fun AiStudioScreen(
    viewModel: MarketplaceViewModel,
    onPublished: () -> Unit
) {
    val context = LocalContext.current
    val draft by viewModel.studioDraft.collectAsStateWithLifecycle()
    var showGameTestDialog by remember { mutableStateOf(false) }

    // Zero-permission Android Photo Picker for Images & Album Covers (Google Play Compliant)
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val shouldWatermark = draft.category == AssetCategory.IMAGE || draft.category == AssetCategory.VIDEO
            viewModel.handleUploadedCoverOrImage(context, uri, applyWatermark = shouldWatermark)
        }
    }

    // Zero-permission Android Photo Picker for Video Uploads -> 30s Preview + Watermark
    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.handleUploadedAudioOrVideo(context, uri, isVideo = true)
        }
    }

    // Zero-permission Storage Access Framework (OpenDocument) for Audio tracks, PDFs, Documents & Game Archives
    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.handleUploadedAudioOrVideo(context, uri, isVideo = false)
        }
    }

    val documentOrGamePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.handleUploadedDocumentOrGame(context, uri)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("ai_studio_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Studio Hero Header
        item {
            Card(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_studio_banner_1796684054525),
                        contentDescription = "Digi Marketplace AI Creator Studio",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.horizontalGradient(listOf(Color(0xE00B0F17), Color(0x660B0F17))))
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("CREATOR STUDIO", style = MaterialTheme.typography.labelSmall, color = EmeraldBright)
                        Text(
                            "AI Prompt Lab & Upload Pipeline",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Auto 30s audio/video previews & Digi Marketplace watermarking",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD1D5DB)
                        )
                    }
                }
            }
        }

        // Source Toggle: AI Prompt vs Upload Existing File
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = draft.creationSource == "AI",
                    onClick = { viewModel.updateStudioSource("AI") },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp)) }
                ) {
                    Text("AI Prompt Generator")
                }
                SegmentedButton(
                    selected = draft.creationSource == "UPLOAD",
                    onClick = { viewModel.updateStudioSource("UPLOAD") },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = { Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp)) }
                ) {
                    Text("Upload File")
                }
            }
        }

        // Asset Category Selector with Glossy Icons
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("1. Choose Digital Asset Type", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AssetCategory.entries.forEach { cat ->
                        val selected = draft.category == cat
                        Surface(
                            onClick = { viewModel.updateStudioCategory(cat) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) EmeraldGloss.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.5.dp, if (selected) EmeraldGloss else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.testTag("studio_category_${cat.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                GlossyCategoryIcon(category = cat, size = 40.dp)
                                Spacer(Modifier.height(5.dp))
                                Text(cat.shortLabel, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // AI Generation or File Upload Panel
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (draft.creationSource == "AI") {
                        Text("2. Describe What AI Should Produce", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = draft.prompt,
                            onValueChange = { viewModel.updateStudioFields(prompt = it) },
                            label = {
                                Text(
                                    when (draft.category) {
                                        AssetCategory.MUSIC -> "Music prompt (genre, BPM, mood, instruments)"
                                        AssetCategory.DOCUMENT -> "Essay / PDF guide topic and target audience"
                                        AssetCategory.IMAGE -> "Artwork scene, lighting, and visual style"
                                        AssetCategory.VIDEO -> "30-second video concept & scenes"
                                        AssetCategory.GAME_2D -> "2D playable arcade game mechanics & theme"
                                        AssetCategory.GAME_3D -> "3D interactive game concept & visual style"
                                        AssetCategory.AI_PROMPT -> "High-value AI prompt pack specialty"
                                    }
                                )
                            },
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("studio_ai_prompt_input")
                        )

                        Button(
                            onClick = { viewModel.generateAssetWithAi(context) },
                            enabled = !draft.generatingAsset && !draft.generatingCover,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CobaltGloss, contentColor = Color.White),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("studio_generate_ai_button")
                        ) {
                            if (draft.generatingAsset) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("Generating ${draft.category.shortLabel} via Gemini...")
                            } else {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Generate ${draft.category.displayName} with AI", fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Text("2. Upload From Android Device, Tablet, or Drive", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = when (draft.category) {
                                AssetCategory.MUSIC -> "Upload MP3, WAV, or M4A audio. Digi Marketplace automatically extracts a 30-second preview clip."
                                AssetCategory.VIDEO -> "Upload MP4/MOV video via Photo Picker. Auto-trims a 30s preview with Digi Marketplace watermark."
                                AssetCategory.IMAGE -> "Upload JPG/PNG artwork via Photo Picker. Auto-stamps Digi Marketplace watermark on preview."
                                AssetCategory.DOCUMENT -> "Upload PDF, TXT, or Markdown essay/ebook via system file picker."
                                else -> "Upload HTML5/ZIP game package or prompt text file via system file picker."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Button(
                            onClick = {
                                when (draft.category) {
                                    AssetCategory.MUSIC -> audioPicker.launch(arrayOf("audio/*"))
                                    AssetCategory.VIDEO -> videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                    AssetCategory.IMAGE -> imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    AssetCategory.DOCUMENT -> documentOrGamePicker.launch(arrayOf("application/pdf", "text/*"))
                                    else -> documentOrGamePicker.launch(arrayOf("*/*"))
                                }
                            },
                            enabled = !draft.processingUpload,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CobaltGloss, contentColor = Color.White),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("studio_upload_file_button")
                        ) {
                            if (draft.processingUpload) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("Extracting preview & processing...")
                            } else {
                                Icon(Icons.Filled.CloudUpload, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Pick ${draft.category.shortLabel} File", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Album Cover / Artwork Upload OR AI Image Generation Row
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            enabled = !draft.processingUpload && !draft.generatingCover,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("studio_upload_cover_button")
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (draft.category == AssetCategory.MUSIC) "Upload Cover" else "Upload Image", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = { viewModel.generateCoverOrImageWithAi() },
                            enabled = !draft.generatingCover && !draft.generatingAsset,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("studio_ai_cover_button")
                        ) {
                            if (draft.generatingCover) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(6.dp))
                                Text("30-60s...", maxLines = 1)
                            } else {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (draft.category == AssetCategory.MUSIC) "AI Album Art" else "AI Visual", maxLines = 1)
                            }
                        }
                    }

                    // Live Watermarked Visual Preview
                    if (draft.coverPreviewBitmap != null) {
                        WatermarkedBitmapCard(
                            bitmap = draft.coverPreviewBitmap,
                            category = draft.category,
                            watermarked = draft.watermarked,
                            height = 190.dp
                        )
                        if (draft.watermarked) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.WaterDrop, contentDescription = null, tint = EmeraldGloss, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Protected with Digi Marketplace preview watermark",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldGloss
                                )
                            }
                        }
                    }

                    // Live 30-second Audio Preview Player (Synthesized AI track or Uploaded track)
                    if (draft.localPreviewAudioPath != null) {
                        ThirtySecondAudioPlayer(
                            audioFilePath = draft.localPreviewAudioPath!!,
                            trackTitle = draft.title.ifBlank { draft.mediaFileName.ifBlank { "30s Audio Preview" } }
                        )
                    }

                    // Live 30-second Watermarked Video Preview Player
                    if (draft.localPreviewVideoPath != null) {
                        WatermarkedVideoPreviewPlayer(videoFilePath = draft.localPreviewVideoPath!!)
                    }

                    // Test Playable 2D/3D Game before publishing
                    if ((draft.category == AssetCategory.GAME_2D || draft.category == AssetCategory.GAME_3D) &&
                        draft.fullContent.isNotBlank()
                    ) {
                        OutlinedButton(
                            onClick = { showGameTestDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.SportsEsports, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Test Play Generated ${draft.category.shortLabel}")
                        }
                    }
                }
            }
        }

        // Listing Metadata, Pricing, Auction & Swap Configuration
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("3. Listing & Trade Settings", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                    OutlinedTextField(
                        value = draft.title,
                        onValueChange = { viewModel.updateStudioFields(title = it) },
                        label = { Text("Asset Title") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_title_input")
                    )

                    OutlinedTextField(
                        value = draft.description,
                        onValueChange = { viewModel.updateStudioFields(description = it) },
                        label = { Text("Marketplace Description") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_description_input")
                    )

                    Text("Transaction Mode", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TradeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = draft.tradeMode == mode,
                                onClick = { viewModel.updateStudioFields(tradeMode = mode) },
                                label = { Text(mode.displayName) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = draft.priceDollarsText,
                            onValueChange = { viewModel.updateStudioFields(priceDollarsText = it) },
                            label = { Text("Price / Value ($)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        if (draft.tradeMode == TradeMode.AUCTION || draft.tradeMode == TradeMode.HYBRID) {
                            OutlinedTextField(
                                value = draft.minBidDollarsText,
                                onValueChange = { viewModel.updateStudioFields(minBidDollarsText = it) },
                                label = { Text("Min Bid ($)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (draft.tradeMode == TradeMode.SWAP || draft.tradeMode == TradeMode.HYBRID) {
                        OutlinedTextField(
                            value = draft.swapPreferences,
                            onValueChange = { viewModel.updateStudioFields(swapPreferences = it) },
                            label = { Text("Desired Swap Items (equal, higher, or lower value)") },
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (draft.errorMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = draft.errorMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Button(
                        onClick = { viewModel.publishDraftListing(onPublished) },
                        enabled = !draft.publishing && !draft.generatingAsset && !draft.generatingCover,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldGloss, contentColor = Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("studio_publish_button")
                    ) {
                        if (draft.publishing) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Publishing to Digi Marketplace...")
                        } else {
                            Icon(Icons.Filled.Publish, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Publish Listing Live", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showGameTestDialog) {
        PlayableGamePreviewDialog(
            title = draft.title.ifBlank { "AI Game Preview" },
            htmlContent = draft.fullContent,
            onDismiss = { showGameTestDialog = false }
        )
    }
}

package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.ai.DigiAiEngine
import com.example.data.repository.MarketplaceRepository
import com.example.media.MediaPreviewEngine
import com.example.media.WatermarkEngine
import com.example.model.AssetCategory
import com.example.model.AuctionBid
import com.example.model.DigitalListing
import com.example.model.MembershipTier
import com.example.model.SwapOffer
import com.example.model.SwapOfferStatus
import com.example.model.TradeMode
import com.example.model.UserProfile
import com.example.model.VaultItem
import com.example.monetization.MonetizationManager
import com.example.monetization.ProPlan
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val TAG = "MarketplaceVM"
private const val STOP_TIMEOUT_MS = 5000L

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class StudioDraftState(
    val category: AssetCategory = AssetCategory.MUSIC,
    val creationSource: String = "AI", // "AI" or "UPLOAD"
    val prompt: String = "",
    val title: String = "",
    val description: String = "",
    val tradeMode: TradeMode = TradeMode.HYBRID,
    val priceDollarsText: String = "14.99",
    val minBidDollarsText: String = "9.99",
    val auctionHours: Int = 48,
    val swapPreferences: String = "Open to equal, higher, or lower value digital assets + cash balance",
    val previewSummary: String = "",
    val fullContent: String = "",
    val mediaFileName: String = "",
    val mediaMimeType: String = AssetCategory.MUSIC.defaultMimeType,
    val previewDurationSec: Int = 30,
    val bpm: Int = 120,
    val musicalKey: String = "D Minor",
    val localPreviewAudioPath: String? = null,
    val localPreviewVideoPath: String? = null,
    val coverPreviewBitmap: Bitmap? = null,
    val coverArtBase64: String? = null,
    val watermarked: Boolean = false,
    val aiGenerated: Boolean = false,
    val generatingAsset: Boolean = false,
    val generatingCover: Boolean = false,
    val processingUpload: Boolean = false,
    val publishing: Boolean = false,
    val errorMessage: String? = null
)

class MarketplaceViewModel(
    private val repository: MarketplaceRepository,
    private val aiEngine: DigiAiEngine,
    val currentUserId: String
) : ViewModel() {

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _studioDraft = MutableStateFlow(StudioDraftState())
    val studioDraft: StateFlow<StudioDraftState> = _studioDraft.asStateFlow()

    private val _stripeLoading = MutableStateFlow(false)
    val stripeLoading: StateFlow<Boolean> = _stripeLoading.asStateFlow()

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiStateFlow("Failed to load profile")

    val publicListingsState: StateFlow<UiState<List<DigitalListing>>> =
        repository.observePublicListings(currentUserId).toUiStateFlow("Failed to load marketplace listings")

    val myListingsState: StateFlow<UiState<List<DigitalListing>>> =
        repository.observeMyListings(currentUserId).toUiStateFlow("Failed to load your store listings")

    val swapOffersState: StateFlow<UiState<List<SwapOffer>>> =
        repository.observeSwapOffers(currentUserId).toUiStateFlow("Failed to load P2P swap offers")

    val vaultItemsState: StateFlow<UiState<List<VaultItem>>> =
        repository.observeVaultItems(currentUserId).toUiStateFlow("Failed to load your digital vault")

    init {
        viewModelScope.launch {
            repository.ensureUserProfile()
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(fallbackMessage: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, fallbackMessage, root)
                emit(UiState.Error(root.message ?: fallbackMessage))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    fun observeBidsForListing(listingId: String): Flow<List<AuctionBid>> =
        repository.observeListingBids(listingId, currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    // --- STUDIO DRAFT MUTATIONS ---

    fun updateStudioCategory(category: AssetCategory) {
        _studioDraft.update {
            it.copy(
                category = category,
                mediaMimeType = category.defaultMimeType,
                watermarked = category.requiresWatermark,
                previewDurationSec = if (category.supportsThirtySecPreview) 30 else 0,
                errorMessage = null
            )
        }
    }

    fun updateStudioSource(source: String) {
        _studioDraft.update { it.copy(creationSource = source, errorMessage = null) }
    }

    fun updateStudioFields(
        prompt: String? = null,
        title: String? = null,
        description: String? = null,
        tradeMode: TradeMode? = null,
        priceDollarsText: String? = null,
        minBidDollarsText: String? = null,
        swapPreferences: String? = null,
        fullContent: String? = null
    ) {
        _studioDraft.update { cur ->
            cur.copy(
                prompt = prompt ?: cur.prompt,
                title = title ?: cur.title,
                description = description ?: cur.description,
                tradeMode = tradeMode ?: cur.tradeMode,
                priceDollarsText = priceDollarsText ?: cur.priceDollarsText,
                minBidDollarsText = minBidDollarsText ?: cur.minBidDollarsText,
                swapPreferences = swapPreferences ?: cur.swapPreferences,
                fullContent = fullContent ?: cur.fullContent,
                errorMessage = null
            )
        }
    }

    // --- AI PROMPT GENERATION ---

    fun generateAssetWithAi(context: Context) {
        val draft = _studioDraft.value
        val prompt = draft.prompt.trim()
        if (prompt.length < 4) {
            _studioDraft.update { it.copy(errorMessage = "Enter a descriptive AI prompt (at least 4 characters).") }
            return
        }

        viewModelScope.launch {
            _studioDraft.update { it.copy(generatingAsset = true, errorMessage = null) }
            try {
                val result = aiEngine.generateDigitalProduct(draft.category, prompt)
                var synthesizedAudioPath: String? = null
                var generatedFileName = when (draft.category) {
                    AssetCategory.MUSIC -> "${sanitizeFileName(result.title)}_30s_preview.wav"
                    AssetCategory.DOCUMENT -> "${sanitizeFileName(result.title)}.pdf"
                    AssetCategory.IMAGE -> "${sanitizeFileName(result.title)}_watermarked.jpg"
                    AssetCategory.VIDEO -> "${sanitizeFileName(result.title)}_storyboard_30s.mp4"
                    AssetCategory.GAME_2D -> "${sanitizeFileName(result.title)}_2d_game.html"
                    AssetCategory.GAME_3D -> "${sanitizeFileName(result.title)}_3d_game.html"
                    AssetCategory.AI_PROMPT -> "${sanitizeFileName(result.title)}_prompt_pack.txt"
                }

                // Synthesize real playable 30-second WAV audio for AI-generated music!
                if (draft.category == AssetCategory.MUSIC) {
                    val wavFile = MediaPreviewEngine.synthesizeAiMusicWav(
                        context = context,
                        title = result.title,
                        bpm = result.bpm,
                        melodyFrequencies = result.melodyFrequencies,
                        durationSec = 30
                    )
                    synthesizedAudioPath = wavFile.absolutePath
                    generatedFileName = wavFile.name
                }

                val dollars = String.format(java.util.Locale.US, "%.2f", result.suggestedPriceCents / 100.0)
                val minBidDollars = String.format(java.util.Locale.US, "%.2f", (result.suggestedPriceCents * 0.7) / 100.0)

                _studioDraft.update { cur ->
                    cur.copy(
                        title = result.title,
                        description = result.description,
                        previewSummary = result.previewSummary,
                        fullContent = result.fullContent,
                        priceDollarsText = dollars,
                        minBidDollarsText = minBidDollars,
                        bpm = result.bpm,
                        musicalKey = result.musicalKey,
                        mediaFileName = generatedFileName,
                        mediaMimeType = cur.category.defaultMimeType,
                        localPreviewAudioPath = synthesizedAudioPath ?: cur.localPreviewAudioPath,
                        previewDurationSec = if (cur.category.supportsThirtySecPreview) 30 else 0,
                        watermarked = cur.category.requiresWatermark,
                        aiGenerated = true,
                        generatingAsset = false,
                        errorMessage = null
                    )
                }
                _snackbarMessage.value = when (draft.category) {
                    AssetCategory.MUSIC -> "AI Music track synthesized! Play your 30s preview below."
                    AssetCategory.GAME_2D, AssetCategory.GAME_3D -> "AI playable game compiled! Test it or publish now."
                    else -> "AI digital asset generated! Review and publish to Digi Marketplace."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI generation timed out", e)
                _studioDraft.update {
                    it.copy(generatingAsset = false, errorMessage = "AI generation timed out. Please try again.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI generation failed", e)
                _studioDraft.update {
                    it.copy(generatingAsset = false, errorMessage = e.localizedMessage ?: "AI generation failed.")
                }
            }
        }
    }

    /**
     * Generates album cover art, digital artwork, or video poster using Gemini Nano Banana 2.1,
     * and stamps the "Digi Marketplace" watermark onto image/video previews automatically.
     */
    fun generateCoverOrImageWithAi() {
        val draft = _studioDraft.value
        val basePrompt = draft.prompt.trim().ifBlank { draft.title.trim() }
        if (basePrompt.length < 3) {
            _studioDraft.update { it.copy(errorMessage = "Enter a prompt or title first to generate artwork.") }
            return
        }

        val styledPrompt = when (draft.category) {
            AssetCategory.MUSIC -> "High-craft square music album cover artwork for: $basePrompt. Vibrant glossy studio lighting, no text."
            AssetCategory.IMAGE -> "Stunning high-resolution digital collector artwork of: $basePrompt. Masterpiece visual craft, no text."
            AssetCategory.VIDEO -> "Cinematic 16:9 keyframe still for a digital video about: $basePrompt. Crisp film lighting, no text."
            AssetCategory.GAME_2D -> "Vibrant 2D indie game cover art for: $basePrompt. Clean stylized illustration, no text."
            AssetCategory.GAME_3D -> "Sleek 3D game key art render for: $basePrompt. Volumetric lighting, no text."
            else -> "Clean editorial cover graphic representing: $basePrompt. Modern minimal studio design, no text."
        }

        viewModelScope.launch {
            _studioDraft.update { it.copy(generatingCover = true, errorMessage = null) }
            try {
                val rawBitmap = aiEngine.generateVisualAsset(styledPrompt)
                val shouldWatermark = draft.category == AssetCategory.IMAGE || draft.category == AssetCategory.VIDEO
                val displayBitmap = withContext(Dispatchers.Default) {
                    if (shouldWatermark) {
                        WatermarkEngine.applyDigiMarketplaceWatermark(rawBitmap, "Digi Marketplace")
                    } else {
                        rawBitmap
                    }
                }
                val base64 = withContext(Dispatchers.Default) {
                    WatermarkEngine.bitmapToCompactBase64(displayBitmap)
                }
                _studioDraft.update { cur ->
                    cur.copy(
                        coverPreviewBitmap = displayBitmap,
                        coverArtBase64 = base64,
                        watermarked = shouldWatermark || cur.watermarked,
                        aiGenerated = true,
                        generatingCover = false,
                        errorMessage = null
                    )
                }
                _snackbarMessage.value = if (shouldWatermark) {
                    "AI artwork generated & watermarked with Digi Marketplace!"
                } else {
                    "AI album/cover art generated!"
                }
            } catch (e: TimeoutCancellationException) {
                _studioDraft.update {
                    it.copy(generatingCover = false, errorMessage = "Image generation timed out after 60s. Please retry.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI image generation failed", e)
                _studioDraft.update {
                    it.copy(generatingCover = false, errorMessage = e.localizedMessage ?: "AI image generation failed.")
                }
            }
        }
    }

    // --- ZERO-PERMISSION UPLOAD PROCESSING (PHOTO PICKER & SAF) ---

    fun handleUploadedCoverOrImage(context: Context, uri: Uri, applyWatermark: Boolean) {
        viewModelScope.launch {
            _studioDraft.update { it.copy(processingUpload = true, errorMessage = null) }
            try {
                val fileName = MediaPreviewEngine.queryFileName(context, uri)
                val rawBitmap = withContext(Dispatchers.IO) { WatermarkEngine.decodeUriToBitmap(context, uri) }
                    ?: throw IllegalStateException("Could not decode the selected image.")
                val processed = withContext(Dispatchers.Default) {
                    if (applyWatermark) {
                        WatermarkEngine.applyDigiMarketplaceWatermark(rawBitmap, "Digi Marketplace")
                    } else {
                        rawBitmap
                    }
                }
                val base64 = withContext(Dispatchers.Default) {
                    WatermarkEngine.bitmapToCompactBase64(processed)
                }
                _studioDraft.update { cur ->
                    cur.copy(
                        coverPreviewBitmap = processed,
                        coverArtBase64 = base64,
                        watermarked = applyWatermark || cur.watermarked,
                        mediaFileName = if (cur.category == AssetCategory.IMAGE) fileName else cur.mediaFileName.ifBlank { fileName },
                        title = cur.title.ifBlank { fileName.substringBeforeLast('.').replace('_', ' ').take(60) },
                        processingUpload = false
                    )
                }
                _snackbarMessage.value = if (applyWatermark) {
                    "Image uploaded & watermarked with Digi Marketplace!"
                } else {
                    "Cover art uploaded!"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _studioDraft.update { it.copy(processingUpload = false, errorMessage = e.localizedMessage ?: "Image upload failed.") }
            }
        }
    }

    fun handleUploadedAudioOrVideo(context: Context, uri: Uri, isVideo: Boolean) {
        viewModelScope.launch {
            _studioDraft.update { it.copy(processingUpload = true, errorMessage = null) }
            try {
                val extraction = MediaPreviewEngine.extractThirtySecondPreview(context, uri, isVideo)
                var coverBmp = _studioDraft.value.coverPreviewBitmap
                var coverB64 = _studioDraft.value.coverArtBase64

                if (isVideo && extraction.extractedFrame != null) {
                    val watermarkedFrame = withContext(Dispatchers.Default) {
                        WatermarkEngine.applyDigiMarketplaceWatermark(extraction.extractedFrame, "Digi Marketplace")
                    }
                    coverBmp = watermarkedFrame
                    coverB64 = withContext(Dispatchers.Default) {
                        WatermarkEngine.bitmapToCompactBase64(watermarkedFrame)
                    }
                }

                val summaryNote = buildString {
                    append("Uploaded ${if (isVideo) "video" else "audio"}: ${extraction.displayFileName}. ")
                    append("Original length: ${extraction.originalDurationSec}s. ")
                    append("Extracted ${extraction.previewDurationSec}s preview")
                    if (extraction.hardwareTrimmed) append(" via hardware MediaMuxer trim.")
                    else append(" with 30s playback gate.")
                    if (isVideo) append(" Digi Marketplace watermark active.")
                }

                _studioDraft.update { cur ->
                    cur.copy(
                        title = cur.title.ifBlank { extraction.displayFileName.substringBeforeLast('.').replace('_', ' ').take(60) },
                        description = cur.description.ifBlank { summaryNote },
                        mediaFileName = extraction.displayFileName,
                        mediaMimeType = extraction.mimeType,
                        previewDurationSec = extraction.previewDurationSec,
                        previewSummary = summaryNote,
                        fullContent = cur.fullContent.ifBlank { "Uploaded ${extraction.displayFileName} (${extraction.mimeType}) — Full ${extraction.originalDurationSec}s master asset." },
                        localPreviewAudioPath = if (!isVideo) extraction.previewFile.absolutePath else cur.localPreviewAudioPath,
                        localPreviewVideoPath = if (isVideo) extraction.previewFile.absolutePath else cur.localPreviewVideoPath,
                        coverPreviewBitmap = coverBmp,
                        coverArtBase64 = coverB64,
                        watermarked = isVideo || cur.watermarked,
                        processingUpload = false
                    )
                }
                _snackbarMessage.value = "Extracted ${extraction.previewDurationSec}s preview from ${extraction.displayFileName}!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _studioDraft.update { it.copy(processingUpload = false, errorMessage = e.localizedMessage ?: "Media extraction failed.") }
            }
        }
    }

    fun handleUploadedDocumentOrGame(context: Context, uri: Uri) {
        viewModelScope.launch {
            _studioDraft.update { it.copy(processingUpload = true, errorMessage = null) }
            try {
                val fileName = MediaPreviewEngine.queryFileName(context, uri)
                val mime = context.contentResolver.getType(uri) ?: _studioDraft.value.category.defaultMimeType
                val extractedText = withContext(Dispatchers.IO) {
                    if (mime.startsWith("text/") || fileName.endsWith(".html") || fileName.endsWith(".txt") || fileName.endsWith(".md")) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText().take(45000) }
                    } else {
                        "Uploaded binary digital package: $fileName ($mime). Ready for instant P2P delivery on Digi Marketplace."
                    }
                }.orEmpty()

                _studioDraft.update { cur ->
                    cur.copy(
                        title = cur.title.ifBlank { fileName.substringBeforeLast('.').replace('_', ' ').take(60) },
                        description = cur.description.ifBlank { "Digital asset file ($fileName) uploaded for sale, auction, or P2P swap." },
                        mediaFileName = fileName,
                        mediaMimeType = mime,
                        previewSummary = extractedText.take(600),
                        fullContent = extractedText,
                        processingUpload = false
                    )
                }
                _snackbarMessage.value = "Uploaded $fileName ready for listing!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _studioDraft.update { it.copy(processingUpload = false, errorMessage = e.localizedMessage ?: "File upload failed.") }
            }
        }
    }

    fun publishDraftListing(onPublished: () -> Unit) {
        val draft = _studioDraft.value
        val title = draft.title.trim()
        val desc = draft.description.trim()
        if (title.length < 3) {
            _studioDraft.update { it.copy(errorMessage = "Please enter a title (at least 3 characters).") }
            return
        }
        if (desc.length < 5) {
            _studioDraft.update { it.copy(errorMessage = "Please enter a description (at least 5 characters).") }
            return
        }
        val priceCents = parseDollarsToCents(draft.priceDollarsText)
        val minBidCents = parseDollarsToCents(draft.minBidDollarsText)
        val profile = (profileState.value as? UiState.Success)?.data

        viewModelScope.launch {
            _studioDraft.update { it.copy(publishing = true, errorMessage = null) }
            val result = repository.createListing(
                profile = profile,
                title = title,
                description = desc,
                category = draft.category.name,
                tradeMode = draft.tradeMode.name,
                priceCents = priceCents,
                minBidCents = minBidCents,
                auctionDurationHours = draft.auctionHours,
                swapPreferences = draft.swapPreferences,
                aiGenerated = draft.aiGenerated,
                aiPromptUsed = draft.prompt,
                watermarked = draft.watermarked || draft.category.requiresWatermark,
                previewDurationSec = draft.previewDurationSec.toLong(),
                previewSummary = draft.previewSummary.ifBlank { desc },
                fullContent = draft.fullContent.ifBlank { desc },
                mediaFileName = draft.mediaFileName.ifBlank { "${sanitizeFileName(title)}.txt" },
                mediaMimeType = draft.mediaMimeType,
                coverArtBase64 = draft.coverArtBase64
            )
            result.fold(
                onSuccess = {
                    _studioDraft.value = StudioDraftState()
                    _snackbarMessage.value = "Published \"$title\" to Digi Marketplace!"
                    onPublished()
                },
                onFailure = { err ->
                    _studioDraft.update {
                        it.copy(publishing = false, errorMessage = err.localizedMessage ?: "Failed to publish listing.")
                    }
                }
            )
        }
    }

    // --- MARKETPLACE ACTIONS: BUY, BID, SWAP, STOREFRONT, STRIPE ---

    fun placeBid(listing: DigitalListing, bidDollarsText: String, onDone: () -> Unit) {
        val bidCents = parseDollarsToCents(bidDollarsText)
        val profile = (profileState.value as? UiState.Success)?.data
        val bidderName = profile?.displayName?.ifBlank { "Digi Bidder" } ?: "Digi Bidder"
        viewModelScope.launch {
            val res = repository.placeBid(listing, bidCents, bidderName)
            res.fold(
                onSuccess = {
                    _snackbarMessage.value = "Bid placed on ${listing.title}!"
                    onDone()
                },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Could not place bid." }
            )
        }
    }

    fun buyListingNow(listing: DigitalListing, onDone: () -> Unit) {
        viewModelScope.launch {
            val res = repository.buyListingNow(listing)
            res.fold(
                onSuccess = {
                    _snackbarMessage.value = "Purchased! Unlocked full asset in your Vault."
                    onDone()
                },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Purchase failed." }
            )
        }
    }

    fun proposeSwap(
        targetListing: DigitalListing,
        offeredListing: DigitalListing,
        cashDiffDollarsText: String,
        message: String,
        onDone: () -> Unit
    ) {
        val cashDiffCents = parseSignedDollarsToCents(cashDiffDollarsText)
        val profile = (profileState.value as? UiState.Success)?.data
        val proposerName = profile?.displayName?.ifBlank { "Digi Creator" } ?: "Digi Creator"
        viewModelScope.launch {
            val res = repository.proposeSwap(proposerName, targetListing, offeredListing, cashDiffCents, message)
            res.fold(
                onSuccess = {
                    _snackbarMessage.value = "P2P Swap proposal sent to ${targetListing.sellerName}!"
                    onDone()
                },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Failed to send swap offer." }
            )
        }
    }

    fun acceptSwap(offer: SwapOffer) {
        viewModelScope.launch {
            val res = repository.acceptSwapAtomically(offer)
            res.fold(
                onSuccess = { _snackbarMessage.value = "Swap completed! New digital asset unlocked in your Vault." },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Swap completion failed." }
            )
        }
    }

    fun declineSwap(offerId: String) {
        viewModelScope.launch {
            val res = repository.updateSwapOfferStatus(offerId, SwapOfferStatus.DECLINED)
            res.fold(
                onSuccess = { _snackbarMessage.value = "Swap offer declined." },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Could not decline offer." }
            )
        }
    }

    fun cancelSwap(offerId: String) {
        viewModelScope.launch {
            val res = repository.updateSwapOfferStatus(offerId, SwapOfferStatus.CANCELLED)
            res.fold(
                onSuccess = { _snackbarMessage.value = "Swap offer cancelled." },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Could not cancel offer." }
            )
        }
    }

    fun counterSwap(offerId: String, newCashDiffDollarsText: String, message: String) {
        val cashCents = parseSignedDollarsToCents(newCashDiffDollarsText)
        viewModelScope.launch {
            val res = repository.updateSwapOfferStatus(offerId, SwapOfferStatus.COUNTERED, cashCents, message)
            res.fold(
                onSuccess = { _snackbarMessage.value = "Counter-offer sent!" },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Could not send counter-offer." }
            )
        }
    }

    fun deleteListing(listingId: String) {
        viewModelScope.launch {
            val res = repository.deleteListing(listingId)
            res.fold(
                onSuccess = { _snackbarMessage.value = "Listing removed from Digi Marketplace." },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Could not delete listing." }
            )
        }
    }

    fun updateStorefront(displayName: String, storeName: String, bio: String) {
        viewModelScope.launch {
            val res = repository.updateStorefrontProfile(displayName, storeName, bio)
            res.fold(
                onSuccess = { _snackbarMessage.value = "Storefront profile updated!" },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Failed to update storefront." }
            )
        }
    }

    fun launchStripeCheckout(context: Context, plan: ProPlan) {
        viewModelScope.launch {
            _stripeLoading.value = true
            val res = MonetizationManager.startStripeProCheckout(context, currentUserId, plan)
            _stripeLoading.value = false
            res.fold(
                onSuccess = {
                    _snackbarMessage.value = "Stripe Checkout opened for ${plan.title}. Complete payment to unlock Digi Pro."
                },
                onFailure = { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Stripe checkout unavailable."
                }
            )
        }
    }

    fun handleStripeDeepLinkReturn(isSuccess: Boolean, customerId: String? = null) {
        viewModelScope.launch {
            if (isSuccess) {
                val res = repository.updateMembershipStatus(MembershipTier.PRO, "ACTIVE", customerId)
                res.fold(
                    onSuccess = {
                        _snackbarMessage.value = "Welcome to Digi Pro! Google Ads removed and 0% seller fees unlocked."
                    },
                    onFailure = { err ->
                        _snackbarMessage.value = err.localizedMessage ?: "Payment succeeded, but syncing Pro status failed."
                    }
                )
            } else {
                _snackbarMessage.value = "Stripe checkout cancelled. No charges were made."
            }
        }
    }

    fun exportDocumentToPdf(context: Context, title: String, body: String): File? {
        return try {
            val author = (profileState.value as? UiState.Success)?.data?.displayName ?: "Digi Marketplace Creator"
            val pdf = WatermarkEngine.generatePdfDocument(context, title, author, body)
            _snackbarMessage.value = "PDF exported: ${pdf.name}"
            pdf
        } catch (e: Exception) {
            _snackbarMessage.value = "PDF export failed: ${e.localizedMessage}"
            null
        }
    }

    suspend fun synthesizeTrackForPreview(context: Context, title: String): File {
        return MediaPreviewEngine.synthesizeAiMusicWav(
            context = context,
            title = title,
            bpm = 118,
            melodyFrequencies = listOf(261.63, 329.63, 392.0, 440.0, 523.25, 440.0, 392.0, 329.63),
            durationSec = 30
        )
    }

    private fun parseDollarsToCents(input: String): Long {
        val cleaned = input.replace(Regex("[^0-9.]"), "")
        val dollars = cleaned.toDoubleOrNull() ?: 0.0
        return (dollars * 100.0).toLong().coerceIn(0L, 100_000_000L)
    }

    private fun parseSignedDollarsToCents(input: String): Long {
        val isNeg = input.trim().startsWith("-")
        val cleaned = input.replace(Regex("[^0-9.]"), "")
        val dollars = cleaned.toDoubleOrNull() ?: 0.0
        val cents = (dollars * 100.0).toLong().coerceIn(0L, 100_000_000L)
        return if (isNeg) -cents else cents
    }

    private fun sanitizeFileName(name: String): String =
        name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(28).ifBlank { "digi_asset" }

    companion object {
        fun provideFactory(currentUserId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]) {
                    "APPLICATION_KEY missing"
                }
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                MarketplaceViewModel(
                    repository = MarketplaceRepository(db),
                    aiEngine = DigiAiEngine(),
                    currentUserId = currentUserId
                )
            }
        }
    }
}

package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Locale

enum class AssetCategory(
    val displayName: String,
    val shortLabel: String,
    val defaultMimeType: String,
    val requiresWatermark: Boolean,
    val supportsThirtySecPreview: Boolean
) {
    MUSIC("Music & Audio", "Music", "audio/wav", false, true),
    DOCUMENT("Documents & PDFs", "Docs", "application/pdf", false, false),
    IMAGE("Digital Art & Images", "Images", "image/jpeg", true, false),
    VIDEO("Videos & Clips", "Videos", "video/mp4", true, true),
    GAME_2D("2D Games", "2D Game", "text/html", false, false),
    GAME_3D("3D Games", "3D Game", "text/html", false, false),
    AI_PROMPT("AI Prompts", "Prompts", "text/plain", false, false);

    companion object {
        fun fromRaw(raw: String): AssetCategory =
            entries.firstOrNull { it.name == raw } ?: AI_PROMPT
    }
}

enum class TradeMode(val displayName: String) {
    BUY_NOW("Buy It Now"),
    AUCTION("Live Auction"),
    SWAP("Swap Only"),
    HYBRID("Buy It Now / Bid / Swap");

    companion object {
        fun fromRaw(raw: String): TradeMode =
            entries.firstOrNull { it.name == raw } ?: HYBRID
    }
}

enum class ListingVisibility {
    PUBLIC,
    DRAFT,
    SOLD,
    SWAPPED;

    companion object {
        fun fromRaw(raw: String): ListingVisibility =
            entries.firstOrNull { it.name == raw } ?: PUBLIC
    }
}

enum class SwapValueComparison(val label: String) {
    EQUAL("Equal Value"),
    GREATER("Higher Value Offered"),
    LESSER("Lower Value Offered");

    companion object {
        fun fromRaw(raw: String): SwapValueComparison =
            entries.firstOrNull { it.name == raw } ?: EQUAL
    }
}

enum class SwapOfferStatus(val displayName: String) {
    PENDING("Pending"),
    COUNTERED("Countered"),
    ACCEPTED("Accepted"),
    DECLINED("Declined"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String): SwapOfferStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class MembershipTier {
    FREE,
    PRO;

    companion object {
        fun fromRaw(raw: String): MembershipTier =
            entries.firstOrNull { it.name == raw } ?: FREE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val storeName: String = "",
    val bio: String = "",
    val membershipTier: String = MembershipTier.FREE.name,
    val stripeCustomerId: String? = null,
    val stripeSubscriptionStatus: String = "NONE",
    val totalSalesCount: Long = 0L,
    val totalSwapsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val tierEnum: MembershipTier get() = MembershipTier.fromRaw(membershipTier)
    val proActive: Boolean get() = tierEnum == MembershipTier.PRO && stripeSubscriptionStatus == "ACTIVE"
}

@Keep
@IgnoreExtraProperties
data class DigitalListing(
    @DocumentId val id: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val sellerStoreName: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = AssetCategory.AI_PROMPT.name,
    val tradeMode: String = TradeMode.HYBRID.name,
    val visibility: String = ListingVisibility.PUBLIC.name,
    val priceCents: Long = 0L,
    val minBidCents: Long = 0L,
    val currentBidCents: Long = 0L,
    val highestBidderId: String? = null,
    val highestBidderName: String? = null,
    val bidCount: Long = 0L,
    val auctionEndsAtMillis: Long = 0L,
    val swapPreferences: String = "",
    val aiGenerated: Boolean = false,
    val aiPromptUsed: String = "",
    val watermarked: Boolean = false,
    val previewDurationSec: Long = 0L,
    val previewSummary: String = "",
    val fullContent: String = "",
    val mediaFileName: String = "",
    val mediaMimeType: String = "",
    val coverArtBase64: String? = null,
    val buyerId: String? = null,
    val swapOfferId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: AssetCategory get() = AssetCategory.fromRaw(category)
    val tradeModeEnum: TradeMode get() = TradeMode.fromRaw(tradeMode)
    val visibilityEnum: ListingVisibility get() = ListingVisibility.fromRaw(visibility)
}

@Keep
@IgnoreExtraProperties
data class AuctionBid(
    @DocumentId val id: String = "",
    val listingId: String = "",
    val listingSellerId: String = "",
    val bidderId: String = "",
    val bidderName: String = "",
    val amountCents: Long = 0L,
    val publicBid: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SwapOffer(
    @DocumentId val id: String = "",
    val proposerId: String = "",
    val proposerName: String = "",
    val recipientId: String = "",
    val recipientName: String = "",
    val participantUids: List<String> = emptyList(),
    val targetListingId: String = "",
    val targetListingTitle: String = "",
    val targetValueCents: Long = 0L,
    val offeredListingId: String = "",
    val offeredListingTitle: String = "",
    val offeredValueCents: Long = 0L,
    val valueComparison: String = SwapValueComparison.EQUAL.name,
    val cashDifferenceCents: Long = 0L,
    val message: String = "",
    val status: String = SwapOfferStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val comparisonEnum: SwapValueComparison get() = SwapValueComparison.fromRaw(valueComparison)
    val statusEnum: SwapOfferStatus get() = SwapOfferStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class VaultItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val listingId: String = "",
    val title: String = "",
    val category: String = AssetCategory.AI_PROMPT.name,
    val acquiredVia: String = "PURCHASE",
    val pricePaidCents: Long = 0L,
    val fullContent: String = "",
    val mediaFileName: String = "",
    val mediaMimeType: String = "",
    val coverArtBase64: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: AssetCategory get() = AssetCategory.fromRaw(category)
}

fun formatCents(cents: Long): String {
    val absCents = kotlin.math.abs(cents)
    val dollars = absCents / 100
    val rem = absCents % 100
    val sign = if (cents < 0) "-" else ""
    return String.format(Locale.US, "%s$%d.%02d", sign, dollars, rem)
}

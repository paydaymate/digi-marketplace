package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.domain.SwapLogicEngine
import com.example.model.AuctionBid
import com.example.model.DigitalListing
import com.example.model.ListingVisibility
import com.example.model.MembershipTier
import com.example.model.SwapOffer
import com.example.model.SwapOfferStatus
import com.example.model.UserProfile
import com.example.model.VaultItem
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MarketplaceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Digi Marketplace.")

    private fun currentUserDisplayName(): String =
        auth.currentUser?.displayName?.trim()?.take(50).takeIf { !it.isNullOrBlank() }
            ?: auth.currentUser?.email?.substringBefore('@')?.take(40)
            ?: "Digi Creator"

    // --- USER PROFILE & MEMBERSHIP ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error -> logFlowError(error, OperationType.GET, path, userId); throw error }
        )
    }

    suspend fun ensureUserProfile(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val name = currentUserDisplayName()
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to name,
                    "storeName" to "${name.take(36)}'s Digi Store",
                    "bio" to "Creator on Digi Marketplace selling & swapping original AI and digital assets.",
                    "membershipTier" to MembershipTier.FREE.name,
                    "stripeSubscriptionStatus" to "NONE",
                    "totalSalesCount" to 0L,
                    "totalSwapsCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStorefrontProfile(displayName: String, storeName: String, bio: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val cleanDisplay = displayName.trim().take(60)
            val cleanStore = storeName.trim().take(60)
            val cleanBio = bio.trim().take(300)
            require(cleanDisplay.isNotEmpty()) { "Display name cannot be blank." }
            require(cleanStore.length >= 2) { "Store name must be at least 2 characters." }

            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to cleanDisplay,
                    "storeName" to cleanStore,
                    "bio" to cleanBio,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMembershipStatus(
        tier: MembershipTier,
        subscriptionStatus: String,
        stripeCustomerId: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val payload = mutableMapOf<String, Any>(
                "membershipTier" to tier.name,
                "stripeSubscriptionStatus" to subscriptionStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!stripeCustomerId.isNullOrBlank()) {
                payload["stripeCustomerId"] = stripeCustomerId.take(128)
            }
            db.collection("users").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- LISTINGS ---

    fun observePublicListings(userId: String): Flow<List<DigitalListing>> = flow {
        val path = "listings"
        emitAll(
            db.collection("listings")
                .whereEqualTo("visibility", ListingVisibility.PUBLIC.name)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DigitalListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeMyListings(userId: String): Flow<List<DigitalListing>> = flow {
        val path = "listings"
        emitAll(
            db.collection("listings")
                .whereEqualTo("sellerId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DigitalListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeListingBids(listingId: String, userId: String): Flow<List<AuctionBid>> = flow {
        val path = "listings/$listingId/bids"
        emitAll(
            db.collection("listings").document(listingId).collection("bids")
                .whereEqualTo("publicBid", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AuctionBid::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.amountCents }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    suspend fun createListing(
        profile: UserProfile?,
        title: String,
        description: String,
        category: String,
        tradeMode: String,
        priceCents: Long,
        minBidCents: Long,
        auctionDurationHours: Int,
        swapPreferences: String,
        aiGenerated: Boolean,
        aiPromptUsed: String,
        watermarked: Boolean,
        previewDurationSec: Long,
        previewSummary: String,
        fullContent: String,
        mediaFileName: String,
        mediaMimeType: String,
        coverArtBase64: String?
    ): Result<String> {
        val path = "listings"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(100)
            val cleanDesc = description.trim().take(1000)
            require(cleanTitle.length >= 3) { "Title must be at least 3 characters." }
            require(cleanDesc.length >= 5) { "Description must be at least 5 characters." }

            val sellerName = (profile?.displayName?.takeIf { it.isNotBlank() } ?: currentUserDisplayName()).take(60)
            val storeName = (profile?.storeName?.takeIf { it.isNotBlank() } ?: "$sellerName's Store").take(60)
            val listingRef = db.collection("listings").document()
            val vaultRef = db.collection("users").document(uid).collection("vault").document()

            val auctionEndMillis = System.currentTimeMillis() + auctionDurationHours.coerceIn(1, 336) * 3_600_000L

            val listingPayload = mutableMapOf<String, Any?>(
                "sellerId" to uid,
                "sellerName" to sellerName,
                "sellerStoreName" to storeName,
                "title" to cleanTitle,
                "description" to cleanDesc,
                "category" to category,
                "tradeMode" to tradeMode,
                "visibility" to ListingVisibility.PUBLIC.name,
                "priceCents" to priceCents.coerceIn(0L, 100_000_000L),
                "minBidCents" to minBidCents.coerceIn(0L, 100_000_000L),
                "currentBidCents" to 0L,
                "bidCount" to 0L,
                "auctionEndsAtMillis" to auctionEndMillis,
                "swapPreferences" to swapPreferences.trim().take(300),
                "aiGenerated" to aiGenerated,
                "aiPromptUsed" to aiPromptUsed.trim().take(1000),
                "watermarked" to watermarked,
                "previewDurationSec" to previewDurationSec.coerceIn(0L, 30L),
                "previewSummary" to previewSummary.trim().take(4000),
                "fullContent" to fullContent.take(50000),
                "mediaFileName" to mediaFileName.trim().take(200),
                "mediaMimeType" to mediaMimeType.trim().take(100),
                "coverArtBase64" to coverArtBase64?.take(250000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val vaultPayload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "listingId" to listingRef.id,
                "title" to cleanTitle,
                "category" to category,
                "acquiredVia" to "CREATED",
                "pricePaidCents" to 0L,
                "fullContent" to fullContent.take(50000),
                "mediaFileName" to mediaFileName.trim().take(200),
                "mediaMimeType" to mediaMimeType.trim().take(100),
                "coverArtBase64" to coverArtBase64?.take(250000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val batch = db.batch()
            batch.set(listingRef, listingPayload)
            batch.set(vaultRef, vaultPayload)
            batch.commit().await()
            Result.success(listingRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteListing(listingId: String): Result<Unit> {
        val path = "listings/$listingId"
        return try {
            requireUserId()
            require(listingId.isNotBlank()) { "Listing ID is required." }
            db.collection("listings").document(listingId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- AUCTION BIDDING ---

    suspend fun placeBid(
        listing: DigitalListing,
        bidAmountCents: Long,
        bidderDisplayName: String
    ): Result<Unit> {
        val path = "listings/${listing.id}"
        return try {
            val uid = requireUserId()
            require(listing.id.isNotBlank()) { "Listing ID missing." }
            require(listing.sellerId != uid) { "You cannot bid on your own listing." }
            val minAllowed = maxOf(listing.minBidCents, listing.currentBidCents + 100L)
            require(bidAmountCents >= minAllowed) { "Bid must be at least ${com.example.model.formatCents(minAllowed)}." }

            val listingRef = db.collection("listings").document(listing.id)
            val bidRef = listingRef.collection("bids").document()

            val batch = db.batch()
            batch.update(
                listingRef,
                mapOf(
                    "currentBidCents" to bidAmountCents,
                    "highestBidderId" to uid,
                    "highestBidderName" to bidderDisplayName.trim().take(60).ifBlank { currentUserDisplayName() },
                    "bidCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bidRef,
                mapOf(
                    "listingId" to listing.id,
                    "listingSellerId" to listing.sellerId,
                    "bidderId" to uid,
                    "bidderName" to bidderDisplayName.trim().take(60).ifBlank { currentUserDisplayName() },
                    "amountCents" to bidAmountCents,
                    "publicBid" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- BUY NOW PURCHASE ---

    suspend fun buyListingNow(listing: DigitalListing): Result<Unit> {
        val path = "listings/${listing.id}"
        return try {
            val uid = requireUserId()
            require(listing.id.isNotBlank()) { "Listing ID missing." }
            require(listing.sellerId != uid) { "You already own this listing." }

            val listingRef = db.collection("listings").document(listing.id)
            val vaultRef = db.collection("users").document(uid).collection("vault").document()

            val vaultPayload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "listingId" to listing.id,
                "title" to listing.title.take(100),
                "category" to listing.category,
                "acquiredVia" to "PURCHASE",
                "pricePaidCents" to listing.priceCents,
                "fullContent" to listing.fullContent.take(50000),
                "mediaFileName" to listing.mediaFileName.take(200),
                "mediaMimeType" to listing.mediaMimeType.take(100),
                "coverArtBase64" to listing.coverArtBase64?.take(250000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val batch = db.batch()
            batch.update(
                listingRef,
                mapOf(
                    "buyerId" to uid,
                    "visibility" to ListingVisibility.SOLD.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(vaultRef, vaultPayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- P2P SWAP OFFERS ---

    fun observeSwapOffers(userId: String): Flow<List<SwapOffer>> = flow {
        val path = "swap_offers"
        emitAll(
            db.collection("swap_offers")
                .whereArrayContains("participantUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SwapOffer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    suspend fun proposeSwap(
        proposerName: String,
        targetListing: DigitalListing,
        offeredListing: DigitalListing,
        cashDifferenceCents: Long,
        message: String
    ): Result<String> {
        val path = "swap_offers"
        return try {
            val uid = requireUserId()
            require(targetListing.sellerId != uid) { "Cannot propose a swap on your own listing." }
            require(offeredListing.sellerId == uid) { "You must own the offered listing." }

            val eval = SwapLogicEngine.evaluateSwap(offeredListing, targetListing)
            val offerRef = db.collection("swap_offers").document()
            val payload = mapOf(
                "proposerId" to uid,
                "proposerName" to proposerName.trim().take(60).ifBlank { currentUserDisplayName() },
                "recipientId" to targetListing.sellerId,
                "recipientName" to targetListing.sellerName.take(60),
                "participantUids" to listOf(uid, targetListing.sellerId),
                "targetListingId" to targetListing.id,
                "targetListingTitle" to targetListing.title.take(100),
                "targetValueCents" to targetListing.priceCents,
                "offeredListingId" to offeredListing.id,
                "offeredListingTitle" to offeredListing.title.take(100),
                "offeredValueCents" to offeredListing.priceCents,
                "valueComparison" to eval.comparison.name,
                "cashDifferenceCents" to cashDifferenceCents.coerceIn(-100_000_000L, 100_000_000L),
                "message" to message.trim().take(400),
                "status" to SwapOfferStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            offerRef.set(payload).await()
            Result.success(offerRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptSwapAtomically(offer: SwapOffer): Result<Unit> {
        val path = "swap_offers/${offer.id}"
        return try {
            val uid = requireUserId()
            require(uid in offer.participantUids) { "Only swap participants can accept." }

            val offerRef = db.collection("swap_offers").document(offer.id)
            val targetRef = db.collection("listings").document(offer.targetListingId)
            val offeredRef = db.collection("listings").document(offer.offeredListingId)

            // Fetch the peer's listing so we can unlock it in our private vault
            val receivedListingId = if (uid == offer.recipientId) offer.offeredListingId else offer.targetListingId
            val receivedSnap = db.collection("listings").document(receivedListingId).get().await()
            val receivedListing = receivedSnap.toObject(DigitalListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            val batch = db.batch()
            batch.update(
                offerRef,
                mapOf(
                    "status" to SwapOfferStatus.ACCEPTED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                targetRef,
                mapOf(
                    "buyerId" to offer.proposerId,
                    "visibility" to ListingVisibility.SWAPPED.name,
                    "swapOfferId" to offer.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                offeredRef,
                mapOf(
                    "buyerId" to offer.recipientId,
                    "visibility" to ListingVisibility.SWAPPED.name,
                    "swapOfferId" to offer.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (receivedListing != null) {
                val vaultRef = db.collection("users").document(uid).collection("vault").document()
                val vaultPayload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "listingId" to receivedListing.id,
                    "title" to receivedListing.title.take(100),
                    "category" to receivedListing.category,
                    "acquiredVia" to "SWAP",
                    "pricePaidCents" to kotlin.math.abs(offer.cashDifferenceCents),
                    "fullContent" to receivedListing.fullContent.take(50000),
                    "mediaFileName" to receivedListing.mediaFileName.take(200),
                    "mediaMimeType" to receivedListing.mediaMimeType.take(100),
                    "coverArtBase64" to receivedListing.coverArtBase64?.take(250000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(vaultRef, vaultPayload)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSwapOfferStatus(
        offerId: String,
        newStatus: SwapOfferStatus,
        cashDifferenceCents: Long? = null,
        message: String? = null
    ): Result<Unit> {
        val path = "swap_offers/$offerId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cashDifferenceCents != null) {
                updates["cashDifferenceCents"] = cashDifferenceCents.coerceIn(-100_000_000L, 100_000_000L)
            }
            if (message != null) {
                updates["message"] = message.trim().take(400)
            }
            db.collection("swap_offers").document(offerId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- USER VAULT ---

    fun observeVaultItems(userId: String): Flow<List<VaultItem>> = flow {
        val path = "users/$userId/vault"
        emitAll(
            db.collection("users").document(userId).collection("vault")
                .snapshots()
                .map { snap ->
                    snap.toObjects(VaultItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    private fun logFlowError(error: Throwable, op: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }
}

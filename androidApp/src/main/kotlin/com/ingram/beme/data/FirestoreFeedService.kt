package com.ingram.beme.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import com.ingram.beme.domain.model.AttachmentType
import com.ingram.beme.domain.model.ChatMessage
import com.ingram.beme.domain.model.ChatThread
import com.ingram.beme.domain.model.FacialZone
import com.ingram.beme.domain.model.LookComment
import com.ingram.beme.domain.model.LookPost
import com.ingram.beme.domain.model.ProductTag
import com.ingram.beme.domain.model.UserProfile
import com.ingram.beme.domain.util.TimeFormatter
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

data class UsernameUpdateResult(
    val success: Boolean,
    val errorMessage: String? = null,
    val newUsername: String = "",
    val newDisplayName: String = ""
)

class FirestoreFeedService(private val context: Context) {

    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }
    private val storage: FirebaseStorage by lazy {
        FirebaseStorage.getInstance("gs://beme-782f8.appspot.com")
    }

    /**
     * Upload photo bytes to Firebase Storage (gs://beme-782f8.appspot.com/looks/{id}.jpg)
     * and publish the post into the universal Firestore 'looks' collection.
     * All users on the app receive this post in real time with its public HTTPS photo URL.
     */
    suspend fun publishLookToCloud(post: LookPost, localImageUriString: String?): LookPost {
        var cloudImageUrl = post.imageUrl

        // 1. Upload local photo to Firebase Storage; if Storage bucket is unavailable (e.g. HTTP 412),
        // fall back to a compressed JPEG data URI inside Firestore so ALL users still see the real photo immediately.
        if (!localImageUriString.isNullOrBlank() && !localImageUriString.startsWith("http") && !localImageUriString.startsWith("data:")) {
            val imageBytes = readBytesFromLocalUri(localImageUriString)
            if (imageBytes != null && imageBytes.isNotEmpty()) {
                var uploadedToStorage = false
                try {
                    val storageRef = storage.reference.child("looks/${post.id}.jpg")
                    val metadata = StorageMetadata.Builder()
                        .setContentType("image/jpeg")
                        .build()
                    storageRef.putBytes(imageBytes, metadata).await()
                    val downloadUri = storageRef.downloadUrl.await()
                    cloudImageUrl = downloadUri.toString()
                    uploadedToStorage = true
                    Log.d("FirestoreFeedService", "Uploaded look photo (${imageBytes.size} bytes) to Firebase Storage: $cloudImageUrl")
                } catch (t: Throwable) {
                    Log.w("FirestoreFeedService", "Firebase Storage upload failed (${t.localizedMessage}); encoding compressed cloud photo for Firestore universal sync")
                }

                if (!uploadedToStorage) {
                    val dataUri = compressToFirestoreDataUri(imageBytes)
                    if (dataUri != null) {
                        cloudImageUrl = dataUri
                        Log.d("FirestoreFeedService", "Encoded compressed cloud photo (${dataUri.length} chars) for universal Firestore sync")
                    }
                }
            } else {
                Log.w("FirestoreFeedService", "Could not read bytes from local URI: $localImageUriString")
            }
        }

        val cloudPost = post.copy(imageUrl = cloudImageUrl)

        // 2. Write document to Firestore universal 'looks' collection with algorithm-ready metadata
        try {
            val ownerUid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
            val doc = hashMapOf<String, Any>(
                "id" to cloudPost.id,
                "ownerUid" to ownerUid,
                "visibility" to "universal",
                "artistId" to cloudPost.artistId,
                "artistHandle" to cloudPost.artistHandle,
                "artistName" to cloudPost.artistName,
                "artistAvatarUrl" to cloudPost.artistAvatarUrl,
                "isVerifiedMUA" to cloudPost.isVerifiedMUA,
                "location" to (cloudPost.location ?: ""),
                "title" to cloudPost.title,
                "caption" to cloudPost.caption,
                "imageUrl" to cloudPost.imageUrl,
                "imageAspectRatio" to cloudPost.imageAspectRatio.toDouble(),
                "timestampMs" to cloudPost.timestampMs,
                "createdAt" to FieldValue.serverTimestamp(),
                "likesCount" to cloudPost.likesCount,
                "commentsCount" to cloudPost.commentsCount,
                "bookmarksCount" to cloudPost.bookmarksCount,
                "tagsCount" to cloudPost.tags.size,
                "tags" to serializeTags(cloudPost.tags)
            )

            firestore.collection("looks").document(cloudPost.id).set(doc).await()
            Log.d("FirestoreFeedService", "Saved look to universal Firestore 'looks' collection: ${cloudPost.id}")
        } catch (t: Throwable) {
            Log.e("FirestoreFeedService", "Failed to write look to Firestore", t)
            throw t
        }

        return cloudPost
    }

    private fun readBytesFromLocalUri(uriString: String): ByteArray? {
        return try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file" || uriString.startsWith("file:") || uriString.startsWith("/")) {
                val rawPath = uri.path ?: uriString.removePrefix("file:").let {
                    if (it.startsWith("//")) it.removePrefix("//") else it
                }
                val file = File(rawPath)
                if (file.exists()) file.readBytes() else null
            } else {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }
        } catch (t: Throwable) {
            Log.e("FirestoreFeedService", "Error reading bytes for URI $uriString", t)
            null
        }
    }

    /**
     * Compress image bytes to a crisp JPEG data URI safely under Firestore's 1 MB document limit (~120-350 KB)
     * so every user across all devices can render the real uploaded photo even if Firebase Storage bucket needs re-linking.
     */
    private fun compressToFirestoreDataUri(rawBytes: ByteArray): String? {
        return try {
            val orig = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return null
            val maxDim = 960
            val scaled = if (orig.width > maxDim || orig.height > maxDim) {
                val ratio = maxDim.toFloat() / maxOf(orig.width, orig.height).toFloat()
                val newW = (orig.width * ratio).toInt().coerceAtLeast(1)
                val newH = (orig.height * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(orig, newW, newH, true).also {
                    if (it !== orig) orig.recycle()
                }
            } else {
                orig
            }

            var quality = 78
            var jpegBytes: ByteArray
            do {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                jpegBytes = out.toByteArray()
                quality -= 12
            } while (jpegBytes.size > 420_000 && quality >= 30)

            scaled.recycle()
            val b64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
            "data:image/jpeg;base64,$b64"
        } catch (t: Throwable) {
            Log.e("FirestoreFeedService", "Error compressing photo to data URI", t)
            null
        }
    }

    private fun serializeTags(tags: List<ProductTag>): List<Map<String, Any>> {
        return tags.map { tag ->
            mapOf(
                "id" to tag.id,
                "zone" to tag.zone.name,
                "xPercent" to tag.xPercent.toDouble(),
                "yPercent" to tag.yPercent.toDouble(),
                "brand" to tag.brand,
                "productName" to tag.productName,
                "shadeName" to tag.shadeName,
                "shadeHex" to tag.shadeHex,
                "retailPrice" to tag.retailPrice,
                "affiliateUrl" to tag.affiliateUrl,
                "muaApproved" to tag.muaApproved,
                "techniqueNote" to (tag.techniqueNote ?: "")
            )
        }
    }

    /**
     * Self-healing backfill: if any cloud look still has a local file:// imageUrl from an older build
     * AND that file exists on THIS device, upload/encode it to the cloud and patch the Firestore doc
     * so all other users immediately see the real photo without requiring a repost.
     */
    suspend fun backfillLocalPhotosToCloud(posts: List<LookPost>) {
        for (post in posts) {
            val url = post.imageUrl
            if (url.startsWith("file:") || url.startsWith("/")) {
                val bytes = readBytesFromLocalUri(url) ?: continue
                if (bytes.isEmpty()) continue
                var newCloudUrl: String? = null
                try {
                    val storageRef = storage.reference.child("looks/${post.id}.jpg")
                    val metadata = StorageMetadata.Builder().setContentType("image/jpeg").build()
                    storageRef.putBytes(bytes, metadata).await()
                    newCloudUrl = storageRef.downloadUrl.await().toString()
                } catch (_: Throwable) {
                    newCloudUrl = compressToFirestoreDataUri(bytes)
                }
                if (!newCloudUrl.isNullOrBlank()) {
                    try {
                        firestore.collection("looks").document(post.id)
                            .update("imageUrl", newCloudUrl)
                            .await()
                        Log.d("FirestoreFeedService", "Backfilled cloud photo for ${post.id}")
                    } catch (t: Throwable) {
                        Log.w("FirestoreFeedService", "Failed to backfill photo for ${post.id}", t)
                    }
                }
            }
        }
    }

    /**
     * Update an existing look's title, caption, location, and tags in Firestore.
     */
    suspend fun updateLookInCloud(
        postId: String,
        newTitle: String,
        newCaption: String,
        newLocation: String?,
        newTags: List<ProductTag>?
    ) {
        try {
            val updates = mutableMapOf<String, Any>(
                "title" to newTitle,
                "caption" to newCaption
            )
            if (newLocation != null) {
                updates["location"] = newLocation
            }
            if (newTags != null) {
                updates["tags"] = serializeTags(newTags)
                updates["tagsCount"] = newTags.size
            }
            firestore.collection("looks").document(postId).update(updates).await()
            Log.d("FirestoreFeedService", "Updated look in Firestore: $postId")
        } catch (t: Throwable) {
            Log.w("FirestoreFeedService", "Could not update look $postId in Firestore (may be local-only)", t)
        }
    }

    /**
     * Delete a look from Firestore 'looks' collection.
     */
    suspend fun deleteLookFromCloud(postId: String) {
        try {
            firestore.collection("looks").document(postId).delete().await()
            Log.d("FirestoreFeedService", "Deleted look from Firestore: $postId")
        } catch (t: Throwable) {
            Log.w("FirestoreFeedService", "Could not delete look $postId from Firestore", t)
        }
    }

    /**
     * Sync per-user persistent like to Firestore ('likes/{uid}__{postId}') and atomically adjust likesCount.
     * Prevents duplicate likes across app restarts.
     */
    suspend fun toggleLikeInCloud(postId: String, liked: Boolean, uid: String = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()) {
        try {
            if (uid.isNotBlank()) {
                val likeDocId = "${uid}__${postId}"
                val likeRef = firestore.collection("likes").document(likeDocId)
                val existing = likeRef.get().await().exists()
                if (liked && existing) return
                if (!liked && !existing) return
                if (liked) {
                    likeRef.set(
                        hashMapOf(
                            "uid" to uid,
                            "lookId" to postId,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    likeRef.delete().await()
                }
            }
            val delta = if (liked) 1L else -1L
            firestore.collection("looks").document(postId)
                .update("likesCount", FieldValue.increment(delta))
                .await()
        } catch (t: Throwable) {
            Log.w("FirestoreFeedService", "Could not update like count for $postId", t)
        }
    }

    /**
     * Observe the current user's liked look IDs in real time so heart states persist across restarts.
     */
    fun observeUserLikedLookIds(uid: String): Flow<Set<String>> = callbackFlow {
        if (uid.isBlank()) {
            trySend(emptySet())
            awaitClose {}
            return@callbackFlow
        }
        val reg = firestore.collection("likes")
            .whereEqualTo("uid", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                if (snapshot != null) {
                    trySend(snapshot.documents.mapNotNull { it.getString("lookId") }.toSet())
                }
            }
        awaitClose { reg.remove() }
    }

    /**
     * Observe the current user's liked comment IDs in real time.
     */
    fun observeUserLikedCommentIds(uid: String): Flow<Set<String>> = callbackFlow {
        if (uid.isBlank()) {
            trySend(emptySet())
            awaitClose {}
            return@callbackFlow
        }
        val reg = firestore.collection("commentLikes")
            .whereEqualTo("uid", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                if (snapshot != null) {
                    trySend(snapshot.documents.mapNotNull { it.getString("commentId") }.toSet())
                }
            }
        awaitClose { reg.remove() }
    }

    /**
     * Observe comments on a universal look in real time.
     */
    fun observeCommentsForLook(lookId: String): Flow<List<LookComment>> = callbackFlow {
        val registration = firestore.collection("looks")
            .document(lookId)
            .collection("comments")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w("FirestoreFeedService", "Error listening to comments for $lookId", error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val comments = snapshot.documents.mapNotNull { parseDocToComment(lookId, it) }
                        .sortedByDescending { it.likesCount }
                    trySend(comments)
                }
            }

        awaitClose { registration.remove() }
    }

    /**
     * Add a comment to a universal look in Firestore and increment its commentsCount.
     */
    suspend fun addCommentToCloud(
        lookId: String,
        content: String,
        authorName: String,
        authorHandle: String,
        isMUA: Boolean,
        commentId: String = "c_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
    ) {
        try {
            val doc = hashMapOf<String, Any>(
                "id" to commentId,
                "lookId" to lookId,
                "authorName" to authorName,
                "authorHandle" to authorHandle,
                "isVerifiedMUA" to isMUA,
                "content" to content,
                "timestamp" to "Just now",
                "timestampMs" to System.currentTimeMillis(),
                "likesCount" to 0
            )
            firestore.collection("looks")
                .document(lookId)
                .collection("comments")
                .document(commentId)
                .set(doc)
                .await()

            firestore.collection("looks")
                .document(lookId)
                .update("commentsCount", FieldValue.increment(1L))
                .await()
        } catch (t: Throwable) {
            Log.w("FirestoreFeedService", "Could not add comment in Firestore for $lookId", t)
        }
    }

    /**
     * Toggle comment like count in Firestore with per-user persistence.
     */
    suspend fun toggleCommentLikeInCloud(
        lookId: String,
        commentId: String,
        liked: Boolean,
        uid: String = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
    ) {
        try {
            if (uid.isNotBlank()) {
                val docId = "${uid}__${commentId}"
                val ref = firestore.collection("commentLikes").document(docId)
                val exists = ref.get().await().exists()
                if (liked && exists) return
                if (!liked && !exists) return
                if (liked) {
                    ref.set(
                        hashMapOf(
                            "uid" to uid,
                            "lookId" to lookId,
                            "commentId" to commentId,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    ref.delete().await()
                }
            }
            val delta = if (liked) 1L else -1L
            firestore.collection("looks")
                .document(lookId)
                .collection("comments")
                .document(commentId)
                .update("likesCount", FieldValue.increment(delta))
                .await()
        } catch (t: Throwable) {
            Log.w("FirestoreFeedService", "Could not toggle comment like in Firestore", t)
        }
    }

    /**
     * Register the current user's username in the cloud 'usernames' registry if not already claimed.
     */
    suspend fun ensureUsernameRegistered(userId: String, username: String, displayName: String) {
        val clean = username.trim().removePrefix("@")
        val lower = clean.lowercase()
        if (lower.isBlank()) return
        try {
            val docRef = firestore.collection("usernames").document(lower)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    hashMapOf(
                        "username" to clean,
                        "lowercaseUsername" to lower,
                        "displayName" to displayName.trim().ifBlank { clean },
                        "ownerId" to userId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (t: Throwable) {
            Log.w("FirestoreFeedService", "Could not register username $clean", t)
        }
    }

    /**
     * Check whether a candidate username is valid and available in Firestore
     * (verifies both 'usernames' registry and active 'looks' authors).
     */
    suspend fun checkUsernameAvailable(
        candidateUsername: String,
        currentUserId: String,
        currentUsername: String,
        knownLooks: List<LookPost> = emptyList()
    ): Pair<Boolean, String?> {
        val clean = candidateUsername.trim().removePrefix("@")
        if (clean.length < 3) return false to "Username must be at least 3 characters"
        if (clean.length > 24) return false to "Username must be 24 characters or fewer"
        if (!clean.matches(Regex("^[A-Za-z0-9._]+$"))) {
            return false to "Use only letters, numbers, periods, or underscores"
        }

        val lower = clean.lowercase()
        val currentLower = currentUsername.trim().removePrefix("@").lowercase()
        if (lower == currentLower) {
            return true to null
        }

        // 1. Check in-memory active cloud looks
        val usedInKnownLooks = knownLooks.any { post ->
            val authorLower = post.artistHandle.trim().removePrefix("@").lowercase()
            authorLower == lower && authorLower != currentLower
        }
        if (usedInKnownLooks) {
            return false to "Username \"$clean\" is already taken"
        }

        // 2. Check authoritative Firestore 'usernames' collection
        try {
            val doc = try {
                firestore.collection("usernames").document(lower).get(Source.SERVER).await()
            } catch (_: Throwable) {
                firestore.collection("usernames").document(lower).get().await()
            }
            if (doc.exists()) {
                val existingOwner = doc.getString("ownerId").orEmpty()
                if (existingOwner.isNotBlank() && existingOwner != currentUserId) {
                    return false to "Username \"$clean\" is already taken"
                }
            }
        } catch (t: Throwable) {
            Log.w("FirestoreFeedService", "Error checking username availability in registry", t)
            return false to "Could not verify availability. Check your connection."
        }

        // 3. Double-check server 'looks' docs in case another user posted before usernames registry existed
        try {
            val looksSnap = try {
                firestore.collection("looks").limit(200).get(Source.SERVER).await()
            } catch (_: Throwable) {
                firestore.collection("looks").limit(200).get().await()
            }
            val takenByOtherAuthor = looksSnap.documents.any { d ->
                val authorLower = (d.getString("artistHandle") ?: "").trim().removePrefix("@").lowercase()
                authorLower == lower && authorLower != currentLower
            }
            if (takenByOtherAuthor) {
                return false to "Username \"$clean\" is already taken"
            }
        } catch (t: Throwable) {
            Log.w("FirestoreFeedService", "Error checking looks for username conflict", t)
        }

        return true to null
    }

    /**
     * Claim a new username if available, release the old username, and cascade the rename
     * across existing posts and follow edges in Firestore.
     */
    suspend fun updateUsernameInCloud(
        userId: String,
        oldUsername: String,
        newUsername: String,
        newDisplayName: String,
        knownLooks: List<LookPost> = emptyList()
    ): UsernameUpdateResult {
        val cleanNew = newUsername.trim().removePrefix("@")
        val cleanOld = oldUsername.trim().removePrefix("@")
        val cleanDisplay = newDisplayName.trim().ifBlank { cleanNew }

        val (available, err) = checkUsernameAvailable(
            candidateUsername = cleanNew,
            currentUserId = userId,
            currentUsername = cleanOld,
            knownLooks = knownLooks
        )
        if (!available) {
            return UsernameUpdateResult(success = false, errorMessage = err ?: "Username is not available")
        }

        val newLower = cleanNew.lowercase()
        val oldLower = cleanOld.lowercase()

        try {
            // 1. Reserve new username doc
            firestore.collection("usernames").document(newLower).set(
                hashMapOf(
                    "username" to cleanNew,
                    "lowercaseUsername" to newLower,
                    "displayName" to cleanDisplay,
                    "ownerId" to userId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // 2. Release old username doc if renamed
            if (oldLower.isNotBlank() && oldLower != newLower) {
                try {
                    val oldDoc = firestore.collection("usernames").document(oldLower).get().await()
                    if (oldDoc.exists() && (oldDoc.getString("ownerId").isNullOrBlank() || oldDoc.getString("ownerId") == userId)) {
                        firestore.collection("usernames").document(oldLower).delete().await()
                    }
                } catch (t: Throwable) {
                    Log.w("FirestoreFeedService", "Could not delete old username doc $oldLower", t)
                }
            }

            // 3. Cascade rename to all posts authored by old handle
            if (oldLower.isNotBlank()) {
                try {
                    val looksSnap = firestore.collection("looks").limit(200).get().await()
                    for (doc in looksSnap.documents) {
                        val docHandleLower = (doc.getString("artistHandle") ?: "").trim().removePrefix("@").lowercase()
                        if (docHandleLower == oldLower) {
                            firestore.collection("looks").document(doc.id).update(
                                mapOf(
                                    "artistHandle" to cleanNew,
                                    "artistName" to cleanDisplay,
                                    "artistId" to "artist-$cleanNew"
                                )
                            ).await()
                        }
                    }
                } catch (t: Throwable) {
                    Log.w("FirestoreFeedService", "Could not cascade username update to looks", t)
                }
            }

            // 4. Cascade rename to follow edges
            if (oldLower.isNotBlank() && oldLower != newLower) {
                try {
                    val followsSnap = firestore.collection("follows").limit(500).get().await()
                    for (doc in followsSnap.documents) {
                        val fLower = (doc.getString("followerHandle") ?: "").lowercase()
                        val tLower = (doc.getString("targetHandle") ?: "").lowercase()
                        if (fLower == oldLower || tLower == oldLower) {
                            val updatedFollower = if (fLower == oldLower) newLower else fLower
                            val updatedTarget = if (tLower == oldLower) newLower else tLower
                            val updatedTargetDisplay = if (tLower == oldLower) cleanNew else (doc.getString("targetDisplayHandle") ?: updatedTarget)
                            val newDocId = "${updatedFollower}__${updatedTarget}"
                            firestore.collection("follows").document(newDocId).set(
                                hashMapOf(
                                    "followerHandle" to updatedFollower,
                                    "targetHandle" to updatedTarget,
                                    "targetDisplayHandle" to updatedTargetDisplay,
                                    "createdAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                            if (doc.id != newDocId) {
                                firestore.collection("follows").document(doc.id).delete().await()
                            }
                        }
                    }
                } catch (t: Throwable) {
                    Log.w("FirestoreFeedService", "Could not cascade username update to follows", t)
                }
            }

            return UsernameUpdateResult(
                success = true,
                newUsername = cleanNew,
                newDisplayName = cleanDisplay
            )
        } catch (t: Throwable) {
            Log.e("FirestoreFeedService", "Failed to update username in Firestore", t)
            return UsernameUpdateResult(
                success = false,
                errorMessage = t.localizedMessage ?: "Failed to update username"
            )
        }
    }

    /**
     * Observe the universal follow graph in real time as (followerLower, targetLower) pairs.
     * Powers live Following feed, Follow buttons, and Follower/Following counts across all profiles.
     */
    fun observeAllFollows(): Flow<List<Pair<String, String>>> = callbackFlow {
        val registration = firestore.collection("follows")
            .limit(1000)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w("FirestoreFeedService", "Error listening to follows graph", error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val edges = snapshot.documents.mapNotNull { doc ->
                        val follower = doc.getString("followerHandle")?.trim()?.removePrefix("@")?.lowercase()
                        val target = doc.getString("targetHandle")?.trim()?.removePrefix("@")?.lowercase()
                        if (!follower.isNullOrBlank() && !target.isNullOrBlank()) follower to target else null
                    }
                    trySend(edges)
                }
            }

        awaitClose { registration.remove() }
    }

    /**
     * Follow or unfollow another user in Firestore.
     */
    suspend fun toggleFollowInCloud(followerHandle: String, targetHandle: String, follow: Boolean) {
        val followerLower = followerHandle.trim().removePrefix("@").lowercase()
        val targetClean = targetHandle.trim().removePrefix("@")
        val targetLower = targetClean.lowercase()
        if (followerLower.isBlank() || targetLower.isBlank() || followerLower == targetLower) return

        val docId = "${followerLower}__${targetLower}"
        try {
            if (follow) {
                firestore.collection("follows").document(docId).set(
                    hashMapOf(
                        "followerHandle" to followerLower,
                        "targetHandle" to targetLower,
                        "targetDisplayHandle" to targetClean,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                firestore.collection("follows").document(docId).delete().await()
            }
            Log.d("FirestoreFeedService", "${if (follow) "Followed" else "Unfollowed"} $targetClean by $followerLower")
        } catch (t: Throwable) {
            Log.w("FirestoreFeedService", "Failed to update follow edge $docId", t)
        }
    }

    /**
     * Observe the current user's saved post IDs in real time (powers Profile -> Saved tab).
     */
    fun observeSavedLookIds(userHandle: String): Flow<Set<String>> = callbackFlow {
        val userLower = userHandle.trim().removePrefix("@").lowercase()
        if (userLower.isBlank()) {
            trySend(emptySet())
            awaitClose {}
            return@callbackFlow
        }
        val registration = firestore.collection("savedPosts")
            .whereEqualTo("userHandle", userLower)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w("FirestoreFeedService", "Error listening to savedPosts for $userLower", error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val ids = snapshot.documents.mapNotNull { it.getString("lookId") }.toSet()
                    trySend(ids)
                }
            }
        awaitClose { registration.remove() }
    }

    /**
     * Save or unsave a post in Firestore so it persists across restarts in Profile -> Saved.
     */
    suspend fun toggleSavedPostInCloud(userHandle: String, lookId: String, saved: Boolean) {
        val userLower = userHandle.trim().removePrefix("@").lowercase()
        if (userLower.isBlank() || lookId.isBlank()) return
        val docId = "${userLower}__${lookId}"
        try {
            if (saved) {
                firestore.collection("savedPosts").document(docId).set(
                    hashMapOf(
                        "userHandle" to userLower,
                        "lookId" to lookId,
                        "savedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                firestore.collection("savedPosts").document(docId).delete().await()
            }
        } catch (t: Throwable) {
            Log.w("FirestoreFeedService", "Failed to toggle saved post $docId", t)
        }
    }

    /**
     * Observe the current user's saved Vanity Shelf beauty products in real time.
     */
    fun observeVanityProducts(userHandle: String): Flow<List<ProductTag>> = callbackFlow {
        val userLower = userHandle.trim().removePrefix("@").lowercase()
        if (userLower.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }
        val registration = firestore.collection("vanityProducts")
            .whereEqualTo("userHandle", userLower)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w("FirestoreFeedService", "Error listening to vanityProducts for $userLower", error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val items = snapshot.documents.mapNotNull { doc ->
                        try {
                            val zoneStr = doc.getString("zone") ?: "PINPOINT"
                            val zone = try { FacialZone.valueOf(zoneStr) } catch (_: Exception) { FacialZone.PINPOINT }
                            ProductTag(
                                id = doc.getString("id") ?: doc.id,
                                zone = zone,
                                xPercent = (doc.getDouble("xPercent") ?: 0.5).toFloat(),
                                yPercent = (doc.getDouble("yPercent") ?: 0.5).toFloat(),
                                brand = doc.getString("brand") ?: "",
                                productName = doc.getString("productName") ?: "",
                                shadeName = doc.getString("shadeName") ?: "",
                                shadeHex = doc.getString("shadeHex") ?: "#B5935A",
                                retailPrice = doc.getDouble("retailPrice") ?: 0.0,
                                affiliateUrl = doc.getString("affiliateUrl") ?: "https://sephora.com",
                                muaApproved = doc.getBoolean("muaApproved") ?: true,
                                techniqueNote = doc.getString("techniqueNote")?.ifBlank { null }
                            )
                        } catch (_: Throwable) {
                            null
                        }
                    }
                    trySend(items)
                }
            }
        awaitClose { registration.remove() }
    }

    /**
     * Persist a beauty product to the user's Vanity Shelf in Firestore.
     */
    suspend fun saveVanityProductToCloud(userHandle: String, tag: ProductTag) {
        val userLower = userHandle.trim().removePrefix("@").lowercase()
        if (userLower.isBlank()) return
        val slug = "${tag.brand}_${tag.productName}_${tag.shadeName}"
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .take(64)
        val docId = "${userLower}__${slug}"
        try {
            firestore.collection("vanityProducts").document(docId).set(
                hashMapOf(
                    "userHandle" to userLower,
                    "id" to tag.id,
                    "zone" to tag.zone.name,
                    "xPercent" to tag.xPercent.toDouble(),
                    "yPercent" to tag.yPercent.toDouble(),
                    "brand" to tag.brand,
                    "productName" to tag.productName,
                    "shadeName" to tag.shadeName,
                    "shadeHex" to tag.shadeHex,
                    "retailPrice" to tag.retailPrice,
                    "affiliateUrl" to tag.affiliateUrl,
                    "muaApproved" to tag.muaApproved,
                    "techniqueNote" to (tag.techniqueNote ?: ""),
                    "savedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (t: Throwable) {
            Log.w("FirestoreFeedService", "Failed to save vanity product $docId", t)
        }
    }

    /**
     * Remove a beauty product from the user's Vanity Shelf in Firestore.
     */
    suspend fun removeVanityProductFromCloud(userHandle: String, tag: ProductTag) {
        val userLower = userHandle.trim().removePrefix("@").lowercase()
        if (userLower.isBlank()) return
        val slug = "${tag.brand}_${tag.productName}_${tag.shadeName}"
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .take(64)
        val docId = "${userLower}__${slug}"
        try {
            firestore.collection("vanityProducts").document(docId).delete().await()
        } catch (t: Throwable) {
            Log.w("FirestoreFeedService", "Failed to remove vanity product $docId", t)
        }
    }

    /**
     * Observe the universal feed of looks published by ALL users in real time.
     * Queries without an index-filtering orderBy so no document is silently excluded;
     * final ordering is delegated to FeedRankingAlgorithm.
     */
    fun observeGlobalLooks(): Flow<List<LookPost>> = callbackFlow {
        val query = firestore.collection("looks").limit(200)

        val registration = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w("FirestoreFeedService", "Error listening to universal looks feed", error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                val posts = snapshot.documents.mapNotNull { parseDocToLookPost(it) }
                Log.d("FirestoreFeedService", "Universal feed snapshot received: ${posts.size} posts (fromCache=${snapshot.metadata.isFromCache})")
                trySend(posts)
            }
        }

        awaitClose { registration.remove() }
    }

    /**
     * Force a fresh server fetch of the universal feed (for pull-to-refresh).
     */
    suspend fun fetchGlobalLooksFromServer(): List<LookPost> {
        return try {
            val snapshot = firestore.collection("looks").limit(200).get(Source.SERVER).await()
            snapshot.documents.mapNotNull { parseDocToLookPost(it) }
        } catch (t: Throwable) {
            Log.w("FirestoreFeedService", "Server refresh failed, falling back to cache", t)
            try {
                val snapshot = firestore.collection("looks").limit(200).get().await()
                snapshot.documents.mapNotNull { parseDocToLookPost(it) }
            } catch (_: Throwable) {
                emptyList()
            }
        }
    }

    private fun parseDocToComment(lookId: String, doc: DocumentSnapshot): LookComment? {
        return try {
            val tsMs = doc.getLong("timestampMs") ?: 0L
            val fallbackLabel = doc.getString("timestamp") ?: "Recently"
            LookComment(
                id = doc.getString("id") ?: doc.id,
                lookId = lookId,
                authorName = doc.getString("authorName") ?: "BeMe Member",
                authorHandle = (doc.getString("authorHandle") ?: "member").removePrefix("@"),
                isVerifiedMUA = doc.getBoolean("isVerifiedMUA") ?: false,
                content = doc.getString("content") ?: "",
                timestamp = TimeFormatter.formatRelative(tsMs, System.currentTimeMillis(), fallbackLabel),
                timestampMs = tsMs,
                likesCount = (doc.getLong("likesCount")?.toInt() ?: 0).coerceAtLeast(0),
                isLikedByMe = false
            )
        } catch (t: Throwable) {
            null
        }
    }

    // ─── USER PROFILES, AVATARS, BIO, ROLE & ACCOUNT DELETION ─────────────────

    suspend fun syncUserProfile(
        uid: String,
        username: String,
        displayName: String,
        email: String,
        isMUA: Boolean,
        bio: String,
        avatarUrl: String
    ): UserProfile {
        val cleanHandle = username.trim().removePrefix("@")
        if (uid.isBlank()) {
            return UserProfile(uid, cleanHandle, displayName, email, avatarUrl, bio, isMUA)
        }
        return try {
            val ref = firestore.collection("users").document(uid)
            val snap = ref.get().await()
            if (snap.exists()) {
                val existingUsername = snap.getString("username")?.takeIf { it.isNotBlank() } ?: cleanHandle
                val existingName = snap.getString("displayName")?.takeIf { it.isNotBlank() } ?: displayName
                val existingAvatar = snap.getString("avatarUrl")?.takeIf { it.isNotBlank() } ?: avatarUrl
                val existingBio = snap.getString("bio") ?: bio
                val existingMUA = snap.getBoolean("isMUA") ?: isMUA
                ref.set(
                    hashMapOf(
                        "uid" to uid,
                        "username" to existingUsername,
                        "lowercaseUsername" to existingUsername.lowercase(),
                        "displayName" to existingName,
                        "email" to email,
                        "avatarUrl" to existingAvatar,
                        "bio" to existingBio,
                        "isMUA" to existingMUA,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
                UserProfile(uid, existingUsername, existingName, email, existingAvatar, existingBio, existingMUA)
            } else {
                val profile = UserProfile(uid, cleanHandle, displayName, email, avatarUrl, bio, isMUA)
                ref.set(
                    hashMapOf(
                        "uid" to uid,
                        "username" to cleanHandle,
                        "lowercaseUsername" to cleanHandle.lowercase(),
                        "displayName" to displayName,
                        "email" to email,
                        "avatarUrl" to avatarUrl,
                        "bio" to bio,
                        "isMUA" to isMUA,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
                profile
            }
        } catch (t: Throwable) {
            Log.w("FirestoreFeedService", "Could not sync user profile $uid", t)
            UserProfile(uid, cleanHandle, displayName, email, avatarUrl, bio, isMUA)
        }
    }

    suspend fun registerFcmToken(uid: String) {
        if (uid.isBlank()) return
        try {
            val token = FirebaseMessaging.getInstance().token.await()
            if (token.isNotBlank()) {
                firestore.collection("users").document(uid)
                    .set(mapOf("fcmToken" to token), SetOptions.merge())
                    .await()
            }
        } catch (t: Throwable) {
            Log.d("FirestoreFeedService", "FCM token sync skipped: ${t.message}")
        }
    }

    fun observeAllUserProfiles(): Flow<Map<String, UserProfile>> = callbackFlow {
        val reg = firestore.collection("users")
            .limit(500)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                if (snapshot != null) {
                    val map = mutableMapOf<String, UserProfile>()
                    for (doc in snapshot.documents) {
                        val uname = (doc.getString("username") ?: "").trim().removePrefix("@")
                        if (uname.isNotBlank()) {
                            map[uname.lowercase()] = UserProfile(
                                uid = doc.getString("uid") ?: doc.id,
                                username = uname,
                                displayName = doc.getString("displayName") ?: uname,
                                email = doc.getString("email") ?: "",
                                avatarUrl = doc.getString("avatarUrl") ?: "",
                                bio = doc.getString("bio") ?: "",
                                isMUA = doc.getBoolean("isMUA") ?: false,
                                fcmToken = doc.getString("fcmToken") ?: ""
                            )
                        }
                    }
                    trySend(map)
                }
            }
        awaitClose { reg.remove() }
    }

    suspend fun uploadProfileAvatar(uid: String, username: String, localUriString: String): String? {
        val bytes = readBytesFromLocalUri(localUriString) ?: return null
        if (bytes.isEmpty()) return null
        var resolvedUrl: String? = null
        try {
            val storageRef = storage.reference.child("avatars/$uid/avatar.jpg")
            val metadata = StorageMetadata.Builder().setContentType("image/jpeg").build()
            storageRef.putBytes(bytes, metadata).await()
            resolvedUrl = storageRef.downloadUrl.await().toString()
        } catch (_: Throwable) {
            resolvedUrl = compressAvatarToDataUri(bytes)
        }
        val finalUrl = resolvedUrl ?: return null
        try {
            if (uid.isNotBlank()) {
                firestore.collection("users").document(uid)
                    .set(mapOf("avatarUrl" to finalUrl, "updatedAt" to FieldValue.serverTimestamp()), SetOptions.merge())
                    .await()
            }
            val cleanLower = username.trim().removePrefix("@").lowercase()
            if (cleanLower.isNotBlank()) {
                val looksSnap = firestore.collection("looks").limit(200).get().await()
                for (doc in looksSnap.documents) {
                    val docHandle = (doc.getString("artistHandle") ?: "").trim().removePrefix("@").lowercase()
                    if (docHandle == cleanLower) {
                        firestore.collection("looks").document(doc.id).update("artistAvatarUrl", finalUrl).await()
                    }
                }
            }
        } catch (t: Throwable) {
            Log.w("FirestoreFeedService", "Could not persist avatar URL", t)
        }
        return finalUrl
    }

    private fun compressAvatarToDataUri(rawBytes: ByteArray): String? {
        return try {
            val orig = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return null
            val maxDim = 320
            val scaled = if (orig.width > maxDim || orig.height > maxDim) {
                val ratio = maxDim.toFloat() / maxOf(orig.width, orig.height).toFloat()
                Bitmap.createScaledBitmap(
                    orig,
                    (orig.width * ratio).toInt().coerceAtLeast(1),
                    (orig.height * ratio).toInt().coerceAtLeast(1),
                    true
                ).also { if (it !== orig) orig.recycle() }
            } else orig
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 76, out)
            scaled.recycle()
            "data:image/jpeg;base64,${Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)}"
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun updateProfileDetails(uid: String, username: String, bio: String, isMUA: Boolean) {
        try {
            if (uid.isNotBlank()) {
                firestore.collection("users").document(uid).set(
                    hashMapOf(
                        "bio" to bio.trim(),
                        "isMUA" to isMUA,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            }
            val cleanLower = username.trim().removePrefix("@").lowercase()
            if (cleanLower.isNotBlank()) {
                val looksSnap = firestore.collection("looks").limit(200).get().await()
                for (doc in looksSnap.documents) {
                    val docHandle = (doc.getString("artistHandle") ?: "").trim().removePrefix("@").lowercase()
                    if (docHandle == cleanLower) {
                        firestore.collection("looks").document(doc.id).update("isVerifiedMUA", isMUA).await()
                    }
                }
            }
        } catch (t: Throwable) {
            Log.w("FirestoreFeedService", "Could not update profile bio/role", t)
        }
    }

    suspend fun deleteAccountDataInCloud(uid: String, username: String) {
        val cleanLower = username.trim().removePrefix("@").lowercase()
        try {
            if (uid.isNotBlank()) {
                firestore.collection("users").document(uid).delete().await()
            }
            if (cleanLower.isNotBlank()) {
                firestore.collection("usernames").document(cleanLower).delete().await()
                val looksSnap = firestore.collection("looks").limit(200).get().await()
                for (doc in looksSnap.documents) {
                    val docHandle = (doc.getString("artistHandle") ?: "").trim().removePrefix("@").lowercase()
                    if (docHandle == cleanLower || (uid.isNotBlank() && doc.getString("ownerUid") == uid)) {
                        firestore.collection("looks").document(doc.id).delete().await()
                    }
                }
                val savedSnap = firestore.collection("savedPosts").whereEqualTo("userHandle", cleanLower).get().await()
                savedSnap.documents.forEach { it.reference.delete().await() }
                val vanitySnap = firestore.collection("vanityProducts").whereEqualTo("userHandle", cleanLower).get().await()
                vanitySnap.documents.forEach { it.reference.delete().await() }
            }
            if (uid.isNotBlank()) {
                val likesSnap = firestore.collection("likes").whereEqualTo("uid", uid).get().await()
                likesSnap.documents.forEach { it.reference.delete().await() }
                val blocksSnap = firestore.collection("blocks").whereEqualTo("blockerUid", uid).get().await()
                blocksSnap.documents.forEach { it.reference.delete().await() }
            }
        } catch (t: Throwable) {
            Log.w("FirestoreFeedService", "Partial error cleaning account data", t)
        }
    }

    // ─── MODERATION: REPORT CONTENT & BLOCK USERS ─────────────────────────────

    fun observeBlockedHandles(uid: String): Flow<Set<String>> = callbackFlow {
        if (uid.isBlank()) {
            trySend(emptySet())
            awaitClose {}
            return@callbackFlow
        }
        val reg = firestore.collection("blocks")
            .whereEqualTo("blockerUid", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                if (snapshot != null) {
                    val blocked = snapshot.documents.mapNotNull { it.getString("blockedHandle")?.lowercase() }.toSet()
                    trySend(blocked)
                }
            }
        awaitClose { reg.remove() }
    }

    suspend fun blockUserInCloud(uid: String, targetHandle: String) {
        val targetLower = targetHandle.trim().removePrefix("@").lowercase()
        if (uid.isBlank() || targetLower.isBlank()) return
        try {
            firestore.collection("blocks").document("${uid}__${targetLower}").set(
                hashMapOf(
                    "blockerUid" to uid,
                    "blockedHandle" to targetLower,
                    "blockedDisplayHandle" to targetHandle.trim().removePrefix("@"),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (t: Throwable) {
            Log.w("FirestoreFeedService", "Could not block user $targetLower", t)
        }
    }

    suspend fun unblockUserInCloud(uid: String, targetHandle: String) {
        val targetLower = targetHandle.trim().removePrefix("@").lowercase()
        if (uid.isBlank() || targetLower.isBlank()) return
        try {
            firestore.collection("blocks").document("${uid}__${targetLower}").delete().await()
        } catch (t: Throwable) {
            Log.w("FirestoreFeedService", "Could not unblock user $targetLower", t)
        }
    }

    suspend fun reportContentInCloud(
        reporterUid: String,
        reporterHandle: String,
        targetType: String,
        targetId: String,
        targetAuthorHandle: String,
        reason: String
    ) {
        try {
            val reportId = "rep_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
            firestore.collection("reports").document(reportId).set(
                hashMapOf(
                    "id" to reportId,
                    "reporterUid" to reporterUid,
                    "reporterHandle" to reporterHandle.trim().removePrefix("@"),
                    "targetType" to targetType,
                    "targetId" to targetId,
                    "targetAuthorHandle" to targetAuthorHandle.trim().removePrefix("@"),
                    "reason" to reason,
                    "status" to "open",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (t: Throwable) {
            Log.w("FirestoreFeedService", "Could not submit report", t)
        }
    }

    // ─── REAL-TIME CLOUD DIRECT MESSAGING (INBOX) ─────────────────────────────

    fun observeUserThreads(myHandle: String): Flow<List<ChatThread>> = callbackFlow {
        val myLower = myHandle.trim().removePrefix("@").lowercase()
        if (myLower.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }
        val reg = firestore.collection("threads")
            .whereArrayContains("participants", myLower)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w("FirestoreFeedService", "Error observing DM threads", error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val now = System.currentTimeMillis()
                    val threads = snapshot.documents.mapNotNull { doc ->
                        try {
                            @Suppress("UNCHECKED_CAST")
                            val participants = doc.get("participants") as? List<String> ?: emptyList()
                            @Suppress("UNCHECKED_CAST")
                            val displayMap = doc.get("participantNames") as? Map<String, String> ?: emptyMap()
                            @Suppress("UNCHECKED_CAST")
                            val handleMap = doc.get("participantHandles") as? Map<String, String> ?: emptyMap()
                            @Suppress("UNCHECKED_CAST")
                            val muaMap = doc.get("participantMUA") as? Map<String, Boolean> ?: emptyMap()

                            val otherLower = participants.firstOrNull { it != myLower } ?: myLower
                            val otherHandle = handleMap[otherLower] ?: otherLower
                            val otherName = displayMap[otherLower] ?: otherHandle
                            val lastTsMs = doc.getLong("lastTimestampMs") ?: 0L

                            Pair(
                                lastTsMs,
                                ChatThread(
                                    id = doc.id,
                                    recipientName = otherName,
                                    recipientHandle = otherHandle,
                                    isVerifiedMUA = muaMap[otherLower] ?: false,
                                    lastMessage = doc.getString("lastMessage") ?: "Start the conversation",
                                    lastTimestamp = TimeFormatter.formatRelative(lastTsMs, now, "Now"),
                                    unreadCount = 0,
                                    messages = emptyList()
                                )
                            )
                        } catch (_: Throwable) {
                            null
                        }
                    }.sortedByDescending { it.first }.map { it.second }
                    trySend(threads)
                }
            }
        awaitClose { reg.remove() }
    }

    fun observeMessagesForThread(threadId: String, myHandle: String): Flow<List<ChatMessage>> = callbackFlow {
        val myLower = myHandle.trim().removePrefix("@").lowercase()
        if (threadId.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }
        val reg = firestore.collection("threads")
            .document(threadId)
            .collection("messages")
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                if (snapshot != null) {
                    val now = System.currentTimeMillis()
                    val msgs = snapshot.documents.mapNotNull { doc ->
                        try {
                            val sender = (doc.getString("senderHandle") ?: "").trim().removePrefix("@")
                            val tsMs = doc.getLong("timestampMs") ?: 0L
                            val attStr = doc.getString("attachmentType") ?: "NONE"
                            val att = try { AttachmentType.valueOf(attStr) } catch (_: Exception) { AttachmentType.NONE }
                            Pair(
                                tsMs,
                                ChatMessage(
                                    id = doc.id,
                                    senderHandle = sender,
                                    text = doc.getString("text") ?: "",
                                    timestamp = TimeFormatter.formatRelative(tsMs, now, "Just now"),
                                    isMe = sender.lowercase() == myLower,
                                    attachmentType = att,
                                    attachmentMediaRes = doc.getString("attachmentMediaRes"),
                                    videoDuration = doc.getString("videoDuration")
                                )
                            )
                        } catch (_: Throwable) {
                            null
                        }
                    }.sortedBy { it.first }.map { it.second }
                    trySend(msgs)
                }
            }
        awaitClose { reg.remove() }
    }

    suspend fun openOrCreateThread(
        myHandle: String,
        myName: String,
        myIsMUA: Boolean,
        targetHandle: String,
        targetName: String,
        targetIsMUA: Boolean
    ): ChatThread {
        val meClean = myHandle.trim().removePrefix("@")
        val meLower = meClean.lowercase()
        val targetClean = targetHandle.trim().removePrefix("@")
        val targetLower = targetClean.lowercase()
        val sorted = listOf(meLower, targetLower).sorted()
        val threadId = "${sorted[0]}__${sorted[1]}"

        try {
            val ref = firestore.collection("threads").document(threadId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val now = System.currentTimeMillis()
                ref.set(
                    hashMapOf(
                        "id" to threadId,
                        "participants" to sorted,
                        "participantHandles" to mapOf(meLower to meClean, targetLower to targetClean),
                        "participantNames" to mapOf(
                            meLower to myName.ifBlank { meClean },
                            targetLower to targetName.ifBlank { targetClean }
                        ),
                        "participantMUA" to mapOf(meLower to myIsMUA, targetLower to targetIsMUA),
                        "lastMessage" to "Say hello ✨",
                        "lastTimestampMs" to now,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            }
        } catch (t: Throwable) {
            Log.w("FirestoreFeedService", "Could not create DM thread $threadId", t)
        }

        return ChatThread(
            id = threadId,
            recipientName = targetName.ifBlank { targetClean },
            recipientHandle = targetClean,
            isVerifiedMUA = targetIsMUA,
            lastMessage = "",
            lastTimestamp = "Now",
            unreadCount = 0,
            messages = emptyList()
        )
    }

    suspend fun sendMessageToCloud(
        threadId: String,
        senderHandle: String,
        text: String,
        attachmentType: AttachmentType = AttachmentType.NONE,
        attachmentMediaRes: String? = null,
        videoDuration: String? = null
    ) {
        if (threadId.isBlank()) return
        val senderClean = senderHandle.trim().removePrefix("@")
        val now = System.currentTimeMillis()
        val msgId = "m_${now}_${UUID.randomUUID().toString().take(6)}"
        try {
            val msgDoc = hashMapOf<String, Any>(
                "id" to msgId,
                "senderHandle" to senderClean,
                "text" to text,
                "timestampMs" to now,
                "attachmentType" to attachmentType.name
            )
            if (!attachmentMediaRes.isNullOrBlank()) msgDoc["attachmentMediaRes"] = attachmentMediaRes
            if (!videoDuration.isNullOrBlank()) msgDoc["videoDuration"] = videoDuration

            firestore.collection("threads")
                .document(threadId)
                .collection("messages")
                .document(msgId)
                .set(msgDoc)
                .await()

            val preview = when {
                text.isNotBlank() -> text
                attachmentType == AttachmentType.PHOTO -> "Sent a photo"
                attachmentType == AttachmentType.VIDEO -> "Sent a video"
                else -> ""
            }
            firestore.collection("threads").document(threadId).set(
                hashMapOf(
                    "lastMessage" to preview,
                    "lastTimestampMs" to now,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
        } catch (t: Throwable) {
            Log.w("FirestoreFeedService", "Could not send cloud DM message", t)
        }
    }

    private fun parseDocToLookPost(doc: DocumentSnapshot): LookPost? {
        return try {
            val id = doc.getString("id") ?: doc.id
            val artistId = doc.getString("artistId") ?: "artist-user"
            val artistHandle = doc.getString("artistHandle") ?: "@creator"
            val artistName = doc.getString("artistName") ?: "Creator"
            val artistAvatarUrl = doc.getString("artistAvatarUrl") ?: "https://beme-782f8.web.app/assets/app-icon.png"
            val isVerifiedMUA = doc.getBoolean("isVerifiedMUA") ?: false
            val location = doc.getString("location")
            val title = doc.getString("title") ?: "Beauty Look"
            val caption = doc.getString("caption") ?: ""
            val imageUrl = doc.getString("imageUrl") ?: ""
            val imageAspectRatio = (doc.getDouble("imageAspectRatio") ?: 0.8).toFloat()
            val timestampMs = doc.getLong("timestampMs")
                ?: doc.getTimestamp("createdAt")?.toDate()?.time
                ?: 0L
            val likesCount = (doc.getLong("likesCount")?.toInt() ?: 0).coerceAtLeast(0)
            val commentsCount = (doc.getLong("commentsCount")?.toInt() ?: 0).coerceAtLeast(0)
            val bookmarksCount = (doc.getLong("bookmarksCount")?.toInt() ?: 0).coerceAtLeast(0)

            @Suppress("UNCHECKED_CAST")
            val rawTags = doc.get("tags") as? List<Map<String, Any?>> ?: emptyList()
            val tags = rawTags.mapNotNull { tagMap ->
                try {
                    val zoneStr = tagMap["zone"] as? String ?: "PINPOINT"
                    val zone = try { FacialZone.valueOf(zoneStr) } catch (e: Exception) { FacialZone.PINPOINT }
                    ProductTag(
                        id = tagMap["id"] as? String ?: UUID.randomUUID().toString(),
                        zone = zone,
                        xPercent = ((tagMap["xPercent"] as? Number)?.toFloat()) ?: 0.5f,
                        yPercent = ((tagMap["yPercent"] as? Number)?.toFloat()) ?: 0.5f,
                        brand = tagMap["brand"] as? String ?: "",
                        productName = tagMap["productName"] as? String ?: "",
                        shadeName = tagMap["shadeName"] as? String ?: "",
                        shadeHex = tagMap["shadeHex"] as? String ?: "#D4AF37",
                        retailPrice = ((tagMap["retailPrice"] as? Number)?.toDouble()) ?: 0.0,
                        affiliateUrl = tagMap["affiliateUrl"] as? String ?: "",
                        muaApproved = tagMap["muaApproved"] as? Boolean ?: true,
                        techniqueNote = (tagMap["techniqueNote"] as? String)?.ifBlank { null }
                    )
                } catch (e: Exception) {
                    null
                }
            }

            LookPost(
                id = id,
                artistId = artistId,
                artistHandle = artistHandle,
                artistName = artistName,
                artistAvatarUrl = artistAvatarUrl,
                isVerifiedMUA = isVerifiedMUA,
                location = location,
                title = title,
                caption = caption,
                imageUrl = imageUrl,
                imageAspectRatio = imageAspectRatio,
                timestampMs = timestampMs,
                likesCount = likesCount,
                commentsCount = commentsCount,
                bookmarksCount = bookmarksCount,
                tags = tags
            )
        } catch (t: Throwable) {
            Log.w("FirestoreFeedService", "Error parsing look doc ${doc.id}", t)
            null
        }
    }
}

package com.ingram.beme.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import com.ingram.beme.domain.model.FacialZone
import com.ingram.beme.domain.model.LookComment
import com.ingram.beme.domain.model.LookPost
import com.ingram.beme.domain.model.ProductTag
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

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
            val doc = hashMapOf<String, Any>(
                "id" to cloudPost.id,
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
     * Sync like increment/decrement to Firestore so all users see updated counts.
     */
    suspend fun toggleLikeInCloud(postId: String, liked: Boolean) {
        try {
            val delta = if (liked) 1L else -1L
            firestore.collection("looks").document(postId)
                .update("likesCount", FieldValue.increment(delta))
                .await()
        } catch (t: Throwable) {
            Log.w("FirestoreFeedService", "Could not update like count for $postId", t)
        }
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
        isMUA: Boolean
    ) {
        try {
            val commentId = "c_${System.currentTimeMillis()}"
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
     * Toggle comment like count in Firestore.
     */
    suspend fun toggleCommentLikeInCloud(lookId: String, commentId: String, liked: Boolean) {
        try {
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
            LookComment(
                id = doc.getString("id") ?: doc.id,
                lookId = lookId,
                authorName = doc.getString("authorName") ?: "BeMe Member",
                authorHandle = doc.getString("authorHandle") ?: "@member",
                isVerifiedMUA = doc.getBoolean("isVerifiedMUA") ?: false,
                content = doc.getString("content") ?: "",
                timestamp = doc.getString("timestamp") ?: "Recently",
                likesCount = doc.getLong("likesCount")?.toInt() ?: 0,
                isLikedByMe = false
            )
        } catch (t: Throwable) {
            null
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
            val title = doc.getString("title") ?: "Editorial Look"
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

package com.ingram.beme.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import com.ingram.beme.domain.model.FacialZone
import com.ingram.beme.domain.model.LookPost
import com.ingram.beme.domain.model.ProductTag
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.io.File
import java.util.UUID

class FirestoreFeedService(private val context: Context) {

    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }
    private val storage: FirebaseStorage by lazy { FirebaseStorage.getInstance() }
    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

    init {
        // Ensure user is signed in to Firebase so all cloud actions succeed
        if (auth.currentUser == null) {
            auth.signInAnonymously().addOnSuccessListener {
                Log.d("FirestoreFeedService", "Signed in anonymously as ${it.user?.uid}")
            }
        }
    }

    suspend fun ensureAuth() {
        if (auth.currentUser == null) {
            try {
                val res = auth.signInAnonymously().await()
                Log.d("FirestoreFeedService", "Signed in anonymously as ${res.user?.uid}")
            } catch (t: Throwable) {
                Log.w("FirestoreFeedService", "Anonymous sign in failed", t)
            }
        }
    }

    /**
     * Upload image to Firebase Storage and publish look to Firestore.
     * All users on the app will receive this post in real-time.
     */
    suspend fun publishLookToCloud(post: LookPost, localImageUriString: String?): LookPost {
        ensureAuth()
        var cloudImageUrl = post.imageUrl

        // 1. Upload local photo to Firebase Storage if it's a local file or content URI
        if (!localImageUriString.isNullOrBlank() && !localImageUriString.startsWith("http")) {
            try {
                val storageRef = storage.reference.child("looks/${post.id}.jpg")
                val uri = Uri.parse(localImageUriString)

                val uploadTask = if (uri.scheme == "file" || localImageUriString.startsWith("file:") || localImageUriString.startsWith("/")) {
                    val rawPath = uri.path ?: localImageUriString.removePrefix("file:").let { if (it.startsWith("//")) it.removePrefix("//") else it }
                    val file = File(rawPath)
                    if (file.exists()) {
                        val metadata = StorageMetadata.Builder().setContentType("image/jpeg").build()
                        storageRef.putFile(Uri.fromFile(file), metadata).await()
                    } else {
                        null
                    }
                } else {
                    val metadata = StorageMetadata.Builder().setContentType("image/jpeg").build()
                    storageRef.putFile(uri, metadata).await()
                }

                if (uploadTask != null) {
                    val downloadUri = storageRef.downloadUrl.await()
                    cloudImageUrl = downloadUri.toString()
                    Log.d("FirestoreFeedService", "Uploaded look photo to Firebase Storage: $cloudImageUrl")
                }
            } catch (t: Throwable) {
                Log.e("FirestoreFeedService", "Failed to upload image to Firebase Storage, keeping local URI fallback", t)
            }
        }

        val cloudPost = post.copy(imageUrl = cloudImageUrl)

        // 2. Write document to Firestore 'looks' collection
        try {
            val doc = mapOf(
                "id" to cloudPost.id,
                "artistId" to cloudPost.artistId,
                "artistHandle" to cloudPost.artistHandle,
                "artistName" to cloudPost.artistName,
                "artistAvatarUrl" to cloudPost.artistAvatarUrl,
                "isVerifiedMUA" to cloudPost.isVerifiedMUA,
                "location" to (cloudPost.location ?: ""),
                "title" to cloudPost.title,
                "caption" to cloudPost.caption,
                "imageUrl" to cloudPost.imageUrl,
                "imageAspectRatio" to cloudPost.imageAspectRatio,
                "timestampMs" to cloudPost.timestampMs,
                "likesCount" to cloudPost.likesCount,
                "commentsCount" to cloudPost.commentsCount,
                "bookmarksCount" to cloudPost.bookmarksCount,
                "tags" to cloudPost.tags.map { tag ->
                    mapOf(
                        "id" to tag.id,
                        "zone" to tag.zone.name,
                        "xPercent" to tag.xPercent,
                        "yPercent" to tag.yPercent,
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
            )

            firestore.collection("looks").document(cloudPost.id).set(doc).await()
            Log.d("FirestoreFeedService", "Saved look to Firestore 'looks' collection: ${cloudPost.id}")
        } catch (t: Throwable) {
            Log.e("FirestoreFeedService", "Failed to write look to Firestore", t)
        }

        return cloudPost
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
        ensureAuth()
        try {
            val updates = mutableMapOf<String, Any>(
                "title" to newTitle,
                "caption" to newCaption
            )
            if (newLocation != null) {
                updates["location"] = newLocation
            }
            if (newTags != null) {
                updates["tags"] = newTags.map { tag ->
                    mapOf(
                        "id" to tag.id,
                        "zone" to tag.zone.name,
                        "xPercent" to tag.xPercent,
                        "yPercent" to tag.yPercent,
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
        ensureAuth()
        try {
            firestore.collection("looks").document(postId).delete().await()
            Log.d("FirestoreFeedService", "Deleted look from Firestore: $postId")
        } catch (t: Throwable) {
            Log.w("FirestoreFeedService", "Could not delete look $postId from Firestore", t)
        }
    }

    /**
     * Observe global looks published by ALL users in real time.
     */
    fun observeGlobalLooks(): Flow<List<LookPost>> = callbackFlow {
        val query = firestore.collection("looks")
            .orderBy("timestampMs", Query.Direction.DESCENDING)
            .limit(100)

        val registration = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w("FirestoreFeedService", "Error listening to global looks", error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                val posts = snapshot.documents.mapNotNull { parseDocToLookPost(it) }
                trySend(posts)
            }
        }

        awaitClose { registration.remove() }
    }

    private fun parseDocToLookPost(doc: DocumentSnapshot): LookPost? {
        return try {
            val id = doc.getString("id") ?: doc.id
            val artistId = doc.getString("artistId") ?: "artist-user"
            val artistHandle = doc.getString("artistHandle") ?: "@creator"
            val artistName = doc.getString("artistName") ?: "Creator"
            val artistAvatarUrl = doc.getString("artistAvatarUrl") ?: "https://beme-782f8.web.app/assets/app-icon.png"
            val isVerifiedMUA = doc.getBoolean("isVerifiedMUA") ?: true
            val location = doc.getString("location")
            val title = doc.getString("title") ?: "Editorial Look"
            val caption = doc.getString("caption") ?: ""
            val imageUrl = doc.getString("imageUrl") ?: ""
            val imageAspectRatio = (doc.getDouble("imageAspectRatio") ?: 0.8).toFloat()
            val timestampMs = doc.getLong("timestampMs") ?: System.currentTimeMillis()
            val likesCount = doc.getLong("likesCount")?.toInt() ?: 0
            val commentsCount = doc.getLong("commentsCount")?.toInt() ?: 0
            val bookmarksCount = doc.getLong("bookmarksCount")?.toInt() ?: 0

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
                        techniqueNote = tagMap["techniqueNote"] as? String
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

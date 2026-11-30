package com.ingram.beme.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.ingram.beme.R
import com.ingram.beme.domain.model.FacialZone
import com.ingram.beme.domain.model.LookPost
import com.ingram.beme.domain.model.ProductTag
import com.ingram.beme.ui.theme.*

// ─── 1. CREATE PRODUCT TAG DIALOG ───────────────────────────────────────────
@Composable
fun CreateProductTagDialog(
    initialXPercent: Float = 0.5f,
    initialYPercent: Float = 0.5f,
    onDismiss: () -> Unit,
    onTagCreated: (ProductTag) -> Unit
) {
    var brand by remember { mutableStateOf("") }
    var productName by remember { mutableStateOf("") }
    var shadeName by remember { mutableStateOf("") }
    var retailPriceText by remember { mutableStateOf("28") }
    var selectedZone by remember { mutableStateOf(FacialZone.CHEEKBONES) }
    var affiliateUrl by remember { mutableStateOf("") }
    var techniqueNote by remember { mutableStateOf("") }

    val popularBrands = listOf("Rare Beauty", "Fenty Beauty", "Charlotte Tilbury", "Dior", "Chanel", "Natasha Denona", "Pat McGrath")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Sell, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Tag Beauty Formulation", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Quick Brand Chips
                item {
                    Text(text = "POPULAR BRANDS", color = ChampagneGold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(popularBrands) { b ->
                            Surface(
                                shape = RoundedCornerShape(9999.dp),
                                color = if (brand == b) ChampagneGold else SurfaceMid,
                                border = BorderStroke(1.dp, if (brand == b) ChampagneGold else BorderSubtle),
                                modifier = Modifier.clickable { brand = b }
                            ) {
                                Text(
                                    text = b,
                                    color = if (brand == b) Color.White else TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                // Brand Field
                item {
                    OutlinedTextField(
                        value = brand,
                        onValueChange = { brand = it },
                        singleLine = true,
                        label = { Text("Brand", color = TextMuted) },
                        placeholder = { Text("e.g. Dior Beauty", color = TextMuted.copy(alpha = 0.5f)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ChampagneGold,
                            unfocusedBorderColor = BorderSubtle
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Product Name Field
                item {
                    OutlinedTextField(
                        value = productName,
                        onValueChange = { productName = it },
                        singleLine = true,
                        label = { Text("Product Name", color = TextMuted) },
                        placeholder = { Text("e.g. Rosy Glow Blush", color = TextMuted.copy(alpha = 0.5f)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ChampagneGold,
                            unfocusedBorderColor = BorderSubtle
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Shade Name Field
                item {
                    OutlinedTextField(
                        value = shadeName,
                        onValueChange = { shadeName = it },
                        singleLine = true,
                        label = { Text("Shade Name", color = TextMuted) },
                        placeholder = { Text("e.g. 001 Pink", color = TextMuted.copy(alpha = 0.5f)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ChampagneGold,
                            unfocusedBorderColor = BorderSubtle
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Facial Zone Chips
                item {
                    Text(text = "FACIAL ZONE", color = ChampagneGold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(FacialZone.values()) { zone ->
                            val isSel = zone == selectedZone
                            Surface(
                                shape = RoundedCornerShape(9999.dp),
                                color = if (isSel) ChampagneGold else SurfaceMid,
                                border = BorderStroke(1.dp, if (isSel) ChampagneGold else BorderSubtle),
                                modifier = Modifier.clickable { selectedZone = zone }
                            ) {
                                Text(
                                    text = zone.name.replace("_", " "),
                                    color = if (isSel) Color.White else TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                // Price Field
                item {
                    OutlinedTextField(
                        value = retailPriceText,
                        onValueChange = { retailPriceText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        singleLine = true,
                        label = { Text("Retail Price ($)", color = TextMuted) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ChampagneGold,
                            unfocusedBorderColor = BorderSubtle
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Retailer Link
                item {
                    OutlinedTextField(
                        value = affiliateUrl,
                        onValueChange = { affiliateUrl = it },
                        singleLine = true,
                        label = { Text("Direct Retailer Link (Optional)", color = TextMuted) },
                        placeholder = { Text("https://sephora.com/product/...", color = TextMuted.copy(alpha = 0.5f)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ChampagneGold,
                            unfocusedBorderColor = BorderSubtle
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Technique Note
                item {
                    OutlinedTextField(
                        value = techniqueNote,
                        onValueChange = { techniqueNote = it },
                        singleLine = true,
                        label = { Text("Artistry Note (Optional)", color = TextMuted) },
                        placeholder = { Text("e.g. Blended on high temples for editorial lift", color = TextMuted.copy(alpha = 0.5f)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ChampagneGold,
                            unfocusedBorderColor = BorderSubtle
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val resolvedBrand = brand.trim().ifBlank { "Luxury Brand" }
                    val resolvedProduct = productName.trim().ifBlank { "Couture Formulation" }
                    val resolvedShade = shadeName.trim().ifBlank { "Editorial Finish" }
                    val price = retailPriceText.toDoubleOrNull() ?: 32.0
                    val finalUrl = affiliateUrl.trim().ifBlank { "https://sephora.com" }

                    val newTag = ProductTag(
                        id = "tag-${System.currentTimeMillis()}",
                        zone = selectedZone,
                        xPercent = initialXPercent,
                        yPercent = initialYPercent,
                        brand = resolvedBrand,
                        productName = resolvedProduct,
                        shadeName = resolvedShade,
                        shadeHex = "#D4AF37",
                        retailPrice = price,
                        affiliateUrl = finalUrl,
                        muaApproved = true,
                        techniqueNote = techniqueNote.trim().ifBlank { null }
                    )
                    onTagCreated(newTag)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold),
                shape = RoundedCornerShape(9999.dp)
            ) {
                Text("Add Tag ✨", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextMuted)
            }
        },
        containerColor = SurfaceLow
    )
}

// ─── 2. RETROACTIVE MANAGE LOOK TAGS DIALOG ─────────────────────────────────
@Composable
fun ManageLookTagsDialog(
    post: LookPost,
    onDismiss: () -> Unit,
    onSaveTags: (List<ProductTag>) -> Unit
) {
    val context = LocalContext.current
    val currentTags = remember { mutableStateListOf<ProductTag>().apply { addAll(post.tags) } }
    var isAddingTag by remember { mutableStateOf(false) }
    var pendingTapPercentX by remember { mutableFloatStateOf(0.5f) }
    var pendingTapPercentY by remember { mutableFloatStateOf(0.5f) }

    val defaultDrawable = if (post.id.contains("smoky")) R.drawable.look_smoky else R.drawable.look_sunset_glamour
    val photoModel: Any = when {
        post.imageUrl.startsWith("content://") || post.imageUrl.startsWith("file://") -> post.imageUrl
        post.imageUrl.contains("smoky") -> R.drawable.look_smoky
        post.imageUrl.contains("sunset") -> R.drawable.look_sunset_glamour
        post.imageUrl.isNotBlank() && post.imageUrl.startsWith("http") -> post.imageUrl
        else -> defaultDrawable
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            color = NeutralAlabaster,
            border = BorderStroke(1.dp, BorderSubtle)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Top Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = TextPrimary)
                    }
                    Text(
                        text = "MANAGE PRODUCT TAGS",
                        color = ChampagneGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Button(
                        onClick = { onSaveTags(currentTags.toList()) },
                        colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold),
                        shape = RoundedCornerShape(9999.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text("Save ✨", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Tap anywhere on the photo to drop a pin and tag a product:",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Interactive Photo Canvas with Hotspot Pins
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black)
                        .border(1.5.dp, ChampagneGold, RoundedCornerShape(16.dp))
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                pendingTapPercentX = (offset.x / size.width.toFloat()).coerceIn(0.05f, 0.95f)
                                pendingTapPercentY = (offset.y / size.height.toFloat()).coerceIn(0.05f, 0.95f)
                                isAddingTag = true
                            }
                        }
                ) {
                    val boxW = maxWidth
                    val boxH = maxHeight

                    AsyncImage(
                        model = ImageRequest.Builder(context).data(photoModel).crossfade(true).build(),
                        contentDescription = post.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Render current tags with pulsing pins
                    currentTags.forEach { tag ->
                        PulsingProductPin(
                            tag = tag,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset(
                                    x = boxW * tag.xPercent,
                                    y = boxH * tag.yPercent
                                ),
                            onClick = {}
                        )
                    }

                    // Bottom instruction pill
                    Surface(
                        shape = RoundedCornerShape(9999.dp),
                        color = Color.Black.copy(alpha = 0.7f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp)
                    ) {
                        Text(
                            text = "Tap photo to place tag pin",
                            color = ChampagneGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Tag List Header & Manual Add Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "TAGGED FORMULATIONS (${currentTags.size})",
                        color = ChampagneGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    TextButton(onClick = {
                        pendingTapPercentX = 0.5f
                        pendingTapPercentY = 0.5f
                        isAddingTag = true
                    }) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("+ Add Tag", color = ChampagneGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // List of tags with delete button
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (currentTags.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SurfaceLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No products tagged yet. Tap the photo above to drop a pin!",
                                    color = TextMuted,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(16.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }

                    items(currentTags, key = { it.id }) { tag ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = SurfaceLow),
                            border = BorderStroke(1.dp, BorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = ChampagneGold.copy(alpha = 0.15f),
                                    modifier = Modifier.size(36.dp),
                                    contentColor = ChampagneGold
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Sell, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${tag.brand} • ${tag.productName}",
                                        color = TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${tag.shadeName} • $${tag.retailPrice.toInt()} (${tag.zone.name.replace("_", " ")})",
                                        color = TextMuted,
                                        fontSize = 11.sp
                                    )
                                }

                                IconButton(
                                    onClick = { currentTags.remove(tag) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Remove Tag",
                                        tint = Color(0xFFE53935),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal Create Tag Dialog
    if (isAddingTag) {
        CreateProductTagDialog(
            initialXPercent = pendingTapPercentX,
            initialYPercent = pendingTapPercentY,
            onDismiss = { isAddingTag = false },
            onTagCreated = { newTag ->
                currentTags.add(newTag)
                isAddingTag = false
            }
        )
    }
}

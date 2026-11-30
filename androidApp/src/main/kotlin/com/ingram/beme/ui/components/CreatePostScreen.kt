package com.ingram.beme.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.material.icons.filled.Sell
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.ingram.beme.R
import com.ingram.beme.domain.model.FacialZone
import com.ingram.beme.domain.model.ProductTag
import com.ingram.beme.ui.theme.*
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

enum class AspectRatioMode(val label: String, val ratio: Float) {
    PORTRAIT_4_5("4:5 Editorial", 0.80f),
    SQUARE_1_1("1:1 Classic", 1.0f),
    STORY_9_16("9:16 Runway", 0.5625f)
}

data class EditorialPresetPhoto(
    val id: String,
    val name: String,
    val drawableRes: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePostScreen(
    onDismiss: () -> Unit,
    onPublish: (title: String, caption: String, location: String, imageUri: String, aspectRatio: Float, tags: List<ProductTag>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var caption by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("Paris Haute Couture Week") }

    // Presets for quick luxury beauty framing
    val editorialPresets = remember {
        listOf(
            EditorialPresetPhoto("preset_sunset", "Sunset Glamour", R.drawable.look_sunset_glamour),
            EditorialPresetPhoto("preset_smoky", "Midnight Smoky", R.drawable.look_smoky),
            EditorialPresetPhoto("preset_charlotte", "Red Carpet Glow", R.drawable.ad_charlotte),
            EditorialPresetPhoto("preset_sephora", "Studio Radiance", R.drawable.ad_sephora)
        )
    }

    // Active image source: can be Uri from picker or drawable Int
    var activeImageSource by remember { mutableStateOf<Any?>(editorialPresets[0].drawableRes) }
    var loadedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    // Zoom & Crop State
    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    var panOffsetX by remember { mutableFloatStateOf(0f) }
    var panOffsetY by remember { mutableFloatStateOf(0f) }
    var selectedAspectRatio by remember { mutableStateOf(AspectRatioMode.PORTRAIT_4_5) }
    var isCroppedConfirmed by remember { mutableStateOf(false) }
    var croppedImageResultUri by remember { mutableStateOf<String?>(null) }

    // Formulation Tagging State
    val availableFormulations = remember {
        listOf(
            ProductTag(
                id = "tag-rare-joy",
                zone = FacialZone.CHEEKBONES,
                xPercent = 0.65f,
                yPercent = 0.48f,
                brand = "Rare Beauty",
                productName = "Soft Pinch Liquid Blush",
                shadeName = "Joy (Dewy Peach)",
                shadeHex = "#F88379",
                retailPrice = 23.00,
                affiliateUrl = "https://sephora.com/product/rare-beauty-soft-pinch-liquid-blush",
                techniqueNote = "Dabbed on high cheekbones for warmth"
            ),
            ProductTag(
                id = "tag-natasha-bronze",
                zone = FacialZone.EYES,
                xPercent = 0.32f,
                yPercent = 0.38f,
                brand = "Natasha Denona",
                productName = "Bronze Eyeshadow Palette",
                shadeName = "Suntan & Silk Foil",
                shadeHex = "#C68E64",
                retailPrice = 69.00,
                affiliateUrl = "https://sephora.com/product/natasha-denona-bronze-palette",
                techniqueNote = "Parisian bronze cut crease"
            ),
            ProductTag(
                id = "tag-fenty-glow",
                zone = FacialZone.LIPS,
                xPercent = 0.50f,
                yPercent = 0.70f,
                brand = "Fenty Beauty",
                productName = "Gloss Bomb Universal Luminizer",
                shadeName = "Fenty Glow",
                shadeHex = "#B3675A",
                retailPrice = 21.00,
                affiliateUrl = "https://fentybeauty.com/products/gloss-bomb",
                techniqueNote = "High-shine wet reflection on center lip"
            ),
            ProductTag(
                id = "tag-tilbury-flawless",
                zone = FacialZone.BASE_SKIN,
                xPercent = 0.50f,
                yPercent = 0.40f,
                brand = "Charlotte Tilbury",
                productName = "Hollywood Flawless Filter",
                shadeName = "4.5 Medium",
                shadeHex = "#E0AC69",
                retailPrice = 49.00,
                affiliateUrl = "https://charlottetilbury.com",
                techniqueNote = "Subtle dewy red-carpet finish"
            )
        )
    }
    val selectedTags = remember { mutableStateListOf<ProductTag>(availableFormulations[0], availableFormulations[1]) }
    var isAddingCustomTag by remember { mutableStateOf(false) }
    var pendingPinX by remember { mutableFloatStateOf(0.5f) }
    var pendingPinY by remember { mutableFloatStateOf(0.5f) }

    // Decode Bitmap when activeImageSource changes
    LaunchedEffect(activeImageSource) {
        activeImageSource?.let { src ->
            loadedBitmap = loadBitmapFromSource(context, src)
            // Reset crop offsets
            zoomScale = 1.0f
            panOffsetX = 0f
            panOffsetY = 0f
            isCroppedConfirmed = false
            croppedImageResultUri = null
        }
    }

    // Photo Picker launcher
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            activeImageSource = uri
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = NeutralAlabaster
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // ─── TOP ACTION BAR ─────────────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cancel",
                        tint = TextPrimary
                    )
                }

                Text(
                    text = if (!isCroppedConfirmed) "CROP & FRAME" else "EDITORIAL DETAILS",
                    color = ChampagneGold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                )

                Button(
                    onClick = {
                        if (!isCroppedConfirmed) {
                            // Perform Crop
                            val bmp = loadedBitmap
                            if (bmp != null) {
                                val savedUri = cropAndSaveBitmap(
                                    context = context,
                                    sourceBitmap = bmp,
                                    scale = zoomScale,
                                    panXPercent = panOffsetX,
                                    panYPercent = panOffsetY,
                                    targetAspectRatio = selectedAspectRatio.ratio
                                )
                                if (savedUri != null) {
                                    croppedImageResultUri = savedUri
                                    isCroppedConfirmed = true
                                } else {
                                    Toast.makeText(context, "Framing applied", Toast.LENGTH_SHORT).show()
                                    isCroppedConfirmed = true
                                }
                            } else {
                                isCroppedConfirmed = true
                            }
                        } else {
                            // Final Publish
                            val resolvedTitle = title.trim().ifBlank { "Editorial Beauty Creation" }
                            val resolvedCaption = caption.trim().ifBlank {
                                "Curated haute editorial look created for BeMe ✨ Recreated with luxury formulations."
                            }
                            val finalUri = croppedImageResultUri
                                ?: (if (activeImageSource is Uri) activeImageSource.toString() else "look_sunset_glamour")

                            onPublish(
                                resolvedTitle,
                                resolvedCaption,
                                location.trim(),
                                finalUri,
                                selectedAspectRatio.ratio,
                                selectedTags.toList()
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold),
                    shape = RoundedCornerShape(9999.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (!isCroppedConfirmed) "Next →" else "Publish ✨",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            HorizontalDivider(color = BorderSubtle)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // ─── STAGE 1: CROP & ZOOM STUDIO ────────────────────────────
                if (!isCroppedConfirmed) {
                    // Framing canvas
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(selectedAspectRatio.ratio)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.Black)
                            .border(1.5.dp, ChampagneGold.copy(alpha = 0.8f), RoundedCornerShape(20.dp))
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    zoomScale = (zoomScale * zoom).coerceIn(1.0f, 4.0f)
                                    panOffsetX = (panOffsetX + pan.x / 400f).coerceIn(-1.5f, 1.5f)
                                    panOffsetY = (panOffsetY + pan.y / 400f).coerceIn(-1.5f, 1.5f)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        // Image under transform
                        if (loadedBitmap != null) {
                            Image(
                                bitmap = loadedBitmap!!.asImageBitmap(),
                                contentDescription = "Framing Target",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = zoomScale
                                        scaleY = zoomScale
                                        translationX = panOffsetX * 200f
                                        translationY = panOffsetY * 200f
                                    }
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = ChampagneGold)
                            }
                        }

                        // Rule of Thirds Editorial Grid Overlay
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .drawBehind {
                                    val strokeW = 1.dp.toPx()
                                    val gridColor = Color.White.copy(alpha = 0.35f)
                                    // 2 vertical lines
                                    drawLine(gridColor, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), strokeW)
                                    drawLine(gridColor, Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), strokeW)
                                    // 2 horizontal lines
                                    drawLine(gridColor, Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), strokeW)
                                    drawLine(gridColor, Offset(0f, size.height * 2f / 3f), Offset(size.width, size.height * 2f / 3f), strokeW)
                                }
                        )

                        // Live Zoom Pill
                        Surface(
                            shape = RoundedCornerShape(9999.dp),
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                        ) {
                            Text(
                                text = "%.1fx Zoom".format(zoomScale),
                                color = ChampagneGold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Zoom Controls Bar (Slider + Buttons for easy touch/mouse/emulator use)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceLow, RoundedCornerShape(16.dp))
                            .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "Zoom", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = { zoomScale = (zoomScale - 0.25f).coerceIn(1.0f, 4.0f) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Text(text = "－", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = zoomScale,
                            onValueChange = { zoomScale = it },
                            valueRange = 1.0f..4.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = ChampagneGold,
                                activeTrackColor = ChampagneGold,
                                inactiveTrackColor = SurfaceMid
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { zoomScale = (zoomScale + 0.25f).coerceIn(1.0f, 4.0f) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Text(text = "＋", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                        IconButton(
                            onClick = {
                                zoomScale = 1.0f
                                panOffsetX = 0f
                                panOffsetY = 0f
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Refresh, contentDescription = "Reset Framing", tint = ChampagneGold, modifier = Modifier.size(16.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Aspect Ratio Selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AspectRatioMode.values().forEach { mode ->
                            val isSelected = mode == selectedAspectRatio
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) ChampagneGold else SurfaceLow,
                                border = BorderStroke(1.dp, if (isSelected) ChampagneGold else BorderSubtle),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { selectedAspectRatio = mode }
                            ) {
                                Text(
                                    text = mode.label,
                                    color = if (isSelected) Color.White else TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Image Source Choosers
                    Text(
                        text = "SELECT BEAUTY PHOTOGRAPHY",
                        color = ChampagneGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        modifier = Modifier.align(Alignment.Start)
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Device Gallery Picker
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SurfaceLow,
                            border = BorderStroke(1.dp, ChampagneGold),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Choose Photo", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Quick Luxury Editorial Presets
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(editorialPresets) { preset ->
                            val isSelected = activeImageSource == preset.drawableRes
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) ChampagneGold.copy(alpha = 0.15f) else SurfaceLow,
                                border = BorderStroke(1.dp, if (isSelected) ChampagneGold else BorderSubtle),
                                modifier = Modifier
                                    .width(130.dp)
                                    .clickable { activeImageSource = preset.drawableRes }
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Image(
                                        painter = painterResource(id = preset.drawableRes),
                                        contentDescription = preset.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = preset.name,
                                        color = TextPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // ─── STAGE 2: DETAILS & FORMULATIONS ────────────────────

                    // Interactive Cropped Preview Canvas with Live Draggable Pins
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(270.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black)
                            .border(1.5.dp, ChampagneGold, RoundedCornerShape(16.dp))
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    pendingPinX = (offset.x / size.width.toFloat()).coerceIn(0.04f, 0.96f)
                                    pendingPinY = (offset.y / size.height.toFloat()).coerceIn(0.04f, 0.96f)
                                    isAddingCustomTag = true
                                }
                            }
                    ) {
                        val boxW = maxWidth
                        val boxH = maxHeight
                        val density = LocalDensity.current
                        val boxWidthPx = with(density) { maxWidth.toPx() }
                        val boxHeightPx = with(density) { maxHeight.toPx() }
                        val thumbModel: Any = croppedImageResultUri ?: activeImageSource ?: R.drawable.look_sunset_glamour
                        AsyncImage(
                            model = ImageRequest.Builder(context).data(thumbModel).crossfade(true).build(),
                            contentDescription = "Cropped Preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Render DRAGGABLE pins for all selected tags
                        selectedTags.forEach { tag ->
                            DraggableProductPin(
                                tag = tag,
                                containerWidthPx = boxWidthPx,
                                containerHeightPx = boxHeightPx,
                                onPositionChanged = { newX, newY ->
                                    val idx = selectedTags.indexOfFirst { it.id == tag.id }
                                    if (idx != -1) {
                                        selectedTags[idx] = tag.copy(xPercent = newX, yPercent = newY)
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .offset(
                                        x = boxW * tag.xPercent,
                                        y = boxH * tag.yPercent
                                    )
                            )
                        }

                        // Top Row: Info pill & Reframe Button
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(9999.dp),
                                color = Color.Black.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, BorderSubtle)
                            ) {
                                Text(
                                    text = "${selectedAspectRatio.label} • %.1fx Zoom".format(zoomScale),
                                    color = ChampagneGold,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }

                            OutlinedButton(
                                onClick = { isCroppedConfirmed = false },
                                shape = RoundedCornerShape(9999.dp),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.Black.copy(alpha = 0.65f)),
                                border = BorderStroke(1.dp, ChampagneGold),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text("Reframe", color = ChampagneGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        // Bottom tap hint pill
                        Surface(
                            shape = RoundedCornerShape(9999.dp),
                            color = Color.Black.copy(alpha = 0.75f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 10.dp)
                        ) {
                            Text(
                                text = "✨ Touch photo to start tag • Drag pins to reposition",
                                color = SilkIvory,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Title Input
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        singleLine = true,
                        label = { Text("Look Title", color = TextMuted) },
                        placeholder = { Text("e.g. Gilded Golden Hour Radiance", color = TextMuted.copy(alpha = 0.5f)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ChampagneGold,
                            unfocusedBorderColor = BorderSubtle,
                            focusedContainerColor = SurfaceLow,
                            unfocusedContainerColor = SurfaceLow
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Caption / Story Input
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it },
                        minLines = 3,
                        maxLines = 6,
                        label = { Text("Editorial Story & Technique", color = TextMuted) },
                        placeholder = { Text("Describe the formulation layers, lighting, and cut-crease technique...", color = TextMuted.copy(alpha = 0.5f)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ChampagneGold,
                            unfocusedBorderColor = BorderSubtle,
                            focusedContainerColor = SurfaceLow,
                            unfocusedContainerColor = SurfaceLow
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Location Input
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it },
                        singleLine = true,
                        label = { Text("Event / Location", color = TextMuted) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ChampagneGold,
                            unfocusedBorderColor = BorderSubtle,
                            focusedContainerColor = SurfaceLow,
                            unfocusedContainerColor = SurfaceLow
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // Tag Curated Products
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TAG BEAUTY PRODUCTS (${selectedTags.size} pinned)",
                            color = ChampagneGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        TextButton(
                            onClick = {
                                pendingPinX = 0.5f
                                pendingPinY = 0.5f
                                isAddingCustomTag = true
                            }
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("+ Create Custom Tag", color = ChampagneGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Display Custom tags added during this session
                        val customTags = selectedTags.filter { sel -> availableFormulations.none { it.id == sel.id } }
                        customTags.forEach { cTag ->
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = SurfaceLow),
                                border = BorderStroke(1.dp, ChampagneGold),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Sell, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(text = "${cTag.brand} • ${cTag.productName}", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        val zoneName = cTag.zone.name.replace('_', ' ')
                                        Text(text = "${cTag.shadeName} • $${cTag.retailPrice.toInt()} ($zoneName)", color = TextMuted, fontSize = 11.sp)
                                    }
                                    IconButton(
                                        onClick = { selectedTags.remove(cTag) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Remove Tag", tint = Color(0xFFE53935), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }

                        // Display Preset Formulations
                        availableFormulations.forEach { prod ->
                            val isTagSelected = selectedTags.any { it.id == prod.id }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isTagSelected) ChampagneGold.copy(alpha = 0.12f) else SurfaceLow,
                                border = BorderStroke(1.dp, if (isTagSelected) ChampagneGold else BorderSubtle),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (isTagSelected) selectedTags.removeAll { it.id == prod.id }
                                        else selectedTags.add(prod)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(if (isTagSelected) ChampagneGold else Color.Transparent)
                                            .border(1.dp, ChampagneGold, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isTagSelected) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(text = "${prod.brand} • ${prod.productName}", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        Text(text = "${prod.shadeName} • $${prod.retailPrice.toInt()}", color = TextMuted, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Big Publish Button
                    Button(
                        onClick = {
                            val resolvedTitle = title.trim().ifBlank { "Editorial Beauty Creation" }
                            val resolvedCaption = caption.trim().ifBlank {
                                "Curated haute editorial look created for BeMe ✨ Recreated with luxury formulations."
                            }
                            val finalUri = croppedImageResultUri
                                ?: (if (activeImageSource is Uri) activeImageSource.toString() else "look_sunset_glamour")

                            onPublish(
                                resolvedTitle,
                                resolvedCaption,
                                location.trim(),
                                finalUri,
                                selectedAspectRatio.ratio,
                                selectedTags.toList()
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold),
                        shape = RoundedCornerShape(9999.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text(
                            text = "Publish Editorial Look to Feed ✨",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }

    if (isAddingCustomTag) {
        CreateProductTagDialog(
            initialXPercent = pendingPinX,
            initialYPercent = pendingPinY,
            onDismiss = { isAddingCustomTag = false },
            onTagCreated = { newTag ->
                selectedTags.add(newTag)
                isAddingCustomTag = false
                Toast.makeText(context, "Added tag: ${newTag.productName}", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

// ─── HELPER: LOAD BITMAP SAFELY ─────────────────────────────────────────────
private fun loadBitmapFromSource(context: Context, source: Any): Bitmap? {
    return try {
        when (source) {
            is Uri -> {
                context.contentResolver.openInputStream(source)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }
            is String -> {
                if (source.startsWith("file://") || source.startsWith("content://")) {
                    val uri = Uri.parse(source)
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                } else {
                    BitmapFactory.decodeFile(source)
                }
            }
            is Int -> {
                BitmapFactory.decodeResource(context.resources, source)
            }
            else -> null
        }
    } catch (e: Exception) {
        null
    }
}

// ─── HELPER: REAL BITMAP ZOOM & CROP TO CACHE ───────────────────────────────
private fun cropAndSaveBitmap(
    context: Context,
    sourceBitmap: Bitmap,
    scale: Float,
    panXPercent: Float,
    panYPercent: Float,
    targetAspectRatio: Float
): String? {
    return try {
        val srcW = sourceBitmap.width.toFloat()
        val srcH = sourceBitmap.height.toFloat()
        val srcAspect = srcW / srcH

        // Calculate base window matching the target aspect ratio
        val (baseW, baseH) = if (srcAspect > targetAspectRatio) {
            Pair(srcH * targetAspectRatio, srcH)
        } else {
            Pair(srcW, srcW / targetAspectRatio)
        }

        // Apply zoom scale (higher scale shrinks crop window in source)
        val clampedScale = scale.coerceIn(1.0f, 4.0f)
        val cropW = (baseW / clampedScale).coerceAtMost(srcW)
        val cropH = (baseH / clampedScale).coerceAtMost(srcH)

        // Center calculation with pan offset
        val centerX = srcW / 2f - (panXPercent * (srcW / clampedScale) * 0.4f)
        val centerY = srcH / 2f - (panYPercent * (srcH / clampedScale) * 0.4f)

        val left = (centerX - cropW / 2f).toInt().coerceIn(0, (srcW - cropW).toInt().coerceAtLeast(0))
        val top = (centerY - cropH / 2f).toInt().coerceIn(0, (srcH - cropH).toInt().coerceAtLeast(0))
        val w = cropW.toInt().coerceAtMost(sourceBitmap.width - left)
        val h = cropH.toInt().coerceAtMost(sourceBitmap.height - top)

        if (w <= 0 || h <= 0) return null

        val cropped = Bitmap.createBitmap(sourceBitmap, left, top, w, h)
        val cacheFile = File(context.cacheDir, "beme_look_${System.currentTimeMillis()}.jpg")
        FileOutputStream(cacheFile).use { out ->
            cropped.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }
        cacheFile.toURI().toString()
    } catch (e: Exception) {
        null
    }
}

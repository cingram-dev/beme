package com.ingram.beme.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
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
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Sell
import androidx.compose.ui.focus.onFocusChanged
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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



@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePostScreen(
    onDismiss: () -> Unit,
    onPublish: (title: String, caption: String, location: String, imageUri: String, aspectRatio: Float, tags: List<ProductTag>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var title by remember { mutableStateOf("") }
    var caption by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var isLocationFocused by remember { mutableStateOf(false) }

    // Active image source from device gallery (no placeholder images of other people)
    var activeImageSource by remember { mutableStateOf<Any?>(null) }
    var loadedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    // Zoom & Crop State
    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    var panOffsetX by remember { mutableFloatStateOf(0f) }
    var panOffsetY by remember { mutableFloatStateOf(0f) }
    var selectedAspectRatio by remember { mutableStateOf(AspectRatioMode.PORTRAIT_4_5) }
    var isCroppedConfirmed by remember { mutableStateOf(false) }
    var croppedImageResultUri by remember { mutableStateOf<String?>(null) }

    // Formulation Tagging State - starts completely empty with no pre-tagged products
    val selectedTags = remember { mutableStateListOf<ProductTag>() }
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
                    text = if (!isCroppedConfirmed) "CROP & FRAME" else "POST",
                    color = ChampagneGold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                )

                // Spacer to keep title centered (Publish button removed)
                Spacer(modifier = Modifier.size(40.dp))
            }
            HorizontalDivider(color = BorderSubtle)

            val scrollState = rememberScrollState()

            LaunchedEffect(isLocationFocused) {
                if (isLocationFocused) {
                    scrollState.animateScrollTo(scrollState.maxValue)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .imePadding()
                    .verticalScroll(scrollState)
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
                        // Image under transform or clean luxury upload placeholder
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
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = ChampagneGold.copy(alpha = 0.25f),
                                    border = BorderStroke(2.dp, ChampagneGold),
                                    modifier = Modifier.size(72.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.AddPhotoAlternate,
                                            contentDescription = null,
                                            tint = ChampagneGold,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = "Select Photo",
                                    color = Color.White,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                )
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

                    // Select Photo Action Button
                    Button(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SurfaceLow),
                        border = BorderStroke(1.5.dp, ChampagneGold),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = null,
                                tint = ChampagneGold,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Select Photo",
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Next button moved below Select Photo button
                    Button(
                        onClick = {
                            if (loadedBitmap == null) {
                                Toast.makeText(context, "Please select a photo first", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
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
                                } else {
                                    croppedImageResultUri = activeImageSource?.toString()
                                }
                                isCroppedConfirmed = true
                            } else {
                                croppedImageResultUri = activeImageSource?.toString()
                                isCroppedConfirmed = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text(
                            text = "Next",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    // ─── STAGE 2: DETAILS & FORMULATIONS ────────────────────

                    // Top Row: Info pill & Reframe Button (Placed outside canvas so pins can drag anywhere)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(9999.dp),
                            color = SurfaceMid,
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
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = SurfaceLow),
                            border = BorderStroke(1.dp, ChampagneGold),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text("Reframe", color = ChampagneGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Interactive Cropped Preview Canvas with Full Live Draggable Pins
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(290.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black)
                            .border(1.5.dp, ChampagneGold, RoundedCornerShape(16.dp))
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    pendingPinX = (offset.x / size.width.toFloat()).coerceIn(0.005f, 0.995f)
                                    pendingPinY = (offset.y / size.height.toFloat()).coerceIn(0.005f, 0.995f)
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

                        // Render DRAGGABLE pins for all selected tags (centered with -17.dp)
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
                                        x = (boxW * tag.xPercent - 17.dp).coerceAtLeast(0.dp),
                                        y = (boxH * tag.yPercent - 17.dp).coerceAtLeast(0.dp)
                                    )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Bottom tap hint pill (outside canvas)
                    Surface(
                        shape = RoundedCornerShape(9999.dp),
                        color = SurfaceMid,
                        border = BorderStroke(1.dp, BorderSubtle)
                    ) {
                        Text(
                            text = "✨ Touch photo to start tag • Drag pins to reposition",
                            color = SilkIvory,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Title Input
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        singleLine = true,
                        label = { Text("Title", color = TextMuted) },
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

                    // Description Input
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it },
                        minLines = 3,
                        maxLines = 6,
                        label = { Text("Description", color = TextMuted) },
                        placeholder = { Text("Write a description for your look...", color = TextMuted.copy(alpha = 0.5f)) },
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

                    // Location Input with Google Suggestions
                    val googleLocations = remember {
                        listOf(
                            "Paris, France",
                            "Paris Haute Couture Week, Paris, France",
                            "Milan Fashion Week, Milan, Italy",
                            "New York Fashion Week, New York, NY",
                            "London Fashion Week, London, United Kingdom",
                            "Beverly Hills, CA, USA",
                            "Fifth Avenue, New York, NY",
                            "Champs-Élysées, Paris, France",
                            "SoHo Studio, New York, NY",
                            "Tokyo, Japan",
                            "Ginza, Tokyo, Japan",
                            "Miami Beach, FL, USA",
                            "Dubai, United Arab Emirates",
                            "Cannes, France",
                            "Tribeca, New York, NY",
                            "West Hollywood, Los Angeles, CA",
                            "Rodeo Drive, Beverly Hills, CA",
                            "Place Vendôme, Paris, France",
                            "Seoul, South Korea",
                            "Gangnam District, Seoul, South Korea",
                            "Sydney, Australia",
                            "Toronto, Canada",
                            "Rome, Italy",
                            "Madrid, Spain"
                        )
                    }
                    val locationSuggestions = remember(location) {
                        if (location.trim().length >= 1) {
                            googleLocations.filter {
                                it.contains(location.trim(), ignoreCase = true) && !it.equals(location.trim(), ignoreCase = true)
                            }.take(4)
                        } else {
                            emptyList()
                        }
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = location,
                            onValueChange = {
                                location = it
                                isLocationFocused = true
                            },
                            singleLine = true,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Place,
                                    contentDescription = null,
                                    tint = ChampagneGold,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            trailingIcon = {
                                if (location.isNotBlank()) {
                                    IconButton(onClick = { location = "" }) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Clear",
                                            tint = TextMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            },
                            label = { Text("Location", color = TextMuted) },
                            placeholder = { Text("Start typing city or venue...", color = TextMuted.copy(alpha = 0.5f)) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                focusedBorderColor = ChampagneGold,
                                unfocusedBorderColor = BorderSubtle,
                                focusedContainerColor = SurfaceLow,
                                unfocusedContainerColor = SurfaceLow
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { isLocationFocused = it.isFocused }
                        )

                        if (isLocationFocused && locationSuggestions.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = SurfaceLow),
                                border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "SUGGESTED LOCATIONS",
                                            color = ChampagneGold,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.sp
                                        )
                                    }
                                    HorizontalDivider(color = BorderSubtle.copy(alpha = 0.5f))

                                    locationSuggestions.forEachIndexed { index, suggestion ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    location = suggestion
                                                    isLocationFocused = false
                                                    keyboardController?.hide()
                                                }
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Place,
                                                contentDescription = null,
                                                tint = ChampagneGold,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = suggestion,
                                                color = TextPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                        if (index < locationSuggestions.size - 1) {
                                            HorizontalDivider(
                                                color = BorderSubtle.copy(alpha = 0.3f),
                                                modifier = Modifier.padding(horizontal = 12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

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
                            Text("Create Custom Tag", color = ChampagneGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (selectedTags.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = SurfaceLow,
                                border = BorderStroke(1.dp, BorderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Sell,
                                        contentDescription = null,
                                        tint = ChampagneGold.copy(alpha = 0.6f),
                                        modifier = Modifier.size(26.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "No Products Tagged Yet",
                                        color = TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Touch anywhere on your photo above to drop a pinpoint tag, or tap '+ Create Custom Tag'.",
                                        color = TextMuted,
                                        fontSize = 11.sp,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }
                            }
                        } else {
                            selectedTags.forEach { tag ->
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = SurfaceLow),
                                    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.6f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = ChampagneGold.copy(alpha = 0.15f),
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.Sell,
                                                    contentDescription = null,
                                                    tint = ChampagneGold,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${tag.brand} • ${tag.productName}",
                                                color = TextPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            val zoneName = if (tag.zone == FacialZone.PINPOINT) "Pinpoint Placement" else tag.zone.name.replace('_', ' ')
                                            Text(
                                                text = "${tag.shadeName} • $${tag.retailPrice.toInt()} ($zoneName)",
                                                color = TextMuted,
                                                fontSize = 11.sp
                                            )
                                        }
                                        IconButton(
                                            onClick = { selectedTags.remove(tag) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remove Tag",
                                                tint = Color(0xFFE53935),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Primary Post Button
                    Button(
                        onClick = {
                            val resolvedTitle = title.trim().ifBlank { "Editorial Creation" }
                            val resolvedCaption = caption.trim()
                            val finalUri = croppedImageResultUri
                                ?: activeImageSource?.toString() ?: ""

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
                            text = "Post",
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

// ─── HELPER: LOAD BITMAP SAFELY WITH DOWNSAMPLING & EXIF ROTATION ─────────────
private fun loadBitmapFromSource(context: Context, source: Any): Bitmap? {
    return try {
        when (source) {
            is Uri -> {
                // Pass 1: Decode bounds only to prevent OutOfMemoryError on modern phone cameras
                val boundsOptions = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                context.contentResolver.openInputStream(source)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOptions)
                }

                val origW = boundsOptions.outWidth
                val origH = boundsOptions.outHeight
                if (origW <= 0 || origH <= 0) return null

                // Compute inSampleSize so largest dimension is <= 2048px
                val maxDim = 2048
                var sampleSize = 1
                while ((origW / sampleSize) > maxDim || (origH / sampleSize) > maxDim) {
                    sampleSize *= 2
                }

                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }

                val decoded = context.contentResolver.openInputStream(source)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOptions)
                } ?: return null

                // Handle EXIF orientation
                fixOrientation(context, source, decoded)
            }
            is String -> {
                if (source.startsWith("file://") || source.startsWith("content://")) {
                    val uri = Uri.parse(source)
                    loadBitmapFromSource(context, uri)
                } else {
                    val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(source, boundsOptions)
                    val maxDim = 2048
                    var sampleSize = 1
                    while ((boundsOptions.outWidth / sampleSize) > maxDim || (boundsOptions.outHeight / sampleSize) > maxDim) {
                        sampleSize *= 2
                    }
                    val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                    BitmapFactory.decodeFile(source, decodeOptions)
                }
            }
            is Int -> {
                BitmapFactory.decodeResource(context.resources, source)
            }
            else -> null
        }
    } catch (t: Throwable) {
        t.printStackTrace()
        null
    }
}

private fun fixOrientation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
    return try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            val orientation = exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
                else -> return bitmap
            }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } ?: bitmap
    } catch (t: Throwable) {
        bitmap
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
        // Cap resolution at 1600px max dimension for fast upload & low memory
        val finalBmp = if (cropped.width > 1600 || cropped.height > 1600) {
            val ratio = 1600f / maxOf(cropped.width, cropped.height)
            Bitmap.createScaledBitmap(cropped, (cropped.width * ratio).toInt(), (cropped.height * ratio).toInt(), true)
        } else {
            cropped
        }

        val cacheFile = File(context.cacheDir, "beme_look_${System.currentTimeMillis()}.jpg")
        FileOutputStream(cacheFile).use { out ->
            finalBmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
        }
        Uri.fromFile(cacheFile).toString()
    } catch (t: Throwable) {
        t.printStackTrace()
        null
    }
}

package com.ingram.beme.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ingram.beme.R
import com.ingram.beme.ui.theme.*
import kotlinx.coroutines.launch

data class TutorialStep(
    val badge: String,
    val title: String,
    val headline: String,
    val description: String,
    val iconEmoji: String,
    val drawableRes: Int
)

@Composable
fun TutorialScreen(
    initialIsMUA: Boolean = false,
    onCompleteTutorial: (isMUA: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedIsMUA by remember { mutableStateOf(initialIsMUA) }

    val steps = remember {
        listOf(
            TutorialStep(
                badge = "STEP 1 OF 5",
                title = "Profile Preference",
                headline = "Select Your Profile Type",
                description = "Choose how you'd like to experience BeMe. You can change this at any time in your profile.",
                iconEmoji = "✨",
                drawableRes = R.drawable.app_logo
            ),
            TutorialStep(
                badge = "STEP 2 OF 5",
                title = "Curated Beauty Feed",
                headline = "Discover High-Fashion Artistry",
                description = "Immerse yourself in a curated feed of beauty creations from verified makeup artists and creators across the globe.",
                iconEmoji = "✨",
                drawableRes = R.drawable.look_sunset_glamour
            ),
            TutorialStep(
                badge = "STEP 3 OF 5",
                title = "Interactive Hotspot Pins",
                headline = "Tap Facial Zones to Inspect Details",
                description = "Tap the glowing pins placed directly on eyes, cheekbones, lips, and brows to instantly view exact formulations and techniques.",
                iconEmoji = "🔍",
                drawableRes = R.drawable.look_smoky
            ),
            TutorialStep(
                badge = "STEP 4 OF 5",
                title = "Curated Product Links",
                headline = "Curated Products & Direct Retailer Links",
                description = "Discover the exact beauty products used in each creation, with seamless direct links to premier beauty retailers.",
                iconEmoji = "🛍️",
                drawableRes = R.drawable.ad_sephora
            ),
            TutorialStep(
                badge = "STEP 5 OF 5",
                title = "Vanity Shelf & Bookings",
                headline = "Curate Your Personal Holy Grails",
                description = "Save your favorite looks into your bespoke Vanity Shelf, recreate signature glam, and connect with top artists for bookings.",
                iconEmoji = "💄",
                drawableRes = R.drawable.ad_charlotte
            )
        )
    }

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { steps.size }
    )
    val scope = rememberCoroutineScope()
    val currentStep = steps[pagerState.currentPage]
    val isLastStep = pagerState.currentPage == steps.size - 1

    BackHandler(enabled = pagerState.currentPage > 0) {
        scope.launch {
            pagerState.animateScrollToPage(pagerState.currentPage - 1)
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = CaviarObsidian
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Navigation: Step Badge & Skip button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(9999.dp),
                    color = ChampagneGold.copy(alpha = 0.12f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle)
                ) {
                    Text(
                        text = currentStep.badge,
                        color = ChampagneGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                if (!isLastStep) {
                    TextButton(onClick = { onCompleteTutorial(selectedIsMUA) }) {
                        Text(
                            text = "Skip",
                            color = TextMuted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(48.dp))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Horizontal Swipeable Pager for Smooth Slide Transitions
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { pageIndex ->
                if (pageIndex == 0) {
                    // Step 1: Interactive Profile Type Selection during Onboarding
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "CHOOSE YOUR JOURNEY",
                            color = ChampagneGold,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Select Your Profile Type",
                            color = SilkIvory,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "How do you plan to use BeMe? You can switch this at any time in your profile.",
                            color = TextSecondary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        // Beauty Lover Card
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedIsMUA = false },
                            shape = RoundedCornerShape(20.dp),
                            color = if (!selectedIsMUA) SurfaceHigh else SurfaceLow,
                            border = androidx.compose.foundation.BorderStroke(
                                1.5.dp,
                                if (!selectedIsMUA) ChampagneGold else BorderSubtle
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .background(if (!selectedIsMUA) ChampagneGold.copy(alpha = 0.15f) else SurfaceMid),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = "💄", fontSize = 24.sp)
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "Beauty Lover",
                                            color = TextPrimary,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (!selectedIsMUA) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(text = "✓", color = ChampagneGold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = "Discover high-fashion looks, explore exact formulations, and save to Vanity.",
                                        color = TextSecondary,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Makeup Artist Pro Card
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedIsMUA = true },
                            shape = RoundedCornerShape(20.dp),
                            color = if (selectedIsMUA) SurfaceHigh else SurfaceLow,
                            border = androidx.compose.foundation.BorderStroke(
                                1.5.dp,
                                if (selectedIsMUA) ChampagneGold else BorderSubtle
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .background(if (selectedIsMUA) ChampagneGold.copy(alpha = 0.15f) else SurfaceMid),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = "✦", color = ChampagneGold, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "Makeup Artist Pro",
                                            color = TextPrimary,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (selectedIsMUA) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(text = "✓", color = ChampagneGold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = "Showcase your portfolio, tag products, and receive client bookings.",
                                        color = TextSecondary,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val step = steps[pageIndex]
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        // Feature Visual Preview Card
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .clip(RoundedCornerShape(28.dp))
                                .border(1.5.dp, ChampagneGold.copy(alpha = 0.4f), RoundedCornerShape(28.dp))
                                .background(SurfaceMid),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = step.drawableRes),
                                contentDescription = step.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )

                            // Glowing Feature Badge
                            Surface(
                                shape = CircleShape,
                                color = CaviarObsidian.copy(alpha = 0.85f),
                                border = androidx.compose.foundation.BorderStroke(1.5.dp, ChampagneGold),
                                modifier = Modifier
                                    .size(56.dp)
                                    .align(Alignment.BottomEnd)
                                    .padding(12.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(text = step.iconEmoji, fontSize = 20.sp)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Text(
                            text = step.title.uppercase(),
                            color = ChampagneGold,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = step.headline,
                            color = SilkIvory,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            lineHeight = 28.sp
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = step.description,
                            color = TextSecondary,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 20.sp,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }

            // Step Indicator Dots (Interactive tap or swipe sync)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 16.dp)
            ) {
                steps.indices.forEach { index ->
                    val isSelected = index == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(if (isSelected) 24.dp else 6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (isSelected) ChampagneGold else TextMuted.copy(alpha = 0.4f))
                            .clickable {
                                scope.launch {
                                    pagerState.animateScrollToPage(index)
                                }
                            }
                    )
                }
            }

            // Bottom Action Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (pagerState.currentPage > 0) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage - 1)
                            }
                        },
                        shape = RoundedCornerShape(9999.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = SurfaceLow),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) {
                        Text(
                            text = "Back",
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Button(
                    onClick = {
                        if (isLastStep) {
                            onCompleteTutorial(selectedIsMUA)
                        } else {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        }
                    },
                    shape = RoundedCornerShape(9999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold),
                    modifier = Modifier
                        .weight(if (pagerState.currentPage > 0) 1.6f else 1f)
                        .height(52.dp)
                ) {
                    Text(
                        text = if (isLastStep) "Enter BeMe" else "Continue",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}


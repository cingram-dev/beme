package com.ingram.beme.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.ingram.beme.R
import com.ingram.beme.domain.model.InlineAd
import com.ingram.beme.ui.theme.*

@Composable
fun InlineAdCard(
    ad: InlineAd,
    onAdClicked: (InlineAd) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val logoRequest = androidx.compose.runtime.remember(ad.sponsorLogoUrl) {
        ImageRequest.Builder(context)
            .data(ad.sponsorLogoUrl)
            .crossfade(true)
            .placeholder(R.drawable.app_logo)
            .error(R.drawable.app_logo)
            .fallback(R.drawable.app_logo)
            .build()
    }

    val adDrawable = androidx.compose.runtime.remember(ad.id) {
        if (ad.id.contains("charlotte")) R.drawable.ad_charlotte else R.drawable.ad_sephora
    }

    val creativeRequest = androidx.compose.runtime.remember(ad.creativeImageUrl, adDrawable) {
        ImageRequest.Builder(context)
            .data(ad.creativeImageUrl)
            .crossfade(true)
            .placeholder(adDrawable)
            .error(adDrawable)
            .fallback(adDrawable)
            .build()
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onAdClicked(ad) },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceLow),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle)
    ) {
        Column {
            // 1. Sponsored Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = logoRequest,
                    contentDescription = ad.sponsorName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .border(1.dp, ChampagneGold.copy(alpha = 0.5f), CircleShape)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ad.sponsorName,
                        color = SilkIvory,
                        fontSize = 14.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                    )
                    Text(
                        text = "Official Brand Partner",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
                // Ad/Sponsored Pill Badge
                Surface(
                    shape = RoundedCornerShape(9999.dp),
                    color = ChampagneGold.copy(alpha = 0.12f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = ad.badgeLabel.uppercase(),
                        color = ChampagneGold,
                        fontSize = 10.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // 2. Ad Visual Creative
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(ad.creativeAspectRatio)
                    .background(Color.Black)
            ) {
                AsyncImage(
                    model = creativeRequest,
                    contentDescription = ad.headline,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Native Network Indicator
                if (ad.isNativeAdMob) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 8.dp),
                        color = Color.Black.copy(alpha = 0.65f),
                        modifier = Modifier.align(Alignment.BottomEnd)
                    ) {
                        Text(
                            text = "AdMob",
                            color = TextMuted,
                            fontSize = 9.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // 3. Ad Details & CTA Button
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = ad.headline,
                    color = SilkIvory,
                    fontSize = 16.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = ad.bodyText,
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = { onAdClicked(ad) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold),
                    shape = RoundedCornerShape(9999.dp)
                ) {
                    Text(
                        text = ad.ctaText.replace("→", "").replace("->", "").trim(),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                    )
                }
            }
        }
    }
}

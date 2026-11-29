package com.ingram.beme.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ingram.beme.domain.model.ProductTag
import com.ingram.beme.ui.theme.*

@Composable
fun ProductTagSheet(
    tags: List<ProductTag>,
    totalBundlePrice: Double,
    onShopCompleteLook: () -> Unit,
    onBuyDirect: (ProductTag) -> Unit,
    onAddToVanity: (ProductTag) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(SurfaceLow)
            .padding(20.dp)
    ) {
        // Drag Handle
        Box(
            modifier = Modifier
                .width(40.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(TextMuted)
                .align(Alignment.CenterHorizontally)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Curated Products Breakdown",
            color = SilkIvory,
            fontSize = 20.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
        )
        Text(
            text = "Curated Formulations • ${tags.size} Products",
            color = TextMuted,
            fontSize = 12.sp
        )

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier.weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(tags) { tag ->
                ProductTagItemRow(
                    tag = tag,
                    onBuyDirect = { onBuyDirect(tag) },
                    onAddToVanity = { onAddToVanity(tag) }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Sticky Bottom Bundle Bar
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = SurfaceMid,
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Complete Look Bundle",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "$${totalBundlePrice.toInt()}.00",
                        color = ChampagneGold,
                        fontSize = 18.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                    )
                }
                Button(
                    onClick = onShopCompleteLook,
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold),
                    shape = RoundedCornerShape(9999.dp)
                ) {
                    Text(
                        text = "Shop Look",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun ProductTagItemRow(
    tag: ProductTag,
    onBuyDirect: () -> Unit,
    onAddToVanity: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceMid),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Color swatch
                val swatchColor = try {
                    Color(android.graphics.Color.parseColor(tag.shadeHex))
                } catch (e: Exception) {
                    ChampagneGold
                }
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = tag.brand.uppercase(),
                    color = ChampagneGold,
                    fontSize = 11.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "$${tag.retailPrice.toInt()}",
                    color = SilkIvory,
                    fontSize = 15.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = tag.productName,
                color = SilkIvory,
                fontSize = 14.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
            )
            Text(
                text = "Shade: ${tag.shadeName}",
                color = TextSecondary,
                fontSize = 12.sp
            )

            tag.techniqueNote?.let { note ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "MUA Note: \"$note\"",
                    color = TextMuted,
                    fontSize = 11.sp,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onBuyDirect,
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold),
                    shape = RoundedCornerShape(9999.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Buy Direct",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = onAddToVanity,
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                    shape = RoundedCornerShape(9999.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "+ Vanity",
                        color = SilkIvory,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

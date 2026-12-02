package com.FreeRave.shredzilla.screens.pro

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.pro.SupportTip
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassFootnote
import com.FreeRave.shredzilla.ui.glass.GlassSubpageScaffold
import com.FreeRave.shredzilla.ui.glass.glassSurface
import com.FreeRave.shredzilla.ui.theme.glass

/**
 * Tips only: a pre-workout shot, a protein scoop or a creatine tub. They thank the developer and
 * add a Supporter badge; Pro has its own page.
 */
@Composable
fun SupportScreen(
    supporterTips: Int,
    prices: Map<String, String>,
    onBuy: (productId: String) -> Unit,
    onOpenPro: () -> Unit,
    onBack: () -> Unit,
) {
    val palette = MaterialTheme.glass
    GlassSubpageScaffold(title = AppText.text(R.string.text_support_the_developer), onBack = onBack) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(palette)
                .background(Brush.verticalGradient(listOf(SupporterPink.copy(alpha = 0.16f), Color.Transparent)))
                .padding(vertical = 26.dp, horizontal = 20.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(SupporterPink.copy(alpha = 0.18f))
            ) {
                Icon(Icons.Filled.Favorite, contentDescription = null, tint = SupporterPink, modifier = Modifier.size(38.dp))
            }
            Text(
                if (supporterTips > 0) AppText.text(R.string.text_thank_you_for_the_fuel) else AppText.text(R.string.text_fuel_the_developer),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                color = palette.content,
                textAlign = TextAlign.Center
            )
            Text(
                if (supporterTips > 0) AppText.text(R.string.tips_sent, supporterTips)
                else AppText.text(R.string.text_dotshredzilla_is_built_by_one_person_with_no_forced_ads_a_tip_kee),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.contentMuted,
                textAlign = TextAlign.Center
            )
            if (supporterTips > 0) SupporterBadge()
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text(AppText.text(R.string.text_pick_a_tip), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.content)
            SupportTip.entries.forEach { tip ->
                TipRow(tip, price = prices[tip.productId] ?: tip.fallbackPrice, onClick = { onBuy(tip.productId) })
            }
            Text(
                AppText.text(R.string.text_tips_can_be_sent_as_often_as_you_like_each_one_adds_to_your_suppo),
                style = MaterialTheme.typography.bodySmall,
                color = palette.contentMuted
            )
        }

        Text(
            AppText.text(R.string.text_looking_for_pro_features_see_dotshredzilla_pro),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = palette.accent,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onOpenPro)
                .padding(12.dp)
        )
        GlassFootnote(AppText.text(R.string.text_payments_are_handled_by_google_play_tips_are_optional_thank_yous))
        Spacer(Modifier.height(8.dp))
    }
}

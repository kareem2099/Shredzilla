package com.FreeRave.shredzilla.screens.pro

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.Blender
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import android.widget.Toast
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.delay
import com.FreeRave.shredzilla.pro.AdBlock
import com.FreeRave.shredzilla.pro.AdHours
import com.FreeRave.shredzilla.pro.AdTimeBank
import com.FreeRave.shredzilla.pro.ProCatalog
import com.FreeRave.shredzilla.pro.ProCrown
import com.FreeRave.shredzilla.pro.ProGold
import com.FreeRave.shredzilla.pro.ProPill
import com.FreeRave.shredzilla.pro.ProSource
import com.FreeRave.shredzilla.pro.RewardedAds
import com.FreeRave.shredzilla.pro.SupportTip
import com.FreeRave.shredzilla.pro.findActivity
import com.FreeRave.shredzilla.pro.formatRemaining
import com.FreeRave.shredzilla.pro.rememberTickingNow
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassDefaults
import com.FreeRave.shredzilla.ui.glass.GlassFootnote
import com.FreeRave.shredzilla.ui.glass.GlassPrimaryButton
import com.FreeRave.shredzilla.ui.glass.GlassSubpageScaffold
import com.FreeRave.shredzilla.ui.glass.glassSurface
import com.FreeRave.shredzilla.ui.theme.glass

private data class ProFeature(val icon: ImageVector, val title: String, val text: String)

private val proFeatures: List<ProFeature> get() = listOf(
    ProFeature(Icons.Filled.AccessibilityNew, AppText.text(R.string.pro_feature_heatmap_title), AppText.text(R.string.pro_feature_heatmap_text)),
    ProFeature(Icons.Filled.SelfImprovement, AppText.text(R.string.pro_feature_deload_title), AppText.text(R.string.pro_feature_deload_text)),
    ProFeature(Icons.Filled.Medication, AppText.text(R.string.pro_feature_supplements_title), AppText.text(R.string.pro_feature_supplements_text)),
    ProFeature(Icons.Filled.Whatshot, AppText.text(R.string.pro_feature_warmup_title), AppText.text(R.string.pro_feature_warmup_text)),
    ProFeature(Icons.Filled.Timer, AppText.text(R.string.pro_feature_custom_rest_title), AppText.text(R.string.pro_feature_custom_rest_text)),
    ProFeature(Icons.Filled.MilitaryTech, AppText.text(R.string.pro_feature_standards_title), AppText.text(R.string.pro_feature_standards_text)),
    ProFeature(Icons.Filled.Download, AppText.text(R.string.pro_feature_wrapped_export_title), AppText.text(R.string.pro_feature_wrapped_export_text)),
    ProFeature(Icons.Filled.Psychology, AppText.text(R.string.text_next_set_coach), AppText.text(R.string.text_your_next_weight_and_reps_from_your_last_session_in_the_app_and_o)),
    ProFeature(Icons.AutoMirrored.Filled.CompareArrows, AppText.text(R.string.text_last_time_comparison), AppText.text(R.string.text_2_reps_1_plate_and_last_session_s_sets_in_workout_mode_and_its_no)),
    ProFeature(Icons.Filled.Straighten, AppText.text(R.string.text_body_insights), AppText.text(R.string.text_trend_charts_and_what_your_weight_and_waist_changes_mean)),
    ProFeature(Icons.Filled.AutoGraph, AppText.text(R.string.text_advanced_stats), AppText.text(R.string.text_sets_per_muscle_each_week_estimated_1rm_volume_and_training_time)),
    ProFeature(Icons.Filled.NotificationsActive, AppText.text(R.string.text_workout_notification_styles), AppText.text(R.string.text_rest_focus_and_a_progress_bar_across_your_workout_a_live_status_b)),
    ProFeature(Icons.Filled.Palette, AppText.text(R.string.text_accent_themes), AppText.text(R.string.text_inferno_ocean_gold_and_volt_on_top_of_your_profile_colors)),
    ProFeature(Icons.Filled.Share, AppText.text(R.string.text_share_card_styles), AppText.text(R.string.text_midnight_and_accent_looks_for_your_workout_summaries)),
)

/**
 * The Pro page: buy Pro for life, earn Pro hours with optional ads, or send a tip.
 * Everything that's free stays free; this page is the only place ads ever appear.
 */
@Composable
fun ProScreen(
    proSource: ProSource,
    adTimeBank: AdTimeBank,
    supporterTips: Int,
    prices: Map<String, String>,
    storeAvailable: Boolean,
    onBuy: (productId: String) -> Unit,
    onRestore: () -> Unit,
    /** Firebase uid the server credits the ad hour to. */
    userId: String?,
    /** Decides which ads may be shown; see [com.FreeRave.shredzilla.pro.AdConsent]. */
    userAge: Int? = null,
    onBack: () -> Unit,
    onOpenSupport: () -> Unit = {},
) {
    val palette = MaterialTheme.glass
    val now = rememberTickingNow()
    DisposableEffect(Unit) { onDispose { RewardedAds.cancelPending() } }

    GlassSubpageScaffold(title = AppText.text(R.string.text_dotshredzilla_pro), onBack = onBack) {
        HeroCard(proSource, adTimeBank.remainingMillis(now), supporterTips)

        GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(AppText.text(R.string.text_what_pro_adds), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.content)
            proFeatures.forEach { FeatureRow(it, unlocked = proSource != ProSource.NONE) }
            Text(
                AppText.text(R.string.text_logging_lists_programs_workout_mode_supersets_logging_from_the_lo),
                style = MaterialTheme.typography.bodySmall,
                color = palette.contentMuted
            )
        }

        if (proSource == ProSource.LIFETIME) {
            OwnedCard()
        } else {
            LifetimeCard(price = prices[ProCatalog.PRO_LIFETIME] ?: ProCatalog.PRO_FALLBACK_PRICE, storeAvailable, onBuy = { onBuy(ProCatalog.PRO_LIFETIME) })
            AdTimeCard(adTimeBank, now, userId, userAge)
        }

        SupportLinkCard(onOpenSupport)

        Text(
            AppText.text(R.string.text_restore_purchases),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = palette.accent,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onRestore)
                .padding(12.dp)
        )
        GlassFootnote(
            AppText.text(R.string.text_payments_are_handled_by_google_play_pro_for_life_belongs_to_your) +
                AppText.text(R.string.text_ad_hours_are_confirmed_with_google_and_added_to_your_dotshredzill, ProCatalog.MAX_ADS_PER_DAY)
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun HeroCard(source: ProSource, remainingMillis: Long, supporterTips: Int) {
    val palette = MaterialTheme.glass
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(palette)
            .background(Brush.verticalGradient(listOf(ProGold[1].copy(alpha = 0.16f), Color.Transparent)))
            .padding(vertical = 26.dp, horizontal = 20.dp)
    ) {
        ProCrown()
        Text(
            when (source) {
                ProSource.LIFETIME -> AppText.text(R.string.text_you_re_pro_for_life)
                ProSource.AD_TIME -> AppText.text(R.string.text_pro_is_on)
                ProSource.NONE -> AppText.text(R.string.text_train_smarter_with_pro)
            },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Black,
            color = palette.content,
            textAlign = TextAlign.Center
        )
        when (source) {
            ProSource.AD_TIME -> AnimatedContent(targetState = formatRemaining(remainingMillis), label = "proLeft") { left ->
                Text(AppText.text(R.string.text_value_left, left), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ProGold[2])
            }
            ProSource.LIFETIME -> Text(AppText.text(R.string.text_every_pro_feature_now_and_in_future_updates), style = MaterialTheme.typography.bodyMedium, color = palette.contentMuted, textAlign = TextAlign.Center)
            ProSource.NONE -> Text(AppText.text(R.string.text_a_coach_in_your_pocket_insights_from_your_body_data_and_stats_tha), style = MaterialTheme.typography.bodyMedium, color = palette.contentMuted, textAlign = TextAlign.Center)
        }
        if (supporterTips > 0) SupporterBadge()
    }
}

@Composable
fun SupporterBadge(modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xFFFF4F7B).copy(alpha = 0.16f))
            .border(1.dp, Color(0xFFFF4F7B).copy(alpha = 0.5f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Icon(Icons.Filled.Favorite, contentDescription = null, tint = Color(0xFFFF4F7B), modifier = Modifier.size(14.dp))
        Text(AppText.text(R.string.text_supporter), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color(0xFFFF4F7B))
    }
}

@Composable
private fun FeatureRow(feature: ProFeature, unlocked: Boolean) {
    val palette = MaterialTheme.glass
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(palette.accentGradient.map { it.copy(alpha = 0.22f) }))
        ) {
            Icon(feature.icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(feature.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = palette.content)
            Text(feature.text, style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
        }
        if (unlocked) Icon(Icons.Filled.CheckCircle, contentDescription = AppText.text(R.string.text_unlocked), tint = ProGold[1], modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun LifetimeCard(price: String, storeAvailable: Boolean, onBuy: () -> Unit) {
    val palette = MaterialTheme.glass
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(palette)
            .border(1.5.dp, Brush.linearGradient(ProGold), GlassDefaults.CardShape)
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                ProPill(text = AppText.text(R.string.text_best))
                Text(price, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = palette.content)
            }
            Text(AppText.text(R.string.text_pro_for_life), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = palette.content)
            Text(AppText.text(R.string.text_one_payment_no_subscription_no_renewals), style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
        }
        GoldButton(text = AppText.text(R.string.text_get_pro_for_value, price), onClick = onBuy)
        if (!storeAvailable) {
            Text(AppText.text(R.string.text_connecting_to_google_play), style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
        }
    }
}

@Composable
private fun GoldButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(GlassDefaults.ButtonHeight)
            .clip(GlassDefaults.ControlShape)
            .background(Brush.horizontalGradient(ProGold))
            .clickable(onClick = onClick)
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(0xFF2A1A00))
    }
}

@Composable
private fun OwnedCard() {
    val palette = MaterialTheme.glass
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = ProGold[1], modifier = Modifier.size(28.dp))
            Column {
                Text(AppText.text(R.string.text_pro_for_life_is_yours), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.content)
                Text(AppText.text(R.string.text_thank_you_for_backing_dotshredzilla_no_ads_nothing_to_renew), style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
            }
        }
    }
}

/** Ad hours: a bank of up to 8 one-hour cells, filling as ads are watched and draining in real time. */
@Composable
private fun AdTimeCard(bank: AdTimeBank, now: Long, userId: String?, userAge: Int?) {
    val palette = MaterialTheme.glass
    val context = LocalContext.current
    val block = AdHours.blockReason(bank, now)
    val adsInWindow = bank.adsInWindow(now)
    var playing by remember { mutableStateOf(false) }
    // The server adds the hour after AdMob's callback; wait for the account to show it
    var awaitingFrom by remember { mutableStateOf<Long?>(null) }
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(bank.untilMillis, awaitingFrom) {
        val from = awaitingFrom ?: return@LaunchedEffect
        if (bank.untilMillis > from) {
            awaitingFrom = null
            slow = false
            Toast.makeText(context, AppText.text(R.string.text_value_hour_of_pro, ProCatalog.HOURS_PER_AD), Toast.LENGTH_SHORT).show()
        }
    }
    LaunchedEffect(awaitingFrom) {
        if (awaitingFrom == null) return@LaunchedEffect
        delay(20_000)
        slow = true
    }
    val hoursBanked = bank.remainingMillis(now) / 3_600_000f

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Filled.PlayCircle, contentDescription = null, tint = palette.accent, modifier = Modifier.size(30.dp))
            Column(Modifier.weight(1f)) {
                Text(AppText.text(R.string.text_watch_an_ad_get_an_hour), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.content)
                Text(
                    AppText.text(R.string.text_each_ad_adds_value_hour_of_pro_bank_up_to_value_hours, ProCatalog.HOURS_PER_AD, ProCatalog.MAX_BANKED_HOURS),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.contentMuted
                )
            }
        }
        TimeBankMeter(hoursBanked)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (hoursBanked > 0f) AppText.text(R.string.text_value_banked, formatRemaining(bank.remainingMillis(now))) else AppText.text(R.string.text_nothing_banked_yet),
                style = MaterialTheme.typography.labelLarge,
                color = palette.content,
                modifier = Modifier.weight(1f)
            )
            Text(AppText.text(R.string.text_value_value_in_24h, adsInWindow, ProCatalog.MAX_ADS_PER_DAY), style = MaterialTheme.typography.labelLarge, color = palette.contentMuted)
        }
        val adLoading = RewardedAds.loadState == RewardedAds.LoadState.LOADING
        GlassPrimaryButton(
            text = when {
                awaitingFrom != null -> AppText.text(R.string.text_adding_your_hour)
                block == AdBlock.DAILY_LIMIT -> bank.nextAdAllowedAt(now)
                    ?.let { AppText.text(R.string.text_next_ad_at_value, DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(it))) }
                    ?: AppText.text(R.string.text_daily_limit_reached)
                block == AdBlock.BANK_FULL -> AppText.text(R.string.text_bank_full_enjoy_your_pro_time)
                RewardedAds.loadState == RewardedAds.LoadState.FAILED -> AppText.text(R.string.text_no_ad_available_tap_to_retry)
                adLoading -> AppText.text(R.string.text_loading_ad)
                else -> AppText.text(R.string.text_watch_ad_value_hour, ProCatalog.HOURS_PER_AD)
            },
            enabled = userId != null && awaitingFrom == null && block == null && !playing,
            loading = playing || awaitingFrom != null,
            onClick = {
                val activity = context.findActivity() ?: return@GlassPrimaryButton
                val uid = userId ?: return@GlassPrimaryButton
                playing = true
                val before = bank.untilMillis
                RewardedAds.watch(activity, uid, userAge, onRewarded = { awaitingFrom = before }, onClosed = { playing = false })
            }
        )
        if (slow && awaitingFrom != null) {
            Text(
                AppText.text(R.string.text_google_is_still_confirming_the_ad_your_hour_will_appear_here_as_s),
                style = MaterialTheme.typography.bodySmall,
                color = palette.contentMuted
            )
        }
        // AdMob only runs after this tap, and the user should know what that means before it
        Text(AppText.text(R.string.ad_privacy_note), style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
        if (adLoading && block == null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(strokeWidth = 2.dp, color = palette.contentMuted, modifier = Modifier.size(12.dp))
                Text(AppText.text(R.string.text_getting_an_ad_ready), style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
            }
        }
    }
}

@Composable
private fun TimeBankMeter(hoursBanked: Float) {
    val palette = MaterialTheme.glass
    val animated by animateFloatAsState(hoursBanked, tween(700), label = "bank")
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
        repeat(ProCatalog.MAX_BANKED_HOURS) { i ->
            val fill = (animated - i).coerceIn(0f, 1f)
            Box(
                Modifier
                    .weight(1f)
                    .height(14.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(palette.content.copy(alpha = 0.08f))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(fill)
                        .height(14.dp)
                        .background(Brush.horizontalGradient(ProGold))
                )
            }
        }
    }
}

/** A one-line way to the separate Support page; tips live there, not on the Pro page. */
@Composable
private fun SupportLinkCard(onClick: () -> Unit) {
    val palette = MaterialTheme.glass
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(palette, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Icon(Icons.Filled.Favorite, contentDescription = null, tint = SupporterPink, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(AppText.text(R.string.text_support_the_developer), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = palette.content)
            Text(AppText.text(R.string.text_send_a_tip_and_get_a_supporter_badge), style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.contentMuted)
    }
}

internal val SupporterPink = Color(0xFFFF4F7B)

internal val SupportTip.icon: ImageVector
    get() = when (this) {
        SupportTip.PRE_WORKOUT -> Icons.Filled.Bolt
        SupportTip.PROTEIN -> Icons.Filled.Blender
        SupportTip.CREATINE -> Icons.Filled.Inventory2
    }

internal val SupportTip.tint: Color
    get() = when (this) {
        SupportTip.PRE_WORKOUT -> Color(0xFFFF7A45)
        SupportTip.PROTEIN -> Color(0xFF4FC3F7)
        SupportTip.CREATINE -> Color(0xFFB388FF)
    }

@Composable
internal fun TipRow(tip: SupportTip, price: String, onClick: () -> Unit) {
    val palette = MaterialTheme.glass
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(palette, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(tip.tint.copy(alpha = 0.18f))
        ) {
            Icon(tip.icon, contentDescription = null, tint = tip.tint, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(tip.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = palette.content)
            Text(tip.blurb, style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
        }
        Text(
            price,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = palette.onAccent,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(palette.accentGradient))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

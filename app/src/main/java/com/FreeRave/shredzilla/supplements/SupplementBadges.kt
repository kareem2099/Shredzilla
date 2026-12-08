package com.FreeRave.shredzilla.supplements

import androidx.compose.runtime.Composable
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.badges.*
import com.FreeRave.shredzilla.localization.AppText

internal fun supplementBadges(plan: Planner): List<BadgeStatus> {
    val days = plan.entries.filter { it.taken }.sortedBy { it.at }.distinctBy { it.dose.day }
    return listOf(1 to R.string.sup_first,7 to R.string.sup_week,30 to R.string.sup_month).map { (goal,title) ->
        val tier = when (goal) { 1 -> BadgeTier.BRONZE; 7 -> BadgeTier.SILVER; else -> BadgeTier.GOLD }
        val badge = Badge("supplement_$goal",AppText.text(title),AppText.text(R.string.sup_badge_detail,goal),
            "💊",BadgeCategory.CONSISTENCY,tier,goal)
        BadgeStatus(badge,days.size,days.getOrNull(goal-1)?.at)
    }
}
@Composable internal fun accountSupplementBadges(uid: String?): List<BadgeStatus> =
    if (uid == null) emptyList() else supplementBadges(rememberPlanner(uid).second)

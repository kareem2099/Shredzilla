package com.FreeRave.shredzilla.localization

import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.badges.Badge
import com.FreeRave.shredzilla.badges.FOUNDING
import com.FreeRave.shredzilla.models.workoutPrograms

/** Program-generated names are stored in English so changing language never changes identity. */
fun workoutListText(name: String): String {
    for (program in workoutPrograms) {
        for (day in program.days) {
            if (name == "${program.shortName} · ${day.name}") {
                return "${catalogText(program.shortName)} · ${catalogText(day.name)}"
            }
        }
    }
    return name
}

val Badge.localizedTitle: String
    get() = when {
        id == FOUNDING && title.contains('#') -> AppText.text(R.string.founding_number, title.substringAfter('#'))
        id.startsWith("club_") -> {
            val parts = title.split(' ')
            AppText.text(R.string.strength_club, parts[0], parts[1])
        }
        else -> catalogText(title)
    }

val Badge.localizedDescription: String
    get() = if (id.startsWith("club_")) {
        val parts = title.split(' ')
        AppText.text(R.string.strength_club_description, parts[0], parts[1])
    } else catalogText(description)

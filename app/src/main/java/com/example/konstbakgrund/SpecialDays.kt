package com.example.konstbakgrund

import java.util.Calendar

data class ActiveSpecialDay(
    val id: String,
    val label: String,
    val query: String? = null,
    val accession: String? = null
)

/** Fördefinierade specialdagar. Rörliga högtider räknas ut för rätt år. */
val PREDEFINED_SPECIAL_DAYS: List<SpecialDayRule> = listOf(
    SpecialDayRule("christmas", "Jul", 12, 24, query = "nativity"),
    SpecialDayRule("newyear", "Nyår", 1, 1, query = "new year"),
    SpecialDayRule("easter", "Påsk", 0, 0, movable = "easter", query = "resurrection"),
    SpecialDayRule("midsummer", "Midsommar", 0, 0, movable = "midsummer", query = "midsummer"),
    SpecialDayRule("valentine", "Alla hjärtans dag", 2, 14, query = "lovers"),
    SpecialDayRule("halloween", "Halloween", 10, 31, query = "witch"),
    SpecialDayRule("nationalday", "Sveriges nationaldag", 6, 6, query = "sweden"),
    SpecialDayRule("museumday", "Internationella museidagen", 5, 18, query = "museum"),
    SpecialDayRule("spring", "Vårdagjämning", 3, 20, query = "spring"),
    SpecialDayRule("autumn", "Höstdagjämning", 9, 22, query = "autumn")
)

fun specialDayRuleDate(rule: SpecialDayRule, year: Int): Pair<Int, Int>? {
    return when (rule.movable) {
        "easter" -> easterSunday(year)
        "midsummer" -> midsummerEve(year)
        null -> rule.month to rule.day
        else -> null
    }
}

/** Hittar aktiv specialdag för datumnyckeln (ÅÅÅÅ-MM-DD) utifrån inställningar. */
fun activeSpecialDay(dateKey: String, settings: AppSettings): ActiveSpecialDay? {
    val cal = calendarFromDateKey(dateKey) ?: return null
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH) + 1
    val day = cal.get(Calendar.DAY_OF_MONTH)

    // Personliga dagar har företräde framför fördefinierade.
    val personal = parsePersonalDays(settings.personalDaysJson).firstOrNull {
        it.month == month && it.day == day && (it.year == null || it.year == year)
    }
    if (personal != null) {
        return ActiveSpecialDay(
            id = personal.id,
            label = personal.label,
            query = personal.query ?: if (personal.accession == null) "painting" else null,
            accession = personal.accession
        )
    }

    val rule = PREDEFINED_SPECIAL_DAYS.firstOrNull { r ->
        if (r.id in settings.disabledSpecialDays) return@firstOrNull false
        val date = specialDayRuleDate(r, year) ?: return@firstOrNull false
        date.first == month && date.second == day
    } ?: return null
    return ActiveSpecialDay(rule.id, rule.label, rule.query, rule.accession)
}

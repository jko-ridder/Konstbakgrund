package com.example.konstbakgrund

import java.util.Calendar
import java.util.Random

data class ActiveSpecialDay(
    val id: String,
    val label: String,
    val query: String? = null,
    val accession: String? = null,
    /** Flera teman, t.ex. för födelsedag. Ett väljs ut deterministiskt per datum och källa. */
    val queries: List<String> = emptyList(),
    val isPersonal: Boolean = false,
    val preset: String? = null
) {
    fun searchQueries(): List<String> =
        if (queries.isNotEmpty()) queries.map(String::trim).filter(String::isNotBlank).distinct()
        else listOfNotNull(query?.trim()?.takeIf(String::isNotBlank))
}

data class SpecialDayGreeting(val title: String, val message: String)

data class SpecialDayPreset(
    val id: String,
    val label: String,
    val description: String,
    val queries: List<String>
)

/** Förvalda teman för personliga dagar där användaren bara anger datum. */
val SPECIAL_DAY_PRESETS: List<SpecialDayPreset> = listOf(
    SpecialDayPreset(
        id = "birthday",
        label = "Födelsedag",
        description = "Firande, fest och blommor",
        queries = listOf("birthday", "celebration", "party", "flowers", "children")
    )
)

fun specialDayPreset(id: String?): SpecialDayPreset? =
    SPECIAL_DAY_PRESETS.firstOrNull { it.id == id }

/**
 * Returnerar förvalt tema-id för en personlig dag.
 * Äldre personliga dagar utan egen sökfras/objekt-ID får födelsedagstemat automatiskt.
 */
fun personalDayPresetId(day: PersonalDay): String? =
    specialDayPreset(day.preset)?.id
        ?: if (day.preset == null && day.query == null && day.accession == null) "birthday" else null

/** Roterar temalistan utifrån en deterministisk slump så samma datum/källa ger samma val. */
fun specialQueriesInOrder(special: ActiveSpecialDay, random: Random): List<String> {
    val queries = special.searchQueries()
    if (queries.size <= 1) return queries
    val start = random.nextInt(queries.size)
    return queries.drop(start) + queries.take(start)
}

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
        val preset = personalDayPresetId(personal)?.let(::specialDayPreset)
        if (preset != null && personal.query == null && personal.accession == null) {
            return ActiveSpecialDay(
                id = personal.id,
                label = personal.label,
                queries = preset.queries,
                isPersonal = true,
                preset = preset.id
            )
        }
        return ActiveSpecialDay(
            id = personal.id,
            label = personal.label,
            query = personal.query ?: if (personal.accession == null) "painting" else null,
            accession = personal.accession,
            isPersonal = true
        )
    }

    val rule = PREDEFINED_SPECIAL_DAYS.firstOrNull { r ->
        if (r.id in settings.disabledSpecialDays) return@firstOrNull false
        val date = specialDayRuleDate(r, year) ?: return@firstOrNull false
        date.first == month && date.second == day
    } ?: return null
    return ActiveSpecialDay(rule.id, rule.label, rule.query, rule.accession)
}

/** Passande hälsning för notisen när dagens datum är en specialdag eller personlig dag. */
fun specialDayGreeting(dateKey: String, settings: AppSettings): SpecialDayGreeting? {
    val day = activeSpecialDay(dateKey, settings) ?: return null
    return greetingForSpecialDay(day)
}

internal fun greetingForSpecialDay(day: ActiveSpecialDay): SpecialDayGreeting {
    if (day.isPersonal) {
        val isBirthday = day.preset == "birthday" ||
            day.label.contains("födelsedag", ignoreCase = true) ||
            day.label.contains("birthday", ignoreCase = true)
        if (isBirthday) {
            val label = day.label.trim()
            val genericLabel = label.isBlank() ||
                label.equals("Födelsedag", ignoreCase = true) ||
                label.equals("Birthday", ignoreCase = true)
            val message = if (genericLabel) {
                "Dagens konstverk är valt för att fira dig. Hoppas dagen blir underbar!"
            } else {
                "Dagens konstverk är valt för att fira $label. Hoppas dagen blir underbar!"
            }
            return SpecialDayGreeting("Grattis på födelsedagen!", message)
        }
        val label = day.label.ifBlank { "en speciell dag" }
        return SpecialDayGreeting(
            title = label,
            message = "Dagens konstverk är valt för dagen: $label."
        )
    }

    return when (day.id) {
        "christmas" -> SpecialDayGreeting(
            "God jul!",
            "En riktigt god jul önskas dig – dagens konstverk är valt för julafton."
        )
        "newyear" -> SpecialDayGreeting(
            "Gott nytt år!",
            "Ett gott nytt år önskas dig – dagens konstverk är valt för nyårsdagen."
        )
        "easter" -> SpecialDayGreeting(
            "Glad påsk!",
            "En glad påsk önskas dig – dagens konstverk är valt för påskdagen."
        )
        "midsummer" -> SpecialDayGreeting(
            "Glad midsommar!",
            "En glad midsommar önskas dig – dagens konstverk är valt för midsommarafton."
        )
        "valentine" -> SpecialDayGreeting(
            "Glad alla hjärtans dag!",
            "En fin alla hjärtans dag önskas dig – dagens konstverk är valt för dagen."
        )
        "halloween" -> SpecialDayGreeting(
            "Glad halloween!",
            "En spökfull halloween önskas dig – dagens konstverk är valt för dagen."
        )
        "nationalday" -> SpecialDayGreeting(
            "Glad nationaldag!",
            "En glad Sveriges nationaldag önskas dig – dagens konstverk är valt för dagen."
        )
        "museumday" -> SpecialDayGreeting(
            "Internationella museidagen",
            "Uppmärksamma museidagen med dagens konstverk."
        )
        "spring" -> SpecialDayGreeting(
            "Vårdagjämning",
            "Våren är här – dagens konstverk välkomnar den."
        )
        "autumn" -> SpecialDayGreeting(
            "Höstdagjämning",
            "Hösten är här – dagens konstverk fångar stämningen."
        )
        else -> {
            val label = day.label.ifBlank { "en speciell dag" }
            SpecialDayGreeting(label, "Dagens konstverk är valt för dagen: $label.")
        }
    }
}

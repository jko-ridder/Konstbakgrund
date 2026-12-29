package com.example.konstbakgrund

import java.util.Calendar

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

/**
 * Ett handplockat konstverk för en specialdag. [id] är museets accession-/objekt-ID.
 * Verken hämtas direkt från museets API (ingen sökning) och roterar deterministiskt per datum.
 */
data class CuratedArtwork(val source: String, val id: String)

val CURATED_SPECIAL_ARTWORKS: Map<String, List<CuratedArtwork>> = mapOf(
    "birthday" to listOf(
        CuratedArtwork(SOURCE_CMA, "1971.82"),   // Royal Women Celebrating Diwali (fyrverkerifest)
        CuratedArtwork(SOURCE_CMA, "1938.392"),  // Jean-Baptiste Pater – Dancers in a Pavilion
        CuratedArtwork(SOURCE_CMA, "1948.181"),  // François Boucher – Music and Dance and Cupids in Conspiracy
        CuratedArtwork(SOURCE_CMA, "1951.355"),  // Pieter de Hooch – Portrait of a Family Playing Music
        CuratedArtwork(SOURCE_CMA, "1957.489"),  // Le Nain – Children Dancing
        CuratedArtwork(SOURCE_CMA, "1953.155"),  // Claude Monet – Spring Flowers
        CuratedArtwork(SOURCE_CMA, "1944.86"),   // Nicolas Lancret – Declaration of Love
        CuratedArtwork(SOURCE_CMA, "1958.175.2"), // Le Nain – Peasant Children Dancing
        CuratedArtwork(SOURCE_MET, "438817"),    // Edgar Degas – The Dance Class
        CuratedArtwork(SOURCE_MET, "436947"),    // Édouard Manet – Boating
        CuratedArtwork(SOURCE_MET, "437070"),    // Gabriël Metsu – A Musical Party
        CuratedArtwork(SOURCE_MET, "436267"),    // Gerbrand van den Eeckhout – A Musical Party
        CuratedArtwork(SOURCE_MET, "436535"),    // Vincent van Gogh – Wheat Field with Cypresses
        CuratedArtwork(SOURCE_MET, "436528"),    // Vincent van Gogh – Irises
        CuratedArtwork(SOURCE_MET, "437354"),    // Sir Henry Raeburn – The Drummond Children
        CuratedArtwork(SOURCE_MET, "436692"),    // John Hoppner – The Sackville Children
        CuratedArtwork(SOURCE_MET, "437352")     // Pieter Jansz. Quast – A Party of Merrymakers
    ),
    "christmas" to listOf(
        CuratedArtwork(SOURCE_CMA, "1958.320"), // Gerard David – The Nativity
        CuratedArtwork(SOURCE_CMA, "1936.18"),  // Konrad Laib – Adoration of the Magi
        CuratedArtwork(SOURCE_CMA, "1916.807"), // Hans Leonhard Schäufelein – Adoration of the Shepherds
        CuratedArtwork(SOURCE_CMA, "1942.536"), // The Adoration of the Magi
        CuratedArtwork(SOURCE_MET, "436100"),   // Gerard David – The Nativity
        CuratedArtwork(SOURCE_MET, "459064"),   // Adoration of the Magi
        CuratedArtwork(SOURCE_MET, "459133")    // The Adoration of the Magi
    ),
    "newyear" to listOf(
        CuratedArtwork(SOURCE_CMA, "1975.53"),  // Max Beckmann – Happy New Year 1917
        CuratedArtwork(SOURCE_CMA, "1971.82"),  // Royal Women Celebrating Diwali
        CuratedArtwork(SOURCE_CMA, "1927.388"), // A Winter Sky
        CuratedArtwork(SOURCE_CMA, "1992.394"), // Kano Tan’yū – The Four Seasons
        CuratedArtwork(SOURCE_MET, "45805"),    // Utagawa Toyoharu – Mother and Children at the New Year
        CuratedArtwork(SOURCE_MET, "57260"),    // Hokusai – Ebisu and Daikoku Celebrating the New Year Festival
        CuratedArtwork(SOURCE_MET, "436826")    // Winter Landscape, Holland
    ),
    "easter" to listOf(
        CuratedArtwork(SOURCE_CMA, "2017.192"),  // Johann König – The Resurrection of Christ
        CuratedArtwork(SOURCE_CMA, "1982.145"),  // Walter Sickert – Easter Monday
        CuratedArtwork(SOURCE_CMA, "1961.35.a"), // Portable Triptych Icon: The Resurrection and Anastasis
        CuratedArtwork(SOURCE_MET, "436416"),    // The Resurrection
        CuratedArtwork(SOURCE_MET, "437639")     // Ludwig Schongauer – Christ before Pilate; The Resurrection
    ),
    "midsummer" to listOf(
        CuratedArtwork(SOURCE_CMA, "1987.40"),   // Winter and Summer Flowers
        CuratedArtwork(SOURCE_CMA, "1952.540"),  // Jean-Baptiste Pater – Summer
        CuratedArtwork(SOURCE_CMA, "1973.156"),  // Summer Night; Winter Day
        CuratedArtwork(SOURCE_CMA, "1992.380"),  // Summer Flowers
        CuratedArtwork(SOURCE_MET, "438031"),    // Henri Fantin-Latour – Summer Flowers
        CuratedArtwork(SOURCE_MET, "436525"),    // Vincent van Gogh – Bouquet of Flowers in a Vase
        CuratedArtwork(SOURCE_MET, "48980"),     // Spring and Summer Flowers with Bamboo
        CuratedArtwork(SOURCE_MET, "45700")      // Kano Tan’yū – Summer Landscape
    ),
    "valentine" to listOf(
        CuratedArtwork(SOURCE_CMA, "2022.140"), // James Tissot – The Lovers
        CuratedArtwork(SOURCE_CMA, "1971.91"),  // Lovers Embracing
        CuratedArtwork(SOURCE_CMA, "1944.86"),  // Declaration of Love
        CuratedArtwork(SOURCE_MET, "436322"),   // Fragonard – The Love Letter
        CuratedArtwork(SOURCE_MET, "437227"),   // Jacob Ochtervelt – The Love Letter
        CuratedArtwork(SOURCE_MET, "435714")    // Gerard ter Borch – Curiosity
    ),
    "halloween" to listOf(
        CuratedArtwork(SOURCE_CMA, "1977.37.1"), // Salvator Rosa – Scenes of Witchcraft: Morning
        CuratedArtwork(SOURCE_CMA, "1977.37.2"), // Salvator Rosa – Scenes of Witchcraft: Day
        CuratedArtwork(SOURCE_CMA, "1977.37.3"), // Salvator Rosa – Scenes of Witchcraft: Evening
        CuratedArtwork(SOURCE_MET, "436423")     // Henry Fuseli – The Night-Hag Visiting Lapland Witches
    ),
    "nationalday" to listOf(
        CuratedArtwork(SOURCE_CMA, "1996.274"), // Ture Cederström – The Sunlight
        CuratedArtwork(SOURCE_CMA, "1979.43"),  // Franz Xaver Winterhalter – Sophie Guillemette
        CuratedArtwork(SOURCE_CMA, "2005.4"),   // Eugène Jansson – Evening Mood-Lidingö
        CuratedArtwork(SOURCE_MET, "436077")    // Michael Dahl – Portrait of a Woman
    ),
    "museumday" to listOf(
        CuratedArtwork(SOURCE_CMA, "1958.25"),  // Edgar Degas – Paul Lafond and Alphonse Cherfils Examining a Painting
        CuratedArtwork(SOURCE_CMA, "2012.30"),  // Self-Portrait with Five Muses
        CuratedArtwork(SOURCE_CMA, "1982.6")    // Interior
    ),
    "spring" to listOf(
        CuratedArtwork(SOURCE_CMA, "1953.155"), // Claude Monet – Spring Flowers
        CuratedArtwork(SOURCE_CMA, "1951.486"), // Spring
        CuratedArtwork(SOURCE_CMA, "1970.6.1"), // Flowers and Birds in a Spring Landscape
        CuratedArtwork(SOURCE_CMA, "1948.128"), // Birds and Flowers
        CuratedArtwork(SOURCE_CMA, "1974.31"),  // Birds Gather under the Spring Willow
        CuratedArtwork(SOURCE_MET, "436525"),   // Vincent van Gogh – Bouquet of Flowers in a Vase
        CuratedArtwork(SOURCE_MET, "48980")     // Spring and Summer Flowers with Bamboo
    ),
    "autumn" to listOf(
        CuratedArtwork(SOURCE_CMA, "1956.578"), // George Inness – Sunny Autumn Day
        CuratedArtwork(SOURCE_CMA, "1926.485"), // Karl Anderson – The Apple Gatherers
        CuratedArtwork(SOURCE_CMA, "1997.91"),  // Quails and Sparrows in an Autumn Scene
        CuratedArtwork(SOURCE_CMA, "1915.685"), // Autumn Scene in the Adirondacks
        CuratedArtwork(SOURCE_CMA, "1939.234")  // Harvest Time
    )
)

fun curatedArtworksFor(special: ActiveSpecialDay): List<CuratedArtwork> {
    val key = special.preset?.takeIf { it.isNotBlank() } ?: special.id
    return CURATED_SPECIAL_ARTWORKS[key].orEmpty()
}

/** Förvalda teman för personliga dagar där användaren bara anger datum. */
val SPECIAL_DAY_PRESETS: List<SpecialDayPreset> = listOf(
    SpecialDayPreset(
        id = "birthday",
        label = "Födelsedag",
        description = "Blommor, fest och glädje",
        // Blommor först: det ger alltid festliga målningar. Övriga används som reserv.
        queries = listOf("flowers", "party", "children", "birthday")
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

/** Temalistan i prioritetsordning så samma datum/källa ger samma val. */
fun specialQueriesInOrder(special: ActiveSpecialDay): List<String> = special.searchQueries()

/** Titlar som inte passar som födelsedagsmotiv (t.ex. våldsamma eller sorgsna scener). */
internal fun isBirthdayFriendlyTitle(title: String): Boolean {
    val lower = title.lowercase()
    val blocked = listOf(
        "salome", "head of", "behead", "slay", "slaughter", "murder", "death", "dead",
        "wound", "battle", "war", "demon", "devil", "satan", "hell", "crucifix",
        "martyr", "hunt", "rape", "suicide", "funeral", "burial", "lamentation",
        "massacre", "judith", "holofernes", "goliath", "virgin", "madonna",
        "christ", "saint", "suffer", "grief", "mourning"
    )
    return blocked.none { lower.contains(it) }
}

/** Kontrollerar att titeln faktiskt handlar om födelsedagstemat (t.ex. blommor eller fest). */
internal fun matchesBirthdayQueryTitle(title: String, query: String): Boolean {
    val lower = title.lowercase()
    return when (query.trim().lowercase()) {
        "flowers" -> listOf(
            "flower", "blossom", "bloom", "bouquet", "floral", "vase", "garden",
            "spring", "rose", "roses", "lily", "lilies", "tulip", "peony", "iris",
            "poppy", "daisy", "orchid", "sunflower", "camellia", "magnolia",
            "lilac", "jasmine", "carnation", "hibiscus", "hydrangea", "violet",
            "geranium", "anemone", "dahlia", "marigold", "lotus", "pansy",
            "daffodil", "hyacinth", "lavender", "primrose", "wisteria", "zinnia",
            "morning glory", "cherry blossom", "almond blossom"
        ).any(lower::contains)
        "party" -> listOf(
            "party", "celebrat", "festiv", "feast", "ball", "music", "dance",
            "merry", "reception", "garden party"
        ).any(lower::contains)
        "children" -> listOf(
            "child", "children", "boy", "girl", "family", "play", "baby", "infant"
        ).any(lower::contains)
        "birthday" -> listOf(
            "birthday", "anniversary", "celebrat", "feast", "banquet", "greeting", "congrat"
        ).any(lower::contains)
        else -> true
    }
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

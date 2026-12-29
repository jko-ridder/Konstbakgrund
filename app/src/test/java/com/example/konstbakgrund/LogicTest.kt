package com.example.konstbakgrund

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Random

class LogicTest {
    @Test
    fun easterSundayMatchesKnownYears() {
        assertEquals(3 to 31, easterSunday(2024))
        assertEquals(4 to 20, easterSunday(2025))
        assertEquals(4 to 5, easterSunday(2026))
    }

    @Test
    fun midsummerEveIsFridayBetween19And25June() {
        val (month, day) = midsummerEve(2026)
        assertEquals(6, month)
        assertEquals(19, day)
        for (year in 2024..2030) {
            val (m, d) = midsummerEve(year)
            assertEquals(6, m)
            assertTrue(d in 19..25)
            val cal = Calendar.getInstance(STOCKHOLM).apply {
                clear()
                set(year, Calendar.JUNE, d, 12, 0, 0)
            }
            assertEquals(Calendar.FRIDAY, cal.get(Calendar.DAY_OF_WEEK))
        }
    }

    @Test
    fun predefinedSpecialDaysResolveToDates() {
        val christmas = PREDEFINED_SPECIAL_DAYS.first { it.id == "christmas" }
        assertEquals(12 to 24, specialDayRuleDate(christmas, 2026))
        val easter = PREDEFINED_SPECIAL_DAYS.first { it.id == "easter" }
        assertEquals(4 to 5, specialDayRuleDate(easter, 2026))
    }

    @Test
    fun imageFormatRules() {
        assertTrue(aspectAllowedByFormat(1000, 1500, "mobile"))
        assertFalse(aspectAllowedByFormat(2000, 1000, "mobile"))
        assertTrue(aspectAllowedByFormat(2000, 1000, "balanced"))
        assertTrue(aspectAllowedByFormat(3000, 1000, "all"))
        assertFalse(aspectAllowedByFormat(1000, 6000, "all")) // extremt smal bild
        assertTrue(aspectPriority(1000, 1500, "mobile") > aspectPriority(1200, 1000, "mobile"))
    }

    @Test
    fun portraitIsPreferredForMobileFormat() {
        val policy = SelectionPolicy(
            format = "mobile",
            preferredOrientations = emptySet(),
            preferredEra = "any",
            favoriteArtists = emptyList()
        )
        val portrait = ArtworkInfo(
            title = "Porträtt", artist = "Konstnär", date = "1880", medium = "Olja",
            credit = "", description = "Beskrivning", imageUrl = "https://example.test/a.jpg",
            imageWidth = 2000, imageHeight = 2800
        )
        val wide = portrait.copy(title = "Bred", imageUrl = "https://example.test/b.jpg", imageWidth = 3000, imageHeight = 2000)
        val picked = pickBestInfo(listOf(wide, portrait), Random(1), policy, emptySet(), excludeRecent = false)
        assertEquals("Porträtt", picked?.title)
    }

    @Test
    fun recentTitlesAreExcludedForRandomSelection() {
        val policy = SelectionPolicy("mobile", emptySet(), "any", emptyList())
        val info = ArtworkInfo(
            title = "Känd", artist = "A", date = "", medium = "", credit = "", description = "",
            imageUrl = "https://example.test/a.jpg", imageWidth = 2000, imageHeight = 2800
        )
        assertNull(pickBestInfo(listOf(info), Random(1), policy, setOf("Känd"), excludeRecent = true))
        assertNotNull(pickBestInfo(listOf(info), Random(1), policy, setOf("Känd"), excludeRecent = false))
    }

    @Test
    fun preferencesInfluenceScoreSoftly() {
        val base = SelectionPolicy("mobile", emptySet(), "any", emptyList())
        val portraitLover = base.copy(preferredOrientations = setOf("portrait"))
        val info = ArtworkInfo(
            title = "Porträtt", artist = "A", date = "1880", medium = "", credit = "", description = "",
            imageUrl = "https://example.test/a.jpg", imageWidth = 2000, imageHeight = 2800
        )
        val wide = info.copy(title = "Landskap", imageWidth = 3000, imageHeight = 2000)
        assertEquals("Porträtt", pickBestInfo(listOf(wide, info), Random(5), portraitLover, emptySet(), false)?.title)
    }

    @Test
    fun resolutionFilteringRejectsLowResolutionAndRewritesCommonsThumbnails() {
        assertFalse(hasUsableResolution(1000, 794))
        assertFalse(hasUsableResolution(1800, 800))
        assertTrue(hasUsableResolution(1800, 900))
        assertTrue(hasUsableResolution(3840, 4907))
        val url = "https://thumb.wikimedia.org/wikipedia/commons/thumb/1/18/File.tif/lossy-page1-1920px-File.tif.jpg?x=1"
        assertEquals(
            "https://thumb.wikimedia.org/wikipedia/commons/thumb/1/18/File.tif/lossy-page1-3840px-File.tif.jpg?x=1",
            commonsThumbUrlAtWidth(url, 3840)
        )
        assertEquals(url, commonsThumbUrlAtWidth(url, 1920))
    }

    @Test
    fun versionComparisonHandlesPrereleaseAndPrefix() {
        assertTrue(isNewerVersion("v0.3.0", "0.2.0-beta01"))
        assertTrue(isNewerVersion("0.3.0", "0.3.0-beta01"))
        assertFalse(isNewerVersion("0.2.0-beta01", "0.2.0-beta01"))
        assertFalse(isNewerVersion("0.1.9", "0.2.0"))
        assertTrue(isNewerVersion("1.0.0", "0.9.9"))
        assertTrue(compareVersions("0.3.0-beta02", "0.3.0-beta01") > 0)
    }

    @Test
    fun versionComparisonHandlesNumericPrereleaseSegments() {
        assertTrue(isNewerVersion("0.3.0-beta10", "0.3.0-beta9"))
        assertEquals(0, compareVersions("0.3.0-beta03", "0.3.0-beta3"))
        assertTrue(isNewerVersion("0.3.0-beta.2", "0.3.0-beta.1"))
        assertTrue(isNewerVersion("0.3.0", "0.3.0-rc1"))
        assertTrue(compareVersions("0.3.0-beta1", "0.3.0-beta.2") < 0)
        assertEquals(0, compareVersions("v1.2.3+build7", "1.2.3"))
    }

    @Test
    fun releaseParsingPicksNewestPublishedReleaseWithPreferredApk() {
        val json = """
            [
              {
                "tag_name": "v0.4.0",
                "name": "Draft",
                "draft": true,
                "assets": [{"name": "Konstbakgrund-0.4.0.apk", "browser_download_url": "https://example.test/draft.apk", "state": "uploaded"}]
              },
              {
                "tag_name": "v0.3.0-beta10",
                "name": "Beta 10",
                "draft": false,
                "prerelease": true,
                "body": "Nya funktioner",
                "html_url": "https://example.test/releases/tag/v0.3.0-beta10",
                "published_at": "2026-12-26T12:00:00Z",
                "assets": [
                  {"name": "app-debug.apk", "browser_download_url": "https://example.test/app-debug.apk", "state": "uploaded"},
                  {"name": "Konstbakgrund-0.3.0-beta10.apk", "browser_download_url": "https://example.test/Konstbakgrund-0.3.0-beta10.apk", "state": "uploaded"},
                  {"name": "Konstbakgrund-0.3.0-beta10.apk.sha256", "browser_download_url": "https://example.test/checksum", "state": "uploaded"}
                ]
              },
              {
                "tag_name": "v0.3.0-beta9",
                "name": "Beta 9",
                "draft": false,
                "assets": [{"name": "Konstbakgrund-0.3.0-beta9.apk", "browser_download_url": "https://example.test/beta9.apk", "state": "uploaded"}]
              }
            ]
        """.trimIndent()
        val latest = parseLatestRelease(json)
        assertNotNull(latest)
        assertEquals("v0.3.0-beta10", latest!!.tagName)
        assertEquals("Beta 10", latest.name)
        assertEquals("Nya funktioner", latest.notes)
        assertEquals("https://example.test/releases/tag/v0.3.0-beta10", latest.htmlUrl)
        assertEquals("https://example.test/Konstbakgrund-0.3.0-beta10.apk", latest.apkUrl)
    }

    @Test
    fun releaseWithoutApkUsesReleasesPageAndInvalidJsonReturnsNull() {
        val json = """
            [{"tag_name":"v0.3.0","name":"Utan APK","draft":false,"html_url":"","assets":[]}]
        """.trimIndent()
        val release = parseLatestRelease(json)
        assertNotNull(release)
        assertNull(release!!.apkUrl)
        assertEquals("https://github.com/jko-ridder/Konstbakgrund/releases", release.htmlUrl)
        assertNull(parseLatestRelease("inte json"))
        assertNull(parseLatestRelease("[]"))
    }

    @Test
    fun apkAssetSelectionPrefersMatchingReleaseFile() {
        val assets = listOf(
            "app-debug.apk" to "https://example.test/app-debug.apk",
            "app-release.apk" to "https://example.test/app-release.apk",
            "Konstbakgrund-0.3.0-beta10.apk" to "https://example.test/Konstbakgrund.apk",
            "anteckningar.txt" to "https://example.test/readme.txt"
        )
        assertEquals(
            "https://example.test/Konstbakgrund.apk",
            chooseApkDownloadUrl("v0.3.0-beta10", assets)
        )
        assertEquals(
            "https://example.test/app-release.apk",
            chooseApkDownloadUrl("v0.3.0-beta10", assets.take(2))
        )
        assertNull(chooseApkDownloadUrl("v0.3.0", assets.drop(3)))
    }

    @Test
    fun sourceChoiceIsStableForDateAndRespectsSingleSource() {
        val enabled = setOf(SOURCE_CMA, SOURCE_MET, SOURCE_NMA)
        val first = chooseSourceForDate(enabled, "2026-12-26")
        val second = chooseSourceForDate(enabled, "2026-12-26")
        assertEquals(first, second)
        assertTrue(first in enabled)
        assertEquals(SOURCE_CMA, chooseSourceForDate(setOf(SOURCE_CMA), "2026-12-26"))
        assertEquals(SOURCE_CMA, chooseSourceForDate(emptySet(), "2026-12-26"))
    }

    @Test
    fun dailySourceOrderAndSeedAreDeterministic() {
        val enabled = setOf(SOURCE_CMA, SOURCE_MET, SOURCE_NMA)
        val order = dailySourceOrder(enabled, "2026-12-26")
        assertEquals(chooseSourceForDate(enabled, "2026-12-26"), order.first())
        assertEquals(enabled, order.toSet())
        assertEquals(order.size, order.distinct().size)
        assertEquals(listOf(SOURCE_CMA), dailySourceOrder(emptySet(), "2026-12-26"))
        assertEquals(
            dailySelectionSeed("2026-12-26", SOURCE_MET),
            dailySelectionSeed("2026-12-26", SOURCE_MET)
        )
        assertTrue(dailySelectionSeed("2026-12-26", SOURCE_MET) != dailySelectionSeed("2026-12-27", SOURCE_MET))
    }

    @Test
    fun timeFormattingAndDateHelpers() {
        assertEquals("08:05", formatTimeMinutes(8 * 60 + 5))
        assertEquals("23:59", formatTimeMinutes(23 * 60 + 59))
        val cal = stockholmCalendar(0L)
        assertNotNull(cal)
        val delay = nextMidnightDelayMillis()
        assertTrue(delay in 1..(25L * 60 * 60 * 1000))
        val nextNotify = nextNotificationTimeMillis(8 * 60)
        assertTrue(nextNotify > System.currentTimeMillis())
    }

    @Test
    fun birthdayPersonalDayUsesPresetWithoutManualQuery() {
        val json = encodePersonalDays(
            listOf(
                PersonalDay(
                    id = "b1",
                    month = 12,
                    day = 29,
                    label = "Födelsedag",
                    preset = "birthday"
                )
            )
        )
        val settings = AppSettings(personalDaysJson = json)
        val active = activeSpecialDay("2026-12-29", settings)
        assertNotNull(active)
        assertEquals("Födelsedag", active?.label)
        assertEquals("flowers", active?.searchQueries()?.firstOrNull())
        assertTrue(active?.searchQueries()?.contains("birthday") == true)
        assertFalse(active?.searchQueries()?.contains("celebration") == true)
        assertTrue((active?.searchQueries()?.size ?: 0) > 1)
        assertNull(activeSpecialDay("2026-12-28", settings))
    }

    @Test
    fun legacyPersonalDayWithoutQueryGetsBirthdayPreset() {
        val legacyJson = """[{"id":"old","month":12,"day":29,"label":"Min dag","query":"","accession":""}]"""
        val active = activeSpecialDay("2026-12-29", AppSettings(personalDaysJson = legacyJson))
        assertNotNull(active)
        assertEquals("Min dag", active?.label)
        assertTrue(active?.searchQueries()?.contains("birthday") == true)
    }

    @Test
    fun personalDayCustomQueryStillWorks() {
        val json = encodePersonalDays(
            listOf(PersonalDay(id = "q1", month = 12, day = 29, label = "Egen", query = "flowers"))
        )
        val active = activeSpecialDay("2026-12-29", AppSettings(personalDaysJson = json))
        assertEquals(listOf("flowers"), active?.searchQueries())
    }

    @Test
    fun yearSpecificPersonalDayOnlyMatchesThatYear() {
        val json = encodePersonalDays(
            listOf(
                PersonalDay(
                    id = "y1",
                    month = 12,
                    day = 29,
                    label = "Födelsedag",
                    year = 1990,
                    preset = "birthday"
                )
            )
        )
        val settings = AppSettings(personalDaysJson = json)
        assertNotNull(activeSpecialDay("1990-12-29", settings))
        assertNull(activeSpecialDay("2026-12-29", settings))
    }

    @Test
    fun birthdayQueriesKeepPriorityOrder() {
        val active = ActiveSpecialDay(
            "b",
            "Födelsedag",
            queries = listOf("flowers", "party", "children", "birthday"),
            preset = "birthday"
        )
        assertEquals(listOf("flowers", "party", "children", "birthday"), specialQueriesInOrder(active))
        assertTrue(isBirthdayFriendlyTitle("Spring Flowers"))
        assertFalse(isBirthdayFriendlyTitle("Salome with the Head of Saint John the Baptist"))
        assertFalse(isBirthdayFriendlyTitle("The Virgin and Child"))
        assertTrue(matchesBirthdayQueryTitle("Spring Flowers", "flowers"))
        assertTrue(matchesBirthdayQueryTitle("A Musical Party", "party"))
        assertFalse(matchesBirthdayQueryTitle("Pleasure Quarters", "flowers"))
    }

    @Test
    fun specialDayGreetingsForFixedHolidays() {
        val christmas = specialDayGreeting("2026-12-24", AppSettings())
        assertEquals("God jul!", christmas?.title)
        val newyear = specialDayGreeting("2026-01-01", AppSettings())
        assertEquals("Gott nytt år!", newyear?.title)
        val midsummer = specialDayGreeting("2026-06-19", AppSettings())
        assertEquals("Glad midsommar!", midsummer?.title)
        assertNull(specialDayGreeting("2026-12-29", AppSettings()))
    }

    @Test
    fun specialDayGreetingForPersonalBirthday() {
        val json = encodePersonalDays(
            listOf(
                PersonalDay(
                    id = "b1",
                    month = 12,
                    day = 29,
                    label = "Födelsedag",
                    preset = "birthday"
                )
            )
        )
        val greeting = specialDayGreeting("2026-12-29", AppSettings(personalDaysJson = json))
        assertEquals("Grattis på födelsedagen!", greeting?.title)
        assertTrue(greeting?.message?.contains("fira dig") == true)
    }

    @Test
    fun specialDayGreetingForNamedBirthdayAndOtherPersonalDay() {
        val namedJson = encodePersonalDays(
            listOf(
                PersonalDay(
                    id = "b2",
                    month = 5,
                    day = 10,
                    label = "Annas födelsedag",
                    preset = "birthday"
                )
            )
        )
        val named = specialDayGreeting("2026-05-10", AppSettings(personalDaysJson = namedJson))
        assertEquals("Grattis på födelsedagen!", named?.title)
        assertTrue(named?.message?.contains("Annas födelsedag") == true)

        val customJson = encodePersonalDays(
            listOf(PersonalDay(id = "p1", month = 5, day = 26, label = "Mors dag", query = "flowers"))
        )
        val custom = specialDayGreeting("2026-05-26", AppSettings(personalDaysJson = customJson))
        assertEquals("Mors dag", custom?.title)
        assertTrue(custom?.message?.contains("Mors dag") == true)
    }

    @Test
    fun curatedWorksAreAvailableForBirthdayAndAllPredefinedDays() {
        val birthday = ActiveSpecialDay(
            id = "p1",
            label = "Födelsedag",
            queries = listOf("flowers"),
            isPersonal = true,
            preset = "birthday"
        )
        val birthdayWorks = curatedArtworksFor(birthday)
        assertTrue(birthdayWorks.any { it.source == SOURCE_CMA })
        assertTrue(birthdayWorks.any { it.source == SOURCE_MET })
        PREDEFINED_SPECIAL_DAYS.forEach { rule ->
            val works = curatedArtworksFor(ActiveSpecialDay(rule.id, rule.label))
            assertTrue("Saknar kuraterade verk för ${rule.id}", works.isNotEmpty())
        }
        val custom = ActiveSpecialDay("personal-1", "Egen dag", query = "flowers")
        assertTrue(curatedArtworksFor(custom).isEmpty())
    }

    @Test
    fun disabledPredefinedSpecialDayHasNoGreeting() {
        val settings = AppSettings(disabledSpecialDays = setOf("christmas"))
        assertNull(specialDayGreeting("2026-12-24", settings))
    }
}

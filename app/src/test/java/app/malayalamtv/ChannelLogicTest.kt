package app.malayalamtv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** Tests for the pure logic that needs no device: channel names, filtering, versions and timers. */
class ChannelLogicTest {
    private fun channel(name: String, group: String = "News") =
        Channel(name = name, url = "https://example.com/live/$name", group = group, logo = null, userAgent = null)

    @Test
    fun partTimeChannelsAreHidden() {
        assertTrue(isPartTimeChannel("Real News Kerala (1080p) [Not 24/7]"))
        assertTrue(isPartTimeChannel("anand tv [not 24/7]"))
        assertTrue(isPartTimeChannel("Kasargod Vision (576p) (Not 24/7)"))
        assertTrue(isPartTimeChannel("News J (720p) NOT 24x7 HD"))
        assertTrue(isPartTimeChannel("Shalom (Not-24/7)"))
        assertTrue(isPartTimeChannel("Some TV [Not 24/7, evening only]"))
        assertTrue(isPartTimeChannel("Some TV [ Not 24/7 ]"))
        assertFalse(isPartTimeChannel("Asianet News"))
        // A name with 24x7 is a full-time channel and must stay in the list.
        assertFalse(isPartTimeChannel("News Malayalam 24x7 (1080p)"))
        assertFalse(isPartTimeChannel("Big TV 24x7 (1080p)"))
        assertFalse(isPartTimeChannel("UTV HD 24x7 (1080i)"))
    }

    @Test
    fun plainChannelNameTidiesSpacesAndStyledLetters() {
        assertEquals("Asianet News", plainChannelName("  Asianet   News  "))
        assertEquals("VIP", plainChannelName("ⓋⒾⓅ"))
    }

    @Test
    fun baseChannelNameDropsQualityAndPartTimeTags() {
        assertEquals("asianet news", baseChannelName("Asianet News (1080p)"))
        assertEquals("asianet news", baseChannelName("Asianet News [Not 24/7] (1080p)"))
        assertEquals("asianet news", baseChannelName("Asianet News (1080p) (Not 24/7)"))
        assertEquals("asianet news", baseChannelName("Asianet News Not 24x7"))
    }

    @Test
    fun separatorRowsAreDetected() {
        assertTrue(isSeparatorName("##### SPORTS #####"))
        assertTrue(isSeparatorName("------"))
        assertFalse(isSeparatorName("Asianet News"))
    }

    @Test
    fun udpLinksGoThroughTheProxy() {
        assertEquals(
            "http://192.168.1.1:4022/udp/239.1.1.1:1234",
            rewriteUdpUrl("udp://@239.1.1.1:1234", "192.168.1.1:4022"),
        )
        assertEquals(
            "http://192.168.1.1:4022/rtp/239.1.1.1:1234",
            rewriteUdpUrl("rtp://239.1.1.1:1234", "http://192.168.1.1:4022/"),
        )
        assertEquals("udp://@239.1.1.1:1234", rewriteUdpUrl("udp://@239.1.1.1:1234", null))
        assertEquals("https://example.com/live.m3u8", rewriteUdpUrl("https://example.com/live.m3u8", "192.168.1.1:4022"))
    }

    @Test
    fun filterChannelsByGroupAndQuery() {
        val list = listOf(
            channel("Asianet News"),
            channel("Manorama News"),
            channel("Asianet Movies", group = "Movies"),
            channel("Flower", group = "Movies"),
        )
        assertEquals(listOf("Asianet News", "Asianet Movies"), list.filterChannels(GROUP_ALL, "asianet", emptySet()).map { it.name })
        assertEquals(2, list.filterChannels("Movies", "", emptySet()).size)
        assertEquals(listOf("Manorama News"), list.filterChannels(GROUP_ALL, "manorama", emptySet()).map { it.name })
        val favorites = listOf("Asianet Movies", "Asianet News").map { "https://example.com/live/$it" }.toSet()
        assertEquals(
            listOf("Asianet Movies", "Asianet News"),
            list.filterChannels(GROUP_FAVORITES, "", favorites, favoritesSort = 1).map { it.name },
        )
    }

    @Test
    fun versionCompareOrdersDottedVersions() {
        assertTrue(Updates.compareVersions("1.0.15", "1.0.14") > 0)
        assertEquals(0, Updates.compareVersions("1.0.14", "1.0.14"))
        assertTrue(Updates.compareVersions("1.0.9", "1.0.10") < 0)
        assertTrue(Updates.compareVersions("2", "1.9.9") > 0)
    }

    @Test
    fun bufferPresetFollowsTheMeasuredSpeed() {
        assertEquals(3, ChannelStore.bufferPresetForSpeed(500))
        assertEquals(3, ChannelStore.bufferPresetForSpeed(999))
        assertEquals(2, ChannelStore.bufferPresetForSpeed(1000))
        assertEquals(2, ChannelStore.bufferPresetForSpeed(2999))
        assertEquals(1, ChannelStore.bufferPresetForSpeed(3000))
        assertEquals(1, ChannelStore.bufferPresetForSpeed(9999))
        assertEquals(0, ChannelStore.bufferPresetForSpeed(10000))
    }

    @Test
    fun nextDailyRefreshUsesTheChosenHour() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 23, 10, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        fun at(year: Int, month: Int, day: Int, hour: Int): Long = Calendar.getInstance().apply {
            set(year, month, day, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        assertEquals(at(2026, Calendar.DECEMBER, 23, 18), DailyRefresh.nextTrigger(now, 18))
        assertEquals(at(2026, Calendar.DECEMBER, 24, 3), DailyRefresh.nextTrigger(now, 3))
    }

    @Test
    fun firstInstallShowsTheLanguagePicker() {
        // A fresh install must show the language screen before the channel list.
        assertFalse(ChannelStore.LANGUAGE_CHOSEN_DEFAULT)
    }

    @Test
    fun malayalamOrderHasNoRepeats() {
        assertEquals(MALAYALAM_ORDER.size, MALAYALAM_ORDER.distinctBy { it.lowercase() }.size)
    }

    @Test
    fun languageOptionsAreUniqueAndUsePlaylistLinks() {
        assertEquals(LANGUAGES.size, LANGUAGES.map { it.name }.distinct().size)
        assertEquals(LANGUAGES.size, LANGUAGES.map { it.url }.distinct().size)
        assertTrue(LANGUAGES.all { it.url.startsWith("https://") && it.url.endsWith(".m3u") })
        assertEquals("Malayalam", LANGUAGES.first().name)
        assertTrue(LANGUAGES.map { it.name }.containsAll(listOf("Odia", "Nepali", "Maithili")))
    }

    @Test
    fun asianetMoviesComesAfterAsianetCinema() {
        val cinema = MALAYALAM_ORDER.indexOf("Asianet Cinema")
        val movies = MALAYALAM_ORDER.indexOf("Asianet Movies")
        assertTrue(cinema >= 0)
        assertTrue(movies > cinema)
    }

    @Test
    fun mazhavilManoramaInternationalComesAfterMazhavilManorama() {
        val hd = MALAYALAM_ORDER.indexOf("Mazhavil Manorama HD")
        val sd = MALAYALAM_ORDER.indexOf("Mazhavil Manorama")
        val international = MALAYALAM_ORDER.indexOf("Mazhavil Manorama International")
        assertTrue(hd >= 0)
        assertEquals(hd + 1, sd)
        assertEquals(sd + 1, international)
    }

    @Test
    fun englishLanguageChannelsAreHidden() {
        fun ch(name: String, group: String) = Channel(name, "https://example.com/$name", group, null, null)
        assertTrue(isEnglishLanguageChannel(ch("HBO (1080p)", "English Movies")))
        assertTrue(isEnglishLanguageChannel(ch("CNN News18 (1080p)", "English News")))
        assertTrue(isEnglishLanguageChannel(ch("Sony BBC Earth HD (HD)", "English Infotainment")))
        assertFalse(isEnglishLanguageChannel(ch("Asianet News (576p)", "Malayalam News")))
        assertFalse(isEnglishLanguageChannel(ch("Asianet News (576p)", "News")))
        assertFalse(isEnglishLanguageChannel(ch("Flowers TV USA", "United States")))
    }

    @Test
    fun janamTvAndMeWatchAreHiddenInMalayalam() {
        assertTrue(isHiddenInMalayalam("Janam TV"))
        assertTrue(isHiddenInMalayalam("Janam TV (576p)"))
        assertTrue(isHiddenInMalayalam("Janam TV [Geo-locked] (720p)"))
        assertTrue(isHiddenInMalayalam("meWATCH LIVE 1"))
        assertTrue(isHiddenInMalayalam("meWATCH LIVE 1 (1080p)"))
        assertFalse(isHiddenInMalayalam("Asianet News (576p)"))
        assertFalse(isHiddenInMalayalam("Mazhavil Manorama HD (1080p)"))
        assertEquals(2, MALAYALAM_HIDDEN.size)
    }

    @Test
    fun qualityTierFollowsTheMeasuredSpeed() {
        // Not measured: Full HD, as before.
        assertEquals(QUALITY_HIGH, qualityTierForSpeed(0))
        // Very slow network: lower version, not 1080p.
        assertEquals(QUALITY_LOW, qualityTierForSpeed(500))
        assertEquals(QUALITY_LOW, qualityTierForSpeed(1_999))
        // Medium network: 720p.
        assertEquals(QUALITY_MEDIUM, qualityTierForSpeed(2_000))
        assertEquals(QUALITY_MEDIUM, qualityTierForSpeed(7_999))
        // Good network: Full HD 1080p.
        assertEquals(QUALITY_HIGH, qualityTierForSpeed(8_000))
        assertEquals(QUALITY_HIGH, qualityTierForSpeed(50_000))
    }

    @Test
    fun mergeChannelsPicksLinksForTheNetworkSpeed() {
        fun row(name: String, url: String) = Channel(name, url, "News", null, null)
        val rows = listOf(
            row("Asianet News (1080p)", "https://a/1080"),
            row("Asianet Movies (720p)", "https://a/720"),
            row("Amrita TV (1080p)", "https://a/amrita1080"),
            row("Asianet News (576p)", "https://b/576"),
            row("Amrita TV (720p)", "https://a/amrita720"),
            row("Kairali TV (1080p)", "https://a/kairali1080"),
            row("Kairali TV (720p)", "https://b/kairali720"),
        )
        // A good network gets the 1080p links.
        assertEquals(
            listOf("https://a/1080", "https://a/720", "https://a/amrita1080", "https://a/kairali1080"),
            mergeChannels(rows, qualityTier = QUALITY_HIGH).map { it.url },
        )
        // A medium network gets 720p, not 1080p. Asianet News has no 720p row, so its 576p row wins.
        assertEquals(
            listOf("https://b/576", "https://a/720", "https://a/amrita720", "https://b/kairali720"),
            mergeChannels(rows, qualityTier = QUALITY_MEDIUM).map { it.url },
        )
        // A very slow network gets the lower version. With only 1080p and 720p rows, the 720p row wins.
        assertEquals(
            listOf("https://b/576", "https://a/720", "https://a/amrita720", "https://b/kairali720"),
            mergeChannels(rows, qualityTier = QUALITY_LOW).map { it.url },
        )
        // A working link still beats a dead link.
        val dead = setOf("https://b/576")
        assertEquals(
            "https://a/1080",
            mergeChannels(rows, isDead = { it in dead }, qualityTier = QUALITY_LOW).first().url,
        )
    }

    @Test
    fun mergeChannelsPrefersAWorkingLink() {
        fun row(name: String, url: String) = Channel(name, url, "News", null, null)
        val dead = setOf("https://a/1", "https://a/2")
        val merged = mergeChannels(
            listOf(
                row("Asianet News (1080p)", "https://a/1"),
                row("Amrita TV (720p)", "https://a/2"),
                row("Asianet News (576p)", "https://b/1"),
                row("Amrita TV (1080p)", "https://b/2"),
            ),
            isDead = { it in dead },
        )
        // The working 576p link beats the dead 1080p link.
        assertEquals(listOf("Asianet News (576p)", "Amrita TV (1080p)"), merged.map { it.name })
        assertEquals(listOf("https://b/1", "https://b/2"), merged.map { it.url })
        // When every link of a channel failed, the best quality row stays, so the dead filter hides it.
        val allDead = mergeChannels(
            listOf(row("Asianet News (576p)", "https://a/1"), row("Asianet News (1080p)", "https://b/1")),
            isDead = { true },
        )
        assertEquals(listOf("Asianet News (1080p)"), allDead.map { it.name })
    }

    @Test
    fun malayalamSourcesAreMerged() {
        // The picked Malayalam playlist and two extra public lists. The streamline list link is dead (HTTP 404).
        assertEquals(2, MALAYALAM_EXTRA_SOURCES.size)
        assertTrue(MALAYALAM_EXTRA_SOURCES.none { it.second.contains("open-tv-atlas", ignoreCase = true) })
        assertTrue(MALAYALAM_EXTRA_SOURCES.none { it.second.contains("streamline", ignoreCase = true) })
        assertTrue(MALAYALAM_EXTRA_SOURCES.all { it.second.startsWith("https://") && it.second.endsWith(".m3u") })
        assertEquals(MALAYALAM_EXTRA_SOURCES.size, MALAYALAM_EXTRA_SOURCES.map { it.second }.distinct().size)
    }

    @Test
    fun channelMatchKeyFindsTheSameChannelInOtherSpellings() {
        assertEquals(channelMatchKey("Asianet"), channelMatchKey("Asianet HD (1080p)"))
        assertEquals(channelMatchKey("Mazhavil Manorama (576p)"), channelMatchKey("Mazhavil Manorama HD (1080p)"))
        assertEquals(channelMatchKey("City Channel (1080p)"), channelMatchKey("City Channel HD"))
        assertEquals(channelMatchKey("Vision"), channelMatchKey("Vision (India) (576p)"))
        assertEquals(channelMatchKey("Shalom Global (1080p)"), channelMatchKey("Shalom (Global)"))
        assertEquals(channelMatchKey("Anand TV"), channelMatchKey("Anand TV (United Kingdom) (720p) [Not 24/7]"))
        assertEquals(channelMatchKey("News Malayalam 24x7"), channelMatchKey("News Malayalam 24x7 (1080p)"))
    }

    @Test
    fun differentChannelsStayApart() {
        assertTrue(channelMatchKey("Shalom") != channelMatchKey("Shalom Global"))
        assertTrue(channelMatchKey("Shalom") != channelMatchKey("Shalom (Global)"))
        assertTrue(channelMatchKey("Asianet Cinema") != channelMatchKey("Asianet Movies"))
        assertTrue(channelMatchKey("Asianet HD") != channelMatchKey("Asianet Middle East"))
        assertTrue(channelMatchKey("Kairali TV") != channelMatchKey("Kairali News"))
        assertTrue(channelMatchKey("Flowers TV USA") != channelMatchKey("Flowers TV"))
        assertTrue(channelMatchKey("UTV HD 24x7") != channelMatchKey("UTV Palakkad"))
        assertTrue(channelMatchKey("Big TV 24x7 (1080p)") != channelMatchKey("News Malayalam 24x7 (1080p)"))
    }

    @Test
    fun qualityScorePrefersFullHd() {
        assertTrue(channelQualityScore("Asianet News (1080p)") > channelQualityScore("Asianet HD (1080i)"))
        assertTrue(channelQualityScore("Asianet HD (1080i)") > channelQualityScore("Amrita TV (720p)"))
        assertTrue(channelQualityScore("Amrita TV (720p)") > channelQualityScore("24 News (576p)"))
        assertTrue(channelQualityScore("24 News (576p)") > channelQualityScore("Flowers TV USA (396p)"))
        assertTrue(channelQualityScore("Flowers TV USA (396p)") > channelQualityScore("Asianet News"))
        assertEquals(0, channelQualityScore("Asianet News"))
    }

    @Test
    fun mergeChannelsKeepsOneRowWithTheBestQuality() {
        fun row(name: String, url: String) = Channel(name, url, "News", null, null)
        val merged = mergeChannels(
            listOf(
                row("Asianet News (576p)", "https://a/1"),
                row("Amrita TV (720p)", "https://a/2"),
                row("Asianet News (1080p)", "https://b/1"),
                row("Asianet News", "https://c/1"),
                row("Amrita TV (720p)", "https://b/2"),
            ),
        )
        assertEquals(listOf("Asianet News (1080p)", "Amrita TV (720p)"), merged.map { it.name })
        // A tie keeps the earlier row: the 720p Amrita row from the first list.
        assertEquals(listOf("https://b/1", "https://a/2"), merged.map { it.url })
    }

    @Test
    fun mergeChannelsShowsOneDDTamilForTheNetworkSpeed() {
        fun row(name: String, url: String) = Channel(name, url, "General", null, null)
        val rows = listOf(
            row("DD Tamil (576p)", "https://a/576"),
            row("DD Tamil HD (1080p)", "https://b/1080"),
        )
        assertEquals(listOf("https://b/1080"), mergeChannels(rows, qualityTier = QUALITY_HIGH).map { it.url })
        assertEquals(listOf("https://a/576"), mergeChannels(rows, qualityTier = QUALITY_MEDIUM).map { it.url })
        assertEquals(listOf("https://a/576"), mergeChannels(rows, qualityTier = QUALITY_LOW).map { it.url })
    }

    @Test
    fun categoryRankPutsMoviesFirstAndReligiousLast() {
        assertEquals(0, categoryRank("Movies"))
        assertEquals(0, categoryRank("Classic;Movies"))
        assertEquals(1, categoryRank("Entertainment"))
        assertEquals(1, categoryRank("Entertainment;Family;General"))
        assertEquals(2, categoryRank("News"))
        assertEquals(3, categoryRank("Music"))
        assertEquals(3, categoryRank("General"))
        assertEquals(4, categoryRank("Religious"))
        assertEquals(4, categoryRank("Culture;Religious"))
        val groups = listOf("Religious", "News", "Music", "Entertainment", "Movies", "General", "Religious")
        assertEquals(
            listOf("Movies", "Entertainment", "News", "Music", "General", "Religious", "Religious"),
            groups.sortedBy { categoryRank(it) },
        )
    }

    @Test
    fun mergeChannelsKeepsPartTimeNamesAndFirstPlace() {
        fun row(name: String, url: String) = Channel(name, url, "News", null, null)
        val merged = mergeChannels(
            listOf(
                row("Kite Victers (720p) [Not 24/7]", "https://a/1"),
                row("Kaumudy TV (720p)", "https://b/1"),
                row("Kite Victers", "https://c/1"),
                row("Mathrubhumi News (720p)", "https://a/2"),
                row("Mathrubhumi News (1080p)", "https://b/2"),
            ),
        )
        assertEquals(
            listOf("Kite Victers (720p) [Not 24/7]", "Kaumudy TV (720p)", "Mathrubhumi News (1080p)"),
            merged.map { it.name },
        )
        // The part-time mark stays, so the filter still hides it.
        assertTrue(isPartTimeChannel(merged.first().name))
    }
}

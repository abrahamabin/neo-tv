package app.malayalamtv

import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.util.Calendar
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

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
    fun englishMovieOrderHasNoRepeats() {
        assertEquals(ENGLISH_MOVIE_ORDER.size, ENGLISH_MOVIE_ORDER.distinctBy { it.lowercase() }.size)
        assertEquals(ENGLISH_MOVIE_ORDER.size, ENGLISH_MOVIE_ORDER.map { channelMatchKey(it) }.distinct().size)
    }

    @Test
    fun popularFirstPutsEnglishMovieChannelsInOrder() {
        val channels = listOf(
            channel("00s Replay", "Movies"),
            channel("AMC Europe (1080p)", "Movies"),
            channel("HBO Asia HD (1080p)", "Movies"),
            channel("TCM (720p)", "Movies"),
            channel("Zed Movie", "Movies"),
        )
        val sorted = channels.sortedWith(popularFirstComparator(listOf("English Movies")))
        assertEquals(
            listOf("HBO Asia HD (1080p)", "TCM (720p)", "AMC Europe (1080p)", "00s Replay", "Zed Movie"),
            sorted.map { it.name },
        )
    }

    @Test
    fun popularFirstPutsTheMainLanguageBeforeAddedLanguages() {
        val channels = listOf(
            channel("Sony Movies (United States) (720p)", "Movies"),
            channel("Asianet Movies", "Movies"),
            channel("Asianet News", "News"),
        )
        val sorted = channels.sortedWith(popularFirstComparator(listOf("Malayalam", "English Movies")))
        assertEquals(
            listOf("Asianet News", "Asianet Movies", "Sony Movies (United States) (720p)"),
            sorted.map { it.name },
        )
    }

    @Test
    fun englishMoviesPicksPopularFirstByDefault() {
        assertEquals(CHANNEL_SORT_POPULAR_FIRST, channelSortAfterPick(0, listOf("English Movies")))
        assertEquals(CHANNEL_SORT_POPULAR_FIRST, channelSortAfterPick(1, listOf("Malayalam", "English")))
        assertEquals(0, channelSortAfterPick(CHANNEL_SORT_POPULAR_FIRST, listOf("Malayalam")))
        assertEquals(1, channelSortAfterPick(1, listOf("Malayalam", "Tamil")))
    }

    @Test
    fun popularFirstKeepsPlaylistOrderForLanguagesWithoutAnOrder() {
        val channels = listOf(channel("Zed", "Movies"), channel("Alpha", "Movies"))
        val sorted = channels.sortedWith(popularFirstComparator(listOf("Tamil")))
        assertEquals(listOf("Zed", "Alpha"), sorted.map { it.name })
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
        assertTrue(MALAYALAM_EXTRA_SOURCES.none { it.url.contains("open-tv-atlas", ignoreCase = true) })
        assertTrue(MALAYALAM_EXTRA_SOURCES.none { it.url.contains("streamline", ignoreCase = true) })
        assertTrue(MALAYALAM_EXTRA_SOURCES.all { it.url.startsWith("https://") && it.url.endsWith(".m3u") })
        assertEquals(MALAYALAM_EXTRA_SOURCES.size, MALAYALAM_EXTRA_SOURCES.map { it.url }.distinct().size)
    }

    @Test
    fun hindiTamilTeluguHaveExtraSources() {
        for (language in listOf("Hindi", "Tamil", "Telugu")) {
            val sources = extraSourcesFor(language)
            assertEquals(2, sources.size)
            assertTrue(sources.all { it.url.startsWith("https://") && it.url.endsWith(".m3u") })
            assertEquals(sources.size, sources.map { it.url + it.language }.distinct().size)
            // nexonic has the same channels as the main list with other links.
            assertTrue(sources.any { it.name == "nexonic-iptv" && it.knownOnly })
            // India Free TV Hub has all Indian languages, so each language keeps only its own rows.
            assertTrue(sources.any { it.name == "India Free TV Hub" && it.language == language })
        }
        assertEquals(MALAYALAM_EXTRA_SOURCES, extraSourcesFor("Malayalam"))
        assertTrue(extraSourcesFor("Bengali").isEmpty())
        // The ids are stable, so the Malayalam extra caches keep their old names.
        assertEquals("malayalam-extra-1", ChannelStore.extraId("Malayalam", 0))
        assertEquals("hindi-extra-2", ChannelStore.extraId("Hindi", 1))
    }

    @Test
    fun englishLanguageShowsMovieChannelsOnly() {
        val english = LANGUAGES.first { it.name == "English Movies" }
        assertTrue(english.movieOnly)
        assertEquals("https://iptv-org.github.io/iptv/languages/eng.m3u", english.url)
        val sources = extraSourcesFor("English Movies")
        assertEquals(2, sources.size)
        assertTrue(sources.all { it.knownOnly })
        val text = """
            #EXTM3U
            #EXTINF:-1 group-title="Movies",AMC Europe (1080p)
            https://a/1
            #EXTINF:-1 group-title="Movies;Series",50 Cent Action (720p)
            https://a/2
            #EXTINF:-1 group-title="Classic;Movies",70s Cinema
            https://a/3
            #EXTINF:-1 group-title="Movies",80s Rewind
            https://a/6
            #EXTINF:-1 group-title="Movies",Classic Movies Channel
            https://a/7
            #EXTINF:-1 group-title="Movies",TVS Drive In Movie (360p)
            https://a/8
            #EXTINF:-1 group-title="Movies",Cine Mexicano (720p)
            https://a/9
            #EXTINF:-1 group-title="Movies",AMC Europe Romania (576i)
            https://a/10
            #EXTINF:-1 tvg-id="WarnerTV.ro@Romania" group-title="Movies",Warner TV (Romania) (576i)
            https://a/11
            #EXTINF:-1 group-title="Movies",TCM (720p) [Geo-blocked]
            https://a/12
            #EXTINF:-1 group-title="Movies",Cinemax Asia (720p) [Geo-blocked]
            https://a/13
            #EXTINF:-1 group-title="News",Random News (1080p)
            https://a/4
            #EXTINF:-1 group-title="Entertainment",Some Show
            https://a/5
        """.trimIndent()
        // Old movie channels, very low quality and other-language channels stay out.
        assertEquals(
            listOf("AMC Europe (1080p)", "50 Cent Action (720p)"),
            M3uParser.parse(M3uParser.filterMovies(text)).map { it.name },
        )
        assertTrue(isMovieGroup("Movies"))
        assertTrue(isMovieGroup("Classic;Movies"))
        assertFalse(isMovieGroup("News"))
        assertFalse(isMovieGroup("Entertainment"))
        assertTrue(isOldMovieChannel("70s Cinema"))
        assertTrue(isOldMovieChannel("80s Rewind"))
        assertTrue(isOldMovieChannel("1970s Movies"))
        assertTrue(isOldMovieChannel("Cinevault 80s (540p)"))
        assertTrue(isOldMovieChannel("Classic Movies Channel"))
        assertFalse(isOldMovieChannel("00s Replay"))
        assertFalse(isOldMovieChannel("AMC Thrillers (1080p)"))
        assertTrue(isVeryLowQuality("TVS Drive In Movie (360p)"))
        assertTrue(isVeryLowQuality("Classic Cinema (240p)"))
        assertFalse(isVeryLowQuality("Movies! (480p)"))
        assertFalse(isVeryLowQuality("AMC Europe (1080p)"))
        assertFalse(isVeryLowQuality("24 Hour Free Movies"))
        assertTrue(isNonEnglishChannel("Cine Mexicano (720p)"))
        assertTrue(isNonEnglishChannel("FILMBOX+ Comedy Romania"))
        assertTrue(isNonEnglishChannel("Warner TV (Romania) (576i)", "WarnerTV.ro@Romania"))
        assertFalse(isNonEnglishChannel("AMC Thrillers (1080p)"))
        assertFalse(isNonEnglishChannel("MBC 2 (1080p)", "MBC2.ae@SD"))
        assertTrue(isGeoBlockedChannel("TCM (720p) [Geo-blocked]"))
        assertTrue(isGeoBlockedChannel("My Cinema [Geo-blocked]"))
        assertFalse(isGeoBlockedChannel("Cinemax Asia HD (1080p)"))
        assertFalse(isGeoBlockedChannel("AMC Europe (1080p)"))
        assertEquals("English Movies", normalizeLanguage("English"))
        assertEquals("Malayalam", normalizeLanguage("Malayalam"))
    }

    @Test
    fun builtInExtraSourcesCoverTheExtraLanguages() {
        assertTrue(EXTRA_SOURCES_URL.endsWith("/extra-sources.json"))
        for (language in listOf("Malayalam", "English Movies", "Tamil", "Telugu", "Hindi")) {
            assertTrue(extraSourcesFor(language).isNotEmpty())
            assertEquals(BUILTIN_EXTRA_SOURCES[language], extraSourcesFor(language))
        }
    }

    @Test
    fun languageFilterKeepsOnlyOneLanguage() {
        val text = """
            #EXTM3U
            #EXTINF:-1 tvg-language="Hindi" group-title="News",Aaj Tak
            https://a/1
            #EXTINF:-1 tvg-language="Tamil" group-title="News",News18 Tamil Nadu
            https://a/2
            #EXTINF:-1 tvg-language="Hindi;English" group-title="General",Sansad TV
            https://a/3
        """.trimIndent()
        assertEquals(
            listOf("News18 Tamil Nadu"),
            M3uParser.parse(M3uParser.filterByLanguage(text, "Tamil")).map { it.name },
        )
        assertEquals(
            listOf("Aaj Tak", "Sansad TV"),
            M3uParser.parse(M3uParser.filterByLanguage(text, "Hindi")).map { it.name },
        )
        assertTrue(M3uParser.parse(M3uParser.filterByLanguage(text, "Telugu")).isEmpty())
    }

    @Test
    fun extraListWithKnownOnlyDoesNotAddOtherChannels() {
        fun row(name: String, url: String) = Channel(name, url, "News", null, null)
        val main = listOf(row("Aaj Tak (1080p)", "https://a/1"), row("DD News (576p)", "https://a/2"))
        val extra = listOf(
            row("Aaj Tak", "https://b/1"),
            row("Epic TV (Digital)", "https://b/2"),
            row("DD News", "https://b/3"),
        )
        assertEquals(listOf("Aaj Tak", "DD News"), keepKnownChannels(extra, main).map { it.name })
    }

    @Test
    fun languageExtrasMergeWithTheMainListAndKeepOrder() {
        fun row(name: String, url: String, group: String) = Channel(name, url, group, null, null)
        val main = listOf(
            row("DD News (576p)", "https://a/1", "News"),
            row("Dangal TV (576p)", "https://a/2", "Entertainment"),
            row("Aastha TV (576p)", "https://a/3", "Religious"),
            row("B4U Movies (576p)", "https://a/4", "Movies"),
        )
        val extra = listOf(
            row("DD News", "https://b/1", "India"),
            row("Dangal TV", "https://b/2", "India"),
            row("Aastha TV", "https://b/3", "Devotional"),
            row("DD Retro", "https://b/4", "General"),
        )
        // Two main links failed, so the working extra links take their place. One row per channel stays.
        val dead = setOf("https://a/1", "https://a/2")
        val merged = mergeLanguageChannels(main, extra, isDead = { it in dead })
        assertEquals(
            listOf("DD News (576p)", "Dangal TV (576p)", "Aastha TV (576p)", "B4U Movies (576p)", "DD Retro"),
            merged.map { it.name },
        )
        assertEquals(
            listOf("https://b/1", "https://b/2", "https://a/3", "https://a/4", "https://b/4"),
            merged.map { it.url },
        )
        // Extra links do not change the group of a main channel. A new extra channel keeps its own group.
        assertEquals(
            listOf("News", "Entertainment", "Religious", "Movies", "General"),
            merged.map { it.group },
        )
        assertEquals(
            listOf("B4U Movies (576p)", "Dangal TV (576p)", "DD News (576p)", "DD Retro", "Aastha TV (576p)"),
            merged.sortedBy { categoryRank(it.group) }.map { it.name },
        )
    }

    @Test
    fun extraLinkKeepsTheMainNameGroupAndTagsOnASlowNetwork() {
        fun row(name: String, url: String, group: String) =
            Channel(name, url, group, logo = "https://logo/$name", userAgent = null)
        val main = listOf(row("Star Maa (1080p) [Not 24/7]", "https://a/1", "Entertainment"))
        val extra = listOf(row("Star Maa", "https://b/1", "India"))
        // The slow network picks the light extra link, but the main row's name, group, logo and tags stay.
        val merged = mergeLanguageChannels(main, extra, qualityTier = QUALITY_LOW)
        assertEquals(1, merged.size)
        assertEquals("https://b/1", merged.first().url)
        assertEquals("Star Maa (1080p) [Not 24/7]", merged.first().name)
        assertEquals("Entertainment", merged.first().group)
        assertEquals("https://logo/Star Maa (1080p) [Not 24/7]", merged.first().logo)
        assertTrue(isPartTimeChannel(merged.first().name))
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
        // A language in brackets is a note, not part of the channel name.
        assertEquals(channelMatchKey("DD Saptagiri (576p)"), channelMatchKey("DD Saptagiri (Telugu)"))
        assertEquals(channelMatchKey("DD Yadagiri (576p)"), channelMatchKey("DD Yadagiri (Telugu)"))
        assertEquals(channelMatchKey("DD Podhigai (576p)"), channelMatchKey("DD Podhigai (Tamil)"))
    }

    @Test
    fun teluguExtraChannelsDoNotDuplicateTheMainRows() {
        fun row(name: String, url: String, group: String) = Channel(name, url, group, null, null)
        val main = listOf(
            row("DD Saptagiri (576p)", "https://a/saptagiri", "General"),
            row("DD Yadagiri (576p)", "https://a/yadagiri", "General"),
            row("TV9 Telugu (1080p)", "https://a/tv9", "News"),
        )
        val hub = listOf(
            row("DD Saptagiri (Telugu)", "https://b/saptagiri", "General"),
            row("DD Yadagiri (Telugu)", "https://b/yadagiri", "General"),
            row("TV9 Telugu", "https://b/tv9", "News"),
            row("ETV Bal Bharat", "https://b/balbharat", "Kids"),
        )
        for (tier in listOf(QUALITY_HIGH, QUALITY_MEDIUM, QUALITY_LOW)) {
            val merged = mergeLanguageChannels(main, hub, qualityTier = tier)
            assertEquals(4, merged.size)
            assertEquals(
                listOf("DD Saptagiri (576p)", "DD Yadagiri (576p)", "TV9 Telugu (1080p)", "ETV Bal Bharat"),
                merged.map { it.name },
            )
            // The main 576p links win while they are live. The 1080p TV9 link wins on a good network;
            // on a slower network the light extra link wins, but the main name and group stay.
            val tv9 = if (tier == QUALITY_HIGH) "https://a/tv9" else "https://b/tv9"
            assertEquals(
                listOf("https://a/saptagiri", "https://a/yadagiri", tv9, "https://b/balbharat"),
                merged.map { it.url },
            )
            assertEquals("News", merged[2].group)
        }
        // A dead main link loses to the working extra link, and the main row stays.
        val dead = setOf("https://a/saptagiri")
        val merged = mergeLanguageChannels(main, hub, isDead = { it in dead })
        assertEquals("https://b/saptagiri", merged.first().url)
        assertEquals("DD Saptagiri (576p)", merged.first().name)
        assertEquals("General", merged.first().group)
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
        assertEquals(4, categoryRank("Devotional"))
        val groups = listOf("Religious", "News", "Music", "Entertainment", "Movies", "General", "Devotional")
        assertEquals(
            listOf("Movies", "Entertainment", "News", "Music", "General", "Religious", "Devotional"),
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

    @Test
    fun playbackAgentsUseTheChannelThenTheFallbacks() {
        assertEquals(
            listOf("ChannelAgent", FALLBACK_PLAYER_UA, TV_PLAYER_UA, VLC_PLAYER_UA),
            playbackAgents("ChannelAgent", "DefaultAgent"),
        )
        assertEquals(
            listOf("DefaultAgent", FALLBACK_PLAYER_UA, TV_PLAYER_UA, VLC_PLAYER_UA),
            playbackAgents(null, "DefaultAgent"),
        )
        assertEquals(
            listOf(FALLBACK_PLAYER_UA, TV_PLAYER_UA, VLC_PLAYER_UA),
            playbackAgents(FALLBACK_PLAYER_UA, null),
        )
    }

    @Test
    fun linkTestTriesThePlayerAgentsAndStopsOnNotFound() {
        val requests = AtomicInteger(0)
        val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        val worker = Thread {
            try {
                while (!server.isClosed) {
                    val socket = server.accept()
                    socket.use { s ->
                        val reader = BufferedReader(InputStreamReader(s.getInputStream()))
                        val requestLine = reader.readLine() ?: return@use
                        var agent: String? = null
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            if (line.startsWith("User-Agent:", ignoreCase = true)) {
                                agent = line.substringAfter(':').trim()
                            }
                        }
                        requests.incrementAndGet()
                        val path = requestLine.split(' ').getOrNull(1).orEmpty()
                        val code = when {
                            path == "/missing" -> 404
                            agent == FALLBACK_PLAYER_UA -> 200
                            else -> 403
                        }
                        val reply = "HTTP/1.1 $code X\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                        s.getOutputStream().write(reply.toByteArray())
                        s.getOutputStream().flush()
                    }
                }
            } catch (_: Exception) {
            }
        }
        worker.isDaemon = true
        worker.start()
        try {
            val client = OkHttpClient.Builder()
                .connectTimeout(2, TimeUnit.SECONDS)
                .readTimeout(2, TimeUnit.SECONDS)
                .callTimeout(4, TimeUnit.SECONDS)
                .build()
            val base = "http://127.0.0.1:${server.localPort}"
            val channel = Channel("Test", "$base/ok", "News", null, "ChannelAgent")
            assertTrue(probeHttp(client, channel, channel.url, playbackAgents(channel.userAgent, null)))
            requests.set(0)
            val missing = Channel("Missing", "$base/missing", "News", null, null)
            assertFalse(probeHttp(client, missing, missing.url, playbackAgents(null, null)))
            // A 404 does not depend on the user agent, so it stops after the first try.
            assertEquals(1, requests.get())
        } finally {
            server.close()
        }
    }

    @Test
    fun fastMovieCheckRejectsSlowForeignAndLowQualityStreams() {
        val segment = ByteArray(200 * 1024) { 1 }
        val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        val worker = Thread {
            try {
                while (!server.isClosed) {
                    val socket = server.accept()
                    socket.use { s ->
                        val reader = BufferedReader(InputStreamReader(s.getInputStream()))
                        val requestLine = reader.readLine() ?: return@use
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                        }
                        val path = requestLine.split(' ').getOrNull(1).orEmpty()
                        val (type, body) = when (path) {
                            "/master.m3u8" -> "application/vnd.apple.mpegurl" to (
                                "#EXTM3U\n#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"a\",LANGUAGE=\"en\"\n" +
                                    "#EXT-X-STREAM-INF:BANDWIDTH=2000000,RESOLUTION=1280x720\nmedia.m3u8\n"
                                ).toByteArray()
                            "/media.m3u8" -> "application/vnd.apple.mpegurl" to
                                "#EXTM3U\n#EXTINF:6,\nseg.ts\n".toByteArray()
                            "/foreign.m3u8" -> "application/vnd.apple.mpegurl" to (
                                "#EXTM3U\n#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"a\",LANGUAGE=\"hi\"\n" +
                                    "#EXT-X-STREAM-INF:BANDWIDTH=2000000,RESOLUTION=1280x720\nmedia.m3u8\n"
                                ).toByteArray()
                            "/low.m3u8" -> "application/vnd.apple.mpegurl" to (
                                "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=500000,RESOLUTION=640x360\nmedia.m3u8\n"
                                ).toByteArray()
                            "/slow.m3u8" -> "application/vnd.apple.mpegurl" to
                                "#EXTM3U\n#EXTINF:6,\nsmall.ts\n".toByteArray()
                            "/small.ts" -> "video/mp2t" to ByteArray(1024) { 1 }
                            else -> "video/mp2t" to segment
                        }
                        val header = "HTTP/1.1 200 OK\r\nContent-Type: $type\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                        s.getOutputStream().write(header.toByteArray())
                        s.getOutputStream().write(body)
                        s.getOutputStream().flush()
                    }
                }
            } catch (_: Exception) {
            }
        }
        worker.isDaemon = true
        worker.start()
        try {
            val client = OkHttpClient.Builder()
                .connectTimeout(2, TimeUnit.SECONDS)
                .readTimeout(2, TimeUnit.SECONDS)
                .callTimeout(4, TimeUnit.SECONDS)
                .build()
            val base = "http://127.0.0.1:${server.localPort}"
            fun check(path: String) = probeFastStream(
                client,
                Channel("Movie", "$base$path", "Movies", null, null, fastCheck = true),
                "$base$path",
                listOf("TestAgent"),
                minKbps = 500,
            )
            // A fast English 720p stream passes.
            assertTrue(check("/master.m3u8"))
            // A stream with only a non-English sound track fails.
            assertFalse(check("/foreign.m3u8"))
            // A stream with only a 360p picture fails.
            assertFalse(check("/low.m3u8"))
            // A stream that sends too little data fails.
            assertFalse(check("/slow.m3u8"))
        } finally {
            server.close()
        }
    }

    @Test
    fun builtinLinkIsUsedWhenThePlaylistLinkIsDead() {
        val main = Channel("Asianet Cinema (576p)", "https://b-tr1.planetcast.in/asianet/master.m3u8", "Movies", null, null)
        val builtin = builtinLinksFor(main.name)
        assertEquals(1, builtin.size)
        val extra = Channel("Asianet Cinema", "https://p-tr1.planetcast.in/asianet/master.m3u8", "India", null, null)
        // When the main link and another link are dead, the CloudFront link is picked. The main name stays.
        val dead = setOf(main.url, extra.url)
        val byBuiltin = mergeLanguageChannels(listOf(main), builtin + extra, isDead = { it in dead })
        assertEquals(1, byBuiltin.size)
        assertEquals("Asianet Cinema (576p)", byBuiltin[0].name)
        assertEquals("Movies", byBuiltin[0].group)
        assertEquals("https://d2de7cj2i2iwkc.cloudfront.net/asianet/master.m3u8", byBuiltin[0].url)
        // When the builtin link is dead too, the other working link is picked.
        val dead2 = setOf(main.url, builtin[0].url)
        val byExtra = mergeLanguageChannels(listOf(main), builtin + extra, isDead = { it in dead2 })
        assertEquals(extra.url, byExtra[0].url)
        // The builtin link joins in any spelling of the channel name.
        assertEquals(builtin[0].url, builtinLinksFor("Asianet Cinema (576p) [Geo-locked]")[0].url)
        assertTrue(builtinLinksFor("Asianet News").isEmpty())
    }

    @Test
    fun otherLanguageRowsStayOutOfTheMalayalamList() {
        fun ch(name: String, group: String) = Channel(name, "https://example.com/$name", group, null, null)
        val mainKeys = setOf(channelMatchKey("Asianet News (1080p)"), channelMatchKey("Asianet Cinema (576p)"))
        assertTrue(isMalayalamExtraChannel(ch("Asianet News (1080p)", "Malayalam News"), mainKeys))
        assertTrue(isMalayalamExtraChannel(ch("Kaumudy TV (720p)", "Malayalam Entertainment"), mainKeys))
        assertTrue(isMalayalamExtraChannel(ch("KCL TV (720p)", "Kerala Local"), mainKeys))
        // A channel of the main list from an extra list with country groups stays in.
        assertTrue(isMalayalamExtraChannel(ch("Asianet Cinema", "India"), mainKeys))
        // Kids and Sports rows from the extra list in other languages stay out.
        assertFalse(isMalayalamExtraChannel(ch("Kochu TV (576p) [Geo-locked]", "Kids (India)"), mainKeys))
        assertFalse(isMalayalamExtraChannel(ch("Sony Yay! (1080p)", "Kids (India)"), mainKeys))
        assertFalse(isMalayalamExtraChannel(ch("Sony Sports Ten 1 HD (1080p)", "Sports (India)"), mainKeys))
        assertFalse(isMalayalamExtraChannel(ch("Unknown Movie Channel", "Classic;Comedy;Movies"), mainKeys))
    }

    @Test
    fun linkTestMarksAPlaylistWithDeadVideoAsDown() {
        val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        val worker = Thread {
            try {
                while (!server.isClosed) {
                    val socket = server.accept()
                    socket.use { s ->
                        val reader = BufferedReader(InputStreamReader(s.getInputStream()))
                        val requestLine = reader.readLine() ?: return@use
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                        }
                        val path = requestLine.split(' ').getOrNull(1).orEmpty()
                        val (code, body) = when (path) {
                            "/live.m3u8" -> 200 to "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=2000000\nmedia.m3u8\n".toByteArray()
                            "/media.m3u8" -> 200 to "#EXTM3U\n#EXTINF:6,\nseg.ts\n".toByteArray()
                            "/seg.ts" -> 200 to ByteArray(64 * 1024) { 1 }
                            "/dead.m3u8" -> 200 to "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=2000000\ndeadmedia.m3u8\n".toByteArray()
                            "/deadmedia.m3u8" -> 200 to "#EXTM3U\n#EXTINF:6,\nwrong.ts\n".toByteArray()
                            "/wrong.ts" -> 404 to ByteArray(0)
                            else -> 404 to ByteArray(0)
                        }
                        val type = if (path.endsWith(".m3u8")) "application/vnd.apple.mpegurl" else "video/mp2t"
                        val header = "HTTP/1.1 $code X\r\nContent-Type: $type\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                        s.getOutputStream().write(header.toByteArray())
                        s.getOutputStream().write(body)
                        s.getOutputStream().flush()
                    }
                }
            } catch (_: Exception) {
            }
        }
        worker.isDaemon = true
        worker.start()
        try {
            val client = OkHttpClient.Builder()
                .connectTimeout(2, TimeUnit.SECONDS)
                .readTimeout(2, TimeUnit.SECONDS)
                .callTimeout(4, TimeUnit.SECONDS)
                .build()
            val base = "http://127.0.0.1:${server.localPort}"
            val good = Channel("Good", "$base/live.m3u8", "News", null, null)
            assertTrue(probePlayableResult(client, good, good.url, listOf("TestAgent")).ok)
            // The playlist and media list answer, but the video segment is missing: the link is down.
            val dead = Channel("Dead", "$base/dead.m3u8", "News", null, null)
            assertFalse(probePlayableResult(client, dead, dead.url, listOf("TestAgent")).ok)
        } finally {
            server.close()
        }
    }
}

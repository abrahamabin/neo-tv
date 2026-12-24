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
}

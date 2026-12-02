package com.cartube.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeTest {

    @Test
    fun readsVideoIdFromCommonAddresses() {
        listOf(
            "https://youtu.be/dQw4w9WgXcQ?si=abc",
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://m.youtube.com/watch?list=x&v=dQw4w9WgXcQ",
            "https://youtube.com/shorts/dQw4w9WgXcQ",
            "https://www.youtube.com/live/dQw4w9WgXcQ?feature=share"
        ).forEach { assertEquals(it, "dQw4w9WgXcQ", YouTubeUrls.videoId(it)) }
    }

    @Test
    fun rejectsOtherSitesAndBadIds() {
        assertNull(YouTubeUrls.videoId("https://example.com/watch?v=dQw4w9WgXcQ"))
        assertNull(YouTubeUrls.videoId("https://evilyoutube.com/watch?v=dQw4w9WgXcQ"))
        assertNull(YouTubeUrls.videoId("https://www.youtube.com/watch?v=abc'%29%3B"))
        assertNull(YouTubeUrls.fromText("xem cái này https://example.com/x"))
        assertNull(YouTubeUrls.fromText("javascript:alert(1)"))
    }

    @Test
    fun sharedTextBecomesAWatchAddress() {
        assertEquals(
            "https://m.youtube.com/watch?v=dQw4w9WgXcQ&t=42",
            YouTubeUrls.fromText("Hay lắm https://youtu.be/dQw4w9WgXcQ?t=42")
        )
    }

    @Test
    fun playlistsKeepTheirAddressOverHttps() {
        assertEquals(
            "https://www.youtube.com/playlist?list=PL123",
            YouTubeUrls.fromText("http://www.youtube.com/playlist?list=PL123")
        )
    }

    @Test
    fun searchTextIsEncoded() {
        assertEquals(
            "https://m.youtube.com/results?search_query=lofi+%26+chill",
            YouTubeUrls.search(" lofi & chill ")
        )
    }

    @Test
    fun sponsorBlockSendsOnlyAHashPrefix() {
        val prefix = SponsorBlockClient.hashPrefix("dQw4w9WgXcQ")
        assertTrue(prefix.matches(Regex("[0-9a-f]{4}")))
    }

    @Test
    fun sponsorBlockKeepsOnlyThisVideosSkips() {
        val body = """[
          {"videoID":"other000000","segments":[{"segment":[1,2],"actionType":"skip"}]},
          {"videoID":"dQw4w9WgXcQ","segments":[
            {"segment":[30.5,40],"actionType":"skip"},
            {"segment":[5,9],"actionType":"skip"},
            {"segment":[50,60],"actionType":"mute"},
            {"segment":[9,9],"actionType":"skip"}
          ]}
        ]"""
        assertEquals(
            listOf(Segment(5.0, 9.0), Segment(30.5, 40.0)),
            SponsorBlockClient.parse(body, "dQw4w9WgXcQ")
        )
    }

    @Test
    fun scriptsRunOnlyOnYouTube() {
        assertTrue(ScriptInjector.isYouTubePage("https://m.youtube.com/watch?v=x"))
        assertFalse(ScriptInjector.isYouTubePage("https://accounts.google.com/"))
    }

    @Test
    fun readsWhatThePlayerIsDoing() {
        val now = NowPlaying.parse(
            """{"state":"playing","title":"Lofi","author":"A","id":"dQw4w9WgXcQ",
                "duration":90.5,"position":3}"""
        )
        assertEquals(
            NowPlaying(NowPlaying.State.PLAYING, "Lofi", "A", "dQw4w9WgXcQ", 90500, 3000),
            now
        )
    }

    @Test
    fun badPlayerAnswersCountAsNothingPlaying() {
        assertEquals(NowPlaying.NOTHING, NowPlaying.parse("null"))
        assertEquals(NowPlaying.NOTHING, NowPlaying.parse("""{"state":"none"}"""))
        val odd = NowPlaying.parse("""{"state":"paused","id":"../x","duration":null}""")
        assertEquals("", odd.videoId)
        assertEquals(0L, odd.durationMs)
    }

    @Test
    fun tabletAgentKeepsTheChromeVersion() {
        val phone = "Mozilla/5.0 (Linux; Android 14; Pixel 8; wv) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Version/4.0 Chrome/130.0.0.0 Mobile Safari/537.36"
        val tablet = UserAgents.build(phone, true)
        assertTrue(tablet.contains("Chrome/130.0.0.0 Safari"))
        assertFalse(tablet.contains("Mobile"))
        assertFalse(UserAgents.build(phone, false).contains("wv"))
    }
}

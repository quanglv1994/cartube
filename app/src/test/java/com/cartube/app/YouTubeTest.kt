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
    fun readsTheFocusedTextBox() {
        assertEquals(
            TextField(TextField.Kind.PASSWORD, "https://accounts.google.com"),
            TextField.parse("""{"kind":"password","origin":"https://accounts.google.com"}""")
        )
        assertNull(TextField.parse("null"))
        assertNull(TextField.parse("""{"kind":"password","origin":"http://example.com"}"""))
        assertNull(TextField.parse("""{"kind":"other","origin":"https://m.youtube.com"}"""))
    }

    @Test
    fun typedTextCannotBreakOutOfTheScript() {
        val call = ScriptInjector.fillCall("https://m.youtube.com", "a\"');alert(1)//</script>")
        assertTrue(call.endsWith("""("https://m.youtube.com","a\"');alert(1)//<\/script>")"""))
    }

    @Test
    fun addressFollowsTheChosenLayout() {
        assertEquals(
            "https://www.youtube.com/watch?v=x",
            YouTubeUrls.forLayout("https://m.youtube.com/watch?v=x", true)
        )
        assertEquals("https://m.youtube.com/", YouTubeUrls.forLayout("https://www.youtube.com/", false))
        val other = "https://m.youtube.com.example.com/"
        assertEquals(other, YouTubeUrls.forLayout(other, true))
    }

    @Test
    fun desktopAgentLooksLikeAComputer() {
        val phone = "Mozilla/5.0 (Linux; Android 16; X; wv) Chrome/140.0.0.0 Mobile Safari/537.36"
        val desktop = UserAgents.build(phone, true, true)
        assertTrue(desktop.contains("X11; Linux x86_64"))
        assertFalse(desktop.contains("Android"))
    }

    @Test
    fun menuChoiceBecomesTheSavedQuality() {
        assertEquals(Quality.P144, Quality.fromPick("tiny"))
        assertEquals(Quality.P240, Quality.fromPick("small"))
        assertEquals(Quality.AUTO, Quality.fromPick("auto"))
        assertEquals(Quality.P1080, Quality.fromPick("hd2160"))
        assertNull(Quality.fromPick("null"))
    }

    @Test
    fun readsSubscriptionsAndLikedVideos() {
        val channels = YouTubeLibrary.parse(
            """{"nextPageToken":"CDIQAA","items":[
              {"id":"x","snippet":{"title":"Kênh A","resourceId":{"channelId":"UCabc_123"}}},
              {"id":"y","snippet":{"title":"Hỏng","resourceId":{"channelId":"a/b?c"}}}
            ]}""",
            YouTubeLibrary.Kind.SUBSCRIPTIONS
        )
        assertEquals("CDIQAA", channels.next)
        assertEquals(
            listOf(
                YouTubeLibrary.Entry("Kênh A", "", "https://www.youtube.com/channel/UCabc_123/videos")
            ),
            channels.entries
        )
        val liked = YouTubeLibrary.parse(
            """{"items":[{"id":"dQw4w9WgXcQ","snippet":{"title":"Bài","channelTitle":"Ca sĩ"}}]}""",
            YouTubeLibrary.Kind.LIKED
        )
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", liked.entries.single().url)
        assertNull(liked.next)
    }

    @Test
    fun readsGooglesErrorName() {
        assertEquals(
            "accessNotConfigured",
            YouTubeLibrary.errorReason("""{"error":{"errors":[{"reason":"accessNotConfigured"}]}}""")
        )
        assertNull(YouTubeLibrary.errorReason("<html>"))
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

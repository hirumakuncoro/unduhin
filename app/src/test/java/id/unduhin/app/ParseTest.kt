package id.unduhin.app

import org.junit.Assert.*
import org.junit.Test

class ParseTest {
    @Test fun progressWithTotal() {
        val p = Parse.progress("UNDUHIN 500 1000 NA 2048 12")!!
        assertEquals(500L, p.downloaded); assertEquals(1000L, p.total)
        assertEquals(0.5f, p.fraction!!, 0.001f); assertEquals(12L, p.etaSec)
    }
    @Test fun progressFallsBackToEstimate() {
        val p = Parse.progress("UNDUHIN 10 NA 200 NA NA")!!
        assertEquals(200L, p.total); assertNull(p.speed); assertNull(p.etaSec)
    }
    @Test fun progressIgnoresOtherLines() {
        assertNull(Parse.progress("[download] Destination: x.mp4"))
        assertNull(Parse.progress("UNDUHIN garbage"))
    }
    @Test fun infoParsesHeightsAndSkipsAudioOnly() {
        val json = """{"title":"T","uploader":"U","duration":61,"thumbnail":"http://t/x.jpg","formats":[
            {"height":720,"vcodec":"avc1"},{"height":1080,"vcodec":"vp9"},{"height":720,"vcodec":"vp9"},
            {"height":null,"vcodec":"none"},{"height":144,"vcodec":"none"}]}"""
        val i = Parse.info("http://u", json)
        assertEquals(listOf(1080, 720), i.heights); assertEquals("T", i.title); assertEquals(61L, i.durationSec)
    }
    @Test fun errorMapping() {
        assertTrue(Parse.error("ERROR: Sign in to confirm you're not a bot") is EngineError.NeedLogin)
        assertTrue(Parse.error("ERROR: Unsupported URL: foo") is EngineError.BadLink)
        assertTrue(Parse.error("ERROR: Video unavailable") is EngineError.Unavailable)
        assertTrue(Parse.error("ERROR: weird") is EngineError.Other)
    }
    @Test fun argsForChoices() {
        assertEquals(listOf("-f", "bestaudio", "-x", "--audio-format", "mp3"), Parse.args(Choice.Audio("mp3")))
        assertTrue(Parse.args(Choice.Video(720))[1].contains("height<=720"))
    }
}

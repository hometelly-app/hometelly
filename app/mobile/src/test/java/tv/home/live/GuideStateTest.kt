package tv.home.live

import org.junit.Assert.*
import org.junit.Test

class GuideStateTest {
    private val state=GuideState()
    private val channels=listOf(Channel("unique","1","Test","","","","c"))
    private val cached=mapOf("c" to listOf(Show(1,10,"First","",""),Show(10,20,"Second","","")))
    private fun restore() {
        assertTrue(state.replace(state.begin("feed"),cached,channels,5))
    }

    @Test fun coldStartAndMissingFeed() {
        val token=state.begin("feed")
        assertEquals("Loading programme guide",state.missing("c"))
        state.failed(token,"Timeout")
        assertEquals("Guide unavailable",state.missing("c"))
    }
    @Test fun cachedXmlWithMissingMetadataAndDistinctChannelId() {
        val xml="""<tv><programme channel="c" start="20261217100000" stop="20261217110000"/></tv>"""
        val dir=java.nio.file.Files.createTempDirectory("guide").toFile()
        val file=cacheFile(dir,"guide","feed")
        val data=try {
            file.writeText(xml)
            assertFalse(cacheFile(dir,"guide","other").exists())
            file.inputStream().use { guide(it,"https://example.invalid/") }
        } finally { file.delete(); dir.delete() }
        assertTrue(state.replace(state.begin("feed"),data,channels,5))
        assertEquals("Untitled",state.entries.getValue("c").single().title)
        assertEquals("Guide unavailable",state.missing("unique"))
    }
    @Test fun delayedThenFailedRefresh() {
        restore()
        val token=state.begin("feed")
        assertEquals("Refreshing existing guide",state.status)
        assertSame(cached,state.entries)
        state.failed(token,"Timeout")
        assertSame(cached,state.entries)
        assertEquals("Timeout",state.failure)
    }
    @Test fun successfulReplacementAndLateCompletion() {
        restore()
        val old=state.begin("feed")
        val fresh=state.begin("feed")
        val newer=mapOf("c" to listOf(Show(2,12,"Updated","","")))
        assertTrue(state.replace(fresh,newer,channels,5))
        assertFalse(state.replace(old,cached,channels,5){ fail("stale write") })
        state.failed(old,"Timeout")
        assertSame(newer,state.entries)
        assertEquals("",state.failure)
    }
    @Test fun cancellationAndSourceSwitch() {
        restore()
        val old=state.begin("feed")
        state.cancel()
        assertFalse(state.replace(old,cached,channels,5){ fail("cancelled write") })
        val next=state.begin("feed")
        state.begin("other")
        assertTrue(state.entries.isEmpty())
        assertFalse(state.replace(next,cached,channels,5))
    }
    @Test fun rejectExpiredUnmatchedOrUnwritableReplacement() {
        restore()
        val token=state.begin("feed")
        assertThrows(IllegalArgumentException::class.java){ state.replace(token,cached,channels,20) }
        assertThrows(IllegalArgumentException::class.java){ state.replace(token,mapOf("unique" to cached.getValue("c")),channels,5) }
        assertThrows(IllegalStateException::class.java){ state.replace(token,cached.toMap(),channels,5){ error("write") } }
        assertSame(cached,state.entries)
    }
    @Test fun boundaryAndGap() {
        restore()
        val shows=state.entries.getValue("c")
        assertEquals("First",shows.at(9).first?.title)
        assertEquals("Second",shows.at(10).first?.title)
        assertNull(shows.at(20).first)
        assertEquals("No programme scheduled",state.missing("c"))
    }
}

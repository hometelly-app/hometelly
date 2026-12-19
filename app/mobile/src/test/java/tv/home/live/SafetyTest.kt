package tv.home.live
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
class SafetyTest {
    @get:Rule val folder=TemporaryFolder()

    @Test fun limitedStreamStopsAtMaximum() {
        assertEquals(10,ByteArray(10).inputStream().limited(10).readBytes().size)
        assertTrue(runCatching { ByteArray(11).inputStream().limited(10).readBytes() }.exceptionOrNull() is LimitExceeded)
    }
    @Test fun longGuideTextIsCapped() {
        val huge="<tv><programme channel=\"a\" start=\"20261102000000\" stop=\"20261102010000\"><title>"+"x".repeat(100)+"</title></programme></tv>"
        // Parsing succeeds under the limit and titles are capped.
        val shows=guide(("<tv><programme channel=\"a\" start=\"20261102000000\" stop=\"20261102010000\"><title>"+"t".repeat(5000)+"</title></programme></tv>").byteInputStream(),"http://tv/")
        assertEquals(Limits.TITLE,shows.getValue("a").single().title.length)
        assertNotNull(huge)
    }
    @Test fun capKeepsSurrogatePairsWhole() {
        val s="a".repeat(9)+"\uD83D\uDE00"
        val c=s.cap(10)
        assertEquals(9,c.length)
        assertEquals("abc",("abc").cap(10))
    }
    @Test fun externalEntitiesAreNotRead() {
        val secret=folder.newFile("secret.txt").apply { writeText("SECRET-MARKER") }
        val xml="""<?xml version="1.0"?><!DOCTYPE tv [<!ENTITY x SYSTEM "${secret.toURI()}">]>
            <tv><programme channel="a" start="20261102000000" stop="20261102010000"><title>&x;</title></programme></tv>"""
        val title=runCatching { guide(xml.byteInputStream(),"http://tv/") }.getOrNull()?.get("a")?.single()?.title.orEmpty()
        assertFalse(title.contains("SECRET-MARKER"))
    }
    @Test fun staleTempFilesAreRemovedAndCachesKept() {
        folder.newFile("guide123.part"); folder.newFile("epg9.part")
        val keep=folder.newFile("programme-index")
        assertEquals(2,cleanStaleTemp(folder.root))
        assertTrue(keep.exists())
        assertEquals(1,folder.root.listFiles()!!.size)
    }
    @Test fun redactionRemovesAddresses() {
        val text="Failed http://user:pw@203.0.113.8:8000/api/channels.m3u at 203.0.113.9 and fe80:0:0:0:1:2:3:4 mail a@b.example"
        val out=redact(text)
        for(secret in listOf("203.0.113","user","pw@","channels.m3u","fe80","a@b")) assertFalse(secret,out.contains(secret))
        assertEquals("HomeTelly 0.3.3 · Android 14",redact("HomeTelly 0.3.3 · Android 14"))
    }
    @Test fun advisoriesWarnWithoutBlockingLan() {
        assertTrue(Source(true,"10.0.0.5").advisories().isEmpty())
        assertTrue(Source(true,"tunarr").advisories().isEmpty())
        assertTrue(Source(true,"http://tunarr.local:8000").advisories().isEmpty())
        assertTrue(Source(false,"https://example.invalid/list.m3u").advisories().isEmpty())
        assertEquals(1,Source(false,"http://example.com/list.m3u").advisories().size)
        assertEquals(1,Source(false,"https://u:p@example.com/list.m3u").advisories().size)
        // Validation itself still accepts every one of these.
        assertEquals("http://example.com/list.m3u",Source(false,"http://example.com/list.m3u").playlist)
    }
    @Test fun indexWriteLeavesNoTempFile() {
        ProgrammeIndex(folder.root,"k",1).save(mapOf("id" to listOf(Show(1,2,"t","","" ))))
        assertEquals(listOf("programme-index"),folder.root.list()!!.toList())
    }
    @Test fun expiredCacheIsRejectedByGuideState() {
        val state=GuideState()
        val ch=listOf(Channel("a","1","A","http://tv/a","","", "a"))
        val token=state.begin("x")
        val old=mapOf("a" to listOf(Show(1,2,"old","","")))
        assertTrue(runCatching { state.replace(token,old,ch,1000) }.exceptionOrNull()?.message=="Expired guide")
        assertTrue(state.entries.isEmpty())
    }
    @Test fun programmeTransitionAtBoundary() {
        val a=Show(0,100,"A","",""); val b=Show(100,200,"B","","")
        val list=listOf(a,b)
        assertEquals(a to b,list.at(99))
        assertEquals(b to null,list.at(100))
        assertEquals(null to a,listOf(a).at(-1))
    }
    @Test fun tooManyProgrammesIsRejected() {
        val one="""<programme channel="a" start="20261102000000" stop="20261102010000"><title>T</title></programme>"""
        val saved=Limits.PROGRAMMES
        try {
            Limits.PROGRAMMES=2
            assertEquals(2,guide("<tv>$one$one</tv>".byteInputStream(),"http://tv/").getValue("a").size)
            assertTrue(runCatching { guide("<tv>$one$one$one</tv>".byteInputStream(),"http://tv/") }.exceptionOrNull() is LimitExceeded)
        } finally { Limits.PROGRAMMES=saved }
    }    private fun redirect(from:String,to:String?,code:Int=302):Response {
        val b=Response.Builder().request(Request.Builder().url(from).build()).protocol(Protocol.HTTP_1_1).code(code).message("x")
        if(to!=null) b.header("Location",to)
        return b.build()
    }
    @Test fun httpsToHttpRedirectIsBlockedOthersAreNot() {
        assertTrue(isDowngrade(redirect("https://example.invalid/a","http://example.invalid/b")))
        assertTrue(isDowngrade(redirect("https://example.invalid/a","http://10.0.0.5:8000/b")))
        assertFalse(isDowngrade(redirect("https://example.invalid/a","https://other.invalid/b")))
        assertFalse(isDowngrade(redirect("https://example.invalid/a","/relative")))
        assertFalse(isDowngrade(redirect("https://example.invalid/a","//other.invalid/b")))
        assertFalse(isDowngrade(redirect("http://10.0.0.5:8000/a","http://10.0.0.5:8000/b")))
        assertFalse(isDowngrade(redirect("http://example.invalid/a","https://example.invalid/b")))
        assertFalse(isDowngrade(redirect("https://example.invalid/a",null)))
        assertFalse(isDowngrade(redirect("https://example.invalid/a","http://example.invalid/b",code=200)))
    }
    @Test fun typicalXmltvDoctypeIsAccepted() {
        val xml="""<?xml version="1.0" encoding="UTF-8"?><!DOCTYPE tv SYSTEM "xmltv.dtd">
            <tv><programme channel="a" start="20261102000000" stop="20261102010000"><title>T</title></programme></tv>"""
        assertEquals("T",guide(xml.byteInputStream(),"http://tv/").getValue("a").single().title)
    }
    @Test fun externalDtdIsNotLoaded() {
        val dtd=folder.newFile("x.dtd").apply { writeText("<!ENTITY x \"DTD-WAS-LOADED\">") }
        val xml="""<?xml version="1.0"?><!DOCTYPE tv SYSTEM "${dtd.toURI()}">
            <tv><programme channel="a" start="20261102000000" stop="20261102010000"><title>T&x;</title></programme></tv>"""
        val title=runCatching { guide(xml.byteInputStream(),"http://tv/") }.getOrNull()?.get("a")?.single()?.title.orEmpty()
        assertFalse(title.contains("DTD-WAS-LOADED"))
    }
    @Test fun entityExpansionBombIsRejected() {
        val lol=buildString {
            append("<?xml version=\"1.0\"?><!DOCTYPE tv [<!ENTITY a \"aaaaaaaaaa\">")
            var prev="a"
            for(n in 'b'..'k') { append("<!ENTITY $n \"&$prev;&$prev;&$prev;&$prev;&$prev;&$prev;&$prev;&$prev;&$prev;&$prev;\">"); prev=n.toString() }
            append("]><tv><programme channel=\"a\" start=\"20261102000000\" stop=\"20261102010000\"><title>&$prev;</title></programme></tv>")
        }
        val started=System.nanoTime()
        assertTrue(runCatching { guide(lol.byteInputStream(),"http://tv/") }.isFailure)
        assertTrue("took too long",System.nanoTime()-started<10_000_000_000L)
    }
    @Test fun advisoriesFlagCredentialsInQueryToo() {
        assertEquals(1,Source(false,"https://example.invalid/list.m3u?username=a&password=b").advisories().size)
        assertEquals(1,Source(false,"http://10.0.0.5/list.m3u?token=abc").advisories().size)
        assertTrue(Source(false,"http://10.0.0.5/list.m3u?group=news").advisories().isEmpty())
    }
    @Test fun credentialsNeverReachTheExport() {
        val text="Source http://10.0.0.5:8000/get.php?username=bob&password=hunter2 failed; https://bob:hunter2@example.invalid/x"
        val out=redact(text)
        assertFalse(out.contains("bob")); assertFalse(out.contains("hunter2")); assertFalse(out.contains("10.0.0.5"))
    }}

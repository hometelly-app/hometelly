package tv.home.live

import org.junit.Test
import okhttp3.*
import okhttp3.ResponseBody.Companion.toResponseBody

class SourceTest {
    private val base="https://example.invalid/proxy/list.m3u8?key=a%2Bb"
    @Test fun tunarr() {
        check(Source(true,"host").playlist=="http://host:8000/api/channels.m3u")
        check(Source(true,"203.0.113.8:80/p").xml("")=="http://203.0.113.8/p/api/xmltv.xml")
        check(Source(true,"host:8080/p").playlist=="http://host:8080/p/api/channels.m3u")
        val url="https://example.invalid:9443/path/api/channels.m3u?x=1"
        check(Source(true,url).playlist==url)
        check(Source(true,url).xml("")==url.replace("channels.m3u","xmltv.xml"))
        check(Source(true,"https://example.invalid/p/").playlist=="https://example.invalid/p/api/channels.m3u")
        check(Source(true,"host",base,base).let { it.playlist==base && it.xml("")==base })
    }
    @Test fun preferences() {
        check(Source.restore(emptyMap<String,String>())==null)
        val source=Source(false,base,overrideGuide=base,skipGuide=true)
        check(Source.restore(source.fields())==source && source.xml(base)=="")
        check(Source.restore(mapOf("root" to "https://example.invalid","playlist" to base))!!.playlist==base)
        check(Source.restore(mapOf("channels" to base,"guide" to base))!!.xml("")==base)
        check(Source.restore(mapOf("playlist" to base))!!.playlist==base)
    }
    @Test fun generic() {
        check(Source(false,base).playlist==base)
        for(key in listOf("X-TVG-URL","url-tvg"))
            check(discover(base,"#EXTM3U $key = '../epg.xml'")=="https://example.invalid/epg.xml")
        check(Source(false,base,overrideGuide=base).xml("other")==base)
        val list=channels(base,"""#EXTM3U
#EXTINF:-1 tvg-id='news' tvg-logo="mark.png",日本語
live?x=a%2Bb&y=2&y=1
#EXTINF:-1 tvg-id=news tvg-chno=7,News HD
/hd
#EXTINF:-1,24 TV
?channel=2""",false)
        check(list.size==3 && list.first().name=="日本語" && list.first().number=="")
        check(list.first().url=="https://example.invalid/proxy/live?x=a%2Bb&y=2&y=1")
        check(list.first().logo=="https://example.invalid/proxy/mark.png")
        check(list[1].guideId=="news" && list[1].id!=list[0].id)
        check(list.last().logo=="" && list.last().number=="" && list.last().url==base.substringBefore('?')+"?channel=2")
    }
    @Test fun invalid() {
        for(body in listOf("", "<html/>","#EXTM3U\n#EXTINF:-1,A\nfile:///x","#EXTM3U\n#EXT-X-TARGETDURATION:6\n#EXTINF:6,\nclip.ts","#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=10\nvideo"))
            check(runCatching { channels(base,body,false) }.isFailure)
        check(runCatching { Source(false,"ftp://example.invalid").playlist }.isFailure)
    }
    @Test fun timestamps() {
        check(time("202610021230 +0530")==time("20261002070000"))
        check(time("20261002010000 -0600")==time("20261002070000 Z"))
    }
    @Test fun sourceFixtures() {
        val xml="""<tv><programme channel="n" start="20261102000000" stop="20261102010000"><title>A</title></programme></tv>"""
        for((tag,stream) in listOf("tvg-id=\"n\"" to "hls/index.m3u8","channel-id='n'" to "video","tvg-id=n" to "stream?ticket=example","tvg-id=other" to "/ts")) {
            val client=OkHttpClient.Builder().addInterceptor { chain ->
                val req=chain.request()
                val first=req.url.toString()==base
                val data=if(first) "#EXTM3U url-tvg=\"guide.xml\"\n#EXTINF:-1 $tag,Test\n$stream" else xml
                Response.Builder().request(if(first) req.newBuilder().url("https://example.invalid/final/list").build() else req)
                    .code(if(first || req.url.encodedPath=="/final/guide.xml") 200 else 503)
                    .message("Fixture").protocol(Protocol.HTTP_1_1).body(data.toResponseBody()).build()
            }.build()
            val source=Source(false,base)
            check(probe(client,source)==CheckResult(1,if(tag.endsWith("other")) "Guide found, no matching IDs" else "Guide available for 1"))
            check(probe(client,source.copy(overrideGuide="https://example.invalid/down"))==CheckResult(1,"Guide unavailable"))
            check(probe(client,source.copy(skipGuide=true)).guide=="No guide configured")
        }
    }
    @Test fun back() {
        check(backTarget("",true)=="Dismiss")
        check(backTarget("Settings",false)=="Channels")
        check(backTarget("Channels",false)=="" && backTarget("Guide",false)=="")
        check(backTarget("",false)=="Confirm")
    }
}

package tv.home.live

import java.io.InputStream
import java.net.URI
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.zip.GZIPInputStream
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler

data class Channel(val id:String,val number:String,val name:String,val url:String,val logo:String,val group:String,val guideId:String=id)
data class Show(val start:Long,val end:Long,val title:String,val description:String,val art:String,
    val classification:String="",val episode:String="",val subtitle:String="")

private val xmltvNumber = Regex("""(\d+)(?:/\d+)?\s*\.\s*(\d+)(?:/\d+)?(?:\s*\.\s*(?:\d+(?:/\d+)?)?)?""")
private val onscreenNumber = Regex("""(?:S(\d+)\s*E(\d+)|(\d+)x(\d+))""", RegexOption.IGNORE_CASE)
private val australianSystem = Regex("""(?:AU|AUS|ACB|OFLC-AU|Australian?)(?:[ -].*)?""", RegexOption.IGNORE_CASE)

private fun episodeLabel(system:String, raw:String):String {
    val xmltv = system.equals("xmltv_ns",true)
    val pattern = when {
        xmltv -> xmltvNumber
        system.equals("onscreen",true) -> onscreenNumber
        else -> return ""
    }
    val match = pattern.matchEntire(raw) ?: return ""
    val index = if(match.groupValues[1].isEmpty()) 3 else 1
    fun number(i:Int) = match.groupValues[i].toIntOrNull()?.let {
        (it.toLong() + if(xmltv) 1 else 0).toString().padStart(2,'0')
    }
    return "S"+(number(index) ?: return "")+" E"+(number(index+1) ?: return "")
}

val zone:ZoneId = ZoneId.systemDefault()
private val attr = Regex("""([\w-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s,]+))""")
private fun attributes(line:String)=attr.findAll(line).associate { m ->
    m.groupValues[1].lowercase() to m.groupValues.drop(2).joinToString("").trim()
}
private fun link(base:String,path:String):String = runCatching {
    require(path.isNotBlank())
    val uri=if(path.startsWith("?")) URI(base.substringBefore('#').substringBefore('?')+path)
        else URI(base).resolve(path)
    require(uri.scheme.lowercase() in listOf("http","https") && uri.rawAuthority!=null)
    uri.toString()
}.getOrDefault("")

fun discover(base:String,body:String):String {
    val header=body.lineSequence().firstOrNull { it.trimStart('\uFEFF',' ','\t').startsWith("#EXTM3U",true) } ?: return ""
    val fields=attributes(header)
    return listOf("x-tvg-url","url-tvg").map { link(base,fields[it].orEmpty()) }.firstOrNull { it.isNotBlank() }.orEmpty()
}

fun channels(base:String, body:String,tunarr:Boolean=true):List<Channel> {
    var info = ""
    val result = mutableListOf<Channel>()
    val used=mutableSetOf<String>()
    for (raw in body.lineSequence()) {
        val line = raw.trim().removePrefix("\uFEFF")
        require(!line.startsWith("#EXT-X-",true)) { "HLS manifest" }
        if(line.startsWith("#EXTINF:",true)) info=line
        if(line.isEmpty() || line.startsWith("#") || info.isEmpty()) continue
        val fields=attributes(info)
        val url=link(base,line)
        val name=attr.replace(info,"").substringAfter(',',"").trim().ifBlank { fields["tvg-name"].orEmpty() }
        info=""
        if(url.isEmpty()) continue
        val number=fields["tvg-chno"].orEmpty().ifBlank { fields["channel-number"].orEmpty() }
            .ifBlank { if(tunarr) name.takeWhile(Char::isDigit) else "" }
        val guideId=fields["tvg-id"].orEmpty().trim().ifBlank { fields["channel-id"].orEmpty().trim() }
        val key=guideId.ifBlank { url }
        val id=if(used.add(key)) key else "$key|$url"
        if(id!=key && !used.add(id)) continue
        result+=Channel(id,number,name.ifEmpty { "Channel $number" },url,
            link(base,fields["tvg-logo"].orEmpty()),fields["group-title"].orEmpty(),guideId)
    }
    require(result.isNotEmpty()) { "No playable channel entries" }
    return if(tunarr) result.sortedBy { it.number.toDoubleOrNull() ?: Double.MAX_VALUE } else result
}

fun delivery(header:String,bytes:ByteArray):String {
    val prefix = String(bytes,Charsets.US_ASCII).trimStart()
    if (prefix.startsWith("#EXTM3U") || prefix.startsWith("#EXT-X-")) {
        require(!prefix.contains("tvg-id=") && !prefix.contains("tvg-chno=")) {
            "Channel returned a directory instead of a stream"
        }
        return "HLS"
    }
    if ((0..187).any { bytes.getOrNull(it)?.toInt()==71 && bytes.getOrNull(it+188)?.toInt()==71 }) return "TS"
    require(!prefix.startsWith("<") && !prefix.startsWith("{")) { "Server returned a document instead of video" }
    return when {
        header.contains("mpegurl",true) -> "HLS"
        header.contains("mp2t",true) -> "TS"
        else -> error("Unknown media type $header")
    }
}

private val stamp = DateTimeFormatter.ofPattern("uuuuMMddHHmmss")
fun time(raw:String):Long {
    val parts = raw.trim().split(Regex("\\s+"))
    val local = LocalDateTime.parse(parts.first().let { if(it.length==12) it+"00" else it },stamp)
    val tz = parts.getOrNull(1)?.let { if(it=="UTC" || it=="GMT") ZoneOffset.UTC else ZoneOffset.of(it) } ?: ZoneOffset.UTC
    return local.atZone(tz).toInstant().toEpochMilli()
}
fun guide(input:InputStream,base:String):Map<String,List<Show>> = parseGuide(input,base,GuideTimes())

internal fun parseGuide(input:InputStream,base:String,times:GuideTimes):Listings {
    val started=System.nanoTime()
    val buffer = input.buffered()
    buffer.mark(2)
    val gzip = buffer.read()==31 && buffer.read()==139
    buffer.reset()
    val data = (if(gzip) GZIPInputStream(buffer) else buffer).limited(Limits.GUIDE_XML)
    val rows = mutableListOf<Pair<String,Show>>()
    val factory = SAXParserFactory.newInstance()
    factory.isValidating = false
    factory.hardenXml()
    factory.isNamespaceAware = true
    factory.newSAXParser().parse(data,object:DefaultHandler(){
        var id = ""
        var start = 0L
        var end = 0L
        var title = ""
        var desc = ""
        var art = ""
        var ratingSystem:String? = null
        var classification = ""
        var australian = false
        var episodeSystem = ""
        var episode = ""
        var subtitle = ""
        val value = StringBuilder()
        override fun resolveEntity(publicId:String?,systemId:String?):org.xml.sax.InputSource =
            org.xml.sax.InputSource("".reader())
        override fun startElement(uri:String,local:String,q:String,a:Attributes) {
            value.clear()
            if(local=="programme") {
                id = a.getValue("channel").orEmpty().trim().let { if(it.length>Limits.ID) "" else it }
                start = runCatching { time(a.getValue("start")) }.getOrDefault(0)
                end = runCatching { time(a.getValue("stop")) }.getOrDefault(0)
                title = ""; desc = ""; art = ""
                classification = ""; australian = false; episode = ""; subtitle = ""
            } else if(local=="rating") ratingSystem = a.getValue("system").orEmpty().trim()
            else if(local=="episode-num") episodeSystem = a.getValue("system")?.trim() ?: "onscreen"
            else if(local=="icon" && id.isNotEmpty()) art = link(base,a.getValue("src").orEmpty()).let { if(it.length>Limits.LINK) "" else it }
        }
        override fun characters(c:CharArray,offset:Int,length:Int) { value.append(c,offset,length) }
        override fun endElement(uri:String,local:String,q:String) {
            when(local) {
                "title" -> title = value.toString().trim().cap(Limits.TITLE)
                "sub-title" -> subtitle = value.toString().trim().cap(Limits.TITLE)
                "episode-num" -> if(episode.isEmpty() || episodeSystem.equals("xmltv_ns",true)) {
                    episode = episodeLabel(episodeSystem,value.toString().trim()).ifEmpty { episode }
                }
                "rating" -> ratingSystem = null
                "value" -> ratingSystem?.let { system ->
                    val age = value.toString().trim()
                    val au = australianSystem.matches(system)
                    if(age.isNotEmpty() && (classification.isEmpty() || (au && !australian))) {
                        classification = (if(au || system.isEmpty()) age else "$system $age").cap(Limits.TITLE)
                        australian = au
                    }
                }
                "desc" -> desc = value.toString().trim().cap(Limits.TEXT)
                "programme" -> {
                    if(id.isNotEmpty() && start>0 && end>start) {
                        if(rows.size>=Limits.PROGRAMMES) throw LimitExceeded("Too many programmes")
                        rows.add(id to Show(start,end,title.ifBlank{"Untitled"},desc,art,classification,episode,subtitle))
                    }
                    id = ""
                }
            }
        }
    })
    val parsed=System.nanoTime()
    times.xml=parsed-started-times.disk
    val result=mutableMapOf<String,MutableList<Show>>()
    for((id,show) in rows) result.getOrPut(id){mutableListOf()}.add(show)
    result.values.forEach { it.sortBy(Show::start) }
    times.index=System.nanoTime()-parsed
    require(result.isNotEmpty()) { "No guide entries" }
    return result
}
fun List<Show>.at(now:Long):Pair<Show?,Show?> =
    lastOrNull { it.start<=now && now<it.end } to firstOrNull { it.start>now }

fun step(index:Int,delta:Int,count:Int) = Math.floorMod(index+delta,count)
class Tune {
    var generation = 0
    var failures = 0
    fun select():Int { failures=0; return ++generation }
    fun retry(token:Int):Long? = if(token!=generation || failures>=3) null else 1000L shl failures++
}

class Stalls {
    var count=0
        private set
    private var start:Long?=null
    private var elapsed=0L
    fun reset() { count=0; start=null; elapsed=0 }
    fun begin(at:Long):Boolean {
        if(start!=null) return false
        count++
        start=at
        return true
    }
    fun duration(at:Long)=elapsed+(start?.let { at-it } ?: 0L)
    fun end(at:Long) { elapsed=duration(at); start=null }
}

internal fun List<Show>.guideStep(point:Long,now:Long,right:Boolean):Long {
    val focus=maxOf(point,now)
    val current=at(focus).first
    val target=if(right) {
        current?.end ?: minOf(focus+1800000L,firstOrNull { it.start>focus }?.start ?: Long.MAX_VALUE)
    } else {
        val before=current?.start ?: focus
        val previous=lastOrNull { it.start<before }
        if(previous!=null && previous.end>=before-1800000L) previous.start else before-1800000L
    }
    return target.coerceIn(now,now+604800000L)
}

fun surfSlots(index:Int,count:Int):Map<Int,Int> {
    if(index !in 0 until count) return emptyMap()
    val size=minOf(count,5)
    return (-(size/2)..((size-1)/2)).associateWith { step(index,it,count) }
}

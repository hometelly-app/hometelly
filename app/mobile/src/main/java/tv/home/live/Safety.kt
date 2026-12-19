package tv.home.live

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Response
import javax.xml.XMLConstants
import javax.xml.parsers.SAXParserFactory
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream

// Resource limits for untrusted input. They are far above real playlists and guides
// and exist to stop a hostile or broken server from filling storage or memory.
internal object Limits {
    const val PLAYLIST=32L shl 20
    const val GUIDE_DOWNLOAD=256L shl 20
    const val GUIDE_XML=1L shl 30
    var PROGRAMMES=500000 // same ceiling the on-disk index accepts. Variable only so tests can lower it.
    const val TITLE=500
    const val TEXT=8000
    const val LINK=2000
    const val ID=500
}

internal class LimitExceeded(what:String):IOException(what)

internal class LimitedInputStream(input:InputStream, private val max:Long):FilterInputStream(input) {
    private var total=0L
    private fun add(n:Int):Int {
        if(n>0) {
            total+=n
            if(total>max) throw LimitExceeded("Input larger than $max bytes")
        }
        return n
    }
    override fun read():Int { val b=super.read(); if(b>=0) add(1); return b }
    override fun read(b:ByteArray,off:Int,len:Int):Int = add(super.read(b,off,len))
    override fun skip(n:Long):Long { val skipped=super.skip(n); if(skipped>0) add(skipped.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()); return skipped }
    override fun markSupported()=false
}

internal fun InputStream.limited(max:Long):InputStream=LimitedInputStream(this,max)

internal fun String.cap(max:Int):String=if(length<=max) this else
    // Do not cut a surrogate pair in half.
    substring(0,if(this[max-1].isHighSurrogate()) max-1 else max)

// Interrupted downloads leave *.part files behind. Remove them before any download starts.
internal fun cleanStaleTemp(dir:File):Int {
    var removed=0
    dir.listFiles { f -> f.isFile && f.name.endsWith(".part") }?.forEach { if(it.delete()) removed++ }
    return removed
}

private val link=Regex("""[a-zA-Z][a-zA-Z0-9+.-]*://\S+""")
private val ipv4=Regex("""\b(?:\d{1,3}\.){3}\d{1,3}\b""")
private val ipv6=Regex("""\b(?:[0-9a-fA-F]{1,4}:){4,7}[0-9a-fA-F]{1,4}\b""")
private val mail=Regex("""\b[^\s@/]+@[^\s@/]+\.[^\s@/]+\b""")

// Defence in depth for exported diagnostics. The report is built without addresses,
// and this removes any that reach it through an error message or a future field.
fun redact(text:String):String=text.replace(link,"<url>").replace(mail,"<address>")
    .replace(ipv6,"<ip>").replace(ipv4,"<ip>")

private fun privateHost(host:String):Boolean {
    val h=host.trim('[',']').lowercase()
    if(h.isEmpty()) return false
    if(h=="localhost" || h.endsWith(".local") || h.endsWith(".lan") || h.endsWith(".home") ||
        h.endsWith(".internal") || h.endsWith(".home.arpa")) return true
    val v4=Regex("""(\d+)\.(\d+)\.(\d+)\.(\d+)""").matchEntire(h)
    if(v4!=null) {
        val (a,b)=v4.groupValues.drop(1).take(2).map { it.toInt() }
        return a==10 || a==127 || (a==172 && b in 16..31) || (a==192 && b==168) ||
            (a==169 && b==254) || (a==100 && b in 64..127)
    }
    if(h.contains(':')) return h=="::1" || h.startsWith("fe80:") || h.startsWith("fc") || h.startsWith("fd")
    return !h.contains('.') // single-label names resolve on the local network
}

// Warnings only. Plain HTTP on a home network is a supported configuration.
fun Source.advisories():List<String> {
    val urls=listOf(playlist,xml("")).filter { it.isNotBlank() }.mapNotNull { runCatching { it.toHttpUrl() }.getOrNull() }
    return buildList {
        if(urls.any { it.username.isNotEmpty() || it.password.isNotEmpty() || it.queryParameterNames.any(secretName::matches) })
            add("Address includes a password or token, stored unencrypted on this device")
        if(urls.any { !it.isHttps && !privateHost(it.host) })
            add("Unencrypted HTTP over the internet")
    }
}

private val secretName=Regex("(?i)(user(name)?|pass(word|wd)?|pwd|token|access_token|key|api_?key|secret|auth)")

// A secure site must not send the app to a plain-HTTP address. Applies to every hop of every
// request made with the shared client: playlist, guide, streams and segments.
// Plain HTTP sources that you enter yourself, including private LAN servers, are not affected.
internal fun isDowngrade(response:Response):Boolean {
    if(!response.isRedirect || !response.request.isHttps) return false
    val target=response.header("Location")?.let { response.request.url.resolve(it) } ?: return false
    return !target.isHttps
}

internal fun OkHttpClient.Builder.blockDowngrades():OkHttpClient.Builder=addNetworkInterceptor { chain ->
    val response=chain.proceed(chain.request())
    if(isDowngrade(response)) {
        response.close()
        throw java.io.IOException("Blocked redirect from HTTPS to HTTP")
    }
    response
}

// External entities and external DTDs are never loaded. A DOCTYPE is still accepted because many
// real XMLTV files start with one. Features a parser does not know are skipped. The handler's
// resolveEntity (empty input) is the backstop on every parser.
internal fun SAXParserFactory.hardenXml() {
    setFeature("http://xml.org/sax/features/external-general-entities",false)
    setFeature("http://xml.org/sax/features/external-parameter-entities",false)
    for((name,value) in listOf(XMLConstants.FEATURE_SECURE_PROCESSING to true,
        "http://apache.org/xml/features/nonvalidating/load-external-dtd" to false)) {
        try { setFeature(name,value) } catch(e:Exception) { /* feature not supported by this parser */ }
    }
}
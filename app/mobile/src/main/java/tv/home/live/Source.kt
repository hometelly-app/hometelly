package tv.home.live

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

data class Source(val tunarr:Boolean, val address:String, val overrideList:String="",
                  val overrideGuide:String="", val skipGuide:Boolean=false) {
    private fun endpoint(file:String):String {
        val explicit=address.contains("://")
        val url=(if(explicit) address else "http://$address").toHttpUrl()
        val authority=address.substringBefore('/').substringBefore('?').substringAfterLast('@')
        val builder=url.newBuilder()
        if(!explicit && !Regex(""":\d+$""").containsMatchIn(authority)) builder.port(8000)
        val path=url.encodedPath.trimEnd('/')
        val base=path.removeSuffix("/api/channels.m3u")
        return builder.encodedPath("$base/api/$file").build().toString()
    }
    val playlist:String get()=when {
        !tunarr -> address
        overrideList.isNotBlank() -> overrideList
        else -> endpoint("channels.m3u")
    }.also { it.toHttpUrl() }

    fun xml(discovered:String)=when {
        skipGuide -> ""
        overrideGuide.isNotBlank() -> overrideGuide
        tunarr -> endpoint("xmltv.xml")
        else -> discovered
    }
    fun fields()=mapOf("source" to if(tunarr) "Tunarr" else "M3U", "root" to address,
        "playlist" to overrideList, "xml" to overrideGuide, "skipGuide" to skipGuide.toString())

    companion object {
        fun restore(values:Map<String,*>):Source? {
            fun field(key:String)=(values[key] as? String).orEmpty()
            val root=field("root")
            val list=field("playlist")
            val xml=field("xml")
            if("source" in values) return Source(field("source")=="Tunarr",root,list,xml,field("skipGuide")=="true")
            if(root.isNotBlank()) return Source(true,root,list,xml)
            val saved=list.ifBlank { field("channels") }
            if(saved.isBlank()) return null
            val guide=xml.ifBlank { field("guide") }
            return Source(saved.substringBefore('?').endsWith("/api/channels.m3u"),saved,overrideGuide=guide)
        }
    }
}

data class CheckResult(val count:Int, val guide:String)
fun probe(client:OkHttpClient, source:Source):CheckResult {
    fun fetch(url:String)=client.newCall(Request.Builder().url(url).build()).execute()
    val (list,discovered)=fetch(source.playlist).use {
        check(it.isSuccessful)
        val base=it.request.url.toString()
        val body=it.body!!.byteStream().limited(Limits.PLAYLIST).readBytes().toString(Charsets.UTF_8)
        channels(base,body,source.tunarr) to discover(base,body)
    }
    val status=runCatching {
        val url=source.xml(discovered)
        if(url.isBlank()) "No guide configured" else fetch(url).use {
            check(it.isSuccessful)
            val shows=guide(it.body!!.byteStream(),it.request.url.toString())
            val matched=list.count { ch -> ch.guideId in shows }
            if(matched==0) "Guide found, no matching IDs" else "Guide available for $matched"
        }
    }.getOrDefault("Guide unavailable")
    return CheckResult(list.size,status)
}

fun backTarget(panel:String,overlay:Boolean)=when(panel) {
    "Settings","Diagnostics" -> "Channels"
    "" -> if(overlay) "Dismiss" else "Confirm"
    else -> ""
}

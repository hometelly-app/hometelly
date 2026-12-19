package tv.home.live

// Use the original single-file cache until the first successful upgrade write.
internal fun cacheFile(dir:java.io.File,name:String,url:String):java.io.File {
    val hash=java.security.MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
    return java.io.File(dir,name+"-"+java.math.BigInteger(1,hash).toString(16))
}

internal typealias Listings = Map<String,List<Show>>

// Confined to the main dispatcher. Each refresh owns one generation.
internal class GuideState {
    var key=""
        private set
    private var generation=0L
    var entries:Listings=emptyMap()
        private set
    var status="Loading programme guide"
        private set
    var cachePublication:Pair<Long,Long>?=null
    fun composed(now:Long) {
        val (started,publish)=cachePublication ?: return
        cachePublication=null
        cache+=" / UI ${now-publish} ms / total ${now-started} ms"
    }
    var cache="unchecked"
    var timings="download - / parse -"
    var last=0L
    var failure=""
    fun cancel() { generation++ }
    fun begin(source:String):Long {
        if(key!=source) {
            key=source
            entries=emptyMap()
            cachePublication=null
            cache="unchecked"
            timings="download - / parse -"
            last=0
            failure=""
        }
        status=when {
            source.isBlank() -> "Guide unavailable"
            entries.isEmpty() -> "Loading programme guide"
            else -> "Refreshing existing guide"
        }
        return ++generation
    }
    fun replace(token:Long,data:Listings,channels:List<Channel>,now:Long,commit:()->Unit={}):Boolean {
        if(token!=generation) return false
        val matching=channels.mapNotNull { data[it.guideId] }
        require(matching.isNotEmpty()) { "No matching IDs" }
        require(matching.any { shows -> shows.any { it.end>now } }) { "Expired guide" }
        commit()
        entries=data
        status="Updated"
        failure=""
        return true
    }
    fun failed(token:Long,reason:String) {
        if(token!=generation) return
        failure=reason
        status=if(entries.isEmpty()) "Guide unavailable" else "Retained guide"
    }
    fun missing(id:String)=when {
        id in entries -> "No programme scheduled"
        status=="Loading programme guide" || status=="Refreshing existing guide" -> status
        else -> "Guide unavailable"
    }
}

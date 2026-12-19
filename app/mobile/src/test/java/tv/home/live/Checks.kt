package tv.home.live

fun main() {
    val list = channels("http://tv/api/list","""#EXTM3U
#EXTINF:-1 tvg-id="b" tvg-chno="101",Second
/stream/b?streamMode=hls
#EXTINF:-1 tvg-id="a" tvg-chno="9" group-title="Films, HD",First
#EXTVLCOPT:test
../stream/a""")
    check(list.map { it.number } == listOf("9","101"))
    check(list.first().url=="http://tv/stream/a" && list.first().name=="First")
    check(step(0,-1,2)==1 && step(1,1,2)==0)
    check(delivery("video/mp2t","#EXTM3U\n#EXT-X-".toByteArray())=="HLS")
    check(delivery("application/x-mpegurl",ByteArray(376){if(it%188==0) 71 else 0})=="TS")
    check(runCatching { delivery("text/html","<html>".toByteArray()) }.isFailure)
    val xml = """<tv><programme channel="a" start="20260101100000 +1000" stop="20260101110000 +1000"><title>A</title></programme>
        <programme channel="a" start="20260101010000 +0000" stop="20260101020000 +0000"><title>B</title></programme></tv>"""
    val compressed = java.io.ByteArrayOutputStream()
    java.util.zip.GZIPOutputStream(compressed).use { it.write(xml.toByteArray()) }
    val shows = guide(compressed.toByteArray().inputStream(),"http://tv/")[list.first().id]!!
    check(shows.at(time("20260101000000 +0000")).let { it.first?.title=="A" && it.second?.title=="B" })
    check(shows.at(time("20260101110000 +1000")).let { it.first?.title=="B" && it.second==null })
    val stalls=Stalls()
    check(stalls.begin(0) && !stalls.begin(10))
    check(stalls.duration(15)==15L)
    stalls.end(20) // retry exhausted
    check(stalls.duration(200)==20L && stalls.count==1)
    stalls.reset()
    check(stalls.count==0 && stalls.duration(300)==0L)
    check(delivery("",ByteArray(564){if(it%188==7) 71 else 0})=="TS")
    check(runCatching { delivery("application/x-mpegurl","#EXTM3U\n#EXTINF:-1 tvg-id=a".toByteArray()) }.isFailure)
    val tune = Tune()
    val first = tune.select()
    repeat(100) { tune.select() }
    check(tune.retry(first)==null)
    check(List(4){tune.retry(tune.generation)}==listOf(1000L,2000L,4000L,null))
    println("HomeTV core checks passed")
}
package tv.home.live

import java.io.*
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

internal class GuideTimes {
    var disk=0L
    var xml=0L
    var index=0L
    override fun toString()="read ${disk/1000000} / XML ${xml/1000000} / index ${index/1000000} ms"

    fun stream(file:File)=object:FilterInputStream(file.inputStream()) {
        override fun read(b:ByteArray,off:Int,len:Int):Int {
            val start=System.nanoTime()
            return super.read(b,off,len).also { disk+=System.nanoTime()-start }
        }
    }.buffered(65536)
}

// The compressed stream checksum is checked by reading through EOF before publication.
internal class ProgrammeIndex(dir:File, source:String, private val revision:Long) {
    private val file=File(dir,"programme-index")
    private val key=cacheFile(dir,"v1",source).name

    fun save(data:Listings) {
        val tmp=File.createTempFile("epg",".part",file.parentFile)
        try {
            DataOutputStream(GZIPOutputStream(tmp.outputStream().buffered()).buffered()).use { out ->
                out.writeUTF(key)
                out.writeLong(revision)
                out.writeInt(data.size)
                for((id,shows) in data) {
                    out.writeUTF(id)
                    out.writeInt(shows.size)
                    for(s in shows) {
                        out.writeLong(s.start)
                        out.writeLong(s.end)
                        out.writeUTF(s.title)
                        out.writeUTF(s.description)
                        out.writeUTF(s.art)
                        out.writeUTF(s.classification)
                        out.writeUTF(s.episode)
                        out.writeUTF(s.subtitle)
                    }
                }
            }
            // Flush to storage before the rename so a power cut cannot publish a truncated file.
            java.nio.channels.FileChannel.open(tmp.toPath(),java.nio.file.StandardOpenOption.WRITE).use { it.force(true) }
            java.nio.file.Files.move(tmp.toPath(),file.toPath(),
                java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        } finally { tmp.delete() }
    }

    fun restore(times:GuideTimes):Listings {
        val start=System.nanoTime()
        val result=mutableMapOf<String,List<Show>>()
        times.stream(file).use { raw ->
            DataInputStream(GZIPInputStream(raw,32768).buffered()).use { input ->
                require(input.readUTF()==key && input.readLong()==revision)
                var remaining=500000
                repeat(input.readInt().also { require(it in 1..50000) }) {
                    val id=input.readUTF()
                    require(id.isNotBlank() && id !in result)
                    val count=input.readInt()
                    require(count in 1..remaining)
                    remaining-=count
                    var previous=0L
                    result[id]=List(count) {
                        val from=input.readLong()
                        val to=input.readLong()
                        require(from>=previous && to>from)
                        previous=from
                        Show(from,to,input.readUTF(),input.readUTF(),input.readUTF(),
                            input.readUTF(),input.readUTF(),input.readUTF())
                    }
                }
                require(input.read()==-1)
            }
        }
        times.index=System.nanoTime()-start-times.disk
        return result
    }
}

// Only reuse listings for the same resolved base and byte-identical XMLTV.
internal fun GuideTimes.sameFeed(old:File,fresh:File):Boolean {
    if(!old.isFile || old.length()!=fresh.length()) return false
    fun digest(file:File):ByteArray {
        val hash=java.security.MessageDigest.getInstance("SHA-256")
        stream(file).use { input ->
            val chunk=ByteArray(65536)
            while(true) {
                val n=input.read(chunk)
                if(n<0) break
                hash.update(chunk,0,n)
            }
        }
        return hash.digest()
    }
    return try { digest(old).contentEquals(digest(fresh)) } catch(e:IOException) { false }
}

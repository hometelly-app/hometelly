package tv.home.live

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ProgrammeIndexTest {
    @get:Rule val folder=TemporaryFolder()
    private fun index(key:String="a",revision:Long=1)=ProgrammeIndex(folder.root,key,revision)
    private val show=Show(1,10,"One","Description","art","PG","S01 E03","Subtitle")
    private val data=mapOf("id" to listOf(show,show.copy(start=10,end=20,title="Two")))

    @Test fun boundariesAndMetadata() {
        index().save(data)
        val restored=index().restore(GuideTimes())
        assertEquals(data,restored)
        val shows=restored.getValue("id")
        assertEquals(show to shows.last(),shows.at(9))
        assertEquals(shows.last() to null,shows.at(10))
        assertEquals(null to null,shows.at(20))
    }

    @Test fun missingWrongSourceStaleAndCorrupt() {
        fun rejects(cache:ProgrammeIndex) {
            assertTrue(runCatching { cache.restore(GuideTimes()) }.isFailure)
        }
        rejects(index())
        index().save(data)
        rejects(index("b"))
        rejects(index(revision=2))
        val file=folder.root.listFiles()!!.single()
        file.writeBytes(file.readBytes().dropLast(4).toByteArray())
        rejects(index())
        index().save(data)
        assertEquals(data,index().restore(GuideTimes()))
    }

    @Test fun sameSizeIsNotEnoughForReuse() {
        val a=folder.newFile().apply { writeText("abc") }
        val b=folder.newFile().apply { writeText("abc") }
        assertTrue(GuideTimes().sameFeed(a,b))
        b.writeText("abd")
        assertFalse(GuideTimes().sameFeed(a,b))
    }

    @Test fun representativeRoundTrip() {
        val xml=folder.newFile()
        xml.bufferedWriter().use { out ->
            out.write("<tv>")
            repeat(3623) {
                out.write("""<programme channel="${it%13}" start="20261219100000 +1000" stop="20261219110000 +1000"><title>Show $it</title><desc>Sample</desc></programme>""")
            }
            out.write("</tv>")
        }
        val cold=GuideTimes()
        val rows=cold.stream(xml).use { parseGuide(it,"",cold) }
        assertEquals(13,rows.size)
        assertEquals(3623,rows.values.sumOf { it.size })
        index().save(rows)
        val warm=GuideTimes()
        assertEquals(rows,index().restore(warm))
        println("Synthetic XML $cold, restored $warm")
    }
}

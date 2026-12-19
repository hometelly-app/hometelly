package tv.home.live

import org.junit.Test

class MetadataTest {
    private fun shows(vararg entries:String):List<Show> {
        val xml = entries.joinToString("", "<tv>", "</tv>") {
            """<programme channel="c" start="20261217100000" stop="20261217110000"><title>Title</title>$it</programme>"""
        }
        return guide(xml.byteInputStream(),"https://example.invalid/").getValue("c")
    }

    @Test fun moviePrefersAustralianClassification() {
        val movie = shows("""<rating system="MPAA"><value>R</value></rating>
            <rating system="ACB"><value>MA15+</value></rating>
            <star-rating><value>4/5</value></star-rating>""").single()
        check(movie.title=="Title" && movie.classification=="MA15+" && movie.episode.isEmpty())
    }

    @Test fun seriesAndMissingFields() {
        val (series,missing) = shows("""<rating system="BBFC"><value>12</value></rating>
            <episode-num system="xmltv_ns">0/3 . 4/12 .</episode-num><sub-title>A &amp; B</sub-title>""",
            """<star-rating><value>5/5</value></star-rating>""")
        check(series.classification=="BBFC 12" && series.episode=="S01 E05" && series.subtitle=="A & B")
        check(missing.classification.isEmpty() && missing.episode.isEmpty() && missing.subtitle.isEmpty())
    }

    @Test fun numberingSystems() {
        fun episode(system:String,value:String) =
            shows("""<episode-num system="$system">$value</episode-num>""").single().episode
        check(episode("onscreen","S1E5")=="S01 E05")
        check(episode("onscreen","2x12")=="S02 E12")
        check(episode("xmltv_ns","1.0.0/2")=="S02 E01")
        check(episode("xmltv_ns",".4.").isEmpty())
        check(episode("dd_progid","1.4.").isEmpty())
        check(episode("onscreen","0.4.").isEmpty())
        check(shows("<rating><value>PG</value></rating>").single().classification=="PG")
    }
}

package tv.home.live

class OverlayTest {
    @org.junit.Test fun pairedWhileTuningThenIndependentTimeouts() {
        val o=Overlays()
        o.select(1)
        check(o.surfing(45000) && o.banner(45000) && o.nextExpiry(0)==null)
        o.settled(1,50000,6)
        check(o.nextExpiry(50000)==53000L && o.surfing(52999))
        check(!o.surfing(53000) && o.banner(53000) && !o.banner(56000))
    }
    @org.junit.Test fun rapidChangesIgnoreOldFramesAndTimers() {
        val o=Overlays()
        o.select(1)
        o.settled(1,10,6)
        o.select(2)
        o.select(3)
        o.settled(2,50,6)
        check(o.surfing(6010) && o.banner(6010) && o.nextExpiry(6010)==null)
        o.settled(3,7000,2)
        check(o.surfing(9000) && !o.banner(9000))
        check(!o.surfing(10000))
    }
    @org.junit.Test fun backAndTerminalFailureReleaseTimers() {
        val o=Overlays()
        o.select(1)
        o.dismiss()
        o.settled(1,10,6)
        check(!o.surfing(11) && !o.banner(11))
        o.select(2)
        o.settled(2,100,4)
        o.settled(2,200,4)
        check(!o.banner(4100) && !o.surfing(3100))
    }
    @org.junit.Test fun cachedNeighboursRollOverAndHandleGaps() {
        val guide=(0..4).associateWith { listOf(Show(1,5,"A$it","",""),Show(5,9,"B$it","","")) }
        for(i in 0..4) {
            val shows=guide.getValue(i)
            check(shows.surfTitle(4)=="A$i" && shows.surfTitle(5)=="B$i")
            check(shows.surfTitle(9)=="No programme information")
        }
        check(guide[5].orEmpty().surfTitle(5)=="No programme information")
    }
}

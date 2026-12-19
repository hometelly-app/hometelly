package tv.home.live
class CoreTest {
    @org.junit.Test fun carouselWrapsWithoutDuplicates() {
        check(surfSlots(-1,0).isEmpty())
        for(n in 1..10) for(i in 0 until n) {
            val slots=surfSlots(i,n)
            check(slots.size==minOf(5,n) && slots.values.toSet().size==slots.size)
            check(slots[0]==i && slots.keys.all { it in -2..2 })
        }
        check(surfSlots(0,6)==mapOf(-2 to 4,-1 to 5,0 to 0,1 to 1,2 to 2))
    }

    @org.junit.Test fun logic() = main()

    @org.junit.Test fun guideNavigation() {
        val shows=listOf(Show(0,600000,"A","",""),Show(600000,900000,"B","",""))
        check(shows.guideStep(0,100,true)==600000L)
        check(shows.guideStep(600000,100,false)==100L)
        check(shows.guideStep(600000,100,true)==900000L)
        check(emptyList<Show>().guideStep(0,100,true)==1800100L)
    }
}

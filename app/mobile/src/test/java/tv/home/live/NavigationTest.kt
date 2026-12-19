package tv.home.live

import org.junit.Test
import java.io.File

class NavigationTest {
    @Test fun remote() {
        check(opensGuide(21) && opensGuide(172) && !opensGuide(22) && !opensGuide(23))
        check(needsNavigation("Channels",20,10) && needsNavigation("Guide",10,10))
        check(!needsNavigation("Guide",20,10) && destinations[step(0,-1,4)]=="Diagnostics")
    }
    @Test fun guideEntry() {
        val ch=Channel("a","1","One","","","")
        check(entryIndex(listOf(ch,ch.copy(id="b")),"b")==1)
        check(listOf(Show(1,10,"Old","",""),Show(10,20,"Now","","")).at(10).first?.title=="Now")
    }
    @Test fun listings() {
        val show=Show(1,2,"Series","","","PG","S2E3","Return")
        check(show.listing()=="S2E3  Series")
        check(show.block(22f)=="" && show.block(90f)=="Series" && show.block(180f)==show.listing())
        check(show.details()=="S2E3   |   Return   |   PG" && show.copy(episode="").listing()=="Series")
    }
    @Test fun exit() {
        check(backTarget("",true)=="Dismiss" && backTarget("",false)=="Confirm")
        check(exitChoices.first()=="Keep watching" && backTarget("Confirm",false)=="")
    }
    @Test fun branding() {
        val main=File("src/main")
        val manifest=main.resolve("AndroidManifest.xml").readText()
        for(ref in listOf("@string/app_name","@mipmap/ic_hometelly","@drawable/hometelly_tv_banner")) check(ref in manifest)
        check(main.resolve("res/mipmap-anydpi-v26/ic_hometelly.xml").isFile)
        check(">HomeTelly<" in main.resolve("res/values/theme.xml").readText())
    }
}

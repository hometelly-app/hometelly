package tv.home.live

internal val destinations=listOf("Guide","Channels","Settings","Diagnostics")
internal fun entryIndex(list:List<Channel>,id:String?)=list.indexOfFirst { it.id==id }.coerceAtLeast(0)
internal fun needsNavigation(panel:String,point:Long,now:Long)=panel!="Guide" || point<=now
internal fun Show.listing()=listOf(episode,title).filter(String::isNotBlank).joinToString("  ")
internal fun Show.block(width:Float)=when {
    width<52 -> ""
    width<150 -> title
    else -> listing()
}
internal fun Show.details()=listOf(episode,subtitle,classification).filter(String::isNotBlank).joinToString("   |   ")
internal val exitChoices=listOf("Keep watching","Exit")

internal fun opensGuide(key:Int)=key==android.view.KeyEvent.KEYCODE_DPAD_LEFT ||
    key==android.view.KeyEvent.KEYCODE_GUIDE

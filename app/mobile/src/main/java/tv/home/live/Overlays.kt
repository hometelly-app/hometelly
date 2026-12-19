package tv.home.live

internal class Overlays {
    private var pending:Int?=null
    private var carousel=0L
    private var info=0L

    fun select(token:Int) {
        pending=token
        carousel=Long.MAX_VALUE
        info=Long.MAX_VALUE
    }
    fun settled(token:Int,now:Long,seconds:Int) {
        if(token!=pending) return
        pending=null
        carousel=now+3000
        showInfo(now,seconds)
    }
    fun showInfo(now:Long,seconds:Int) {
        if(pending==null) info=now+seconds*1000L
    }
    fun dismiss() {
        pending=null
        carousel=0
        info=0
    }
    fun surfing(now:Long)=now<carousel
    fun banner(now:Long)=now<info
    fun nextExpiry(now:Long)=listOf(carousel,info).filter { it>now && it<Long.MAX_VALUE }.minOrNull()
}

internal fun List<Show>.surfTitle(time:Long)=at(time).first?.title?.takeIf { it.isNotBlank() }
    ?: "No programme information"

package tv.home.live

import android.app.AlertDialog
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.zIndex
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextOverflow
import android.os.*
import android.view.KeyEvent
import android.view.KeyEvent.*
import android.view.WindowManager
import android.widget.*
import androidx.activity.*
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import kotlinx.coroutines.*
import java.time.Instant
import java.time.format.DateTimeFormatter

private val mint=Color(0xff2faea0)
private val ink=Color(0xed0b1532)
private val glass=Color(0xca0b1532)
private val muted=Color(0xffb5c4d7)
private val clock=DateTimeFormatter.ofPattern("HH:mm").withZone(zone)
private fun hour(t:Long)=clock.format(Instant.ofEpochMilli(t))
private fun Channel.label()="$number   $name"

@androidx.media3.common.util.UnstableApi
class MainActivity:ComponentActivity() {
    private val tv by viewModels<Television>()
    private var nav by mutableIntStateOf(-1)
    private var panel by mutableStateOf("")
    private var cursor by mutableIntStateOf(0)
    private var point by mutableLongStateOf(0L)
    private var digits by mutableStateOf("")
    private var numberJob:Job?=null
    private val export=registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if(uri!=null) runCatching { contentResolver.openOutputStream(uri)!!.bufferedWriter().use { it.write(tv.report()) } }
            .onFailure { toast("Could not save report") }
    }
    private fun toast(message:String)=Toast.makeText(this,message,Toast.LENGTH_SHORT).show()
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onBackPressedDispatcher.addCallback(this) {
            when {
                panel=="Sources" -> if(tv.source==null) finish() else open("Settings")
                panel=="Connect" -> { testing?.cancel(); open("Sources") }
                else -> when(val target=backTarget(panel,digits.isNotEmpty() || overlaysVisible())) {
                    "Confirm" -> open("Confirm")
                    "Dismiss" -> open("")
                    else -> open(target)
                }
            }
        }
        if(tv.source==null) open("Sources")
        setContent {
            val revision by tv.changes.collectAsState()
            var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
            LaunchedEffect(Unit) { while(true) { delay(1000); tick=System.currentTimeMillis() } }
            MaterialTheme(colorScheme=darkColorScheme(primary=mint)) {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    AndroidView(factory={ PlayerView(it).apply { setKeepContentOnPlayerReset(false); useController=false; isFocusable=false } },
                        modifier=Modifier.fillMaxSize(),update={ revision; it.player=tv.player })
                    if(revision>=0) {
                        if(tv.guideState.cachePublication!=null) {
                            SideEffect { tv.guideState.composed(SystemClock.uptimeMillis()) }
                        }
                        val now=SystemClock.uptimeMillis()
                        val expiry=tv.overlays.nextExpiry(now)
                        LaunchedEffect(expiry) {
                            if(expiry!=null) {
                                delay(expiry-SystemClock.uptimeMillis())
                                tv.changed()
                            }
                        }
                        if(panel.isEmpty()) {
                            val channel=tv.selected
                            val time=maxOf(tick,System.currentTimeMillis())
                            Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.Bottom) {
                                Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.CenterStart) {
                                    val surfing=tv.overlays.surfing(now)
                                    if(surfing && channel!=null) Surf(channel,time)
                                    if(tv.status.isNotEmpty()) {
                                        Box(Modifier.fillMaxSize().padding(start=if(surfing) 334.dp else 0.dp),
                                            contentAlignment=Alignment.Center) {
                                            Text(tv.status,Modifier.background(ink).padding(18.dp),
                                                color=Color.White,fontSize=19.sp,maxLines=5,overflow=TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                                if(channel!=null && tv.overlays.banner(now)) Banner(channel,time,Modifier)
                            }
                        }
                        if(panel=="Confirm") {
                            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=.5f)),contentAlignment=Alignment.Center) {
                                Column(Modifier.background(ink,RoundedCornerShape(14.dp)).padding(26.dp),
                                    verticalArrangement=Arrangement.spacedBy(18.dp)) {
                                    Text("Exit HomeTelly?",color=Color.White,fontSize=25.sp)
                                    Row(horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                                        exitChoices.forEachIndexed { i,label -> Tab(label,cursor==i) }
                                    }
                                }
                            }
                        } else if(panel=="Sources" || panel=="Connect") Setup() else if(panel.isNotEmpty()) Menu(tick,revision)
                        if(digits.isNotEmpty()) Text(digits,Modifier.align(Alignment.TopEnd).padding(36.dp).background(ink).padding(14.dp),color=mint,fontSize=36.sp)
                    }
                }
            }
        }
    }
    override fun onResume() {
        super.onResume()
        applyImmersiveMode()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersiveMode()
    }

    private fun applyImmersiveMode() {
        try {
            // First resume can precede attachment. Focus retries after layout.
            val content = findViewById<android.view.View>(android.R.id.content) ?: return
            if (!content.isAttachedToWindow || !content.hasWindowFocus()) return
            WindowCompat.getInsetsController(window, content).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        } catch (error: RuntimeException) {
            android.util.Log.w("MainActivity", "Could not hide system bars", error)
        }
    }

    override fun onStart() { super.onStart(); tv.resume() }
    override fun onStop() { numberJob?.cancel(); digits=""; dismissOverlays(); tv.pause(); super.onStop() }
    private fun overlaysVisible()=SystemClock.uptimeMillis().let { tv.overlays.surfing(it) || tv.overlays.banner(it) }
    private fun dismissOverlays() { tv.overlays.dismiss(); tv.changed() }
    private fun open(name:String) {
        dismissOverlays()
        nav=-1
        panel=name
        cursor=if(name=="Channels" || name=="Guide") entryIndex(tv.lineup,tv.selected?.id) else 0
        point=System.currentTimeMillis()
        numberJob?.cancel()
        digits=""
    }
    private var draft by mutableStateOf(Source(false,""))
    private var advanced by mutableStateOf(false)
    private var feedback by mutableStateOf("")
    private var tested by mutableStateOf(false)
    private var testing:Job?=null
    private fun editDraft(value:Source) {
        testing?.cancel()
        draft=value
        feedback=""
        tested=false
    }
    private fun rows():List<String> = buildList {
        add(if(draft.tunarr) "Tunarr address" else "Playlist URL")
        add("Test Connection")
        if(tested) add("Save and watch")
        add(if(advanced) "Hide advanced settings" else "Advanced settings")
        if(advanced) {
            if(draft.tunarr) add("Playlist override")
            add(if(draft.skipGuide) "Guide off" else "Guide on")
            if(!draft.skipGuide) add("Guide URL")
        }
    }
    private fun setupAction() {
        if(panel=="Sources") {
            val tunarr=cursor==1
            editDraft(tv.source?.takeIf { it.tunarr==tunarr } ?: Source(tunarr,""))
            advanced=false
            open("Connect")
            return
        }
        val action=rows()[cursor]
        when(action) {
            "Test Connection" -> {
                editDraft(draft)
                val pending=draft
                feedback="Testing playlist and guide…"
                testing=lifecycleScope.launch {
                    try {
                        val result=withContext(Dispatchers.IO) { probe(tv.client,pending) }
                        feedback="Connected  ·  "+result.count+" channels  ·  "+result.guide+
                            pending.advisories().joinToString("") { "\nNote: $it" }
                        tested=true
                        cursor=2
                    } catch(e:Exception) {
                        ensureActive()
                        feedback="Playlist failed. Check the address and use a channel list, not a video manifest."
                    }
                }
            }
            "Save and watch" -> { tv.save(draft); open("") }
            "Advanced settings","Hide advanced settings" -> advanced=!advanced
            "Guide on","Guide off" -> {
                editDraft(draft.copy(skipGuide=!draft.skipGuide))
                cursor=rows().indexOf(if(draft.skipGuide) "Guide off" else "Guide on")
            }
            else -> {
                val field=EditText(this).apply {
                    setSingleLine()
                    inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
                    setText(when(action) {
                        "Playlist override" -> draft.overrideList
                        "Guide URL" -> draft.overrideGuide
                        else -> draft.address
                    })
                    setSelection(text.length)
                }
                AlertDialog.Builder(this).setTitle(action).setView(field).setNegativeButton("Cancel",null)
                    .setPositiveButton("Done") { _,_ ->
                        val value=field.text.toString().trim()
                        editDraft(when(action) {
                            "Playlist override" -> draft.copy(overrideList=value)
                            "Guide URL" -> draft.copy(overrideGuide=value)
                            else -> draft.copy(address=value)
                        })
                        cursor=1
                    }.show()
            }
        }
    }
    @Composable private fun Brand() {
        AsyncImage(R.drawable.hometelly,"HomeTelly",Modifier.size(142.dp,36.dp))
    }
    @Composable private fun Tab(label:String,focused:Boolean) {
        Text(label,Modifier.background(if(focused) mint else Color(0xff20314a),RoundedCornerShape(6.dp))
            .padding(horizontal=10.dp,vertical=5.dp),color=if(focused) Color.Black else if(label==panel) mint else Color(0xffefe6da),
            fontSize=16.sp,maxLines=1)
    }
    @Composable private fun Setup() {
        val choose=panel=="Sources"
        val labels=if(choose) listOf("M3U Playlist","Tunarr") else rows()
        Column(Modifier.fillMaxSize().background(if(tv.source==null) Color(0xff0b1532) else glass).padding(horizontal=60.dp,vertical=24.dp),
            verticalArrangement=Arrangement.spacedBy(7.dp,Alignment.CenterVertically)) {
            Brand()
            Text(if(choose) "Choose a TV source" else if(draft.tunarr) "Connect Tunarr" else "Connect a playlist",
                color=Color.White,fontSize=27.sp)
            Text(if(choose) "Your channels. Your TV." else feedback.ifEmpty {
                if(draft.tunarr) "Enter a hostname, IP or server URL." else "Enter an HTTP or HTTPS channel list. The guide is optional."
            },color=Color(0xffefe6da),fontSize=16.sp,maxLines=2)
            labels.forEachIndexed { i,label ->
                val detail=when(label) {
                    "M3U Playlist" -> "Connect a compatible IPTV playlist and programme guide."
                    "Tunarr" -> "Automatically configure your Tunarr server."
                    "Playlist URL","Tunarr address" -> if(draft.address.isBlank()) "Enter address" else "Address entered"
                    "Guide URL" -> if(draft.overrideGuide.isBlank()) "Automatic" else "Manual"
                    "Playlist override" -> if(draft.overrideList.isBlank()) "Automatic" else "Manual"
                    else -> ""
                }
                val focused=i==cursor
                val fg=if(focused) Color(0xff0b1532) else Color.White
                Column(Modifier.fillMaxWidth().background(if(focused) mint else Color(0xff20314a),RoundedCornerShape(9.dp))
                    .padding(horizontal=18.dp,vertical=if(choose) 17.dp else 7.dp)) {
                    Text(label+if(!choose && detail.isNotEmpty()) "    ·    $detail" else "",fontSize=18.sp,color=fg)
                    if(choose) Text(detail,color=fg,fontSize=15.sp)
                }
            }
            Text("↑ ↓   Move        OK   Select        Back   "+if(choose && tv.source==null) "Exit" else "Cancel",color=muted)
        }
    }
    private fun options()=listOf("Edit TV source",
        "Test connection and refresh","Buffer   "+listOf("Fast","Balanced","Stable")[tv.setting("buffer",1)],
        "Delivery   "+listOf("Auto","HLS","MPEG-TS")[tv.setting("format")],
        "Banner   "+tv.setting("seconds",6)+" seconds",
        "Recovery   "+if(tv.setting("recover",1)==1) "On" else "Off",
        "Logos   "+if(tv.setting("logos",1)==1) "On" else "Off",
        "Artwork   "+if(tv.setting("art",1)==1) "On" else "Off",
        "Diagnostics","Exit HomeTelly")
    private fun configure() {
        if(cursor==0) { open("Sources"); return }
        val edit=tv.prefs.edit()
        when(cursor+2) {
            3 -> { tv.refresh(); open("Diagnostics") }
            4 -> edit.putInt("buffer",(tv.setting("buffer",1)+1)%3)
            5 -> edit.putInt("format",(tv.setting("format")+1)%3)
            6 -> edit.putInt("seconds",tv.setting("seconds",6)%12+3)
            7,8,9 -> {
                val key=listOf("recover","logos","art")[cursor-5]
                edit.putInt(key,1-tv.setting(key,1))
            }
            10 -> open("Diagnostics")
            11 -> open("Confirm")
        }
        edit.apply()
        if(panel=="Settings" && cursor in 2..3) { tv.pause(); tv.resume() }
        tv.changed()
    }
    override fun dispatchKeyEvent(e:KeyEvent):Boolean {
        val k=e.keyCode
        if(e.action!=ACTION_DOWN || k==KEYCODE_BACK) return super.dispatchKeyEvent(e)
        val list=tv.lineup
        val up=k==KEYCODE_DPAD_UP || k==KEYCODE_CHANNEL_UP
        val down=k==KEYCODE_DPAD_DOWN || k==KEYCODE_CHANNEL_DOWN
        val ok=k==KEYCODE_DPAD_CENTER || k==KEYCODE_ENTER
        if(ok && e.repeatCount>0) return true
        when {
            panel=="Sources" || panel=="Connect" -> {
                if(up || down) cursor=step(cursor,if(up) -1 else 1,if(panel=="Sources") 2 else rows().size)
                else if(ok) setupAction()
            }
            panel=="Confirm" -> when {
                k==KEYCODE_DPAD_LEFT || up -> cursor=0
                k==KEYCODE_DPAD_RIGHT || down -> cursor=1
                ok -> if(cursor==0) open("") else finish()
            }
            k==KEYCODE_GUIDE && e.repeatCount>0 -> return true
            k==KEYCODE_GUIDE && panel.isNotEmpty() -> open(if(panel=="Guide") "" else "Guide")
            nav>=0 -> when {
                k==KEYCODE_DPAD_LEFT || k==KEYCODE_DPAD_RIGHT ->
                    nav=step(nav,if(k==KEYCODE_DPAD_LEFT) -1 else 1,destinations.size)
                ok || down -> if(panel==destinations[nav]) nav=-1 else open(destinations[nav])
                up || k==KEYCODE_MENU -> nav=-1
            }
            panel in destinations && (k==KEYCODE_MENU ||
                (k==KEYCODE_DPAD_LEFT && needsNavigation(panel,point,System.currentTimeMillis()))) ->
                if(e.repeatCount==0) nav=destinations.indexOf(panel)
            panel=="Diagnostics" -> if(ok) export.launch("HomeTelly.txt")
            panel.isNotEmpty() -> {
                val count=when(panel) { "Settings"->options().size; "Channels"->list.size; else->list.size }
                when {
                    up || down -> if(count>0) cursor=step(cursor,if(up) -1 else 1,count)
                    panel=="Guide" && (k==KEYCODE_DPAD_RIGHT || k==KEYCODE_DPAD_LEFT) -> {
                        point=tv.epg[list.getOrNull(cursor)?.guideId].orEmpty()
                            .guideStep(point,System.currentTimeMillis(),k==KEYCODE_DPAD_RIGHT)
                    }
                    panel=="Guide" && k==KEYCODE_0 -> point=System.currentTimeMillis()
                    ok && panel=="Settings" -> configure()
                    ok && cursor in list.indices -> {
                        val ch=list[cursor]
                        val show=tv.epg[ch.guideId].orEmpty().at(maxOf(point,System.currentTimeMillis())).first
                        if(panel=="Guide" && show!=null && show.start>System.currentTimeMillis())
                            AlertDialog.Builder(this).setTitle(show.title).setMessage(hour(show.start)+" - "+hour(show.end)+"\n"+show.details()+"\n"+show.description).setPositiveButton("Close",null).show()
                        else if(panel=="Guide" && show==null && point>System.currentTimeMillis()) toast("No programme information")
                        else { open(""); tv.select(ch,e.eventTime) }
                    }

                }
            }
            up || down -> if(list.isNotEmpty()) {
                open("")
                tv.select(list[step(list.indexOfFirst { it.id==tv.selected?.id },if(up) 1 else -1,list.size)],e.eventTime)
            }
            opensGuide(k) -> open("Guide")
            k==KEYCODE_DPAD_RIGHT -> tv.banner()
            ok -> if(tv.overlays.surfing(SystemClock.uptimeMillis()) || !overlaysVisible()) tv.banner() else dismissOverlays()
            k in KEYCODE_0..KEYCODE_9 -> {
                digits=(digits+(k-KEYCODE_0)).takeLast(5)
                numberJob?.cancel()
                val pressed=e.eventTime
                numberJob=lifecycleScope.launch {
                    delay(1100)
                    tv.lineup.find { it.number==digits }?.let { tv.select(it,pressed) } ?: toast("Channel unavailable")
                    digits=""
                }
            }
            else -> return super.dispatchKeyEvent(e)
        }
        return true
    }

    @Composable private fun Banner(ch:Channel,tick:Long,modifier:Modifier) {
        val (show,next)=tv.epg[ch.guideId].orEmpty().at(tick)
        Row(modifier.fillMaxWidth().background(glass).padding(horizontal=34.dp,vertical=20.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(18.dp)) {
            if(ch.logo.isNotBlank() && tv.setting("logos",1)==1)
                AsyncImage(ch.logo,null,Modifier.size(78.dp))
            if(!show?.art.isNullOrEmpty() && tv.setting("art",1)==1)
                AsyncImage(show?.art,null,Modifier.size(90.dp,116.dp),contentScale=ContentScale.Crop)
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                Text(ch.label(),color=mint,fontSize=18.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    if(show != null && show.classification.isNotEmpty()) {
                        Text(show.classification,Modifier.widthIn(max=150.dp).background(mint).padding(horizontal=6.dp,vertical=2.dp),
                            color=Color.Black,fontSize=15.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                    Text(show?.title ?: tv.guideState.missing(ch.guideId),Modifier.weight(1f),fontSize=25.sp,color=Color.White,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                if(show!=null) {
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                        Text(hour(show.start)+" \u2013 "+hour(show.end)+"     "+((show.end-tick+59999)/60000)+" min remaining",color=muted,maxLines=1,overflow=TextOverflow.Ellipsis)
                        if(show.episode.isNotEmpty()) Text(show.episode,color=mint,maxLines=1)
                        if(show.subtitle.isNotEmpty()) Text(show.subtitle,Modifier.weight(1f),color=Color.White,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                    LinearProgressIndicator(progress={ (tick-show.start).toFloat()/(show.end-show.start) },modifier=Modifier.fillMaxWidth())
                }
                Text("NEXT    "+(next?.let { listOf(hour(it.start),it.title,it.episode,it.subtitle).filter(String::isNotBlank).joinToString("   ") } ?: tv.guideState.missing(ch.guideId)),color=Color.White,fontSize=17.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
            Text(hour(tick),fontSize=22.sp,color=muted)
        }
    }

    @Composable private fun Menu(tick:Long,revision:Long) {
        val list=tv.lineup
        val guide=panel=="Guide"
        val focus=maxOf(point,tick)
        Column(Modifier.fillMaxSize().background(if(guide) ink else glass).padding(horizontal=36.dp,vertical=14.dp),
            verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Brand()
                destinations.forEachIndexed { i,label -> Tab(label,nav==i) }
                Spacer(Modifier.weight(1f))
                if(tv.guideStatus.startsWith("Refreshing") || tv.guideStatus.startsWith("Loading")) Text(tv.guideStatus,color=muted,fontSize=13.sp)
                Text(hour(tick),color=muted)
            }
            Text(if(nav>=0) "Left / Right   Move     OK / Down   Open     Up   Return"
                else if(guide) "Left at live time or Menu   Navigation" else "Left   Navigation",color=muted,fontSize=14.sp)
            if(panel=="Diagnostics") {
                Text(tv.report(),fontSize=14.sp,lineHeight=17.sp,color=Color.White)
                Text("Playlist  "+tv.connection+"     Guide  "+tv.guideStatus,color=muted,maxLines=2)
                Text(tv.error,Modifier.weight(1f),color=Color(0xffffb59a),maxLines=5)
                Text("OK   Save report        Back   Channels",color=mint)
                return@Column
            }
            if(guide) {
                Schedule(tick,focus)
                return@Column
            }
            val labels=if(panel=="Settings") options() else list.map { it.label() }
            val size=7
            val first=(cursor-size/2).coerceIn(0,maxOf(0,labels.size-size))
            for(i in first until minOf(first+size,labels.size)) {
                val current=i==cursor && nav<0
                val ch=list.getOrNull(i)
                Row(Modifier.fillMaxWidth().height(43.dp).background(if(current) mint else Color(0x80263750),RoundedCornerShape(7.dp)).padding(horizontal=12.dp),
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    if(panel!="Settings" && ch!=null && tv.setting("logos",1)==1) AsyncImage(ch.logo,null,Modifier.size(36.dp))
                    val fg=if(current) Color.Black else Color(0xffefe6da)
                    if(panel=="Channels" && ch!=null) {
                        Text(if(ch.id==tv.selected?.id) "ON AIR" else "",Modifier.width(62.dp),color=fg,fontSize=14.sp)
                        Text(tv.epg[ch.guideId].orEmpty().at(tick).first?.listing() ?: tv.guideState.missing(ch.guideId),
                            Modifier.weight(1.5f),color=fg,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                    Text(labels[i],Modifier.weight(1f),fontSize=17.sp,color=fg,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
            }
            Text(when(panel) {
                "Channels" -> "OK   Select       Left   Navigation       Back   Live"
                else -> "OK   Change       Back   Channels"
            },color=muted,fontSize=15.sp)
        }
    }

    @Composable private fun Surf(channel:Channel,tick:Long) {
        val list=tv.lineup
        val index=list.indexOfFirst { it.id==channel.id }
        val shape=RoundedCornerShape(12.dp)
        BoxWithConstraints(Modifier.padding(start=28.dp).width(294.dp).height(320.dp)) {
            val stride=(maxHeight.value+5f)/5f
            for((delta,i) in surfSlots(index,list.size)) key(i) {
                val ch=list[i]
                val distance=kotlin.math.abs(delta)
                val active=distance==0
                val target=(2-delta)*stride
                val y=remember { Animatable(target) }
                LaunchedEffect(target) {
                    if(active || kotlin.math.abs(y.value-target)>100f) y.snapTo(target)
                    else y.animateTo(target,tween(165))
                }
                val inset=(distance*6).dp
                Row(Modifier.zIndex(if(active) 1f else 0f).offset(y=if(active) target.dp else y.value.dp).padding(horizontal=inset)
                    .fillMaxWidth().height((stride-5f).dp).alpha(1f-distance*.15f)
                    .background(if(active) Color(0xbd102638) else glass,shape)
                    .then(if(active) Modifier.border(1.dp,mint.copy(alpha=.72f),shape) else Modifier)
                    .padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                    if(tv.setting("logos",1)==1 && ch.logo.isNotBlank())
                        AsyncImage(ch.logo,null,Modifier.size(42.dp))
                    Text(ch.number,color=if(active) mint else muted,fontSize=16.sp,maxLines=1,
                        modifier=Modifier.widthIn(max=62.dp),overflow=TextOverflow.Ellipsis)
                    Column(Modifier.weight(1f)) {
                        Text(ch.name,color=Color.White,fontSize=if(active) 18.sp else 16.sp,
                            lineHeight=20.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                        Text(tv.epg[ch.guideId].orEmpty().at(tick).first?.title ?: tv.guideState.missing(ch.guideId),color=muted,fontSize=14.sp,
                            lineHeight=17.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    @Composable private fun Schedule(tick:Long,focus:Long) {
        val list=tv.lineup
        val show=tv.epg[list.getOrNull(cursor)?.guideId].orEmpty().at(focus).first
        val slot=1800000L
        val start=focus/slot*slot
        val end=start+4*slot
        val date=remember { DateTimeFormatter.ofPattern("EEE d MMM").withZone(zone) }
        val times=show?.let { hour(it.start)+" – "+hour(it.end) } ?: hour(focus)
        Text(date.format(Instant.ofEpochMilli(focus))+"    "+times+"    "+(show?.title ?: tv.guideState.missing(list.getOrNull(cursor)?.guideId.orEmpty())),
            color=Color.White,fontSize=19.sp,maxLines=1)
        if(show!=null && show.details().isNotBlank()) Text(show.details(),color=Color(0xffefe6da),maxLines=1,overflow=TextOverflow.Ellipsis)
        Text(show?.description.orEmpty(),Modifier.height(44.dp),color=muted,maxLines=2,lineHeight=21.sp)
        val first=(cursor-2).coerceIn(0,maxOf(0,list.size-5))
        val rail=204.dp
        Row(Modifier.fillMaxWidth()) {
            Text(if(tick>=start) "●  LIVE   "+hour(tick) else "0   Now   "+hour(tick),Modifier.width(rail),color=mint)
            repeat(4) { Text(hour(start+it*slot),Modifier.weight(1f),color=Color.White) }
        }
        for(i in first until minOf(first+5,list.size)) {
            val ch=list[i]
            val selected=i==cursor
            Row(Modifier.fillMaxWidth().height(43.dp),verticalAlignment=Alignment.CenterVertically) {
                Row(Modifier.width(rail).padding(end=5.dp),verticalAlignment=Alignment.CenterVertically) {
                    if(tv.setting("logos",1)==1) AsyncImage(ch.logo,null,Modifier.size(34.dp))
                    Text((if(ch.id==tv.selected?.id) "? " else "")+ch.label(),color=if(selected) mint else Color.White,maxLines=1,fontSize=15.sp)
                }
                BoxWithConstraints(Modifier.weight(1f).fillMaxHeight().background(Color(0x55314259))) {
                    val width=maxWidth
                    fun x(time:Long)=width*((time.coerceIn(start,end)-start).toFloat()/(end-start))
                    val programmes=tv.epg[ch.guideId].orEmpty()
                    val visible=remember(programmes,start) {
                        programmes.asSequence().takeWhile { it.start<end }.filter { it.end>start && it.end>it.start }.toList()
                    }
                    if(visible.isEmpty()) Text(tv.guideState.missing(ch.guideId),Modifier.align(Alignment.CenterStart).padding(start=8.dp),color=muted)
                    for(item in visible) {
                        val active=nav<0 && selected && item==show
                        val live=tick>=item.start && tick<item.end
                        val left=x(item.start)
                        Box(Modifier.offset(x=left).width(x(item.end)-left).fillMaxHeight().padding(end=2.dp)
                            .background(if(active) mint else if(live) Color(0xff21585c) else Color(0xab263b54),RoundedCornerShape(5.dp)),
                            contentAlignment=Alignment.CenterStart) {
                            Text(item.block((x(item.end)-left).value),Modifier.padding(horizontal=7.dp),maxLines=1,overflow=TextOverflow.Ellipsis,fontSize=15.sp,
                                color=if(active) Color.Black else Color.White)
                        }
                    }
                    if(tick>=start) Box(Modifier.offset(x=x(tick)).width(2.dp).fillMaxHeight().background(Color(0xffff8868)))
                }
            }
        }
        val action=when {
            show!=null && show.start>tick -> "OK   Details"
            show==null && focus>tick -> tv.guideState.missing(list.getOrNull(cursor)?.guideId.orEmpty())
            else -> "OK   Watch live"
        }
        Text("↑ ↓   Channel      ← →   Programme      0   Now      "+action+"      Back   Live",color=mint,fontSize=15.sp)
    }
}

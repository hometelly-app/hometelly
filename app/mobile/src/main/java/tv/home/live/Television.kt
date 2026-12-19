package tv.home.live

import android.app.Application
import androidx.media3.exoplayer.analytics.AnalyticsListener
import android.os.SystemClock.uptimeMillis as now
import androidx.lifecycle.*
import androidx.media3.common.*
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.hls.HlsDataSourceFactory
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.*
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.MutableStateFlow

import okhttp3.*
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

@androidx.media3.common.util.UnstableApi
class Television(val app:Application):AndroidViewModel(app) {
    val prefs=app.getSharedPreferences("tv",0)
    val client=OkHttpClient.Builder().readTimeout(30,TimeUnit.SECONDS).blockDowngrades().build()
    init { cleanStaleTemp(app.filesDir) }
    val changes=MutableStateFlow(0L)
    fun changed() { changes.value++ }
    var lineup=emptyList<Channel>()
    internal var guideState=GuideState()
    val epg get()=guideState.entries
    var selected:Channel?=null
    var status="Finding channels…"
    var connection="Waiting"
    val guideStatus get()=guideState.status
    var error=""
    var player:ExoPlayer?=null
    internal val overlays=Overlays()
    val source get()=Source.restore(prefs.all)
    fun save(source:Source) {
        prefs.edit().apply { source.fields().forEach { (key,value) -> putString(key,value) } }.apply()
        connection="Waiting"
        reconnect()
    }
    fun setting(key:String,default:Int=0)=prefs.getInt(key,default)
    private var refreshJob:Job?=null
    private var pending:Job?=null
    private var timer:Job?=null
    private var call:Call?=null
    private var reserved=AtomicReference<Response?>()
    private var listener:Player.Listener?=null
    private val tune=Tune()
    private var input=0L
    private val marks=linkedMapOf<String,Long>()
    private val buffering=Stalls()
    private var media="Pending"
    private var failure=""
    private var errors=0
    private var retries=0
    private var decoder:String?=null
    private var droppedEvents=0L
    private var codecErrors=0
    private var sizeChanges=0
    private var analytics:AnalyticsListener?=null
    private fun mark(name:String,t:Long=now()) { marks.putIfAbsent(name,t-input) }

    private suspend fun <T> load(name:String,url:String,cached:Boolean,commitGuide:((T,()->Unit)->Unit)?=null,parse:(File,String)->T):T =
        withContext(Dispatchers.IO) {
            val file=cacheFile(app.filesDir,name,url)
            val legacy=File(app.filesDir,name)
            val previous=prefs.getString(name,null)?.let { cacheFile(app.filesDir,name,it) }
            if(cached) {
                require(prefs.getString(name,null)==url)
                return@withContext parse(if(file.exists()) file else legacy,prefs.getString("$name.base",url)!!)
            }
            val temp=File.createTempFile(name,".part",app.filesDir)
            try {
                val base=client.newCall(Request.Builder().url(url).build()).execute().use { r ->
                    check(r.isSuccessful) { "HTTP "+r.code }
                    temp.outputStream().use { r.body!!.byteStream().limited(if(name=="guide") Limits.GUIDE_DOWNLOAD else Limits.PLAYLIST).copyTo(it) }
                    r.request.url.toString()
                }
                val value=parse(temp,base)
                withContext(Dispatchers.Main.immediate) {
                    ensureActive()
                    val commit:()->Unit = {
                        check(temp.renameTo(file))
                        val edit=prefs.edit().putString(name,url).putString("$name.base",base)
                        if(name=="guide") edit.putLong("guide.time",System.currentTimeMillis())
                            .putString("guide.owner",guideOwner())
                        edit.apply()
                        legacy.delete()
                        if(previous!=file) previous?.delete()
                    }
                    if(commitGuide==null) commit() else commitGuide(value,commit)
                }
                value
            } finally { temp.delete() }
        }
    fun refresh() {
        refreshJob?.cancel()
        val config=source ?: return
        if(lineup.isNotEmpty()) startGuide(guideState.key)
        refreshJob=viewModelScope.launch {
            launch {
                var cached=lineup.isEmpty()
                while(isActive) {
                    try {
                        val (entries,xml)=load("channels",config.playlist,cached){ f,b ->
                            val body=f.readText()
                            channels(b,body,config.tunarr) to config.xml(discover(b,body))
                        }
                        lineup=entries
                        startGuide(xml)
                        connection=if(cached) "Cached" else "Connected"
                        val target=lineup.find { it.id==selected?.id } ?:
                            lineup.find { it.id==prefs.getString("last",null) } ?: lineup.first()
                        if(target.url!=selected?.url) select(target,surf=false) else selected=target
                    } catch(e:Exception) {
                        ensureActive()
                        if(!cached) {
                            connection="Playlist unavailable"
                            if(lineup.isEmpty()) status="Cannot load channels · Left for settings\n$connection"
                        }
                    }
                    changed()
                    if(!cached) delay(if(lineup.isEmpty()) 30000L else 900000L)
                    cached=false
                }
            }
        }
    }
    private val guideLock=Mutex()
    private var guideJob:Job?=null
    private fun guideOwner()=cacheFile(app.filesDir,"owner",source?.fields().toString()).name

    private fun startGuide(xml:String) {
        val state=guideState
        if(state.key==xml && guideJob?.isActive==true) return
        guideJob?.cancel()
        val token=state.begin(xml)
        changed()
        if(xml.isBlank()) return
        val owner=guideOwner()
        guideJob=viewModelScope.launch {
            fun index()=ProgrammeIndex(app.filesDir,owner+"|"+xml,prefs.getLong("guide.time",0))
            suspend fun persist(data:Listings) {
                val target=index()
                try {
                    withContext(Dispatchers.IO) { target.save(data) }
                } catch(e:java.io.IOException) {
                    state.cache+=" / index write failed"
                }
            }
            if(state.entries.isEmpty()) guideLock.withLock {
                val started=now()
                state.cache="missing"
                if(prefs.getString("guide",null)==xml && prefs.getString("guide.owner",owner)==owner) {
                    try {
                        var times=GuideTimes()
                        var indexed=true
                        val data=try {
                            withContext(Dispatchers.IO) { index().restore(times) }
                        } catch(e:Exception) {
                            ensureActive()
                            indexed=false
                            times=GuideTimes()
                            load("guide",xml,true){ f,b -> times.stream(f).use { parseGuide(it,b,times) } }
                        }
                        val publish=now()
                        if(!state.replace(token,data,lineup,System.currentTimeMillis())) return@launch
                        state.last=prefs.getLong("guide.time",0)
                        val kind=if(indexed) "index" else "XML"
                        state.cache="$kind ($times)"
                        state.cachePublication=started to publish
                        changed()
                        if(!indexed) {
                            prefs.edit().putString("guide.owner",owner).apply()
                            persist(data)
                        }
                    } catch(e:Exception) {
                        ensureActive()
                        state.cache="unusable"
                    }
                }
            }
            while(isActive) {
                guideLock.withLock {
                    val request=state.begin(xml)
                    changed()
                    val started=now()
                    var downloaded=0L
                    val times=GuideTimes()
                    val current=state.entries
                    val previousBase=prefs.getString("guide.base",xml)
                    var ui=0L
                    try {
                        val updated=load("guide",xml,false,commitGuide={ data,commit ->
                            val publish=now()
                            check(state.replace(request,data,lineup,System.currentTimeMillis(),commit))
                            state.last=prefs.getLong("guide.time",0)
                            changed()
                            ui=now()-publish
                        }) { f,b ->
                            downloaded=now()
                            if(current.isNotEmpty() && previousBase==b &&
                                times.sameFeed(cacheFile(app.filesDir,"guide",xml),f)) current
                            else times.stream(f).use { parseGuide(it,b,times) }
                        }
                        persist(updated)
                    } catch(e:Exception) {
                        ensureActive()
                        val reason=e.message.orEmpty()
                        state.failed(request,when {
                            reason=="Expired guide" || reason=="No matching IDs" || reason.matches(Regex("HTTP [0-9]{3}")) -> reason
                            downloaded!=0L -> "Invalid XMLTV or cache write failed"
                            e is java.net.SocketTimeoutException -> "Timeout"
                            else -> "Download failed"
                        })
                    }
                    state.timings=if(downloaded==0L) "download ${now()-started} ms" else
                        "download ${downloaded-started} ms / $times / UI $ui ms"
                    changed()
                }
                delay(if(state.failure.isEmpty()) 1800000L else 60000L)
            }
        }
    }
    fun resume() { selected?.let { select(it,surf=false) }; refresh() }
    fun pause() {
        refreshJob?.cancel()
        guideJob?.cancel()
        guideState.cancel()
        tune.select()
        stop()
        player?.release()
        player=null
        changed()
    }
    fun reconnect() {
        pause()
        selected=null
        lineup=emptyList()
        guideState=GuideState()
        status="Finding channels…"
        resume()
    }
    private fun stop() {
        pending?.cancel()
        timer?.cancel()
        listener?.let { player?.removeListener(it) }
        listener=null
        analytics?.let { player?.removeAnalyticsListener(it) }
        analytics=null
        call?.cancel()
        reserved.getAndSet(null)?.close()
        player?.stop()
        player?.clearMediaItems()
    }
    fun banner() { overlays.showInfo(now(),setting("seconds",6)); changed() }
    fun select(channel:Channel,remote:Long=now(),surf:Boolean=true) {
        val token=tune.select()
        errors=0
        retries=0
        failure=""
        input=remote
        marks.clear()
        mark("Select")
        selected=channel
        error=""
        buffering.reset(); media="Pending"
        if(surf) overlays.select(token) else {
            overlays.dismiss()
            overlays.showInfo(now(),setting("seconds",6))
        }
        changed()
        play(token,0)
    }
    private fun buildPlayer():ExoPlayer {
        val ms=listOf(500,1500,3000)[setting("buffer",1)]
        val control=DefaultLoadControl.Builder().setBufferDurationsMs(10000,45000,ms,ms+1000).build()
        // Media3 forwards playback events to Android's MediaMetricsManager by default, which Google
        // may collect. HomeTelly keeps its own on-device Diagnostics only (see PRIVACY.md).
        return ExoPlayer.Builder(app).setLoadControl(control).setUsePlatformDiagnostics(false).build().apply {
            setAudioAttributes(AudioAttributes.DEFAULT,true)
        }
    }
    private fun watch(token:Int) {
        timer?.cancel()
        timer=viewModelScope.launch { delay(45000); fail(token,Exception("Video timeout")) }
    }
    private fun fail(token:Int,e:Throwable) {
        if(token!=tune.generation) return
        errors++
        buffering.end(now())
        val causes=generateSequence(e){it.cause}.take(6).toList()
        error=causes.joinToString("\n"){if(it is PlaybackException) it.errorCodeName else it.javaClass.simpleName}
        failure=causes.joinToString(" / "){it.javaClass.simpleName}
        val incompatible=causes.any { it is PlaybackException && it.errorCode in 4001..4005 }
        val wait=if(!incompatible && setting("recover",1)==1) tune.retry(token) else null
        if(wait==null) {
            stop()
            overlays.settled(token,now(),setting("seconds",6))
            status="Playback stopped · Left to retry\n$error"
            changed()
        } else play(token,wait)
    }
    private fun play(token:Int,wait:Long) {
        stop()
        val channel=selected ?: return
        status=if(wait>0) "Reconnecting · $failure" else "Tuning "+channel.number+"…"
        changed()
        pending=viewModelScope.launch {
            delay(wait+90)
            if(wait>0) retries++
            val holder=AtomicReference<Response?>()
            try {
                watch(token)
                val request=client.newCall(Request.Builder().url(channel.url).build())
                call=request
                mark("Request")
                val info=withContext(Dispatchers.IO) {
                    val r=request.execute()
                    holder.set(r)
                    val headers=now()
                    check(r.isSuccessful) { "HTTP "+r.code }
                    val type=r.header("Content-Type").orEmpty().substringBefore(';')
                    check(r.body!!.source().request(1)) { "Empty response" }
                    val first=now()
                    val sample=r.peekBody(564).bytes()
                    val kind=when(setting("format")) { 1->"HLS"; 2->"TS"; else->delivery(type,sample) }
                    Triple(headers,first,kind to type)
                }
                mark("Headers",info.first)
                val (kind,type)=info.third
                mark(if(kind=="HLS") "Manifest bytes" else "TS bytes",info.second)
                mark("Inspected")
                media=kind+" · "+type.takeIf { it.matches(Regex("[a-zA-Z0-9.+/-]{1,64}")) }.orEmpty()
                // Each attempt owns one response. Media3 consumes the inspected body once.
                val slot=AtomicReference(holder.getAndSet(null))
                reserved=slot
                val http=client.newBuilder().addInterceptor { chain ->
                    val saved=if(chain.request().url==request.request().url) slot.getAndSet(null) else null
                    saved ?: chain.proceed(chain.request())
                }.build()
                val factory=OkHttpDataSource.Factory(http)
                val hls=kind=="HLS"
                val item=MediaItem.Builder().setUri(channel.url)
                    .setMimeType(if(hls) MimeTypes.APPLICATION_M3U8 else MimeTypes.VIDEO_MP2T).build()
                // Only segment transfers count here. Ignore manifests and encryption keys.
                val segmentTiming=object:TransferListener {
                    private val seen=java.util.concurrent.atomic.AtomicBoolean()
                    override fun onTransferInitializing(source:DataSource,spec:DataSpec,network:Boolean) {}
                    override fun onTransferStart(source:DataSource,spec:DataSpec,network:Boolean) {}
                    override fun onTransferEnd(source:DataSource,spec:DataSpec,network:Boolean) {}
                    override fun onBytesTransferred(source:DataSource,spec:DataSpec,network:Boolean,n:Int) {
                        if(n<=0 || !seen.compareAndSet(false,true)) return
                        val at=now()
                        viewModelScope.launch {
                            if(token==tune.generation && reserved===slot) {
                                mark("Segment bytes",at)
                                changed()
                            }
                        }
                    }
                }
                val streams=HlsDataSourceFactory { dataType ->
                    factory.createDataSource().apply {
                        if(dataType==C.DATA_TYPE_MEDIA) addTransferListener(segmentTiming)
                    }
                }
                val source=if(hls) HlsMediaSource.Factory(streams).createMediaSource(item)
                    else ProgressiveMediaSource.Factory(factory).createMediaSource(item)
                val exo=player ?: buildPlayer().also { player=it }
                decoder=null
                droppedEvents=0; codecErrors=0; sizeChanges=0
                analytics=object:AnalyticsListener {
                    override fun onVideoDecoderInitialized(eventTime:AnalyticsListener.EventTime,
                        decoderName:String,initializedTimestampMs:Long,initializationDurationMs:Long) {
                        if(analytics===this) decoder=decoderName
                    }
                    override fun onDroppedVideoFrames(eventTime:AnalyticsListener.EventTime,droppedFrames:Int,elapsedMs:Long) {
                        if(analytics===this) droppedEvents+=droppedFrames
                    }
                    override fun onVideoCodecError(eventTime:AnalyticsListener.EventTime,e:Exception) {
                        if(analytics===this) codecErrors++
                    }
                    override fun onVideoSizeChanged(eventTime:AnalyticsListener.EventTime,size:VideoSize) {
                        if(analytics===this) sizeChanges++
                    }
                }.also { exo.addAnalyticsListener(it) }
                var rendered=false
                val events=object:Player.Listener {
                    override fun onPlayerError(e:PlaybackException) { fail(token,e) }
                    override fun onPlaybackStateChanged(state:Int) {
                        when(state) {
                            Player.STATE_READY -> {
                                mark("Ready")
                                buffering.end(now())
                                if(rendered) { status=""; timer?.cancel() }
                            }
                            Player.STATE_BUFFERING -> if(rendered && buffering.begin(now())) {
                                status="Buffering…"; watch(token)
                            }
                            Player.STATE_ENDED -> fail(token,Exception("Live feed ended"))
                        }
                        changed()
                    }
                    override fun onRenderedFirstFrame() {
                        overlays.settled(token,now(),setting("seconds",6))
                        rendered=true
                        mark("First frame / total")
                        prefs.edit().putString("last",channel.id).apply()
                        status=""
                        timer?.cancel()
                        changed()
                    }
                }
                listener=events
                exo.addListener(events)
                exo.setMediaSource(source)
                exo.prepare()
                exo.play()
                changed()
            } catch(e:Exception) { ensureActive(); fail(token,e) }
            finally { holder.getAndSet(null)?.close() }
        }
    }
    fun report():String {
        val video=player?.videoFormat
        val audio=player?.audioFormat
        val na="N/A"
        fun codec(f:Format?)=listOfNotNull(f?.sampleMimeType,f?.codecs).joinToString(" ").ifBlank { na }
        val resolution=video?.takeIf { it.width>0 && it.height>0 }?.let { "${it.width} x ${it.height}" }
        val bitrate=video?.bitrate?.takeIf { it>0 }?.let { "$it bps" }
        val color=video?.colorInfo
        val space=color?.colorSpace?.takeIf { it>0 }?.let { when(it) {
            C.COLOR_SPACE_BT709 -> "BT.709"
            C.COLOR_SPACE_BT601 -> "BT.601"
            C.COLOR_SPACE_BT2020 -> "BT.2020"
            else -> "Media3 $it"
        } }
        val transfer=color?.colorTransfer?.takeIf { it>0 }?.let { when(it) {
            C.COLOR_TRANSFER_ST2084 -> "PQ"
            C.COLOR_TRANSFER_HLG -> "HLG"
            C.COLOR_TRANSFER_SDR -> "SDR"
            C.COLOR_TRANSFER_LINEAR -> "Linear"
            else -> "Media3 $it"
        } }
        val hdr=color?.hdrStaticInfo?.joinToString("") { "%02x".format(it) }
        val counters=player?.videoDecoderCounters?.apply { ensureUpdated() }
        val drops=counters?.droppedBufferCount
        return listOf("HomeTelly ${BuildConfig.VERSION_NAME} · "+android.os.Build.MODEL+" · Android "+android.os.Build.VERSION.RELEASE,
            "Channels "+lineup.size+" · Programmes "+epg.values.sumOf { it.size }+" / Matched "+lineup.count { it.guideId in epg },
            "Cache ${guideState.cache} / ${guideState.timings}",
            "Last refresh "+guideState.last.takeIf { it>0 }?.let { java.time.Instant.ofEpochMilli(it) }.let { it ?: "-" }+"  "+guideState.failure,
            media+" · Player state "+(player?.playbackState ?: na),
            "Video ${codec(video)} · ${resolution ?: na} · ${bitrate ?: na}",
            "Audio ${codec(audio)} · Video decoder ${if(video!=null) decoder ?: na else na}",
            "Colour ${space ?: na} · Transfer ${transfer ?: na} · HDR static (hex) ${hdr ?: na}",
            "Dropped frames (current decoder) ${drops ?: na} · Errors $errors · Automatic retries $retries",
            "Frames rendered ${counters?.renderedOutputBufferCount ?: na} · skipped ${counters?.skippedOutputBufferCount ?: na} · max consecutive dropped ${counters?.maxConsecutiveDroppedBufferCount ?: na} · drop events $droppedEvents · codec errors $codecErrors · size changes $sizeChanges",
            "Position ${player?.currentPosition ?: na} ms · buffered ahead ${player?.totalBufferedDuration ?: na} ms · playing ${player?.isPlaying ?: na} · video tracks selected ${player?.currentTracks?.isTypeSelected(C.TRACK_TYPE_VIDEO) ?: na}",
            "First frame ${marks["First frame / total"]?.let { "$it ms" } ?: na}",
            "Input $input ms uptime · elapsed ms",
            marks.filterKeys { it!="First frame / total" }.entries.joinToString("  "){it.key+" "+it.value},
            "Stalls ${buffering.count} / "+buffering.duration(now())+" ms",
            failure).joinToString("\n").let(::redact)
    }
    override fun onCleared() { pause() }
}
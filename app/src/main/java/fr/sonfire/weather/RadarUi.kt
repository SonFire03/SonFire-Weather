package fr.sonfire.weather

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import kotlin.math.*
import java.time.*
import java.time.format.DateTimeFormatter

@Composable internal fun RadarPanel(city: City,active: Boolean,modifier: Modifier=Modifier,fullscreen: Boolean=false,onFullscreen: ()->Unit={},onCity: ()->Unit={},source: RadarSource?=null) {
    val context=LocalContext.current
    val preferences=remember(context,source){if(source==null)context.getSharedPreferences("radar-display",android.content.Context.MODE_PRIVATE)else null}
    val repository=source ?: remember {RadarRepository(context.applicationContext)}
    var frames by remember(city.key){mutableStateOf(emptyList<RadarFrame>())}
    var images by remember(city.key){mutableStateOf(emptyList<RadarImage>())}
    var displayedFrame by remember(city.key){mutableStateOf<RadarFrame?>(null)}
    var loadedView by remember(city.key){mutableStateOf<String?>(null)}
    var latitude by rememberSaveable(city.key){mutableDoubleStateOf(city.latitude)}
    var longitude by rememberSaveable(city.key){mutableDoubleStateOf(city.longitude)}
    val center=remember(city,latitude,longitude){city.copy(latitude=latitude,longitude=longitude)}
    var index by rememberSaveable(city.key){mutableIntStateOf(0)}
    var zoom by rememberSaveable {mutableIntStateOf(preferences?.getInt("zoom",6)?.coerceIn(5,7) ?: 6)}
    var playing by rememberSaveable {mutableStateOf(false)}
    var speed by rememberSaveable {mutableIntStateOf(preferences?.getInt("speed",1)?.coerceIn(0,2) ?: 1)}
    var opacity by rememberSaveable {mutableFloatStateOf(preferences?.getFloat("opacity",.8f)?.coerceIn(.2f,1f) ?: .8f)}
    var darkMap by rememberSaveable {mutableStateOf(preferences?.getBoolean("dark",true) ?: true)}
    var settings by remember {mutableStateOf(false)}
    var metadataLoading by remember {mutableStateOf(false)}
    var tileRequest by remember {mutableStateOf<Any?>(null)}
    val loading=metadataLoading || tileRequest!=null
    var error by remember(city.key){mutableStateOf(false)}
    var refresh by remember {mutableIntStateOf(0)}
    var retry by remember {mutableIntStateOf(0)}
    var now by remember {mutableLongStateOf(Instant.now().epochSecond)}
    var aspect by remember {mutableDoubleStateOf(1.0)}
    val viewKey="${center.key}:$zoom:$aspect"
    LaunchedEffect(zoom,speed,opacity,darkMap){delay(250);preferences?.edit()?.putInt("zoom",zoom)?.putInt("speed",speed)?.putFloat("opacity",opacity)?.putBoolean("dark",darkMap)?.apply()}
    LaunchedEffect(city.key,active){if(active)while(true){delay(300_000);refresh++}}
    LaunchedEffect(active){if(active)while(true){now=Instant.now().epochSecond;delay(60_000)}}
    LaunchedEffect(city.key,refresh) {
        metadataLoading=true
        try {
            val latest=repository.frames();require(latest.isNotEmpty())
            val selected=frames.getOrNull(index)?.time
            frames=latest;index=if(playing && selected!=null)latest.indexOfFirst {it.time==selected}.takeIf {it>=0} ?: latest.lastIndex else latest.lastIndex
            error=false;retry++;repository.trim()
        }catch(c: CancellationException){throw c}catch(_: Exception){error=true;playing=false}
        finally {metadataLoading=false}
    }
    LaunchedEffect(viewKey,frames,index,retry) {
        if(frames.isEmpty())return@LaunchedEffect
        val token=Any();tileRequest=token
        if(loadedView!=viewKey){images=emptyList();displayedFrame=null}
        val requested=frames[index.coerceIn(frames.indices)]
        try {
            val loaded=repository.images(center,zoom,requested,aspect)
            ensureActive();images=loaded;loadedView=viewKey;displayedFrame=requested
            error=loaded.isEmpty() || loaded.any {it.rain==null || it.base==null || it.coverage==null}
            if(error)playing=false
        }catch(c: CancellationException){throw c}catch(_: Exception){error=true;playing=false}
        finally {if(tileRequest===token)tileRequest=null}
    }
    LaunchedEffect(playing,active,loading,frames,index,speed){if(playing && active && !loading && !error && frames.size>1){delay(listOf(1500L,900L,450L)[speed]);index=(index+1)%frames.size}}
    fun step(delta: Int){playing=false;index=(index+delta).coerceIn(0,frames.lastIndex.coerceAtLeast(0))}
    fun recenter(){playing=false;latitude=city.latitude;longitude=city.longitude}
    BoxWithConstraints(modifier.fillMaxSize().background(Ink)) {
        val landscape=maxWidth>maxHeight*1.25f
        LaunchedEffect(maxWidth,maxHeight){aspect=(maxWidth.value/maxHeight.value).toDouble().coerceIn(.3,4.0)}
        RadarMap(images,city,center,zoom,aspect,opacity,darkMap,viewKey,{dx,dy,scale,width->
            val moved=panMap(center,zoom,dx.toDouble(),dy.toDouble(),width.toDouble())
            latitude=moved.y;longitude=moved.x;zoom=gestureZoom(zoom,scale);playing=false
        })
        // Compact floating header leaves the map, rather than prose, as the main content.
        Row(Modifier.align(Alignment.TopStart).then(if(landscape)Modifier.width((maxWidth-366.dp).coerceAtLeast(260.dp))else Modifier.fillMaxWidth()).padding(12.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
            Surface(onClick=onCity,color=Ink.copy(alpha=.94f),shape=RoundedCornerShape(20.dp),modifier=Modifier.weight(1f)) {
                Column(Modifier.padding(horizontal=16.dp,vertical=12.dp)) {
                    Text(stringResource(R.string.radar),color=Cyan,style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold)
                    Text(city.name,color=Color.White,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
            }
            MapButton("settings",R.string.radar_options,{settings=true})
            MapButton(if(fullscreen)"collapse"else"expand",if(fullscreen)R.string.radar_exit_fullscreen else R.string.radar_fullscreen,onFullscreen)
        }
        Row(Modifier.align(if(landscape)Alignment.TopStart else Alignment.TopEnd).padding(start=12.dp,end=12.dp,top=94.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
            MapButton("plus",R.string.radar_zoom_in,{zoom=(zoom+1).coerceAtMost(7);playing=false},zoom<7)
            Surface(color=Ink.copy(alpha=.94f),shape=RoundedCornerShape(12.dp)){Text("z$zoom",Modifier.width(48.dp).padding(vertical=8.dp),textAlign=androidx.compose.ui.text.style.TextAlign.Center,color=Muted,style=MaterialTheme.typography.labelMedium)}
            MapButton("minus",R.string.radar_zoom_out,{zoom=(zoom-1).coerceAtLeast(5);playing=false},zoom>5)
            MapButton("center",R.string.radar_recenter,::recenter)
        }
        Surface(color=Ink.copy(alpha=.96f),shape=RoundedCornerShape(26.dp),border=BorderStroke(1.dp,Purple.copy(alpha=.2f)),modifier=Modifier.align(if(landscape)Alignment.BottomEnd else Alignment.BottomCenter).padding(12.dp).then(if(landscape)Modifier.widthIn(max=350.dp)else Modifier.fillMaxWidth())) {
            Column(Modifier.heightIn(max=(maxHeight-24.dp).coerceAtLeast(100.dp)).verticalScroll(rememberScrollState()).padding(horizontal=16.dp,vertical=if(landscape)8.dp else 12.dp),verticalArrangement=Arrangement.spacedBy(if(landscape)2.dp else 6.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(displayedFrame?.let {clock(it.time,ZoneId.systemDefault())} ?: "—",color=Color.White,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                        Text(stringResource(if(displayedFrame?.let {now-it.time>1200}==true)R.string.radar_stale else R.string.radar_past_badge),color=if(displayedFrame?.let {now-it.time>1200}==true)Color(0xFFFFD694)else Cyan,style=MaterialTheme.typography.labelSmall)
                    }
                    if(loading)CircularProgressIndicator(Modifier.size(22.dp),color=Cyan,strokeWidth=2.dp)
                    TextButton(onClick={speed=(speed+1)%3}){Text(stringResource(R.string.radar_speed,listOf("0,5×","1×","2×")[speed]))}
                    IconButton(onClick={refresh++},enabled=!metadataLoading){CanvasIcon("refresh",stringResource(R.string.refresh))}
                }
                if(!landscape)displayedFrame?.let {frame->
                    Text(stringResource(R.string.radar_timestamp,DateTimeFormatter.ofPattern("dd/MM HH:mm",French).format(Instant.ofEpochSecond(frame.time).atZone(ZoneId.systemDefault()))),color=Muted,style=MaterialTheme.typography.labelSmall,maxLines=2)
                }
                if(error)TextButton(onClick={refresh++;retry++},modifier=Modifier.fillMaxWidth()){Text(stringResource(R.string.radar_retry),color=Color(0xFFFFC4B0),style=MaterialTheme.typography.labelSmall)}
                val timeline=stringResource(R.string.radar_timeline)
                Slider(value=index.toFloat().coerceIn(0f,frames.lastIndex.coerceAtLeast(1).toFloat()),onValueChange={playing=false;index=it.roundToInt()},valueRange=0f..frames.lastIndex.coerceAtLeast(1).toFloat(),steps=(frames.size-2).coerceAtLeast(0),enabled=frames.size>1,modifier=Modifier.heightIn(min=40.dp).semantics {contentDescription=timeline})
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(frames.firstOrNull()?.let {clock(it.time,ZoneId.systemDefault())} ?: "—",color=Muted,style=MaterialTheme.typography.labelSmall);Text(frames.lastOrNull()?.let {clock(it.time,ZoneId.systemDefault())} ?: "—",color=Muted,style=MaterialTheme.typography.labelSmall)}
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically) {
                    IconButton(onClick={step(-1)},enabled=index>0){RadarIcon("previous",stringResource(R.string.radar_previous))}
                    FilledTonalButton(onClick={playing=!playing;if(playing && index==frames.lastIndex)index=0},enabled=playing || (frames.size>1 && !error && displayedFrame!=null),modifier=Modifier.weight(1f)) {
                        RadarIcon(if(playing)"pause"else"play",null);Spacer(Modifier.width(8.dp));Text(stringResource(if(playing)R.string.radar_pause else R.string.radar_play),maxLines=1)
                    }
                    IconButton(onClick={step(1)},enabled=frames.isNotEmpty() && index<frames.lastIndex){RadarIcon("next",stringResource(R.string.radar_next))}
                }
                if(!landscape)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(3.dp),verticalAlignment=Alignment.CenterVertically){
                    Text(stringResource(R.string.radar_light),color=Muted,style=MaterialTheme.typography.labelSmall)
                    Box(Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(4.dp)).background(Brush.horizontalGradient(listOf(Color(0xFF88C8F8),Color(0xFF339DD4),Color(0xFF72D15D),Color(0xFFFFD34C),Color(0xFFF04F53)))))
                    Text(stringResource(R.string.radar_heavy),color=Muted,style=MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
    if(settings)AlertDialog(onDismissRequest={settings=false},title={Text(stringResource(R.string.radar_options))},text={Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Text(stringResource(R.string.radar_note),color=Muted)
        Row(verticalAlignment=Alignment.CenterVertically){Text(stringResource(R.string.radar_dark_map),Modifier.weight(1f));Switch(darkMap,{darkMap=it})}
        Text(stringResource(R.string.radar_opacity,(opacity*100).roundToInt()))
        val opacityLabel=stringResource(R.string.radar_opacity_control)
        Slider(value=opacity,onValueChange={opacity=it},valueRange=.2f..1f,modifier=Modifier.semantics {contentDescription=opacityLabel})
        Text(stringResource(R.string.radar_gesture_hint),color=Muted,style=MaterialTheme.typography.bodySmall)
        Text(stringResource(R.string.radar_legend),color=Muted,style=MaterialTheme.typography.bodySmall)
    }},confirmButton={TextButton(onClick={settings=false}){Text(stringResource(R.string.close))}})
}

@Composable private fun RadarMap(images: List<RadarImage>,city: City,camera: City,zoom: Int,aspect: Double,opacity: Float,dark: Boolean,key: String,move: (Float,Float,Float,Float)->Unit) {
    var pan by remember(key){mutableStateOf(Offset.Zero)}
    var scale by remember(key){mutableFloatStateOf(1f)}
    val filter=remember(dark){if(dark)ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(.20f,.12f,.06f,0f,10f,.06f,.22f,.12f,0f,16f,.10f,.16f,.26f,0f,26f,0f,0f,0f,1f,0f)))else null}
    val label=stringResource(R.string.radar_map,city.name)
    Canvas(Modifier.fillMaxSize().semantics {contentDescription=label}.pointerInput(key) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed=false)
            var moved=false
            try {
                do {
                    val event=awaitPointerEvent()
                    if(event.changes.any {it.isConsumed})break
                    val delta=event.calculatePan();val factor=event.calculateZoom()
                    if(delta!=Offset.Zero || factor!=1f){pan+=delta;scale=(scale*factor).coerceIn(.5f,2f);moved=true;event.changes.forEach {it.consume()}}
                }while(event.changes.any {it.pressed})
                if(moved)move(pan.x,pan.y,scale,size.width.toFloat())
            }finally{pan=Offset.Zero;scale=1f}
        }
    }) {
        drawRect(Color(0xFF172536))
        val side=size.width/2
        val origin=this.center
        withTransform({translate(pan.x,pan.y);scale(scale,scale,origin)}) {
            images.forEach {entry->
                val top=IntOffset((entry.tile.left*size.width).toInt(),(entry.tile.top*size.height).toInt())
                val dest=IntSize(side.toInt()+1,side.toInt()+1)
                entry.base?.let {drawImage(it.asImageBitmap(),dstOffset=top,dstSize=dest,colorFilter=filter)}
                entry.rain?.let {drawImage(it.asImageBitmap(),dstOffset=top,dstSize=dest,alpha=opacity)}
                entry.coverage?.let {drawImage(it.asImageBitmap(),dstOffset=top,dstSize=dest,alpha=.6f)}
            }
            val pin=mapMarker(city,camera,zoom,aspect)
            val point=Offset((pin.x*size.width).toFloat(),(pin.y*size.height).toFloat())
            drawCircle(Purple.copy(alpha=.2f),18.dp.toPx(),point);drawCircle(Color.White,7.dp.toPx(),point);drawCircle(Purple,4.dp.toPx(),point)
        }
    }
}
@Composable private fun MapButton(icon: String,label: Int,action: ()->Unit,enabled: Boolean=true) {
    Surface(color=Ink.copy(alpha=.94f),shape=RoundedCornerShape(16.dp),border=BorderStroke(1.dp,Color.White.copy(alpha=.1f))) {
        IconButton(onClick=action,enabled=enabled,modifier=Modifier.size(48.dp)){RadarIcon(icon,stringResource(label),tint=if(enabled)Color.White else Muted.copy(alpha=.3f))}
    }
}
@Composable private fun RadarIcon(kind: String,label: String?,modifier: Modifier=Modifier.size(24.dp),tint: Color=Color.White) {
    Canvas(modifier.then(if(label!=null)Modifier.semantics {contentDescription=label}else Modifier)) {
        val w=size.width;val h=size.height;val stroke=2.dp.toPx()
        fun line(x: Float,y: Float,x2: Float,y2: Float)=drawLine(tint,Offset(w*x,h*y),Offset(w*x2,h*y2),stroke,StrokeCap.Round)
        when(kind){
            "plus"->{line(.2f,.5f,.8f,.5f);line(.5f,.2f,.5f,.8f)}
            "minus"->line(.2f,.5f,.8f,.5f)
            "play","next","previous"->{val p=Path().apply {if(kind=="previous"){moveTo(w*.75f,h*.2f);lineTo(w*.25f,h*.5f);lineTo(w*.75f,h*.8f)}else {moveTo(w*.25f,h*.2f);lineTo(w*.75f,h*.5f);lineTo(w*.25f,h*.8f)};close()};drawPath(p,tint);if(kind=="next")line(.85f,.2f,.85f,.8f);if(kind=="previous")line(.15f,.2f,.15f,.8f)}
            "pause"->{line(.35f,.2f,.35f,.8f);line(.65f,.2f,.65f,.8f)}
            "center"->{drawCircle(tint,w*.28f,center,style=androidx.compose.ui.graphics.drawscope.Stroke(stroke));drawCircle(tint,w*.06f,center);line(.5f,.02f,.5f,.2f);line(.5f,.8f,.5f,.98f);line(.02f,.5f,.2f,.5f);line(.8f,.5f,.98f,.5f)}
            "expand","collapse"->{val a=if(kind=="expand").15f else .35f;val b=if(kind=="expand").35f else .15f;line(a,b,a,a);line(a,a,b,a);line(1-a,1-b,1-a,1-a);line(1-a,1-a,1-b,1-a);line(a,1-b,a,1-a);line(a,1-a,b,1-a);line(1-a,b,1-a,a);line(1-a,a,1-b,a)}
            else->{line(.2f,.15f,.2f,.85f);line(.5f,.15f,.5f,.85f);line(.8f,.15f,.8f,.85f);drawCircle(tint,w*.09f,Offset(w*.2f,h*.35f));drawCircle(tint,w*.09f,Offset(w*.5f,h*.65f));drawCircle(tint,w*.09f,Offset(w*.8f,h*.4f))}
        }
    }
}
@Composable internal fun RadarAttribution() {
    val context=LocalContext.current
    Surface(color=MaterialTheme.colorScheme.background) {
        Row(Modifier.fillMaxWidth()) {
            TextButton(onClick={context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://www.rainviewer.com/")))},modifier=Modifier.weight(1f)){Text("RainViewer",style=MaterialTheme.typography.labelSmall)}
            TextButton(onClick={context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://www.openstreetmap.org/copyright")))},modifier=Modifier.weight(2f)){Text(stringResource(R.string.radar_osm_credit),style=MaterialTheme.typography.labelSmall)}
        }
    }
}

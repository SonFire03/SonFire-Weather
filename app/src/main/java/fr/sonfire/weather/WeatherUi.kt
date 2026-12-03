package fr.sonfire.weather

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import android.widget.Toast
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.lifecycle.*
import androidx.lifecycle.compose.*
import kotlinx.coroutines.delay
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val Ink=Color(0xFF080E1C)
internal val Cyan=Color(0xFF88EBDE)
internal val Muted=Color(0xFFBCC7DF)
internal val Purple=Color(0xFFC3B0FF)
internal val Card=Color(0xDE182338)
internal val French=Locale.FRANCE
internal fun clock(time: Long,zone: ZoneId)=DateTimeFormatter.ofPattern("HH:mm",French).format(Instant.ofEpochSecond(time).atZone(zone))
internal fun dayLabel(date: LocalDate)=DateTimeFormatter.ofPattern("EEE d",French).format(date)
@Composable internal fun description(code: Int): String=stringResource(conditionResource(code))
internal fun number(value: Double?,suffix: String)=value?.let {String.format(French,"%.0f %s",it,suffix)} ?: "—"
@Composable internal fun WeatherApp(model: WeatherModel) {
    val state by model.state.collectAsStateWithLifecycle()
    val owner=LocalLifecycleOwner.current
    var active by remember {mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))}
    DisposableEffect(owner) {val observer=LifecycleEventObserver {_,_->active=owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)};owner.lifecycle.addObserver(observer);onDispose {owner.lifecycle.removeObserver(observer)}}
    var now by remember {mutableLongStateOf(Instant.now().epochSecond)}
    LaunchedEffect(active){if(active)while(true){now=Instant.now().epochSecond;delay(30_000)}}
    var tab by rememberSaveable {mutableIntStateOf(0)}
    var radarFull by rememberSaveable {mutableStateOf(false)}
    BackHandler(enabled=tab==3 && radarFull){radarFull=false}
    var searching by rememberSaveable {mutableStateOf(false)}
    var settings by rememberSaveable {mutableStateOf(false)}
    val mainScroll=rememberLazyListState()
    LaunchedEffect(tab,state.city?.key){mainScroll.scrollToItem(0)}
    val context=LocalContext.current
    var selectedDay by remember {mutableStateOf<Day?>(null)}
    var selectedHour by remember {mutableStateOf<Hour?>(null)}
    val f=state.forecast
    LaunchedEffect(state.city?.key){selectedHour=null;selectedDay=null}
    LaunchedEffect(tab,state.cities){if(tab==2)model.loadPreviews()}
    val background=if(state.theme==WeatherTheme.AMOLED)Color.Black else Ink
    CompositionLocalProvider(LocalWeatherTheme provides state.theme) {
    MaterialTheme(colorScheme=darkColorScheme(primary=Purple,secondary=Cyan,background=background,surface=if(state.theme==WeatherTheme.AMOLED)Color(0xFF101014)else Card,onPrimary=Ink)) {
        if(selectedDay!=null && f!=null){DayDetailScreen(f,requireNotNull(selectedDay),state.fahrenheit,{selectedDay=null});return@MaterialTheme}
        Box(Modifier.fillMaxSize().background(background)) {
            if(state.theme==WeatherTheme.IMMERSIVE)Crossfade(targetState=Triple(f?.let {sky(it.current.code)} ?: Sky.CLEAR,f?.daylight(now) ?: false,f?.solarPhase(now) ?: SolarPhase.NIGHT),animationSpec=tween(if(state.animated)1200 else 0),label="weather transition") {scene->
                AnimatedSky(scene.first,scene.second,state.animated && active,Modifier.fillMaxWidth().fillMaxHeight(.85f),scene.third)
            }
            Scaffold(containerColor=Color.Transparent,contentColor=Color(0xFFF1F4FF),bottomBar={Column {if(tab==3)RadarAttribution();if(tab!=3 || !radarFull)NavigationBar(containerColor=background.copy(alpha=.95f)) {
                listOf(R.string.today,R.string.week,R.string.cities,R.string.radar).forEachIndexed {i,label->NavigationBarItem(selected=tab==i,onClick={tab=i},icon={WeatherNavIcon(i,stringResource(label))},label={Text(stringResource(label))})}
            }}}) {padding->
                if(tab==3 && state.city!=null)RadarPanel(requireNotNull(state.city),active,Modifier.fillMaxSize().padding(padding),radarFull,{radarFull=!radarFull},{searching=true})
                else LazyColumn(Modifier.fillMaxSize().padding(padding),state=mainScroll,contentPadding=PaddingValues(start=20.dp,end=20.dp,top=16.dp,bottom=24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                    item {Row(verticalAlignment=Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ic_weather),null,Modifier.size(44.dp),tint=Color.Unspecified)
                        Column(Modifier.weight(1f).padding(start=12.dp)){Text(stringResource(R.string.brand),color=Purple,style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.Bold);Text(stringResource(when(tab){1->R.string.week_title;2->R.string.city_title;3->R.string.radar;else->R.string.weather_title}),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)}
                        IconButton(onClick={searching=true}){CanvasIcon("search",stringResource(R.string.search_city))}
                        IconButton(onClick={settings=true}){CanvasIcon("settings",stringResource(R.string.settings))}
                    }}
                    if(state.loading)item {LinearProgressIndicator(Modifier.fillMaxWidth(),color=Cyan)}
                    if(tab==2) {
                        item {Text(stringResource(R.string.city_hint),color=Muted);Spacer(Modifier.height(12.dp));Button(onClick={searching=true},modifier=Modifier.fillMaxWidth()){Text(stringResource(R.string.add_city))}}
                        if(state.previewsLoading)item {LinearProgressIndicator(Modifier.fillMaxWidth(),color=Cyan)}
                        items(state.cities,key={it.key}) {city->CityWeatherCard(city,state.previews[city.key],city.key==state.city?.key,state.fahrenheit,city.key in state.previewErrors,now,{model.select(city);tab=0},{model.remove(city)})}
                    } else if(tab==3) {
                        item {state.city?.let {RadarPanel(it,active)} ?: Welcome {searching=true}}
                    } else if(state.city==null) {
                        item {Welcome {searching=true}}
                    } else {
                        item {Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)){Text(state.city!!.name,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold);Text(state.city!!.subtitle,color=Muted,style=MaterialTheme.typography.bodySmall)}
                            IconButton(onClick=model::refresh,enabled=!state.loading){CanvasIcon("refresh",stringResource(R.string.refresh))}
                        }}
                        state.error?.let {error->item {WeatherCard {Text(stringResource(error),color=Color(0xFFFFC4B0));if(f!=null)Text(stringResource(R.string.cached_note),color=Muted,style=MaterialTheme.typography.bodySmall)}}}
                        if(f!=null) {
                            item {Text(stringResource(if(f.stale(now))R.string.old_update else R.string.updated,clock(f.fetched,f.zone),DateTimeFormatter.ofPattern("d MMM yyyy",French).format(Instant.ofEpochSecond(f.fetched).atZone(f.zone))),color=if(f.stale(now))Color(0xFFFFD694)else Muted,style=MaterialTheme.typography.labelSmall)}
                            if(tab==0) {
                                item {Column(Modifier.pointerInput(state.city?.key,state.cities) {
                                    var drag=0f
                                    detectHorizontalDragGestures(onDragStart={drag=0f},onDragCancel={drag=0f},onHorizontalDrag={_,amount->drag+=amount},onDragEnd={if(kotlin.math.abs(drag)>80.dp.toPx())model.adjacent(if(drag<0)1 else -1)})
                                }) {
                                    CurrentHero(f,state.fahrenheit,now)
                                    CitySwitcher(state,model)
                                }}
                                item {HourlyCard(f,state.fahrenheit,now,{selectedHour=it})}
                                item {DetailsCard(f,now)}
                                item {TextButton(onClick={tab=1},modifier=Modifier.fillMaxWidth()){Text(stringResource(R.string.show_week))}}
                            } else {
                                item {Text(stringResource(R.string.forecast_note),color=Muted,style=MaterialTheme.typography.bodySmall)}
                                items(f.days,key={it.date}) {day->DayCard(day,state.fahrenheit,{selectedDay=day})}
                            }
                        } else if(!state.loading)item {WeatherCard {Text(stringResource(R.string.no_data),color=Muted);Button(onClick=model::refresh){Text(stringResource(R.string.retry))}}}
                    }
                    item {Attribution()}
                }
            }
        }
        if(selectedHour!=null && f!=null)HourDialog(requireNotNull(selectedHour),f.zone,state.fahrenheit,{selectedHour=null})
        if(searching)SearchDialog(state,model,{searching=false},{city->model.select(city);searching=false;tab=0})
        if(settings)AlertDialog(onDismissRequest={settings=false},title={Text(stringResource(R.string.settings))},text={Column(Modifier.heightIn(max=460.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(16.dp)) {
            Text(stringResource(R.string.theme_title),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
            WeatherTheme.entries.forEachIndexed {i,theme->FilterChip(selected=state.theme==theme,onClick={model.theme(theme)},label={Text(stringResource(listOf(R.string.theme_immersive,R.string.theme_amoled,R.string.theme_minimal)[i]))})}
            Row(verticalAlignment=Alignment.CenterVertically){Text(stringResource(R.string.animations),Modifier.weight(1f));Switch(state.animated,model::animations)}
            Text(stringResource(R.string.animation_note),color=Muted,style=MaterialTheme.typography.bodySmall)
            Row(verticalAlignment=Alignment.CenterVertically){Text(stringResource(R.string.fahrenheit),Modifier.weight(1f));Switch(state.fahrenheit,model::units)}
            HorizontalDivider()
            Text(stringResource(R.string.widget_title),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
            Text(stringResource(R.string.widget_explanation),color=Muted,style=MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick={if(!WeatherWidgets.pin(context))Toast.makeText(context,R.string.widget_pin_unavailable,Toast.LENGTH_LONG).show()}){Text(stringResource(R.string.widget_add))}
            Text(stringResource(R.string.privacy),color=Muted,style=MaterialTheme.typography.bodySmall)
        }},confirmButton={TextButton(onClick={settings=false}){Text(stringResource(R.string.close))}})
    }
    }
}
@Composable private fun Welcome(search: ()->Unit) {
    Column(Modifier.fillMaxWidth().padding(top=72.dp,bottom=32.dp),verticalArrangement=Arrangement.spacedBy(20.dp)) {
        Text(stringResource(R.string.welcome_label),color=Cyan,style=MaterialTheme.typography.labelLarge)
        Text(stringResource(R.string.welcome_title),style=MaterialTheme.typography.displaySmall,fontWeight=FontWeight.Bold)
        Text(stringResource(R.string.welcome_note),color=Muted,style=MaterialTheme.typography.bodyLarge)
        Button(onClick=search,modifier=Modifier.fillMaxWidth().heightIn(min=54.dp)){Text(stringResource(R.string.choose_city))}
        Text(stringResource(R.string.no_location),color=Muted,style=MaterialTheme.typography.bodySmall)
    }
}
@Composable private fun CurrentHero(f: Forecast,fahrenheit: Boolean,now: Long) {
    Column(Modifier.fillMaxWidth().padding(vertical=22.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Text(displayTemperature(f.current.temperature,fahrenheit),fontSize=104.sp,fontWeight=FontWeight.Light,lineHeight=112.sp)
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){ConditionIcon(f.current.code,f.daylight(now),Modifier.size(30.dp));Text(description(f.current.code),style=MaterialTheme.typography.titleLarge)}
        Text(stringResource(R.string.feels_like,displayTemperature(f.current.apparent,fahrenheit)),color=Muted)
        val today=f.days.firstOrNull {it.date==Instant.ofEpochSecond(now).atZone(f.zone).toLocalDate()}
        if(today!=null)Text(stringResource(R.string.high_low,displayTemperature(today.max,fahrenheit),displayTemperature(today.min,fahrenheit)),color=Muted)
        Text(stringResource(R.string.conditions_at,clock(f.current.time,f.zone)),color=Muted,style=MaterialTheme.typography.labelSmall)
        Text(stringResource(if(f.daylight(now))R.string.daylight else R.string.night),color=Cyan,style=MaterialTheme.typography.labelMedium,modifier=Modifier.padding(top=8.dp))
    }
}
@Composable internal fun WeatherCard(content: @Composable ColumnScope.()->Unit) {
    Surface(color=MaterialTheme.colorScheme.surface,shape=RoundedCornerShape(if(LocalWeatherTheme.current==WeatherTheme.MINIMAL)16.dp else 28.dp),border=BorderStroke(1.dp,Color.White.copy(alpha=.10f))) {Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(14.dp),content=content)}
}
@Composable private fun HourlyCard(f: Forecast,fahrenheit: Boolean,now: Long,select: (Hour)->Unit) {
    val hours=f.upcoming(now)
    WeatherCard {
        Text(stringResource(R.string.next_hours),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.tap_hour),color=Cyan,style=MaterialTheme.typography.labelSmall)
        if(hours.isEmpty())Text(stringResource(R.string.hours_expired),color=Muted)
        else {
            InteractiveForecast(hours,f.zone,fahrenheit)
            LazyRow(horizontalArrangement=Arrangement.spacedBy(22.dp)) {items(hours,key={it.time}) {h->val hourLabel=stringResource(R.string.hour_accessibility,clock(h.time,f.zone),displayTemperature(h.temperature,fahrenheit))
                Surface(onClick={select(h)},shape=RoundedCornerShape(20.dp),color=Color.White.copy(alpha=.04f),modifier=Modifier.semantics {contentDescription=hourLabel}) {Column(Modifier.padding(horizontal=14.dp,vertical=16.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text(clock(h.time,f.zone),color=Muted,style=MaterialTheme.typography.labelMedium)
                ConditionIcon(h.code,h.isDay,Modifier.size(28.dp))
                Text(displayTemperature(h.temperature,fahrenheit),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
                Text(number(h.rain,"%"),color=Cyan,style=MaterialTheme.typography.labelSmall)
            }}}}
            Text(stringResource(R.string.rain_probability),color=Muted,style=MaterialTheme.typography.labelSmall)
        }
    }
}
@Composable private fun DetailsCard(f: Forecast,now: Long) {
    val today=f.days.firstOrNull {it.date==Instant.ofEpochSecond(now).atZone(f.zone).toLocalDate()}
    WeatherCard {
        Text(stringResource(R.string.details),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
        val metrics=listOf(R.string.wind to number(f.current.wind,"km/h"),R.string.gusts to number(f.current.gust,"km/h"),R.string.humidity to number(f.current.humidity,"%"),R.string.precipitation to f.current.precipitation?.let {String.format(French,"%.1f mm",it)},R.string.sunrise to today?.sunrise?.let {clock(it,f.zone)},R.string.sunset to today?.sunset?.let {clock(it,f.zone)},R.string.uv to today?.uv?.let {String.format(French,"%.1f",it)})
        metrics.chunked(2).forEach {row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {row.forEach {(label,value)->Column(Modifier.weight(1f).background(Color.White.copy(alpha=.035f),RoundedCornerShape(14.dp)).padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){Text(stringResource(label),color=Muted,style=MaterialTheme.typography.labelMedium);Text(value ?: "—",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)}}}}
    }
}
@Composable private fun DayCard(d: Day,fahrenheit: Boolean,open: ()->Unit) {
    Surface(onClick=open,color=Color.Transparent) {WeatherCard {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            ConditionIcon(d.code,true,Modifier.size(32.dp))
            Column(Modifier.weight(1f)){Text(dayLabel(d.date),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium);Text(description(d.code),color=Muted,style=MaterialTheme.typography.bodySmall)}
            Text(displayTemperature(d.max,fahrenheit),fontWeight=FontWeight.Bold);Text(displayTemperature(d.min,fahrenheit),color=Muted)
        }
        Text(stringResource(R.string.daily_rain,number(d.rain,"%")),color=Cyan,style=MaterialTheme.typography.labelMedium)
        Text(stringResource(R.string.day_open),color=Purple,style=MaterialTheme.typography.labelSmall)
    }}
}
@Composable private fun CityCard(city: City,selected: Boolean,select: ()->Unit,remove: ()->Unit) {
    var confirm by remember {mutableStateOf(false)}
    Surface(onClick=select,shape=RoundedCornerShape(22.dp),color=Card,border=BorderStroke(1.dp,if(selected)Cyan.copy(alpha=.4f)else Color.White.copy(alpha=.1f))) {
        Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)){Text(city.name,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleLarge);Text(city.subtitle,color=Muted,style=MaterialTheme.typography.bodySmall);if(selected)Text(stringResource(R.string.selected_city),color=Cyan,style=MaterialTheme.typography.labelSmall)}
            IconButton(onClick={confirm=true}){CanvasIcon("remove",stringResource(R.string.remove_city))}
        }
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text(stringResource(R.string.remove_city))},text={Text(stringResource(R.string.remove_city_note,city.name))},confirmButton={TextButton(onClick={remove();confirm=false}){Text(stringResource(R.string.remove))}},dismissButton={TextButton(onClick={confirm=false}){Text(stringResource(R.string.cancel))}})
}
@Composable private fun SearchDialog(state: WeatherState,model: WeatherModel,dismiss: ()->Unit,select: (City)->Unit) {
    var query by rememberSaveable {mutableStateOf("")}
    AlertDialog(onDismissRequest=dismiss,title={Text(stringResource(R.string.search_city))},text={Column(Modifier.heightIn(max=450.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(query,{if(it.length<=100)query=it},label={Text(stringResource(R.string.city_or_postal))},singleLine=true,modifier=Modifier.fillMaxWidth())
        Button(onClick={model.search(query)},enabled=query.trim().length>=2 && !state.searching,modifier=Modifier.fillMaxWidth()){Text(stringResource(R.string.search))}
        if(state.searching)LinearProgressIndicator(Modifier.fillMaxWidth())
        state.searchError?.let {Text(stringResource(it),color=Color(0xFFFFC4B0))}
        if(state.searched && state.results.isEmpty() && state.searchError==null)Text(stringResource(R.string.no_results),color=Muted)
        LazyColumn {items(state.results,key={it.key}) {city->TextButton(onClick={select(city)},enabled=state.cities.size<10 || state.cities.any {it.key==city.key},modifier=Modifier.fillMaxWidth()) {Column(Modifier.fillMaxWidth()){Text(city.name,fontWeight=FontWeight.Bold);Text(city.subtitle,color=Muted,style=MaterialTheme.typography.bodySmall)}}}}
        if(state.cities.size>=10)Text(stringResource(R.string.city_limit),color=Muted)
    }},confirmButton={TextButton(onClick=dismiss){Text(stringResource(R.string.close))}})
}
@Composable private fun Attribution() {
    val context=LocalContext.current
    TextButton(onClick={context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://open-meteo.com/")))},modifier=Modifier.fillMaxWidth()){Text(stringResource(R.string.attribution),style=MaterialTheme.typography.labelSmall,color=Muted)}
}
@Composable private fun WeatherNavIcon(index: Int,description: String) {if(index==0)ConditionIcon(0,true,Modifier.size(24.dp),description)else CanvasIcon(if(index==1)"calendar"else if(index==3)"radar"else"city",description)}
@Composable internal fun CanvasIcon(kind: String,label: String) {
    val hover=when(kind){"search"->"magnifier";"refresh"->"refresh";"remove"->"x";else->null}
    if(hover!=null){HoverIcon(hover,label,color=Color(0xFFD5D9F0));return}
    Canvas(Modifier.size(24.dp).semantics {contentDescription=label}) {
        val w=size.width;val h=size.height;val color=Color(0xFFD5D9F0);val stroke=2.dp.toPx()
        fun line(x: Float,y: Float,x2: Float,y2: Float)=drawLine(color,Offset(x*w,y*h),Offset(x2*w,y2*h),stroke,StrokeCap.Round)
        when(kind){
            "radar"->{drawCircle(color,w*.38f,Offset(w*.5f,h*.5f),style=androidx.compose.ui.graphics.drawscope.Stroke(stroke));drawCircle(color,w*.19f,Offset(w*.5f,h*.5f),style=androidx.compose.ui.graphics.drawscope.Stroke(stroke));line(.5f,.5f,.8f,.2f)}
            "search"->{drawCircle(color,w*.28f,Offset(w*.42f,h*.42f),style=androidx.compose.ui.graphics.drawscope.Stroke(stroke));line(.64f,.64f,.9f,.9f)}
            "refresh"->{drawArc(color,35f,290f,false,Offset(w*.15f,h*.15f),androidx.compose.ui.geometry.Size(w*.7f,h*.7f),style=androidx.compose.ui.graphics.drawscope.Stroke(stroke));line(.8f,.12f,.88f,.35f);line(.88f,.35f,.65f,.3f)}
            "remove"->{line(.25f,.25f,.75f,.75f);line(.25f,.75f,.75f,.25f)}
            "calendar"->{drawRoundRect(color,Offset(w*.13f,h*.2f),androidx.compose.ui.geometry.Size(w*.74f,h*.67f),androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),style=androidx.compose.ui.graphics.drawscope.Stroke(stroke));line(.13f,.4f,.87f,.4f);line(.3f,.1f,.3f,.3f);line(.7f,.1f,.7f,.3f)}
            "city"->{line(.2f,.85f,.2f,.35f);line(.2f,.35f,.55f,.35f);line(.55f,.35f,.55f,.85f);line(.55f,.85f,.85f,.85f);line(.85f,.85f,.85f,.15f);line(.85f,.15f,.55f,.15f);line(.55f,.15f,.55f,.25f);line(.35f,.5f,.4f,.5f);line(.35f,.65f,.4f,.65f)}
            else->{line(.2f,.15f,.2f,.85f);line(.5f,.15f,.5f,.85f);line(.8f,.15f,.8f,.85f);drawCircle(color,stroke*1.5f,Offset(w*.2f,h*.35f));drawCircle(color,stroke*1.5f,Offset(w*.5f,h*.65f));drawCircle(color,stroke*1.5f,Offset(w*.8f,h*.4f))}
        }
    }
}
@Composable internal fun ConditionIcon(code: Int,day: Boolean,modifier: Modifier=Modifier,content: String?=null) {
    val label=content ?: description(code)
    Canvas(modifier.semantics {contentDescription=label}) {
        val w=size.width;val h=size.height;val k=sky(code);val yellow=Color(0xFFFFD790)
        if(k in listOf(Sky.CLEAR,Sky.CLOUD)) {val c=Offset(w*.65f,h*.35f);drawCircle(if(day)yellow else Color(0xFFD8D2FF),w*.24f,c);if(!day)drawCircle(Card,w*.21f,c+Offset(w*.12f,-h*.05f))}
        if(k!=Sky.CLEAR && k!=Sky.UNKNOWN){val color=if(k==Sky.STORM)Purple else Color(0xFFDFE7F4);drawCircle(color,w*.21f,Offset(w*.28f,h*.5f));drawCircle(color,w*.27f,Offset(w*.52f,h*.4f));drawRoundRect(color,Offset(w*.12f,h*.45f),androidx.compose.ui.geometry.Size(w*.78f,h*.26f),androidx.compose.ui.geometry.CornerRadius(w*.13f))}
        when(k){Sky.RAIN->repeat(3){i->drawLine(Cyan,Offset(w*(.25f+i*.23f),h*.8f),Offset(w*(.2f+i*.23f),h*.94f),w*.05f,StrokeCap.Round)};Sky.SNOW->repeat(3){i->drawCircle(Color.White,w*.035f,Offset(w*(.25f+i*.23f),h*.87f))};Sky.STORM->{val p=Path().apply {moveTo(w*.53f,h*.65f);lineTo(w*.37f,h*.85f);lineTo(w*.51f,h*.82f);lineTo(w*.43f,h);lineTo(w*.69f,h*.74f);lineTo(w*.54f,h*.77f);close()};drawPath(p,yellow)};Sky.UNKNOWN->{drawCircle(Muted,w*.3f,Offset(w*.5f,h*.5f),style=androidx.compose.ui.graphics.drawscope.Stroke(w*.05f))};else->Unit}
    }
}

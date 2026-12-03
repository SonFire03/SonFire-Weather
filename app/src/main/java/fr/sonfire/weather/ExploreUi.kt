package fr.sonfire.weather

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import java.time.*
import java.time.format.DateTimeFormatter

internal val LocalWeatherTheme=staticCompositionLocalOf {WeatherTheme.IMMERSIVE}
@Composable internal fun InteractiveForecast(hours: List<Hour>,zone: ZoneId,fahrenheit: Boolean) {
    var metric by rememberSaveable {mutableIntStateOf(0)}
    var index by remember(hours){mutableIntStateOf(0)}
    val type=ChartMetric.entries[metric]
    val labels=listOf(R.string.chart_temperature,R.string.chart_rain,R.string.hour_probability,R.string.wind)
    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){labels.forEachIndexed {i,label->FilterChip(selected=i==metric,onClick={metric=i},label={Text(stringResource(label))})}}
        if(hours.isEmpty()){Text(stringResource(R.string.hours_expired),color=Muted);return}
        val values=hours.map {it.chartValue(type,fahrenheit)}
        val suffix=when(type){ChartMetric.TEMPERATURE->if(fahrenheit)"°F"else"°C";ChartMetric.PRECIPITATION->"mm";ChartMetric.PROBABILITY->"%";ChartMetric.WIND->"km/h"}
        val selected=hours[index.coerceIn(hours.indices)]
        Text(clock(selected.time,zone)+" · "+(values[index]?.let {String.format(French,"%.1f %s",it,suffix)} ?: "—"),style=MaterialTheme.typography.titleLarge,color=Cyan)
        val label=stringResource(R.string.chart_accessibility)
        Canvas(Modifier.fillMaxWidth().height(140.dp).semantics {contentDescription=label}
            .pointerInput(hours,metric){detectTapGestures {index=chartIndex(it.x/size.width,hours.size)}}
            .pointerInput(hours,metric){detectHorizontalDragGestures(onDragStart={index=chartIndex(it.x/size.width,hours.size)},onHorizontalDrag={change,_->change.consume();index=chartIndex(change.position.x/size.width,hours.size)})}) {
            val valid=values.filterNotNull();if(valid.isEmpty())return@Canvas
            val min=if(type==ChartMetric.TEMPERATURE)valid.min() else 0.0
            val max=if(type==ChartMetric.PROBABILITY)100.0 else valid.max();val range=(max-min).coerceAtLeast(1.0)
            repeat(4){i->val y=size.height*i/3;drawLine(Muted.copy(alpha=.15f),Offset(0f,y),Offset(size.width,y),1f)}
            val path=Path();var started=false
            values.forEachIndexed {i,v->if(v==null)started=false else {val x=if(values.size==1)size.width/2 else size.width*i/(values.size-1);val y=size.height*.9f-((v-min)/range).toFloat()*size.height*.8f;if(started)path.lineTo(x,y)else {path.moveTo(x,y);started=true}}}
            drawPath(path,Brush.horizontalGradient(listOf(Cyan,Purple)),style=androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx(),cap=StrokeCap.Round))
            val x=if(values.size==1)size.width/2 else size.width*index/(values.size-1)
            drawLine(Purple.copy(alpha=.6f),Offset(x,0f),Offset(x,size.height),1.dp.toPx())
            values[index]?.let {v->val y=size.height*.9f-((v-min)/range).toFloat()*size.height*.8f;drawCircle(Cyan,5.dp.toPx(),Offset(x,y))}
        }
        val selector=stringResource(R.string.chart_selector)
        Slider(value=index.toFloat(),onValueChange={index=it.roundToInt().coerceIn(hours.indices)},valueRange=0f..(hours.size-1).coerceAtLeast(1).toFloat(),steps=(hours.size-2).coerceAtLeast(0),enabled=hours.size>1,modifier=Modifier.semantics {contentDescription=selector})
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(clock(hours.first().time,zone),color=Muted,style=MaterialTheme.typography.labelSmall);Text(clock(hours.last().time,zone),color=Muted,style=MaterialTheme.typography.labelSmall)}
        Text(stringResource(R.string.chart_hint),style=MaterialTheme.typography.labelSmall,color=Muted)
    }
}
@Composable internal fun DayDetailScreen(f: Forecast,day: Day,fahrenheit: Boolean,close: ()->Unit) {
    BackHandler(onBack=close)
    var hour by remember {mutableStateOf<Hour?>(null)}
    val hours=remember(f,day.date){f.hoursOn(day.date)}
    Surface(color=MaterialTheme.colorScheme.background,contentColor=Color(0xFFF1F4FF)) {
        LazyColumn(Modifier.fillMaxSize().safeDrawingPadding(),contentPadding=PaddingValues(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
            item {Row(verticalAlignment=Alignment.CenterVertically){TextButton(onClick=close){Text(stringResource(R.string.back_forecast))};Text(DateTimeFormatter.ofPattern("EEEE d MMMM",French).format(day.date),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)}}
            item {WeatherCard {
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)){ConditionIcon(day.code,true,Modifier.size(44.dp));Text(description(day.code),style=MaterialTheme.typography.titleLarge)}
                Text(stringResource(R.string.high_low,displayTemperature(day.max,fahrenheit),displayTemperature(day.min,fahrenheit)),color=Cyan,style=MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.daily_rain,number(day.rain,"%")),color=Muted)
                Text(stringResource(R.string.sunrise)+" "+(day.sunrise?.let {clock(it,f.zone)} ?: "—")+" · "+stringResource(R.string.sunset)+" "+(day.sunset?.let {clock(it,f.zone)} ?: "—"),color=Muted)
            }}
            item {WeatherCard {Text(stringResource(R.string.chart_title),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold);InteractiveForecast(hours,f.zone,fahrenheit)}}
            items(hours,key={it.time}) {h->Surface(onClick={hour=h},color=MaterialTheme.colorScheme.surface,shape=MaterialTheme.shapes.large) {
                Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                    Text(clock(h.time,f.zone),fontWeight=FontWeight.Bold);ConditionIcon(h.code,h.isDay,Modifier.size(28.dp))
                    Column(Modifier.weight(1f)){Text(description(h.code));Text(number(h.wind,"km/h")+" · "+number(h.rain,"%"),color=Muted,style=MaterialTheme.typography.bodySmall)}
                    Text(displayTemperature(h.temperature,fahrenheit),style=MaterialTheme.typography.titleLarge,color=Cyan)
                }
            }}
        }
    }
    hour?.let {HourDialog(it,f.zone,fahrenheit,{hour=null})}
}

package fr.sonfire.weather

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.*
import java.time.format.DateTimeFormatter

@Composable internal fun CitySwitcher(s: WeatherState,model: WeatherModel) {
    if(s.cities.size<2)return
    Row(Modifier.fillMaxWidth().padding(bottom=18.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center) {
        IconButton(onClick={model.adjacent(-1)}){Text("‹",style=MaterialTheme.typography.headlineMedium,modifier=Modifier.semanticsLabel(stringResource(R.string.previous_city)))}
        Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){s.cities.forEach {city->Box(Modifier.size(if(city.key==s.city?.key)8.dp else 6.dp).clip(RoundedCornerShape(8.dp)).background(if(city.key==s.city?.key)Cyan else Muted.copy(alpha=.4f)))}}
            Text(stringResource(R.string.swipe_cities),color=Muted,style=MaterialTheme.typography.labelSmall)
        }
        IconButton(onClick={model.adjacent(1)}){Text("›",style=MaterialTheme.typography.headlineMedium,modifier=Modifier.semanticsLabel(stringResource(R.string.next_city)))}
    }
}
private fun Modifier.semanticsLabel(label: String)=then(Modifier.semantics {contentDescription=label})

@Composable internal fun SummaryCard(f: Forecast,now: Long) {
    val summary=f.summary(now)
    val text=stringResource(when(summary.event){SummaryEvent.STORM->R.string.summary_storm;SummaryEvent.SNOW->R.string.summary_snow;SummaryEvent.PRECIPITATION->R.string.summary_rain;SummaryEvent.CLEARING->R.string.summary_clearing;SummaryEvent.LOW_RISK->R.string.summary_low_risk;SummaryEvent.EXPIRED->R.string.summary_expired;else->R.string.summary_incomplete},summary.time?.let {clock(it,f.zone)} ?: "—")
    Surface(shape=RoundedCornerShape(28.dp),color=MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,Cyan.copy(alpha=.22f))) {
        Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Cyan.copy(alpha=.07f),Purple.copy(alpha=.08f)))).padding(20.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.summary_label),color=Cyan,style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.Bold)
            Text(text,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
            if(summary.gust!=null && summary.gust>=40)Text(stringResource(R.string.summary_gust,number(summary.gust,"km/h")),color=Muted,style=MaterialTheme.typography.bodySmall)
            if(f.stale(now))Text(stringResource(R.string.summary_cached),color=Color(0xFFFFD694),style=MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable internal fun HourDialog(h: Hour,zone: ZoneId,fahrenheit: Boolean,dismiss: ()->Unit) {
    AlertDialog(onDismissRequest=dismiss,title={Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text(DateTimeFormatter.ofPattern("EEE d MMM · HH:mm",French).format(Instant.ofEpochSecond(h.time).atZone(zone)))
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){ConditionIcon(h.code,h.isDay,Modifier.size(34.dp));Text(description(h.code),style=MaterialTheme.typography.titleMedium)}
    }},text={Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Text(displayTemperature(h.temperature,fahrenheit),style=MaterialTheme.typography.displaySmall,color=Cyan)
        val metrics=listOf(R.string.hour_feels to displayTemperature(h.apparent,fahrenheit),R.string.hour_probability to number(h.rain,"%"),R.string.hour_amount to h.precipitation?.let {String.format(French,"%.1f mm",it)},R.string.wind to number(h.wind,"km/h"),R.string.gusts to number(h.gust,"km/h"),R.string.humidity to number(h.humidity,"%"))
        metrics.forEach {(label,value)->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(16.dp)){Text(stringResource(label),Modifier.weight(1f),color=Muted);Text(value ?: "—",fontWeight=FontWeight.SemiBold)}}
        Text(stringResource(R.string.hour_model_note),color=Muted,style=MaterialTheme.typography.labelSmall)
    }},confirmButton={TextButton(onClick=dismiss){Text(stringResource(R.string.close))}})
}

@Composable internal fun CityWeatherCard(city: City,f: Forecast?,selected: Boolean,fahrenheit: Boolean,failed: Boolean,now: Long,select: ()->Unit,remove: ()->Unit) {
    var confirm by remember {mutableStateOf(false)}
    Surface(onClick=select,shape=RoundedCornerShape(28.dp),color=MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,if(selected)Cyan.copy(alpha=.5f)else Color.White.copy(alpha=.12f))) {
        Box {
            if(LocalWeatherTheme.current==WeatherTheme.IMMERSIVE)AnimatedSky(f?.let {sky(it.current.code)} ?: Sky.UNKNOWN,f?.daylight(now) ?: false,false,Modifier.matchParentSize(),f?.solarPhase(now) ?: SolarPhase.NIGHT)
            Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)){Text(city.name,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.headlineSmall,maxLines=1,overflow=TextOverflow.Ellipsis);Text(city.subtitle,color=Muted,style=MaterialTheme.typography.bodySmall,maxLines=1,overflow=TextOverflow.Ellipsis)}
                    IconButton(onClick={confirm=true}){CanvasIcon("remove",stringResource(R.string.remove_city))}
                }
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    if(f!=null)ConditionIcon(f.current.code,f.daylight(now),Modifier.size(34.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if(f!=null)description(f.current.code)else stringResource(if(failed)R.string.preview_failed else R.string.preview_missing),style=MaterialTheme.typography.bodyMedium)
                        Text(if(f!=null)stringResource(R.string.preview_updated,clock(f.fetched,f.zone))else stringResource(R.string.preview_open),color=Muted,style=MaterialTheme.typography.labelSmall)
                    }
                    Text(displayTemperature(f?.current?.temperature,fahrenheit),style=MaterialTheme.typography.displaySmall,fontWeight=FontWeight.Light)
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    Text(if(selected)stringResource(R.string.selected_city)else stringResource(R.string.preview_view),color=Cyan,style=MaterialTheme.typography.labelSmall)
                    if(f!=null && (f.stale(now) || failed))Text(stringResource(R.string.preview_old),color=Color(0xFFFFD694),style=MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text(stringResource(R.string.remove_city))},text={Text(stringResource(R.string.remove_city_note,city.name))},confirmButton={TextButton(onClick={remove();confirm=false}){Text(stringResource(R.string.remove))}},dismissButton={TextButton(onClick={confirm=false}){Text(stringResource(R.string.cancel))}})
}

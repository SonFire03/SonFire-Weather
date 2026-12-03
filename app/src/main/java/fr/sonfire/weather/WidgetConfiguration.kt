package fr.sonfire.weather

import android.appwidget.AppWidgetManager
import android.content.*
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

internal class WidgetSettings(private val context: Context) {
    private val prefs=context.getSharedPreferences("weather",Context.MODE_PRIVATE)
    fun read(id: Int)=runCatching {WidgetOptions(prefs.getString("widget:$id:city",null),prefs.getInt("widget:$id:opacity",90).coerceIn(20,100),prefs.getBoolean("widget:$id:compact",false))}.getOrDefault(WidgetOptions())
    fun write(id: Int,value: WidgetOptions){check(id>0);check(prefs.edit().putString("widget:$id:city",value.cityKey).putInt("widget:$id:opacity",value.opacity).putBoolean("widget:$id:compact",value.compact).commit())}
    fun delete(id: Int){prefs.edit().remove("widget:$id:city").remove("widget:$id:opacity").remove("widget:$id:compact").apply()}
}
internal fun widgetCity(options: WidgetOptions,cities: List<City>,selected: String?): City? =
    if(options.cityKey!=null)cities.firstOrNull {it.key==options.cityKey}
    else cities.firstOrNull {it.key==selected} ?: cities.firstOrNull()

class WidgetConfiguration: ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        val id=intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,AppWidgetManager.INVALID_APPWIDGET_ID)
        val info=AppWidgetManager.getInstance(this).getAppWidgetInfo(id)
        if(id<=0 || info?.provider!=ComponentName(this,WeatherWidget::class.java)){finish();return}
        val settings=WidgetSettings(this);val original=settings.read(id);val cities=WeatherRepository(this).cities()
        setContent {
            MaterialTheme(colorScheme=darkColorScheme(primary=Purple,secondary=Cyan,background=Ink,surface=Card)) {
                var city by rememberSaveable {mutableStateOf(original.cityKey)}
                var opacity by rememberSaveable {mutableFloatStateOf(original.opacity.toFloat())}
                var compact by rememberSaveable {mutableStateOf(original.compact)}
                var saving by remember {mutableStateOf(false)}
                var error by remember {mutableStateOf(false)}
                val scope=rememberCoroutineScope()
                Surface(color=Ink,contentColor=androidx.compose.ui.graphics.Color.White) {
                    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                        Text(stringResource(R.string.widget_config_title),style=MaterialTheme.typography.headlineMedium)
                        Text(stringResource(R.string.widget_config_city),color=Cyan)
                        FilterChip(selected=city==null,onClick={city=null},label={Text(stringResource(R.string.widget_follow))})
                        cities.forEach {place->FilterChip(selected=city==place.key,onClick={city=place.key},label={Text(place.name+" · "+place.country)})}
                        if(cities.isEmpty())Text(stringResource(R.string.widget_choose),color=Muted)
                        Text(stringResource(R.string.widget_opacity,opacity.toInt()))
                        Slider(value=opacity,onValueChange={opacity=it},valueRange=20f..100f)
                        Row(verticalAlignment=Alignment.CenterVertically){Text(stringResource(R.string.widget_compact),Modifier.weight(1f));Switch(compact,{compact=it})}
                        Text(stringResource(R.string.widget_resize),color=Muted,style=MaterialTheme.typography.bodySmall)
                        if(error)Text(stringResource(R.string.data_error),color=androidx.compose.ui.graphics.Color(0xFFFFC4B0))
                        Button(onClick={saving=true;scope.launch {try {
                            withContext(Dispatchers.IO){settings.write(id,WidgetOptions(city,opacity.toInt(),compact))}
                            WeatherWidgets.render(this@WidgetConfiguration);WeatherWidgets.schedule(this@WidgetConfiguration,true)
                            setResult(RESULT_OK,Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id));finish()
                        }catch(c: CancellationException){throw c}catch(_: Exception){error=true;saving=false}}},enabled=!saving,modifier=Modifier.fillMaxWidth()){Text(stringResource(R.string.widget_save))}
                        OutlinedButton(onClick={finish()},modifier=Modifier.fillMaxWidth()){Text(stringResource(R.string.cancel))}
                    }
                }
            }
        }
    }
}

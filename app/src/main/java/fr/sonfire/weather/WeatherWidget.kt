package fr.sonfire.weather

import android.app.PendingIntent
import android.app.job.*
import android.appwidget.*
import android.content.*
import android.os.Bundle
import android.widget.RemoteViews
import kotlinx.coroutines.*
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

internal object WeatherWidgets {
    private const val PERIODIC=7301
    private const val REFRESH=7302
    const val ACTION_REFRESH="fr.sonfire.weather.REFRESH_WIDGET"
    fun ids(context: Context)=AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context,WeatherWidget::class.java))
    fun pin(context: Context): Boolean {
        val manager=AppWidgetManager.getInstance(context)
        return manager.isRequestPinAppWidgetSupported && manager.requestPinAppWidget(ComponentName(context,WeatherWidget::class.java),null,null)
    }
    fun schedule(context: Context,refresh: Boolean) {
        val scheduler=context.getSystemService(JobScheduler::class.java)
        if(ids(context).isEmpty()){scheduler.cancel(PERIODIC);scheduler.cancel(REFRESH);return}
        if(scheduler.getPendingJob(PERIODIC)==null)scheduler.schedule(JobInfo.Builder(PERIODIC,ComponentName(context,WeatherWidgetJob::class.java)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(30*60_000L).setPersisted(true).build())
        if(refresh && scheduler.getPendingJob(REFRESH)==null)scheduler.schedule(JobInfo.Builder(REFRESH,ComponentName(context,WeatherWidgetJob::class.java)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build())
    }
    fun changed(context: Context) {
        if(ids(context).isEmpty())return
        CoroutineScope(SupervisorJob()+Dispatchers.IO).launch {try {render(context);schedule(context,false)}catch(_: Exception){/* Widget keeps its last usable rendering. */}}
    }
    suspend fun render(context: Context,repo: WeatherRepository=WeatherRepository(context)) {
        val cities=repo.cities();val settings=WidgetSettings(context)
        ids(context).forEach {id->
            val stored=settings.read(id)
            val height=AppWidgetManager.getInstance(context).getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,180)
            val options=if(height<180)stored.copy(compact=true)else stored
            val city=widgetCity(options,cities,repo.prefs.getString("selected",null))
            val forecast=city?.let {repo.cached(it)}
            val view=views(context,forecast,repo.prefs.getBoolean("fahrenheit",false),repo.prefs.getBoolean("widget_failed:${city?.key}",false),city,id,options)
            if(options.cityKey!=null && city==null)view.setTextViewText(R.id.widget_condition,context.getString(R.string.widget_city_removed))
            AppWidgetManager.getInstance(context).updateAppWidget(id,view)
        }
    }
    fun views(context: Context,forecast: Forecast?,fahrenheit: Boolean,failed: Boolean,city: City?=forecast?.city,id: Int=0,options: WidgetOptions=WidgetOptions()): RemoteViews {
        val now=Instant.now().epochSecond
        return RemoteViews(context.packageName,R.layout.weather_widget).apply {
            setTextViewText(R.id.widget_city,city?.name ?: context.getString(R.string.app_name))
            setTextViewText(R.id.widget_temperature,displayTemperature(forecast?.current?.temperature,fahrenheit))
            setTextViewText(R.id.widget_condition,forecast?.let {conditionText(context,it.current.code)} ?: context.getString(if(city==null)R.string.widget_choose else R.string.no_data))
            val status=when {
                forecast==null->context.getString(R.string.widget_open)
                failed->context.getString(R.string.widget_failed)
                forecast.stale(now)->context.getString(R.string.widget_stale)
                else->context.getString(R.string.widget_frequency)
            }
            setTextViewText(R.id.widget_schedule,status)
            setTextViewText(R.id.widget_updated,forecast?.let {context.getString(R.string.widget_updated,DateTimeFormatter.ofPattern("dd/MM HH:mm",Locale.FRANCE).format(Instant.ofEpochSecond(it.fetched).atZone(it.zone)))} ?: "")
            val bitmap=android.graphics.Bitmap.createBitmap(256,180,android.graphics.Bitmap.Config.ARGB_8888)
            val canvas=android.graphics.Canvas(bitmap);val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            paint.color=android.graphics.Color.argb(options.opacity*255/100,23,30,50)
            canvas.drawRoundRect(0f,0f,256f,180f,20f,20f,paint)
            setImageViewBitmap(R.id.widget_background,bitmap)
            setTextViewTextSize(R.id.widget_temperature,android.util.TypedValue.COMPLEX_UNIT_SP,if(options.compact)28f else 34f)
            setViewVisibility(R.id.widget_schedule,if(options.compact)android.view.View.GONE else android.view.View.VISIBLE)
            val open=PendingIntent.getActivity(context,1000+id,Intent(context,MainActivity::class.java).putExtra("city_key",city?.key).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            setOnClickPendingIntent(R.id.widget_root,open)
            val refresh=PendingIntent.getBroadcast(context,2000+id,Intent(context,WeatherWidget::class.java).setAction(ACTION_REFRESH),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            setOnClickPendingIntent(R.id.widget_refresh,refresh)
            if(id>0){val configure=PendingIntent.getActivity(context,3000+id,Intent(context,WidgetConfiguration::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE);setOnClickPendingIntent(R.id.widget_settings,configure)}
        }
    }
}
internal fun conditionResource(code: Int)=when(code){0->R.string.clear;1,2->R.string.part_cloud;3->R.string.overcast;45,48->R.string.fog;51,53,55,56,57->R.string.drizzle;61,63,65,66,67,80,81,82->R.string.rain;71,73,75,77,85,86->R.string.snow;95,96,99->R.string.storm;else->R.string.unknown}
internal fun conditionText(context: Context,code: Int)=context.getString(conditionResource(code))

class WeatherWidget: AppWidgetProvider() {
    override fun onUpdate(context: Context,manager: AppWidgetManager,ids: IntArray) {
        val pending=goAsync()
        CoroutineScope(SupervisorJob()+Dispatchers.IO).launch {try {WeatherWidgets.render(context);WeatherWidgets.schedule(context,true)}catch(_: Exception){}finally {pending.finish()}}
    }
    override fun onReceive(context: Context,intent: Intent) {
        if(intent.action==WeatherWidgets.ACTION_REFRESH){WeatherWidgets.schedule(context,true);return}
        super.onReceive(context,intent)
    }
    override fun onAppWidgetOptionsChanged(context: Context,manager: AppWidgetManager,id: Int,options: Bundle){WeatherWidgets.changed(context)}
    override fun onDeleted(context: Context,ids: IntArray){ids.forEach {WidgetSettings(context).delete(it)}}
    override fun onDisabled(context: Context){WeatherWidgets.schedule(context,false)}
}
class WeatherWidgetJob: JobService() {
    private val tasks=mutableMapOf<Int,Job>()
    override fun onStartJob(params: JobParameters): Boolean {
        tasks[params.jobId]=CoroutineScope(SupervisorJob()+Dispatchers.Main).launch {
            val repo=WeatherRepository(this@WeatherWidgetJob)
            try {
                if(WeatherWidgets.ids(this@WeatherWidgetJob).isNotEmpty()) {
                    val cities=repo.cities();val settings=WidgetSettings(this@WeatherWidgetJob)
                    val targets=WeatherWidgets.ids(this@WeatherWidgetJob).toList().mapNotNull {id->widgetCity(settings.read(id),cities,repo.prefs.getString("selected",null))}.distinctBy {it.key}
                    for(city in targets){
                        try {
                            val cached=repo.cached(city)
                            if((cached==null || Instant.now().epochSecond-cached.fetched !in 0..899) && repo.cities().any {it.key==city.key})repo.forecast(city)
                            repo.prefs.edit().putBoolean("widget_failed:${city.key}",false).apply()
                        }catch(c: CancellationException){throw c}catch(_: Exception){repo.prefs.edit().putBoolean("widget_failed:${city.key}",true).apply()}
                    }
                    WeatherWidgets.render(this@WeatherWidgetJob,repo)
                }
            }catch(c: CancellationException){throw c}
            catch(_: Exception){repo.prefs.edit().putBoolean("widget_failed",true).apply();runCatching {WeatherWidgets.render(this@WeatherWidgetJob,repo)}}
            finally {if(tasks[params.jobId]===coroutineContext[Job])tasks.remove(params.jobId);if(isActive)jobFinished(params,false)}
        }
        return true
    }
    override fun onStopJob(params: JobParameters): Boolean {tasks.remove(params.jobId)?.cancel();return true}
    override fun onDestroy(){tasks.values.toList().forEach {it.cancel()};tasks.clear();super.onDestroy()}
}

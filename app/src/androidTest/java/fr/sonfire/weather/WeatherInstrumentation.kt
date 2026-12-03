package fr.sonfire.weather

import android.app.*
import android.content.*
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.lifecycle.*
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Only isolated preferences and controlled fixtures. Live requests are explicitly opt-in. */
class WeatherInstrumentation: Instrumentation() {
    private var live=false
    override fun onCreate(arguments: Bundle?){super.onCreate(arguments);live=arguments?.getString("live")=="true";start()}
    override fun onStart() {
        val checks=mutableListOf<String>();var code=0
        val name="weather-fixture-${UUID.randomUUID()}"
        val isolated=object: ContextWrapper(targetContext){override fun getSharedPreferences(ignored: String,mode: Int)=targetContext.getSharedPreferences(name,mode)}
        val store=ViewModelStore();var activity: MainActivity?=null
        try {
            val text=context.assets.open("forecast.json").bufferedReader().use {it.readText()}
            val city=City("Paris","Île-de-France","France",48.8566,2.3522)
            val fixture=WeatherJson.parse(text,city,1_000)
            check(fixture.hours.size==168 && fixture.days.size==7);checks+="controlled_forecast_parses"
            check(fixture.hours.first().wind==18.0 && fixture.hours.first().apparent==9.5 && fixture.hours.first().precipitation==.6);checks+="hourly_details_parse_real_fields"
            check(fixture.days.first().date.toString()=="2026-11-08");checks+="unix_dates_use_city_timezone"
            val nulls=JSONObject(text).apply {getJSONObject("current").put("temperature_2m",JSONObject.NULL);getJSONObject("hourly").getJSONArray("precipitation_probability").put(0,JSONObject.NULL)}
            val missing=WeatherJson.parse(nulls.toString(),city,1_000)
            check(missing.current.temperature==null && missing.hours.first().rain==null);checks+="missing_measurements_are_not_zero"
            check(runCatching {WeatherJson.parse("{}",city,0)}.isFailure);checks+="invalid_response_rejected"
            val radarText="{\"host\":\"https://tilecache.rainviewer.com\",\"radar\":{\"past\":[{\"time\":100,\"path\":\"/v2/radar/3afbb7dc5651\"}]}}"
            check(RadarJson.frames(radarText).single().path.endsWith("3afbb7dc5651"));checks+="radar_metadata_accepts_real_hex_paths"
            check(runCatching {RadarJson.frames(radarText.replace("tilecache.rainviewer.com","evil.invalid"))}.isFailure);checks+="radar_metadata_rejects_untrusted_host"
            var fail=false;var condition=61
            val repo=WeatherRepository(isolated) {url->
                if(fail)throw NetworkFailure(429)
                val uri=android.net.Uri.parse(url)
                if(uri.host=="geocoding-api.open-meteo.com") {
                    check(uri.getQueryParameter("name")=="Saint-Étienne")
                    "{\"results\":["+WeatherJson.city(city).toString()+"]}"
                }else {check(uri.scheme=="https" && uri.getQueryParameter("timeformat")=="unixtime");JSONObject(text).apply {getJSONObject("current").put("weather_code",condition)}.toString()}
            }
            runBlocking {
                check(repo.search("Saint-Étienne").single()==city);checks+="unicode_city_search_uses_structured_parameters"
                val fresh=repo.forecast(city);check(fresh.current.temperature==12.5)
                check(repo.cached(city)?.current==fresh.current);checks+="forecast_cached_and_reloaded"
                fail=true;check(runCatching {repo.forecast(city)}.exceptionOrNull() is NetworkFailure)
                check(repo.cached(city)!=null);checks+="network_failure_preserves_cache"
                fail=false
            }
            val second=City("Lyon","Auvergne-Rhône-Alpes","France",45.75,4.85)
            runBlocking {
                val started=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
                val blocked=WeatherRepository(isolated){started.complete(Unit);release.await();text}
                val request=async {blocked.forecast(second)}
                started.await();blocked.removeCache(second);release.complete(Unit);request.await()
                check(blocked.cached(second)==null);checks+="removed_city_cache_not_recreated_by_inflight_request"
            }
            repo.saveCities(listOf(city,second));check(WeatherRepository(isolated).cities()==listOf(city,second));checks+="saved_city_reloaded"
            activity=startActivitySync(Intent(targetContext,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
            lateinit var model: WeatherModel
            runOnMainSync {
                val owner=object: ViewModelStoreOwner {override val viewModelStore=store}
                model=ViewModelProvider(owner,object: ViewModelProvider.Factory {override fun <T: ViewModel> create(type: Class<T>): T { @Suppress("UNCHECKED_CAST") return WeatherModel(targetContext.applicationContext as Application,repo) as T }})[WeatherModel::class.java]
                activity!!.setContent {WeatherApp(model)}
            }
            fun await(test: ()->Boolean){val end=System.currentTimeMillis()+7000;while(!test() && System.currentTimeMillis()<end)Thread.sleep(100);check(test())}
            await {!model.state.value.loading && model.state.value.forecast!=null};waitForIdleSync();Thread.sleep(600)
            checks+="activity_displays_controlled_forecast"
            fun find(label: String): android.view.accessibility.AccessibilityNodeInfo? {
                fun visit(n: android.view.accessibility.AccessibilityNodeInfo): android.view.accessibility.AccessibilityNodeInfo? {
                    if(n.text?.toString()==label || n.contentDescription?.toString()==label)return n
                    for(i in 0 until n.childCount){visit(n.getChild(i) ?: continue)?.let {return it}};return null
                };return uiAutomation.rootInActiveWindow?.let {visit(it)}
            }
            fun tap(label: String){if(android.os.Build.VERSION.SDK_INT>=33)uiAutomation.clearCache();var n=requireNotNull(find(label)){"missing:$label"};while(!n.isClickable)n=requireNotNull(n.parent);check(n.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK));waitForIdleSync();Thread.sleep(350)}
            check(find("Paris")!=null);checks+="selected_city_is_visible"
            uiAutomation.takeScreenshot()?.let {b->File(targetContext.cacheDir,"weather-fixture.png").outputStream().use {b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};b.recycle()}
            fun findHour(n: android.view.accessibility.AccessibilityNodeInfo): android.view.accessibility.AccessibilityNodeInfo? {
                if(n.contentDescription?.toString()?.startsWith("Détails de ")==true)return n
                for(i in 0 until n.childCount){findHour(n.getChild(i) ?: continue)?.let {return it}};return null
            }
            fun scroll(n: android.view.accessibility.AccessibilityNodeInfo): Boolean {
                if(n.isScrollable && n.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD))return true
                for(i in 0 until n.childCount){if(scroll(n.getChild(i) ?: continue))return true};return false
            }
            var hour=uiAutomation.rootInActiveWindow?.let {findHour(it)}
            repeat(3){if(hour==null){uiAutomation.rootInActiveWindow?.let {scroll(it)};waitForIdleSync();Thread.sleep(300);hour=uiAutomation.rootInActiveWindow?.let {findHour(it)}}}
            var target=requireNotNull(hour);while(!target.isClickable)target=requireNotNull(target.parent)
            check(target.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK));waitForIdleSync();Thread.sleep(300)
            check(find(targetContext.getString(R.string.hour_probability))!=null);checks+="hour_details_dialog_opens"
            uiAutomation.takeScreenshot()?.let {b->File(targetContext.cacheDir,"weather-hour.png").outputStream().use {b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};b.recycle()}
            tap(targetContext.getString(R.string.close))
            tap(targetContext.getString(R.string.week));check(find(targetContext.getString(R.string.week_title))!=null);checks+="seven_day_navigation"
            tap(targetContext.getString(R.string.day_open))
            check(find(targetContext.getString(R.string.back_forecast))!=null && find(targetContext.getString(R.string.chart_title))!=null);checks+="daily_detail_opens_from_day_card"
            tap(targetContext.getString(R.string.chart_rain));checks+="daily_chart_metric_changes"
            val slider=requireNotNull(find(targetContext.getString(R.string.chart_selector)))
            val progress=Bundle().apply {putFloat(android.view.accessibility.AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE,3f)}
            check(slider.performAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.id,progress));waitForIdleSync();Thread.sleep(300)
            uiAutomation.takeScreenshot()?.let {b->File(targetContext.cacheDir,"weather-day.png").outputStream().use {b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};b.recycle()}
            fun chartText(node: android.view.accessibility.AccessibilityNodeInfo): String {
                val own=node.text?.toString().orEmpty()
                return own+"\n"+(0 until node.childCount).joinToString("\n") {i->node.getChild(i)?.let {chartText(it)}.orEmpty()}
            }
            uiAutomation.waitForIdle(500,5000)
            if(android.os.Build.VERSION.SDK_INT>=33)uiAutomation.clearCache()
            val chartTexts=uiAutomation.rootInActiveWindow?.let {chartText(it)}.orEmpty()
            File(targetContext.cacheDir,"weather-chart-text.txt").writeText(chartTexts)
            check(chartTexts.contains("03:00") && chartTexts.contains("0,6 mm"));checks+="interactive_chart_accessible_selection"
            tap(targetContext.getString(R.string.back_forecast))
            tap(targetContext.getString(R.string.cities));check(find("Paris")!=null);checks+="saved_cities_navigation"
            await {!model.state.value.previewsLoading && model.state.value.previews.size==2};checks+="city_cards_load_two_forecasts"
            tap(targetContext.getString(R.string.remove_city));tap(targetContext.getString(R.string.cancel))
            check(repo.cities()==listOf(city,second));checks+="cancel_city_removal_preserves_saved_cities"
            tap(targetContext.getString(R.string.today))
            val bounds=android.graphics.Rect();requireNotNull(uiAutomation.rootInActiveWindow).getBoundsInScreen(bounds)
            val start=android.os.SystemClock.uptimeMillis();val y=bounds.top+bounds.height()*.38f
            fun gesture(action: Int,x: Float,time: Long) {val event=android.view.MotionEvent.obtain(start,time,action,x,y,0);event.source=android.view.InputDevice.SOURCE_TOUCHSCREEN;check(uiAutomation.injectInputEvent(event,true));event.recycle()}
            gesture(android.view.MotionEvent.ACTION_DOWN,bounds.width()*.82f,start)
            for(i in 1..12){Thread.sleep(20);gesture(android.view.MotionEvent.ACTION_MOVE,bounds.width()*(.82f-.64f*i/12),android.os.SystemClock.uptimeMillis())}
            gesture(android.view.MotionEvent.ACTION_UP,bounds.width()*.18f,android.os.SystemClock.uptimeMillis())
            await {!model.state.value.loading && model.state.value.city?.key==second.key};checks+="horizontal_swipe_selects_next_saved_city"
            runOnMainSync {model.adjacent(-1)};await {!model.state.value.loading && model.state.value.city?.key==city.key}
            val originalWidgets=WeatherWidgets.ids(targetContext).toList()
            val widget=WeatherWidgets.views(targetContext,fixture,false,false)
            runOnMainSync {
                val rendered=widget.apply(targetContext,android.widget.FrameLayout(targetContext))
                check(rendered.findViewById<android.widget.TextView>(R.id.widget_city).text.toString()=="Paris")
                check(rendered.findViewById<android.widget.TextView>(R.id.widget_temperature).text.toString()==displayTemperature(12.5,false))
                val width=(280*targetContext.resources.displayMetrics.density).toInt();val height=(180*targetContext.resources.displayMetrics.density).toInt()
                rendered.measure(android.view.View.MeasureSpec.makeMeasureSpec(width,android.view.View.MeasureSpec.EXACTLY),android.view.View.MeasureSpec.makeMeasureSpec(height,android.view.View.MeasureSpec.EXACTLY));rendered.layout(0,0,width,height)
                val root=rendered.findViewById<android.view.ViewGroup>(R.id.widget_content)
                check(root.getChildAt(root.childCount-1).bottom<=height)
                val failedView=WeatherWidgets.views(targetContext,fixture,true,true).apply(targetContext,android.widget.FrameLayout(targetContext))
                check(failedView.findViewById<android.widget.TextView>(R.id.widget_schedule).text.toString()==targetContext.getString(R.string.widget_failed))
                val missingView=WeatherWidgets.views(targetContext,null,false,false).apply(targetContext,android.widget.FrameLayout(targetContext))
                check(missingView.findViewById<android.widget.TextView>(R.id.widget_condition).text.toString()==targetContext.getString(R.string.widget_choose))
            }
            val widgetSettings=WidgetSettings(isolated)
            val one=WidgetOptions(city.key,35,true);val two=WidgetOptions(second.key,100,false)
            widgetSettings.write(123456,one);widgetSettings.write(123457,two)
            check(widgetSettings.read(123456)==one && widgetSettings.read(123457)==two);checks+="widget_preferences_are_independent"
            widgetSettings.delete(123456);check(widgetSettings.read(123457)==two);checks+="removing_one_widget_preserves_other_configuration"
            check(WeatherWidgets.ids(targetContext).toList()==originalWidgets);checks+="widget_remoteviews_render_without_touching_personal_widgets"
            val provider=android.appwidget.AppWidgetManager.getInstance(targetContext).installedProviders.firstOrNull {it.provider.className==WeatherWidget::class.java.name}
            check(provider!=null);checks+="widget_provider_registered"
            runOnMainSync {model.animations(false);model.units(true)}
            check(!repo.prefs.getBoolean("animated",true) && repo.prefs.getBoolean("fahrenheit",false));checks+="animation_and_units_settings_persisted"
            runOnMainSync {model.theme(WeatherTheme.AMOLED)};check(repo.prefs.getString("theme",null)=="AMOLED");checks+="amoled_theme_persisted"
            runOnMainSync {model.theme(WeatherTheme.MINIMAL)};check(model.state.value.theme==WeatherTheme.MINIMAL);checks+="minimal_theme_selected"
            runOnMainSync {model.theme(WeatherTheme.IMMERSIVE)}
            condition=95;runOnMainSync {model.select(city)};await {!model.state.value.loading && model.state.value.forecast?.current?.code==95};checks+="weather_switch_changes_scene_data"
            fail=true;runOnMainSync {model.select(city)};await {!model.state.value.loading}
            check(model.state.value.error==R.string.rate_limit && model.state.value.forecast!=null);checks+="rate_limit_is_visible_with_cached_forecast"
            if(live)runBlocking {
                val network=WeatherRepository(isolated)
                val results=network.search("Lyon");check(results.isNotEmpty());checks+="LIVE_geocoding_over_https"
                val radar=RadarRepository(isolated)
                val radarFrames=radar.frames();check(radarFrames.isNotEmpty());checks+="LIVE_radar_metadata_over_https"
                val tiles=radar.images(city,6,radarFrames.last());check(tiles.isNotEmpty() && tiles.all {it.base!=null && it.rain!=null && it.coverage!=null});checks+="LIVE_map_rain_and_coverage_pngs"
                val f=network.forecast(city);check(f.hours.size>=24 && f.days.size==7 && f.current.temperature!=null && f.hours.first().wind!=null && f.hours.first().apparent!=null);checks+="LIVE_forecast_over_https"
            }
            if(live) {
                tap(targetContext.getString(R.string.radar))
                fun stamp(): String? {
                    if(android.os.Build.VERSION.SDK_INT>=33)uiAutomation.clearCache()
                    fun visit(node: android.view.accessibility.AccessibilityNodeInfo): String? {
                        node.text?.toString()?.takeIf {it.startsWith("Image du ")}?.let {return it}
                        for(i in 0 until node.childCount){visit(node.getChild(i) ?: continue)?.let {return it}};return null
                    };return uiAutomation.rootInActiveWindow?.let {visit(it)}
                }
                val end=System.currentTimeMillis()+30_000
                while((stamp()==null || find(targetContext.getString(R.string.radar_play))==null) && System.currentTimeMillis()<end)Thread.sleep(150)
                val previous=stamp();check(previous!=null)
                uiAutomation.takeScreenshot()?.let {b->File(targetContext.cacheDir,"weather-radar.png").outputStream().use {b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};b.recycle()}
                tap(targetContext.getString(R.string.radar_play))
                val deadline=System.currentTimeMillis()+30_000
                while(stamp()==previous && System.currentTimeMillis()<deadline)Thread.sleep(150)
                check(stamp()!=null && stamp()!=previous);checks+="LIVE_radar_screen_animates_displayed_frame"
                tap(targetContext.getString(R.string.radar_pause))
            }
            radarUiChecks(requireNotNull(activity),checks)
        }catch(t: Throwable){code=1;checks+="FAIL ${t.javaClass.simpleName} "+t.stackTrace.firstOrNull {it.className.startsWith("fr.sonfire.weather")}+" "+t.message.orEmpty().takeIf {it.startsWith("missing:")}.orEmpty()}
        finally {runOnMainSync {activity?.finish();store.clear()};targetContext.deleteSharedPreferences(name)}
        finish(code,Bundle().apply {putString("stream",(if(code==0)"PASS"else"FAIL")+" weather checks: "+checks.size+"\n"+checks.joinToString("\n")+"\n")})
    }
}

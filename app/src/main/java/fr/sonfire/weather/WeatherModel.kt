package fr.sonfire.weather

import android.app.Application
import androidx.lifecycle.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.Instant

internal data class WeatherState(val city: City?=null,val forecast: Forecast?=null,val cities: List<City> = emptyList(),val previews: Map<String,Forecast> = emptyMap(),val previewErrors: Set<String> = emptySet(),val previewsLoading: Boolean=false,val results: List<City> = emptyList(),val loading: Boolean=false,val searching: Boolean=false,val searched: Boolean=false,val error: Int?=null,val searchError: Int?=null,val theme: WeatherTheme=WeatherTheme.IMMERSIVE,val animated: Boolean=true,val fahrenheit: Boolean=false)
internal class WeatherModel(app: Application,private val repo: WeatherRepository,private val widgetUpdates: Boolean=false): AndroidViewModel(app) {
    constructor(app: Application): this(app,WeatherRepository(app),true)
    private val mutable=MutableStateFlow(WeatherState(cities=repo.cities(),theme=runCatching {WeatherTheme.valueOf(repo.prefs.getString("theme","IMMERSIVE")!!)}.getOrDefault(WeatherTheme.IMMERSIVE),animated=repo.prefs.getBoolean("animated",true),fahrenheit=repo.prefs.getBoolean("fahrenheit",false)))
    val state=mutable.asStateFlow()
    private var weatherJob: Job?=null;private var searchJob: Job?=null
    private var lastAttempt=0L
    private var previewJob: Job?=null
    private fun widgets(){if(widgetUpdates)WeatherWidgets.changed(getApplication())}
    init {val selected=mutable.value.cities.firstOrNull {it.key==repo.prefs.getString("selected",null)} ?: mutable.value.cities.firstOrNull();if(selected!=null)select(selected)}
    fun search(value: String) {
        searchJob?.cancel()
        if(value.trim().length !in 2..100){mutable.value=mutable.value.copy(results=emptyList(),searched=false,searching=false,searchError=R.string.search_short);return}
        mutable.value=mutable.value.copy(searching=true,searchError=null,results=emptyList(),searched=false)
        searchJob=viewModelScope.launch {try {val results=repo.search(value);ensureActive();mutable.value=mutable.value.copy(results=results,searching=false,searched=true)}catch(c: CancellationException){throw c}catch(e: Exception){mutable.value=mutable.value.copy(searching=false,searched=true,searchError=error(e))}}
    }
    fun select(city: City) {
        val cities=mutable.value.cities
        if(cities.none {it.key==city.key} && cities.size>=10){mutable.value=mutable.value.copy(searchError=R.string.city_limit);return}
        val updated=if(cities.any {it.key==city.key})cities else cities+city
        repo.saveCities(updated);repo.prefs.edit().putString("selected",city.key).apply()
        weatherJob?.cancel();lastAttempt=0
        mutable.value=mutable.value.copy(city=city,cities=updated,forecast=null,error=null)
        widgets();load(city,true)
    }
    fun refresh() {val city=mutable.value.city ?: return;if(mutable.value.loading)return
        if(android.os.SystemClock.elapsedRealtime()-lastAttempt<60_000){mutable.value=mutable.value.copy(error=R.string.refresh_wait);return};load(city,false)}
    fun resume() {val s=mutable.value;val city=s.city ?: return
        if(!s.loading && (s.forecast==null || Instant.now().epochSecond-s.forecast.fetched>=900) && android.os.SystemClock.elapsedRealtime()-lastAttempt>=60_000)load(city,s.forecast==null)}
    private fun load(city: City,cache: Boolean) {
        weatherJob?.cancel();lastAttempt=android.os.SystemClock.elapsedRealtime()
        mutable.value=mutable.value.copy(loading=true,error=null)
        weatherJob=viewModelScope.launch {
            try {
                if(cache){val saved=repo.cached(city);ensureActive();mutable.value=mutable.value.copy(forecast=saved);if(saved!=null)preview(saved)}
                val fresh=repo.forecast(city);ensureActive();mutable.value=mutable.value.copy(forecast=fresh,loading=false,error=null);preview(fresh);if(widgetUpdates)repo.prefs.edit().putBoolean("widget_failed:${city.key}",false).apply();widgets()
            }catch(c: CancellationException){throw c}catch(e: Exception){mutable.value=mutable.value.copy(loading=false,error=error(e))}
        }
    }
    fun remove(city: City) {
        val remaining=mutable.value.cities.filterNot {it.key==city.key};repo.saveCities(remaining);repo.removeCache(city)
        mutable.value=mutable.value.copy(cities=remaining,previews=mutable.value.previews-city.key,previewErrors=mutable.value.previewErrors-city.key)
        if(mutable.value.city?.key==city.key){weatherJob?.cancel();mutable.value=mutable.value.copy(city=null,forecast=null,loading=false,error=null);repo.prefs.edit().remove("selected").apply();remaining.firstOrNull()?.let(::select)}
        widgets()
    }
    fun theme(value: WeatherTheme){repo.prefs.edit().putString("theme",value.name).apply();mutable.value=mutable.value.copy(theme=value)}
    fun animations(value: Boolean){repo.prefs.edit().putBoolean("animated",value).apply();mutable.value=mutable.value.copy(animated=value)}
    fun units(value: Boolean){repo.prefs.edit().putBoolean("fahrenheit",value).apply();mutable.value=mutable.value.copy(fahrenheit=value);widgets()}
    private fun preview(forecast: Forecast) {
        if(mutable.value.cities.none {it.key==forecast.city.key})return
        mutable.value=mutable.value.copy(previews=mutable.value.previews+(forecast.city.key to forecast),previewErrors=mutable.value.previewErrors-forecast.city.key)
    }
    fun adjacent(direction: Int){adjacentCity(mutable.value.cities,mutable.value.city?.key,direction)?.let(::select)}
    fun loadPreviews() {
        if(previewJob?.isActive==true)return
        val cities=mutable.value.cities
        previewJob=viewModelScope.launch {
            mutable.value=mutable.value.copy(previewsLoading=true)
            try {
                for(city in cities) {
                    val cached=repo.cached(city);ensureActive();if(cached!=null)preview(cached)
                }
                for(city in cities) {
                    if(mutable.value.cities.none {it.key==city.key})continue
                    val cached=mutable.value.previews[city.key]
                    if(cached!=null && java.time.Instant.now().epochSecond-cached.fetched in 0..899)continue
                    try {val fresh=repo.forecast(city);ensureActive();preview(fresh)}
                    catch(c: CancellationException){throw c}
                    catch(_: Exception){if(mutable.value.cities.any {it.key==city.key})mutable.value=mutable.value.copy(previewErrors=mutable.value.previewErrors+city.key)}
                }
            }finally {mutable.value=mutable.value.copy(previewsLoading=false)}
        }
    }
    private fun error(e: Exception)=when(e){is NetworkFailure->if(e.status==429)R.string.rate_limit else R.string.server_error;is java.io.IOException->R.string.network_error;else->R.string.data_error}
}

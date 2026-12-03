package fr.sonfire.weather

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.*
import org.json.*
import java.net.HttpURLConnection
import java.net.URL
import java.time.*

internal class NetworkFailure(val status: Int): Exception()
internal object WeatherJson {
    fun city(o: JSONObject)=City(o.getString("name"),o.optString("admin1",""),o.optString("country",""),o.getDouble("latitude"),o.getDouble("longitude"))
    fun city(c: City)=JSONObject().put("name",c.name).put("admin1",c.region).put("country",c.country).put("latitude",c.latitude).put("longitude",c.longitude)
    private fun number(o: JSONObject,key: String)=if(o.isNull(key))null else o.optDouble(key,Double.NaN).takeIf {it.isFinite()}
    private fun number(a: JSONArray?,i: Int)=if(a==null || a.isNull(i))null else a.optDouble(i,Double.NaN).takeIf {it.isFinite()}
    private fun code(o: JSONObject,key: String)=number(o,key)?.toInt() ?: -1
    fun parse(text: String,city: City,fetched: Long): Forecast {
        require(text.length<=2_000_000)
        val root=JSONObject(text);require(!root.optBoolean("error"))
        val zone=ZoneId.of(root.getString("timezone"));val c=root.getJSONObject("current")
        val current=Current(c.getLong("time"),number(c,"temperature_2m"),number(c,"apparent_temperature"),number(c,"relative_humidity_2m"),number(c,"wind_speed_10m"),number(c,"wind_gusts_10m"),number(c,"precipitation"),code(c,"weather_code"),c.optInt("is_day",1)==1)
        val h=root.getJSONObject("hourly");val times=h.getJSONArray("time");require(times.length()<=500)
        val hours=(0 until times.length()).map {i->Hour(times.getLong(i),number(h.optJSONArray("temperature_2m"),i),number(h.optJSONArray("precipitation_probability"),i),number(h.optJSONArray("weather_code"),i)?.toInt() ?: -1,number(h.optJSONArray("is_day"),i)?.toInt()==1,number(h.optJSONArray("apparent_temperature"),i),number(h.optJSONArray("wind_speed_10m"),i),number(h.optJSONArray("wind_gusts_10m"),i),number(h.optJSONArray("precipitation"),i),number(h.optJSONArray("relative_humidity_2m"),i))}
        val d=root.getJSONObject("daily");val dates=d.getJSONArray("time");require(dates.length()<=16)
        val days=(0 until dates.length()).map {i->Day(Instant.ofEpochSecond(dates.getLong(i)).atZone(zone).toLocalDate(),number(d.optJSONArray("temperature_2m_min"),i),number(d.optJSONArray("temperature_2m_max"),i),number(d.optJSONArray("weather_code"),i)?.toInt() ?: -1,number(d.optJSONArray("precipitation_probability_max"),i),number(d.optJSONArray("sunrise"),i)?.toLong(),number(d.optJSONArray("sunset"),i)?.toLong(),number(d.optJSONArray("uv_index_max"),i))}
        require(hours.isNotEmpty() && days.isNotEmpty())
        return Forecast(city,zone,current,hours,days,fetched)
    }
}
internal class WeatherRepository(context: Context,private val transport: (suspend (String)->String)?=null) {
    companion object {private val cacheLock=Any();private var cacheEpoch=0L}
    val prefs=context.getSharedPreferences("weather",Context.MODE_PRIVATE)
    private suspend fun request(url: String): String=withContext(Dispatchers.IO) {
        transport?.let {return@withContext it(url)}
        val connection=URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout=10_000;connection.readTimeout=10_000;connection.instanceFollowRedirects=false
        connection.setRequestProperty("Accept","application/json")
        try {
            val status=connection.responseCode;if(status!=200)throw NetworkFailure(status)
            val bytes=connection.inputStream.use {it.readBytesBounded()}
            ensureActive();String(bytes,Charsets.UTF_8)
        }finally{connection.disconnect()}
    }
    private fun java.io.InputStream.readBytesBounded(): ByteArray {
        val out=java.io.ByteArrayOutputStream();val buf=ByteArray(8192)
        while(true){val n=read(buf);if(n<0)break;require(out.size()+n<=2_000_000);out.write(buf,0,n)}
        return out.toByteArray()
    }
    suspend fun search(name: String): List<City> {
        require(name.trim().length in 2..100)
        val url=Uri.parse("https://geocoding-api.open-meteo.com/v1/search").buildUpon().appendQueryParameter("name",name.trim()).appendQueryParameter("language","fr").appendQueryParameter("count","8").appendQueryParameter("format","json").build().toString()
        val a=JSONObject(request(url)).optJSONArray("results") ?: return emptyList()
        return (0 until a.length()).map {WeatherJson.city(a.getJSONObject(it))}.distinctBy {it.key}
    }
    suspend fun forecast(city: City): Forecast {
        val epoch=synchronized(cacheLock){cacheEpoch}
        val url=Uri.parse("https://api.open-meteo.com/v1/forecast").buildUpon()
            .appendQueryParameter("latitude",city.latitude.toString()).appendQueryParameter("longitude",city.longitude.toString())
            .appendQueryParameter("current","temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,weather_code,cloud_cover,wind_speed_10m,wind_gusts_10m")
            .appendQueryParameter("hourly","temperature_2m,precipitation_probability,weather_code,is_day,apparent_temperature,wind_speed_10m,wind_gusts_10m,precipitation,relative_humidity_2m")
            .appendQueryParameter("daily","weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,precipitation_probability_max,uv_index_max")
            .appendQueryParameter("timezone","auto").appendQueryParameter("timeformat","unixtime").appendQueryParameter("forecast_days","7").build().toString()
        val text=request(url);val fetched=Instant.now().epochSecond
        val forecast=WeatherJson.parse(text,city,fetched)
        withContext(Dispatchers.IO){ensureActive();synchronized(cacheLock){if(epoch==cacheEpoch)check(prefs.edit().putString("cache:${city.key}",text).putLong("fetched:${city.key}",fetched).commit())}}
        return forecast
    }
    suspend fun cached(city: City): Forecast?=withContext(Dispatchers.IO) {
        runCatching {WeatherJson.parse(prefs.getString("cache:${city.key}",null) ?: return@withContext null,city,prefs.getLong("fetched:${city.key}",0))}.getOrNull()
    }
    fun cities()=runCatching {val a=JSONArray(prefs.getString("cities","[]"));require(a.length()<=10);(0 until a.length()).map {WeatherJson.city(a.getJSONObject(it))}}.getOrDefault(emptyList())
    fun saveCities(cities: List<City>) {require(cities.size<=10);prefs.edit().putString("cities",JSONArray().apply {cities.forEach {put(WeatherJson.city(it))}}.toString()).apply()}
    fun removeCache(city: City){synchronized(cacheLock){cacheEpoch++;prefs.edit().remove("cache:${city.key}").remove("fetched:${city.key}").apply()}}
}

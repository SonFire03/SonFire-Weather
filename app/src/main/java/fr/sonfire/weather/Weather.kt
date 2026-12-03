package fr.sonfire.weather

import java.time.*

internal data class City(val name: String,val region: String,val country: String,val latitude: Double,val longitude: Double) {
    init {require(name.isNotBlank() && latitude.isFinite() && longitude.isFinite() && latitude in -90.0..90.0 && longitude in -180.0..180.0)}
    val key get()="$latitude,$longitude"
    val subtitle get()=listOf(region,country).filter {it.isNotBlank()}.distinct().joinToString(" · ")
}
internal enum class Sky { CLEAR,CLOUD,FOG,RAIN,SNOW,STORM,UNKNOWN }
internal fun sky(code: Int)=when(code) {
    0->Sky.CLEAR;1,2,3->Sky.CLOUD;45,48->Sky.FOG
    51,53,55,56,57,61,63,65,66,67,80,81,82->Sky.RAIN
    71,73,75,77,85,86->Sky.SNOW;95,96,99->Sky.STORM;else->Sky.UNKNOWN
}
internal data class Current(val time: Long,val temperature: Double?,val apparent: Double?,val humidity: Double?,val wind: Double?,val gust: Double?,val precipitation: Double?,val code: Int,val isDay: Boolean)
internal data class Hour(val time: Long,val temperature: Double?,val rain: Double?,val code: Int,val isDay: Boolean,val apparent: Double?=null,val wind: Double?=null,val gust: Double?=null,val precipitation: Double?=null,val humidity: Double?=null)
internal data class Day(val date: LocalDate,val min: Double?,val max: Double?,val code: Int,val rain: Double?,val sunrise: Long?,val sunset: Long?,val uv: Double?)
internal data class Forecast(val city: City,val zone: ZoneId,val current: Current,val hours: List<Hour>,val days: List<Day>,val fetched: Long) {
    fun upcoming(now: Long): List<Hour> {
        val start=Instant.ofEpochSecond(now).atZone(zone).withMinute(0).withSecond(0).withNano(0).toEpochSecond()
        return hours.filter {it.time>=start}.take(24)
    }
    fun daylight(now: Long): Boolean {
        val today=Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
        val d=days.firstOrNull {it.date==today}
        return if(d?.sunrise!=null && d.sunset!=null)now>=d.sunrise && now<d.sunset else current.isDay
    }
    fun stale(now: Long)=now-fetched>3600 || now<fetched-300
}
internal fun displayTemperature(celsius: Double?,fahrenheit: Boolean): String {
    if(celsius==null || !celsius.isFinite())return "—"
    return kotlin.math.round(if(fahrenheit)celsius*1.8+32 else celsius).toInt().toString()+"°"
}

internal enum class SolarPhase { NIGHT,DAWN,DAY,DUSK }
internal fun Forecast.solarPhase(now: Long): SolarPhase {
    val d=days.firstOrNull {it.date==Instant.ofEpochSecond(now).atZone(zone).toLocalDate()}
    val rise=d?.sunrise;val set=d?.sunset
    return when {
        rise!=null && kotlin.math.abs(now-rise)<=2700->SolarPhase.DAWN
        set!=null && kotlin.math.abs(now-set)<=2700->SolarPhase.DUSK
        daylight(now)->SolarPhase.DAY
        else->SolarPhase.NIGHT
    }
}
internal enum class SummaryEvent { STORM,SNOW,PRECIPITATION,CLEARING,LOW_RISK,INCOMPLETE,EXPIRED }
internal data class DaySummary(val event: SummaryEvent,val time: Long?=null,val gust: Double?=null)
internal fun Forecast.summary(now: Long): DaySummary {
    val today=Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
    val remaining=upcoming(now).filter {Instant.ofEpochSecond(it.time).atZone(zone).toLocalDate()==today}
    if(remaining.isEmpty())return DaySummary(SummaryEvent.EXPIRED)
    val gust=remaining.mapNotNull {it.gust}.maxOrNull()
    remaining.firstOrNull {sky(it.code)==Sky.STORM}?.let {return DaySummary(SummaryEvent.STORM,it.time,gust)}
    remaining.firstOrNull {sky(it.code)==Sky.SNOW}?.let {return DaySummary(SummaryEvent.SNOW,it.time,gust)}
    remaining.firstOrNull {(it.rain ?: -1.0)>=50 || (it.precipitation ?: 0.0)>0}?.let {return DaySummary(SummaryEvent.PRECIPITATION,it.time,gust)}
    if(sky(current.code)!=Sky.CLEAR)remaining.firstOrNull {it.code==0}?.let {return DaySummary(SummaryEvent.CLEARING,it.time,gust)}
    return DaySummary(if(remaining.all {it.rain!=null && it.rain<20 && sky(it.code) !in listOf(Sky.RAIN,Sky.SNOW,Sky.STORM,Sky.UNKNOWN)})SummaryEvent.LOW_RISK else SummaryEvent.INCOMPLETE,gust=gust)
}
internal fun adjacentCity(cities: List<City>,key: String?,direction: Int): City? {
    if(cities.size<2 || direction !in listOf(-1,1))return null
    val index=cities.indexOfFirst {it.key==key};if(index<0)return null
    return cities[(index+direction+cities.size)%cities.size]
}

package fr.sonfire.weather

import java.time.*
import kotlin.math.*

internal enum class WeatherTheme { IMMERSIVE,AMOLED,MINIMAL }
internal fun Forecast.hoursOn(date: LocalDate)=hours.filter {Instant.ofEpochSecond(it.time).atZone(zone).toLocalDate()==date}.sortedBy {it.time}
internal enum class ChartMetric { TEMPERATURE,PRECIPITATION,PROBABILITY,WIND }
internal fun Hour.chartValue(metric: ChartMetric,fahrenheit: Boolean): Double?=when(metric) {
    ChartMetric.TEMPERATURE->temperature?.let {if(fahrenheit)it*1.8+32 else it}
    ChartMetric.PRECIPITATION->precipitation
    ChartMetric.PROBABILITY->rain
    ChartMetric.WIND->wind
}
internal fun chartIndex(fraction: Float,count: Int)=if(count<=1)0 else (fraction.coerceIn(0f,1f)*(count-1)).roundToInt()
internal data class MapTile(val x: Int,val y: Int,val left: Double,val top: Double)
internal fun mapTiles(city: City,zoom: Int,aspect: Double=1.0): List<MapTile> {
    require(zoom in 5..7 && aspect in 0.3..4.0)
    val n=1 shl zoom;val center=projectMap(city.latitude,city.longitude,zoom)
    val left=center.x-1;val spanY=2/aspect;val top=center.y-spanY/2
    return (floor(top).toInt()..floor(top+spanY-1e-8).toInt()).flatMap {ty->
        (floor(left).toInt()..floor(left+2-1e-8).toInt()).mapNotNull {tx->if(ty !in 0 until n)null else MapTile(((tx%n)+n)%n,ty,(tx-left)/2,(ty-top)/spanY)}
    }
}

internal data class RadarFrame(val time: Long,val path: String) {
    init {require(time>0 && path.matches(Regex("/v2/radar/[A-Za-z0-9_-]{1,80}")))}
}
internal data class WidgetOptions(val cityKey: String?=null,val opacity: Int=90,val compact: Boolean=false) {
    init {require(opacity in 20..100)}
}

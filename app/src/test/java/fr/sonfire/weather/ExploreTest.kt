package fr.sonfire.weather

import org.junit.Assert.*
import org.junit.Test
import java.time.*

class ExploreTest {
    private val city=City("Paris","","",48.85,2.35)
    private fun forecast(day: LocalDate): Forecast {
        val zone=ZoneId.of("Europe/Paris");val start=day.atStartOfDay(zone).toEpochSecond();val end=day.plusDays(1).atStartOfDay(zone).toEpochSecond()
        val hours=generateSequence(start){it+3600}.takeWhile {it<end}.map {Hour(it,10.0,null,3,true)}.toList()
        return Forecast(city,zone,Current(start,10.0,null,null,null,null,null,3,true),hours,emptyList(),start)
    }
    @Test fun dailyHoursRespectShortDstDay() {val day=LocalDate.of(2026,3,29);assertEquals(23,forecast(day).hoursOn(day).size)}
    @Test fun dailyHoursKeepBothRepeatedDstHours() {val day=LocalDate.of(2026,10,25);assertEquals(25,forecast(day).hoursOn(day).size);assertEquals(25,forecast(day).hoursOn(day).map {it.time}.distinct().size)}
    @Test fun dailyHoursNeverIncludeAnotherDate() {val day=LocalDate.of(2026,11,8);assertTrue(forecast(day).hoursOn(day.plusDays(1)).isEmpty())}
    @Test fun chartSelectsNearestPointAndClamps() {assertEquals(0,chartIndex(-1f,24));assertEquals(23,chartIndex(2f,24));assertEquals(12,chartIndex(.5f,24));assertEquals(0,chartIndex(.8f,1))}
    @Test fun chartKeepsMissingDataDistinctFromZero() {val h=Hour(0,0.0,null,0,true);assertEquals(32.0,h.chartValue(ChartMetric.TEMPERATURE,true)!!,0.0);assertNull(h.chartValue(ChartMetric.PRECIPITATION,false));assertNull(h.chartValue(ChartMetric.WIND,false))}
    @Test fun mercatorVisibleTilesAreBounded() {val tiles=mapTiles(city,7);assertTrue(tiles.size in 4..9);assertTrue(tiles.all {it.x in 0..127 && it.y in 0..127});assertTrue(tiles.all {it.left<1 && it.left+0.5>0 && it.top<1 && it.top+.5>0})}
    @Test fun datelineAndPoleTilesStayValid() {listOf(-180.0,180.0).forEach {lon->assertTrue(mapTiles(city.copy(latitude=90.0,longitude=lon),5).all {it.x in 0..31 && it.y in 0..31})}}
    @Test fun radarFramesAcceptCurrentHexPathsAndRejectTraversal() {RadarFrame(100,"/v2/radar/3afbb7dc5651");assertThrows(IllegalArgumentException::class.java){RadarFrame(100,"/v2/radar/../../secret")};assertThrows(IllegalArgumentException::class.java){RadarFrame(100,"https://evil.invalid/")}}
    @Test fun widgetOpacityIsValidated() {assertThrows(IllegalArgumentException::class.java){WidgetOptions(opacity=0)};assertEquals(20,WidgetOptions(opacity=20).opacity)}
    @Test fun independentWidgetCitiesNeverFallbackWhenMissing() {val b=city.copy(name="Lyon",latitude=45.75);assertEquals(b,widgetCity(WidgetOptions(b.key),listOf(city,b),city.key));assertNull(widgetCity(WidgetOptions(b.key),listOf(city),city.key));assertEquals(city,widgetCity(WidgetOptions(),listOf(city,b),city.key))}
}

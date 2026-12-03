package fr.sonfire.weather

import org.junit.Assert.*
import org.junit.Test
import java.time.*

class WeatherTest {
    private val city=City("Paris","Île-de-France","France",48.85,2.35)
    private val day=LocalDate.of(2026,11,8)
    private fun forecast()=Forecast(city,ZoneId.of("Europe/Paris"),Current(0,10.0,null,null,null,null,null,0,true),listOf(Hour(3600,10.0,25.0,0,true),Hour(7200,11.0,null,3,true)),listOf(Day(day,4.0,12.0,0,25.0,day.atTime(8,0).atZone(ZoneId.of("Europe/Paris")).toEpochSecond(),day.atTime(17,0).atZone(ZoneId.of("Europe/Paris")).toEpochSecond(),1.0)),100)
    @Test fun weatherCodesCoverPhenomena() {assertEquals(Sky.CLEAR,sky(0));assertEquals(Sky.FOG,sky(48));assertEquals(Sky.RAIN,sky(67));assertEquals(Sky.SNOW,sky(86));assertEquals(Sky.STORM,sky(99));assertEquals(Sky.UNKNOWN,sky(-1))}
    @Test fun temperaturesConvertAndDoNotInventMissingValues() {assertEquals("32°",displayTemperature(0.0,true));assertEquals("10°",displayTemperature(10.0,false));assertEquals("—",displayTemperature(null,false));assertEquals("—",displayTemperature(Double.NaN,true))}
    @Test fun invalidCoordinatesRejected() {assertThrows(IllegalArgumentException::class.java){City("Paris","","",91.0,0.0)};assertThrows(IllegalArgumentException::class.java){City("Paris","","",0.0,Double.NaN)}}
    @Test fun cityIdentityUsesCoordinates() {assertEquals(city.key,city.copy(name="Paris test").key);assertNotEquals(city.key,city.copy(longitude=2.36).key)}
    @Test fun pastHourlyForecastsAreNotShownAsFuture() {assertEquals(listOf(7200L),forecast().upcoming(7400).map {it.time});assertTrue(forecast().upcoming(12000).isEmpty())}
    @Test fun staleCacheIncludesUnexpectedFutureTimestamp() {assertFalse(forecast().stale(100));assertTrue(forecast().stale(4000));assertTrue(forecast().stale(-500))}
    @Test fun dayNightUsesCitySunriseAndSunset() {val f=forecast();val zone=f.zone;assertFalse(f.daylight(day.atTime(6,0).atZone(zone).toEpochSecond()));assertTrue(f.daylight(day.atTime(12,0).atZone(zone).toEpochSecond()));assertFalse(f.daylight(day.atTime(20,0).atZone(zone).toEpochSecond()))}
    @Test fun daylightBoundariesAreExplicit() {val f=forecast();assertTrue(f.daylight(f.days[0].sunrise!!));assertFalse(f.daylight(f.days[0].sunset!!))}
}

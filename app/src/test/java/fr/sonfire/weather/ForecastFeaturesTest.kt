package fr.sonfire.weather

import org.junit.Assert.*
import org.junit.Test
import java.time.*

class ForecastFeaturesTest {
    private val city=City("Paris","","",48.85,2.35)
    private val date=LocalDate.of(2026,11,8)
    private val zone=ZoneId.of("Europe/Paris")
    private fun at(hour: Int)=date.atTime(hour,0).atZone(zone).toEpochSecond()
    private fun forecast(hours: List<Hour>)=Forecast(city,zone,Current(at(10),12.0,null,null,null,null,null,3,true),hours,listOf(Day(date,null,null,0,null,at(8),at(17),null)),at(10))
    private fun hour(h: Int,code: Int=0,rain: Double?=0.0)=Hour(at(h),12.0,rain,code,true)
    @Test fun summaryReportsFirstRainRiskToday() {val s=forecast(listOf(hour(10),hour(11,61,60.0),hour(12,61,80.0))).summary(at(10));assertEquals(SummaryEvent.PRECIPITATION,s.event);assertEquals(at(11),s.time)}
    @Test fun summaryPrioritizesStormAndSnow() {assertEquals(SummaryEvent.STORM,forecast(listOf(hour(10,61,70.0),hour(11,95,70.0))).summary(at(10)).event);assertEquals(SummaryEvent.SNOW,forecast(listOf(hour(10,71,70.0))).summary(at(10)).event)}
    @Test fun unknownProbabilitiesNeverBecomeDryForecast() {assertEquals(SummaryEvent.INCOMPLETE,forecast(listOf(hour(10,3,null))).summary(at(10)).event)}
    @Test fun summaryDoesNotUseTomorrowOrExpiredHours() {val tomorrow=hour(10).copy(time=at(10)+86400);assertEquals(SummaryEvent.EXPIRED,forecast(listOf(hour(9),tomorrow)).summary(at(12)).event)}
    @Test fun summaryUsesOnlyRemainingGusts() {val f=forecast(listOf(hour(9).copy(gust=100.0),hour(10).copy(gust=30.0)));assertEquals(30.0,f.summary(at(10)).gust!!,0.0)}
    @Test fun clearingRequiresForecastClearSky() {assertEquals(SummaryEvent.CLEARING,forecast(listOf(hour(10,3),hour(11))).summary(at(10)).event)}
    @Test fun lowRiskRequiresKnownProbabilitiesAndConditions() {val f=forecast(listOf(hour(10,3,10.0),hour(11,3,5.0)));assertEquals(SummaryEvent.LOW_RISK,f.summary(at(10)).event);assertEquals(SummaryEvent.INCOMPLETE,forecast(listOf(hour(10,-1,0.0))).summary(at(10)).event)}
    @Test fun solarPaletteMatchesLocalSunTimes() {val f=forecast(emptyList());assertEquals(SolarPhase.NIGHT,f.solarPhase(at(3)));assertEquals(SolarPhase.DAWN,f.solarPhase(at(8)));assertEquals(SolarPhase.DAY,f.solarPhase(at(12)));assertEquals(SolarPhase.DUSK,f.solarPhase(at(17)));assertEquals(SolarPhase.NIGHT,f.solarPhase(at(21)))}
    @Test fun citySwitchWrapsWithoutChangingOrder() {val b=city.copy(name="Lyon",latitude=45.75);val list=listOf(city,b);assertEquals(b,adjacentCity(list,city.key,-1));assertEquals(city,adjacentCity(list,b.key,1));assertNull(adjacentCity(listOf(city),city.key,1));assertNull(adjacentCity(list,"unknown",1));assertEquals(listOf(city,b),list)}
    @Test fun currentHourUsesNonWholeHourTimezone() {
        val local=LocalDateTime.of(2026,11,8,10,50).atZone(ZoneId.of("Asia/Kathmandu"))
        val currentHour=local.withMinute(0).toEpochSecond()
        val f=forecast(listOf(hour(10).copy(time=currentHour))).copy(zone=local.zone)
        assertEquals(currentHour,f.upcoming(local.toEpochSecond()).single().time)
    }
}

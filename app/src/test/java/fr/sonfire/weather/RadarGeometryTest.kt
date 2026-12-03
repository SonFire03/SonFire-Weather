package fr.sonfire.weather

import org.junit.Assert.*
import org.junit.Test

class RadarGeometryTest {
    private val paris=City("Paris","","",48.8566,2.3522)
    @Test fun projectionRoundTrips() {
        listOf(paris,paris.copy(latitude=-33.9,longitude=151.2),paris.copy(latitude=0.0,longitude=-179.9)).forEach {city->
            val point=unprojectMap(projectMap(city.latitude,city.longitude,6),6)
            assertEquals(city.longitude,point.x,1e-8);assertEquals(city.latitude,point.y,1e-8)
        }
    }
    @Test fun zeroDragDoesNotMoveCamera() {val p=panMap(paris,6,0.0,0.0,400.0);assertEquals(paris.longitude,p.x,1e-8);assertEquals(paris.latitude,p.y,1e-8)}
    @Test fun eastDragMovesCameraWest() {val p=panMap(paris,6,100.0,0.0,400.0);assertTrue(p.x<paris.longitude);assertEquals(paris.latitude,p.y,1e-8)}
    @Test fun northDragMovesCameraSouth() {val p=panMap(paris,6,0.0,-100.0,400.0);assertTrue(p.y<paris.latitude)}
    @Test fun cameraWrapsDatelineAndClampsPoles() {val p=panMap(paris.copy(longitude=179.9),7,-1000.0,1e6,400.0);assertTrue(p.x in -180.0..180.0);assertTrue(p.y in -85.052..85.052)}
    @Test fun markerTracksCameraInRectangularView() {assertEquals(WorldPoint(.5,.5),mapMarker(paris,paris,6,.6));val center=paris.copy(longitude=3.0);assertTrue(mapMarker(paris,center,6,2.0).x<.5)}
    @Test fun rectangularViewportUsesSquareGeographicTiles() {for(aspect in listOf(.4,.7,1.0,2.0,3.0)){val tiles=mapTiles(paris,6,aspect);assertTrue(tiles.isNotEmpty());assertTrue(tiles.all {it.left<1 && it.left+.5>0 && it.top<1 && it.top+aspect/2>0})}}
    @Test fun pinchRespectsPublicZoomLimits() {assertEquals(7,gestureZoom(6,2f));assertEquals(5,gestureZoom(6,.5f));assertEquals(7,gestureZoom(7,2f));assertEquals(5,gestureZoom(5,.5f))}
}

package fr.sonfire.weather

import kotlin.math.*

internal data class WorldPoint(val x: Double,val y: Double)
internal fun projectMap(latitude: Double,longitude: Double,zoom: Int): WorldPoint {
    require(zoom in 5..7 && latitude.isFinite() && longitude.isFinite())
    val n=(1 shl zoom).toDouble();val lat=Math.toRadians(latitude.coerceIn(-85.05112878,85.05112878))
    return WorldPoint((longitude+180)/360*n,((1-ln(tan(lat)+1/cos(lat))/PI)/2*n).coerceIn(0.0,n))
}
internal fun unprojectMap(point: WorldPoint,zoom: Int): WorldPoint {
    val n=(1 shl zoom).toDouble()
    return WorldPoint(((point.x/n*360)%360+360)%360-180,Math.toDegrees(atan(sinh(PI*(1-2*point.y.coerceIn(0.0,n)/n)))))
}
/** Returns longitude in x, latitude in y; dragging east moves the camera west. */
internal fun panMap(city: City,zoom: Int,dx: Double,dy: Double,width: Double): WorldPoint {
    require(width>0)
    val p=projectMap(city.latitude,city.longitude,zoom)
    return unprojectMap(WorldPoint(p.x-dx/width*2,p.y-dy/width*2),zoom)
}
internal fun mapMarker(city: City,center: City,zoom: Int,aspect: Double): WorldPoint {
    val p=projectMap(city.latitude,city.longitude,zoom);val c=projectMap(center.latitude,center.longitude,zoom)
    val n=(1 shl zoom).toDouble();val dx=((p.x-c.x+n*1.5)%n)-n/2
    return WorldPoint(.5+dx/2,.5+(p.y-c.y)*aspect/2)
}
internal fun gestureZoom(zoom: Int,scale: Float): Int {
    require(scale.isFinite() && scale>0)
    return (zoom+log2(scale.toDouble()).roundToInt()).coerceIn(5,7)
}

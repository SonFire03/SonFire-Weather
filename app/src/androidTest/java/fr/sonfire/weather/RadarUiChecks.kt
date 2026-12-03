package fr.sonfire.weather

import android.app.Instrumentation
import android.graphics.*
import android.os.*
import android.view.*
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import kotlinx.coroutines.*
import java.io.File
import java.time.Instant
import java.util.concurrent.atomic.*

/** No network, location or preferences: original bitmap fixtures only. */
internal fun Instrumentation.radarUiChecks(activity: MainActivity,checks: MutableList<String>) {
    val city=City("Ville de test","Fixtures","",48.8566,2.3522)
    val end=Instant.now().epochSecond/600*600
    val frames=(0..3).map {RadarFrame(end-(3-it)*600,"/v2/radar/fixture$it")}
    val base=Bitmap.createBitmap(256,256,Bitmap.Config.ARGB_8888).apply {
        val canvas=Canvas(this);canvas.drawColor(Color.rgb(187,204,189))
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply {color=Color.rgb(244,232,205);strokeWidth=9f}
        for(i in 0..4){canvas.drawLine(i*64f,0f,i*64f,256f,paint);canvas.drawLine(0f,i*64f,256f,i*64f,paint)}
        paint.color=Color.rgb(88,150,190);paint.strokeWidth=15f;canvas.drawLine(0f,30f,256f,220f,paint)
    }
    val rain=Bitmap.createBitmap(256,256,Bitmap.Config.ARGB_8888).apply {val p=Paint(Paint.ANTI_ALIAS_FLAG).apply {color=Color.argb(180,54,181,120)};Canvas(this).drawOval(50f,60f,210f,190f,p)}
    val coverage=Bitmap.createBitmap(256,256,Bitmap.Config.ARGB_8888)
    val failure=AtomicBoolean(false);val count=AtomicInteger()
    val last=AtomicReference<Triple<City,Int,RadarFrame>?>(null)
    val gate=AtomicReference<CompletableDeferred<Unit>?>(null)
    val source=object: RadarSource {
        override suspend fun frames(): List<RadarFrame>{delay(30);if(failure.get())throw java.io.IOException();return frames}
        override suspend fun images(city: City,zoom: Int,frame: RadarFrame,aspect: Double): List<RadarImage> {
            gate.get()?.await();delay(30);if(failure.get())throw java.io.IOException()
            last.set(Triple(city,zoom,frame));count.incrementAndGet()
            return mapTiles(city,zoom,aspect).map {RadarImage(it,base,rain,coverage)}
        }
        override suspend fun trim(){}
    }
    val full=mutableStateOf(false)
    runOnMainSync {activity.setContent {MaterialTheme(colorScheme=darkColorScheme(primary=Purple,secondary=Cyan,background=Ink,surface=Card)) {Column(Modifier.fillMaxSize().safeDrawingPadding()){Box(Modifier.weight(1f)){RadarPanel(city,true,fullscreen=full.value,onFullscreen={full.value=!full.value},source=source)};RadarAttribution()}}}}
    fun fresh(){if(Build.VERSION.SDK_INT>=33)uiAutomation.clearCache()}
    fun find(label: String): AccessibilityNodeInfo? {
        fresh()
        fun visit(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
            if(node.text?.toString()==label || node.contentDescription?.toString()==label)return node
            for(i in 0 until node.childCount){visit(node.getChild(i) ?: continue)?.let {return it}};return null
        };return uiAutomation.rootInActiveWindow?.let {visit(it)}
    }
    fun waitFor(test: ()->Boolean) {val stop=System.currentTimeMillis()+10_000;while(!test() && System.currentTimeMillis()<stop)Thread.sleep(75);check(test())}
    fun tap(resource: Int) {
        val label=targetContext.getString(resource);waitFor {find(label)!=null};var node=requireNotNull(find(label)){"missing:$label"}
        while(!node.isClickable)node=requireNotNull(node.parent)
        check(node.performAction(AccessibilityNodeInfo.ACTION_CLICK));waitForIdleSync();Thread.sleep(180)
    }
    waitFor {last.get()?.third==frames.last()};checks+="radar_fixture_latest_image_loaded"
    tap(R.string.radar_previous);waitFor {last.get()?.third==frames[2]};checks+="radar_previous_frame_control"
    tap(R.string.radar_next);waitFor {last.get()?.third==frames.last()};checks+="radar_next_frame_control"
    tap(R.string.radar_zoom_in);waitFor {last.get()?.second==7};checks+="radar_zoom_control_requests_new_tiles"
    tap(R.string.radar_zoom_out);waitFor {last.get()?.second==6}
    val root=android.graphics.Rect();requireNotNull(uiAutomation.rootInActiveWindow).getBoundsInScreen(root)
    val started=SystemClock.uptimeMillis();val y=root.top+root.height()*.35f
    fun dragEvent(action: Int,x: Float) {val event=MotionEvent.obtain(started,SystemClock.uptimeMillis(),action,x,y,0);event.source=InputDevice.SOURCE_TOUCHSCREEN;check(uiAutomation.injectInputEvent(event,true));event.recycle()}
    dragEvent(MotionEvent.ACTION_DOWN,root.width()*.25f)
    for(i in 1..12){Thread.sleep(15);dragEvent(MotionEvent.ACTION_MOVE,root.width()*(.25f+.3f*i/12))}
    dragEvent(MotionEvent.ACTION_UP,root.width()*.55f)
    waitFor {last.get()?.first?.longitude?.let {it<city.longitude-.01}==true};checks+="radar_map_drag_changes_camera"
    tap(R.string.radar_recenter);waitFor {last.get()?.first?.key==city.key};checks+="radar_recenter_restores_city"
    val pinchStart=SystemClock.uptimeMillis();val cx=root.width()*.4f
    val props=Array(2){i->MotionEvent.PointerProperties().apply {id=i;toolType=MotionEvent.TOOL_TYPE_FINGER}}
    fun pinchEvent(action: Int,number: Int,distance: Float) {
        val coords=Array(2){i->MotionEvent.PointerCoords().apply {x=cx+(if(i==0)-distance else distance);this.y=y;pressure=1f;size=1f}}
        val event=MotionEvent.obtain(pinchStart,SystemClock.uptimeMillis(),action,number,props,coords,0,0,1f,1f,0,0,InputDevice.SOURCE_TOUCHSCREEN,0)
        check(uiAutomation.injectInputEvent(event,true));event.recycle()
    }
    pinchEvent(MotionEvent.ACTION_DOWN,1,45f);pinchEvent(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),2,45f)
    for(i in 1..12){Thread.sleep(20);pinchEvent(MotionEvent.ACTION_MOVE,2,45f+i*6f)}
    pinchEvent(MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),2,117f);pinchEvent(MotionEvent.ACTION_UP,1,117f)
    waitFor {last.get()?.second==7};checks+="radar_two_finger_pinch_changes_zoom"
    tap(R.string.radar_zoom_out);waitFor {last.get()?.second==6}
    tap(R.string.radar_fullscreen);check(full.value && find(targetContext.getString(R.string.radar_exit_fullscreen))!=null);checks+="radar_fullscreen_toggle"
    tap(R.string.radar_exit_fullscreen);check(!full.value)
    tap(R.string.radar_options);check(find(targetContext.getString(R.string.radar_opacity_control))!=null);checks+="radar_layer_options_accessible"
    tap(R.string.close)
    val blocked=CompletableDeferred<Unit>();gate.set(blocked)
    tap(R.string.radar_play);waitFor {find(targetContext.getString(R.string.radar_pause))!=null}
    tap(R.string.radar_pause);gate.set(null);blocked.complete(Unit);checks+="radar_can_pause_while_next_image_loads"
    waitFor {last.get()?.third==frames.first()}
    failure.set(true);tap(R.string.refresh);waitFor {find(targetContext.getString(R.string.radar_retry))!=null};checks+="radar_failure_exposes_retry_without_clearing_image"
    failure.set(false);val before=count.get();tap(R.string.radar_retry);waitFor {count.get()>before && last.get()?.third==frames.last()};checks+="radar_retry_recovers"
    waitForIdleSync();Thread.sleep(300)
    uiAutomation.takeScreenshot()?.let {bitmap->
        val width=640;val thumb=Bitmap.createScaledBitmap(bitmap,width,(bitmap.height.toFloat()*width/bitmap.width).toInt(),true)
        File(targetContext.cacheDir,"radar-redesign-fixture.jpg").outputStream().use {thumb.compress(Bitmap.CompressFormat.JPEG,82,it)}
        if(thumb!==bitmap)thumb.recycle();bitmap.recycle()
    }
    checks+="radar_redesign_fixture_capture"
    // Do not recycle shared fixture bitmaps while the Compose draw tree may still reference them.
}

package fr.sonfire.weather

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

internal object RadarJson {
    fun frames(text: String): List<RadarFrame> {
        require(text.length<=100_000)
        val root=JSONObject(text);require(root.getString("host")=="https://tilecache.rainviewer.com")
        val past=root.getJSONObject("radar").getJSONArray("past");require(past.length()<=30)
        return (0 until past.length()).map {i->val o=past.getJSONObject(i);RadarFrame(o.getLong("time"),o.getString("path"))}.distinctBy {it.time}.sortedBy {it.time}
    }
}
internal data class RadarImage(val tile: MapTile,val base: Bitmap?,val rain: Bitmap?,val coverage: Bitmap?)
internal interface RadarSource {
    suspend fun frames(): List<RadarFrame>
    suspend fun images(city: City,zoom: Int,frame: RadarFrame,aspect: Double=1.0): List<RadarImage>
    suspend fun trim()
}
internal class RadarRepository(context: Context): RadarSource {
    private val folder=File(context.cacheDir,"radar-v1").apply {mkdirs()}
    private val gate=Semaphore(3)
    private val memory=object: android.util.LruCache<String,Bitmap>(20*1024) {
        override fun sizeOf(key: String,value: Bitmap)=value.allocationByteCount/1024
    }
    private suspend fun bytes(url: String,file: File,defaultSeconds: Long): ByteArray=withContext(Dispatchers.IO) {
        val meta=File(file.path+".meta")
        val stored=runCatching {JSONObject(meta.readText())}.getOrElse {JSONObject()}
        if(file.exists() && stored.optLong("expires")>Instant.now().epochSecond)return@withContext file.readBytes()
        val connection=URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout=8000;connection.readTimeout=8000;connection.instanceFollowRedirects=false
        connection.setRequestProperty("User-Agent","SonFireWeather/0.4.0 (fr.sonfire.weather; personal Android app)")
        if(file.exists()){
            stored.optString("etag").takeIf {it.isNotEmpty()}?.let {connection.setRequestProperty("If-None-Match",it)}
            stored.optLong("modified").takeIf {it>0}?.let {connection.ifModifiedSince=it}
        }
        try {
            val status=connection.responseCode
            if(status!=200 && !(status==304 && file.exists()))throw NetworkFailure(status)
            val data=if(status==304)file.readBytes()else connection.inputStream.use {input->
                val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192)
                while(true){val n=input.read(buffer);if(n<0)break;check(out.size()+n<=1_000_000);out.write(buffer,0,n)};out.toByteArray()
            }
            ensureActive()
            val maxAge=Regex("(?:^|[, ])max-age=([0-9]+)").find(connection.getHeaderField("Cache-Control").orEmpty())?.groupValues?.get(1)?.toLongOrNull()
            val expiry=if(maxAge!=null)Instant.now().epochSecond+maxAge else connection.expiration.takeIf {it>0}?.div(1000) ?: (Instant.now().epochSecond+defaultSeconds)
            synchronized(folder.path.intern()) {
                if(status==200){val temp=File(folder,file.name+".tmp");temp.writeBytes(data);check(temp.renameTo(file))}
                meta.writeText(JSONObject().put("expires",expiry).put("etag",connection.getHeaderField("ETag") ?: stored.optString("etag")).put("modified",connection.lastModified.takeIf {it>0} ?: stored.optLong("modified")).toString())
            }
            data
        }finally{connection.disconnect()}
    }
    override suspend fun frames(): List<RadarFrame> {
        val list=RadarJson.frames(bytes("https://api.rainviewer.com/public/weather-maps.json",File(folder,"frames.json"),300).toString(Charsets.UTF_8))
        require(list.isNotEmpty())
        return list.filter {it.time<=Instant.now().epochSecond+300 && it.time>=Instant.now().epochSecond-4*3600}.also {require(it.isNotEmpty())}
    }
    private suspend fun image(url: String,key: String,ttl: Long): Bitmap?=withContext(Dispatchers.IO) {
        try {
            val file=File(folder,key+".png")
            val fresh=runCatching {JSONObject(File(file.path+".meta").readText()).optLong("expires")>Instant.now().epochSecond}.getOrDefault(false)
            if(fresh)memory.get(key)?.let {return@withContext it}
            val data=bytes(url,file,ttl)
            val bounds=BitmapFactory.Options().apply {inJustDecodeBounds=true};BitmapFactory.decodeByteArray(data,0,data.size,bounds)
            require(bounds.outWidth in 1..512 && bounds.outHeight in 1..512)
            BitmapFactory.decodeByteArray(data,0,data.size)?.also {memory.put(key,it)}
        }catch(c: CancellationException){throw c}catch(_: Exception){null}
    }
    override suspend fun images(city: City,zoom: Int,frame: RadarFrame,aspect: Double): List<RadarImage> = coroutineScope {
        mapTiles(city,zoom,aspect).map {tile->async {gate.withPermit {
            val key="$zoom/${tile.x}/${tile.y}"
            val base=image("https://tile.openstreetmap.org/$key.png","osm_${zoom}_${tile.x}_${tile.y}",7*86400)
            val rain=image("https://tilecache.rainviewer.com${frame.path}/256/$key/2/1_1.png","rain_${frame.path.substringAfterLast('/')}_${zoom}_${tile.x}_${tile.y}",86400)
            val cover=image("https://tilecache.rainviewer.com/v2/coverage/0/256/$key/0/0_0.png","cover_${zoom}_${tile.x}_${tile.y}",86400)
            RadarImage(tile,base,rain,cover)
        }}}.awaitAll()
    }
    override suspend fun trim()=withContext(Dispatchers.IO) {
        // Radar frames are immutable; retain the current loop on disk, expire old loops.
        val files=folder.listFiles().orEmpty()
        files.filter {it.name.startsWith("rain_") && System.currentTimeMillis()-it.lastModified()>24*3600_000L}.forEach {it.delete()}
        // OSM tiles are not evicted while their HTTP freshness lifetime is active.
        if(files.sumOf {it.length()}>80_000_000L)files.filter {it.extension=="png"}.sortedBy {it.lastModified()}.take(100).forEach {file->
            val metadata=File(file.path+".meta")
            if(!file.name.startsWith("osm_") || runCatching {JSONObject(metadata.readText()).optLong("expires")<Instant.now().epochSecond}.getOrDefault(false)){file.delete();metadata.delete()}
        }
    }
}

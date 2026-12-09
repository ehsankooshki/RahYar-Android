package ir.rahyar.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.*

private data class NearbyMetroStation(val name: String, val latitude: Double, val longitude: Double, val distanceMeters: Int, val accuracyMeters: Int)

@Composable
fun MetroNearbyStationFinder() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("برای یافتن نزدیک‌ترین ایستگاه، موقعیت مکانی فقط هنگام استفاده از این قابلیت دریافت می‌شود.") }
    var station by remember { mutableStateOf<NearbyMetroStation?>(null) }
    var loading by remember { mutableStateOf(false) }
    var speechReady by remember { mutableStateOf(false) }
    var speechStatus by remember { mutableStateOf("در حال آماده‌سازی صدای فارسی…") }
    var alertEnabled by remember { mutableStateOf(false) }
    var alertStatus by remember { mutableStateOf("هشدار نزدیک‌شدن خاموش است.") }
    val speechRef = remember { mutableStateOf<TextToSpeech?>(null) }
    val speech = remember(context) {
        TextToSpeech(context) { result ->
            val languageResult = if (result == TextToSpeech.SUCCESS) {
                speechRef.value?.setLanguage(Locale("fa", "IR")) ?: TextToSpeech.LANG_NOT_SUPPORTED
            } else TextToSpeech.LANG_NOT_SUPPORTED
            speechReady = result == TextToSpeech.SUCCESS &&
                languageResult != TextToSpeech.LANG_MISSING_DATA &&
                languageResult != TextToSpeech.LANG_NOT_SUPPORTED
            speechStatus = if (speechReady) "صدای فارسی آماده است."
                else "صدای فارسی روی موتور گفتار این دستگاه در دسترس نیست."
        }
    }
    speechRef.value = speech
    DisposableEffect(speech) { onDispose { speech.stop(); speech.shutdown() } }
    DisposableEffect(alertEnabled, station?.name) {
        val target = station
        if (!alertEnabled || target == null) {
            onDispose { }
        } else {
            val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (!fine && !coarse) {
                alertEnabled = false
                alertStatus = "برای هشدار نزدیک‌شدن، اجازه موقعیت مکانی لازم است."
                onDispose { }
            } else {
                val listener = LocationListener { location ->
                    val distance = haversineMeters(location.latitude, location.longitude, target.latitude, target.longitude).roundToInt()
                    if (location.accuracy <= 100f && distance <= 300) {
                        alertEnabled = false
                        alertStatus = "به محدوده ۳۰۰ متری ایستگاه ${target.name} رسیدی."
                        if (speechReady) {
                            speech.language = Locale("fa", "IR")
                            speech.speak("به ایستگاه ${target.name} نزدیک می‌شوی. حدود ${distance} متر فاصله باقی مانده است.", TextToSpeech.QUEUE_FLUSH, null, "rahyar-approach-alert")
                        }
                    } else {
                        alertStatus = "هشدار فعال است؛ فاصله فعلی حدود ${distance} متر است."
                    }
                }
                val providers = manager.getProviders(true).filter { it == LocationManager.GPS_PROVIDER || it == LocationManager.NETWORK_PROVIDER }
                providers.forEach { provider -> runCatching { manager.requestLocationUpdates(provider, 5_000L, 10f, listener, Looper.getMainLooper()) } }
                if (providers.isEmpty()) { alertEnabled = false; alertStatus = "برای هشدار، موقعیت‌یاب گوشی را روشن کن." }
                onDispose { runCatching { manager.removeUpdates(listener) } }
            }
        }
    }

    fun searchNearby(location: Location) {
        loading = true
        status = "در حال بررسی ایستگاه‌های مترو در شعاع ۳ کیلومتری…"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { findNearestMetroStation(location.latitude, location.longitude, location.accuracy.roundToInt()) }.getOrNull()
            }
            loading = false
            station = result
            status = if (result == null) "ایستگاه مترویی در داده‌های نقشه در نزدیکی شما پیدا نشد؛ ممکن است داده نقشه کامل نباشد." else "نزدیک‌ترین ایستگاه ثبت‌شده در نقشه:"
        }
    }

    fun requestCurrentLocation() {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val permissionGranted =
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!permissionGranted) return
        try {
            val providers = manager.getProviders(true).filter { it == LocationManager.GPS_PROVIDER || it == LocationManager.NETWORK_PROVIDER }
            val cached = providers.mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
                .filter { System.currentTimeMillis() - it.time < 120_000L }.maxByOrNull { it.time }
            if (cached != null) {
                searchNearby(cached)
                return
            }
            if (providers.isEmpty()) {
                status = "موقعیت‌یاب گوشی خاموش است. GPS یا Location را روشن کن."
                return
            }
            loading = true
            status = "در حال دریافت موقعیت فعلی گوشی…"
            val completed = AtomicBoolean(false)
            lateinit var listener: LocationListener
            val handler = Handler(Looper.getMainLooper())
            fun finishWith(location: Location?) {
                if (!completed.compareAndSet(false, true)) return
                runCatching { manager.removeUpdates(listener) }
                handler.removeCallbacksAndMessages(null)
                if (location != null) searchNearby(location)
                else {
                    loading = false
                    status = "دریافت موقعیت ممکن نشد. دسترسی مکان و روشن‌بودن GPS را بررسی کن."
                }
            }
            listener = LocationListener { location -> finishWith(location) }
            providers.forEach { provider -> runCatching { manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper()) } }
            handler.postDelayed({ finishWith(null) }, 15_000L)
        } catch (_: SecurityException) {
            loading = false
            status = "دسترسی موقعیت مکانی داده نشده است."
        } catch (_: Exception) {
            loading = false
            status = "خطا در دریافت موقعیت مکانی."
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
        if (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true || permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true) requestCurrentLocation()
        else status = "بدون اجازه موقعیت مکانی، امکان یافتن ایستگاه نزدیک وجود ندارد."
    }

    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("ایستگاه متروی نزدیک من", color = Color(0xFF102A43), fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(speechStatus, color = Color(0xFF6B8192), fontSize = 10.sp)
            Text(status, color = Color(0xFF6B8192), fontSize = 12.sp, lineHeight = 19.sp)
            station?.let { found ->
                Text(found.name, color = Color(0xFF16A6A1), fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                Text(if (found.distanceMeters < 1000) "حدود ${found.distanceMeters} متر فاصله مستقیم" else "حدود %.1f کیلومتر فاصله مستقیم".format(Locale.US, found.distanceMeters / 1000.0), color = Color(0xFF243B53), fontSize = 13.sp)
                Text("دقت موقعیت گوشی: حدود ${found.accuracyMeters} متر", color = Color(0xFF6B8192), fontSize = 11.sp)
                OutlinedButton(
                    onClick = {
                        alertEnabled = !alertEnabled
                        alertStatus = if (alertEnabled) "هشدار نزدیک‌شدن به ${found.name} فعال شد؛ برنامه فقط هنگام بازبودن این صفحه موقعیت را بررسی می‌کند." else "هشدار نزدیک‌شدن خاموش شد."
                    },
                    enabled = speechReady && !alertEnabled,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("فعال‌سازی هشدار نزدیک‌شدن (۳۰۰ متر)") }
                if (alertEnabled || alertStatus != "هشدار نزدیک‌شدن خاموش است.") {
                    Text(alertStatus, color = Color(0xFFB7791F), fontSize = 11.sp, lineHeight = 17.sp)
                    if (alertEnabled) TextButton(onClick = { alertEnabled = false; alertStatus = "هشدار نزدیک‌شدن خاموش شد." }) { Text("خاموش‌کردن هشدار") }
                }
                OutlinedButton(
                    onClick = {
                        speech.language = Locale("fa", "IR")
                        val distanceText = if (found.distanceMeters < 1000) "${found.distanceMeters} متر" else "حدود %.1f کیلومتر".format(Locale.US, found.distanceMeters / 1000.0)
                        speech.speak("نزدیک‌ترین ایستگاه مترو، ${found.name} است. فاصله مستقیم، $distanceText.", TextToSpeech.QUEUE_FLUSH, null, "rahyar-nearest-station")
                    },
                    enabled = speechReady,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("پخش اعلام صوتی ایستگاه") }
            }
            Button(
                onClick = {
                    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    if (fine || coarse) requestCurrentLocation()
                    else permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                },
                enabled = !loading, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A6A1))
            ) { Text(if (loading) "در حال بررسی…" else "یافتن نزدیک‌ترین ایستگاه") }
            Text("منبع مکان ایستگاه‌ها: داده‌های مشارکتی OpenStreetMap؛ ممکن است کامل یا کاملاً به‌روز نباشد. موقعیت فقط در زمان درخواست و در پیش‌زمینه استفاده می‌شود.", color = Color(0xFF6B8192), fontSize = 10.sp, lineHeight = 16.sp)
        }
    }
}

private fun findNearestMetroStation(latitude: Double, longitude: Double, accuracyMeters: Int): NearbyMetroStation? {
    val query = """
        [out:json][timeout:12];
        (
          nwr(around:3000,$latitude,$longitude)["railway"="station"]["station"="subway"];
          nwr(around:3000,$latitude,$longitude)["railway"="station"]["subway"="yes"];
        );
        out center tags;
    """.trimIndent()
    val encoded = URLEncoder.encode(query, "UTF-8")
    val connection = (URL("https://overpass-api.de/api/interpreter?data=$encoded").openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 10_000
        readTimeout = 15_000
        setRequestProperty("User-Agent", "RahYarAndroid/0.1 (metro nearby station lookup)")
    }
    try {
        if (connection.responseCode !in 200..299) return null
        val body = connection.inputStream.bufferedReader().use { it.readText() }
        val elements = JSONObject(body).optJSONArray("elements") ?: return null
        var nearest: NearbyMetroStation? = null
        for (index in 0 until elements.length()) {
            val element = elements.optJSONObject(index) ?: continue
            val tags = element.optJSONObject("tags") ?: continue
            val name = tags.optString("name:fa").takeIf { it.isNotBlank() && it != "null" }
                ?: tags.optString("name").takeIf { it.isNotBlank() && it != "null" } ?: continue
            val lat = if (element.has("lat")) element.optDouble("lat") else element.optJSONObject("center")?.optDouble("lat") ?: continue
            val lon = if (element.has("lon")) element.optDouble("lon") else element.optJSONObject("center")?.optDouble("lon") ?: continue
            val distance = haversineMeters(latitude, longitude, lat, lon).roundToInt()
            if (nearest == null || distance < nearest.distanceMeters) nearest = NearbyMetroStation(name, lat, lon, distance, accuracyMeters)
        }
        return nearest
    } finally {
        connection.disconnect()
    }
}

private fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val earthRadius = 6_371_000.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
    return 2 * earthRadius * asin(sqrt(a))
}

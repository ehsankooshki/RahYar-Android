package ir.rahyar.app

import android.location.Geocoder
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.osmdroid.config.Configuration
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.views.overlay.Marker

@Composable
fun RahYarMapScreen() {
    val context = LocalContext.current
    var selectedPoint by remember { mutableStateOf<GeoPoint?>(null) }
    var searchText by remember { mutableStateOf("") }
    var submittedSearch by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("نام مکان را جست‌وجو کن یا روی نقشه لمس طولانی انجام بده.") }
    var mapView by remember { mutableStateOf<MapView?>(null) }
    var mapReady by remember { mutableStateOf(false) }

    LaunchedEffect(submittedSearch) {
        val query = submittedSearch.trim()
        if (query.isBlank()) return@LaunchedEffect
        status = "در حال جست‌وجوی مکان…"
        try {
            val result = withContext(Dispatchers.IO) {
                @Suppress("DEPRECATION")
                Geocoder(context).getFromLocationName(query, 1)
            }
            val address = result?.firstOrNull()
            if (address != null && address.hasLatitude() && address.hasLongitude()) {
                selectedPoint = GeoPoint(address.latitude, address.longitude)
                status = "مکان پیدا شد: ${address.getAddressLine(0) ?: query}"
            } else {
                status = "مکانی با این نام پیدا نشد. نام دقیق‌تر یا نزدیک‌ترین نشانی را امتحان کن."
            }
        } catch (_: Exception) {
            status = "جست‌وجوی مکان فعلاً در دسترس نیست؛ اتصال اینترنت را بررسی کن یا روی نقشه انتخاب کن."
        }
    }

    LaunchedEffect(selectedPoint, mapReady) {
        val point = selectedPoint
        if (point != null && mapReady) mapView?.controller?.animateTo(point)
    }

    Column(Modifier.fillMaxSize()) {
        Text("نقشه راه‌یار", style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                label = { Text("نام مکان یا نشانی") }
            )
            Button(
                onClick = { submittedSearch = searchText.trim() },
                modifier = Modifier.align(androidx.compose.ui.Alignment.CenterVertically)
            ) { Text("جست‌وجو") }
        }
        Text(status, style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { ctx ->
                Configuration.getInstance().userAgentValue = ctx.packageName
                MapView(ctx).apply {
                    setTileSource(org.osmdroid.tileprovider.tilesource.TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    controller.setZoom(12.0)
                    controller.setCenter(GeoPoint(35.6892, 51.3890))
                    val receiver = object : MapEventsReceiver {
                        override fun singleTapConfirmedHelper(p: GeoPoint?) = false
                        override fun longPressHelper(p: GeoPoint?): Boolean {
                            if (p != null) {
                                selectedPoint = p
                                status = "نقطه مقصد روی نقشه انتخاب شد."
                            }
                            return true
                        }
                    }
                    overlays.add(0, MapEventsOverlay(receiver))
                    mapView = this
                    mapReady = true
                }
            },
            update = { map ->
                map.overlays.removeAll { it is Marker }
                selectedPoint?.let { point ->
                    map.overlays.add(Marker(map).apply {
                        position = point
                        title = "مقصد انتخاب‌شده"
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    })
                }
                map.invalidate()
            },
            onRelease = {
                it.onDetach()
                mapView = null
                mapReady = false
            }
        )
        selectedPoint?.let { point ->
            Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("مختصات مقصد: %.5f, %.5f".format(point.latitude, point.longitude))
                    Text("محاسبه مسیر و پیشنهاد وسایل حمل‌ونقل در گام بعدی به سرویس مسیریابی متصل می‌شود.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

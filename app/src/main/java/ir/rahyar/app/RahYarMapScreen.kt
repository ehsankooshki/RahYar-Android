package ir.rahyar.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.config.Configuration
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.views.overlay.Marker

@Composable
fun RahYarMapScreen() {
    var selectedPoint by remember { mutableStateOf<GeoPoint?>(null) }
    Column(Modifier.fillMaxSize()) {
        Text("نقشه راه‌یار", style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(16.dp))
        Text("برای انتخاب مقصد، روی نقطه موردنظر چند لحظه لمس کن.",
            modifier = Modifier.padding(horizontal = 16.dp))
        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { context ->
                Configuration.getInstance().userAgentValue = context.packageName
                MapView(context).apply {
                    setTileSource(org.osmdroid.tileprovider.tilesource.TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    controller.setZoom(12.0)
                    controller.setCenter(GeoPoint(35.6892, 51.3890))
                    val receiver = object : MapEventsReceiver {
                        override fun singleTapConfirmedHelper(p: GeoPoint?) = false
                        override fun longPressHelper(p: GeoPoint?): Boolean {
                            if (p != null) selectedPoint = p
                            return true
                        }
                    }
                    overlays.add(0, MapEventsOverlay(receiver))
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
            onRelease = { it.onDetach() }
        )
        selectedPoint?.let { point ->
            Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("مختصات مقصد: %.5f, %.5f".format(point.latitude, point.longitude))
                    Text("جست‌وجوی نام مکان و محاسبه مسیر در مرحله بعد متصل می‌شود.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

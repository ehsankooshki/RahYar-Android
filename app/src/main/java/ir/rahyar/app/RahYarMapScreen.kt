package ir.rahyar.app

import android.Manifest
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import android.location.LocationListener
import android.location.Location
import android.os.Looper
import android.os.Handler
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import java.util.concurrent.atomic.AtomicBoolean
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.json.JSONArray
import org.osmdroid.config.Configuration
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

private data class NearbyPlace(
    val name: String,
    val category: String,
    val point: GeoPoint
)

private data class RouteStep(val instruction: String, val roadName: String, val distanceMeters: Double)
private data class RoadRoute(val points: List<GeoPoint>, val distanceMeters: Double, val durationSeconds: Double, val steps: List<RouteStep>)

private data class RouteHistoryItem(
    val origin: GeoPoint,
    val destination: GeoPoint,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val savedAt: Long
)

private data class PlaceCategory(
    val label: String,
    val filter: String,
    val fallback: String
)

private val nearbyCategories = listOf(
    PlaceCategory("همه", "", "مکان"),
    PlaceCategory("کافه", """["amenity"="cafe"]""", "کافه"),
    PlaceCategory("رستوران", """["amenity"="restaurant"]""", "رستوران"),
    PlaceCategory("موزه و جاذبه", """["tourism"~"museum|attraction|gallery"]""", "جاذبه"),
    PlaceCategory("داروخانه", """["amenity"="pharmacy"]""", "داروخانه"),
    PlaceCategory("ایستگاه", """["public_transport"~"station|stop_position"]""", "ایستگاه")
)

@Composable
fun RahYarMapScreen(
    initialSearch: String = "",
    initialCategory: String = "همه",
    initialLatitude: Double? = null,
    initialLongitude: Double? = null,
    initialPlaceName: String = "",
    initialDiscoverNearby: Boolean = false,
    onDiscoverNearbyHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var selectedPoint by remember { mutableStateOf<GeoPoint?>(null) }
    var selectedPointName by remember { mutableStateOf("") }
    var originPoint by remember { mutableStateOf<GeoPoint?>(null) }
    var currentPoint by remember { mutableStateOf<GeoPoint?>(null) }
    var roadRoute by remember { mutableStateOf<RoadRoute?>(null) }
    var isRouting by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }
    var submittedSearch by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("نام مکان را جست‌وجو کن یا روی نقشه لمس طولانی انجام بده.") }
    var mapView by remember { mutableStateOf<MapView?>(null) }
    var mapReady by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf(nearbyCategories.first()) }
    LaunchedEffect(initialCategory) {
        selectedCategory = nearbyCategories.firstOrNull { it.label == initialCategory } ?: nearbyCategories.first()
    }
    var nearbyPlaces by remember { mutableStateOf<List<NearbyPlace>>(emptyList()) }
    var savedPlaces by remember { mutableStateOf(loadSavedPlaces(context)) }
    var recentPlaces by remember { mutableStateOf(loadRecentPlaces(context)) }
    var routeHistory by remember { mutableStateOf(loadRouteHistory(context)) }
    var isLoadingNearby by remember { mutableStateOf(false) }
    var pendingNearbySearch by remember { mutableStateOf(false) }
    var speechAvailable by remember { mutableStateOf(false) }
    var speechMessage by remember { mutableStateOf("در حال آماده‌سازی صدای فارسی…") }
    val speakerRef = remember { mutableStateOf<TextToSpeech?>(null) }
    val routeSpeaker = remember(context) {
        TextToSpeech(context) { result ->
            if (result == TextToSpeech.SUCCESS) {
                val languageResult = speakerRef.value?.setLanguage(Locale("fa", "IR")) ?: TextToSpeech.LANG_NOT_SUPPORTED
                speechAvailable = languageResult != TextToSpeech.LANG_MISSING_DATA &&
                    languageResult != TextToSpeech.LANG_NOT_SUPPORTED
                speechMessage = if (speechAvailable) "صدای فارسی آماده است." else "صدای فارسی روی موتور گفتار این دستگاه پشتیبانی نمی‌شود."
            } else {
                speechAvailable = false
                speechMessage = "موتور گفتار دستگاه آماده نیست."
            }
        }
    }
    speakerRef.value = routeSpeaker
    DisposableEffect(routeSpeaker) {
        onDispose {
            routeSpeaker.stop()
            routeSpeaker.shutdown()
        }
    }

    fun searchNearbyAt(point: GeoPoint) {
        currentPoint = point
        originPoint = point
        mapView?.controller?.animateTo(point)
        isLoadingNearby = true
        status = "در حال جست‌وجوی مکان‌های اطراف موقعیت فعلی…"
        coroutineScope.launch {
            try {
                val places = withContext(Dispatchers.IO) {
                    fetchNearbyPlaces(point.latitude, point.longitude, selectedCategory)
                }
                nearbyPlaces = places
                status = if (places.isEmpty()) "در شعاع ۱۲۰۰ متری موقعیت فعلی مکانی در این دسته‌بندی پیدا نشد."
                    else "${places.size} مکان در اطراف موقعیت فعلی پیدا شد."
            } catch (_: Exception) {
                status = "جست‌وجوی مکان‌های اطراف ممکن نشد. اتصال اینترنت را بررسی و دوباره تلاش کن."
            } finally {
                isLoadingNearby = false
            }
        }
    }

    val locationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true || grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true) {
            requestCurrentLocation(context) { point ->
                if (point != null) {
                    if (pendingNearbySearch) {
                        pendingNearbySearch = false
                        searchNearbyAt(point)
                    } else {
                        currentPoint = point
                        originPoint = point
                        mapView?.controller?.animateTo(point)
                        status = "موقعیت فعلی دستگاه دریافت و به‌عنوان مبدأ ثبت شد."
                    }
                } else {
                    pendingNearbySearch = false
                    status = "موقعیت فعلی دریافت نشد؛ GPS یا خدمات مکان‌یابی را بررسی کن."
                }
            }
        } else {
            pendingNearbySearch = false
            status = "برای دریافت موقعیت و کشف مکان‌های اطراف، باید اجازه مکان را بدهی."
        }
    }

    LaunchedEffect(initialSearch) {
        if (initialSearch.isNotBlank()) {
            searchText = initialSearch
            submittedSearch = initialSearch
        }
    }

    LaunchedEffect(initialDiscoverNearby, mapReady) {
        if (initialDiscoverNearby && mapReady) {
            onDiscoverNearbyHandled()
            val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (fine || coarse) {
                requestCurrentLocation(context) { point ->
                    if (point != null) searchNearbyAt(point)
                    else status = "موقعیت فعلی دریافت نشد؛ GPS یا خدمات مکان‌یابی را بررسی کن."
                }
            } else {
                pendingNearbySearch = true
                locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }
        }
    }

    LaunchedEffect(initialLatitude, initialLongitude, initialPlaceName, mapReady) {
        val latitude = initialLatitude
        val longitude = initialLongitude
        if (latitude != null && longitude != null && latitude.isFinite() && longitude.isFinite()) {
            selectedPoint = GeoPoint(latitude, longitude)
            selectedPointName = initialPlaceName.ifBlank { "مکان ذخیره‌شده" }
            searchText = selectedPointName
            roadRoute = null
            if (mapReady) {
                mapView?.controller?.setZoom(15.0)
                mapView?.controller?.animateTo(GeoPoint(latitude, longitude))
            }
            status = "مکان ذخیره‌شده از فهرست علاقه‌مندی‌ها روی نقشه نمایش داده شد."
        }
    }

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
                selectedPointName = query
                roadRoute = null
                val historyItem = NearbyPlace(query, "جست‌وجو", GeoPoint(address.latitude, address.longitude))
                recentPlaces = (listOf(historyItem) + recentPlaces.filterNot {
                    kotlin.math.abs(it.point.latitude - historyItem.point.latitude) < 0.00001 &&
                        kotlin.math.abs(it.point.longitude - historyItem.point.longitude) < 0.00001
                }).take(20)
                persistRecentPlaces(context, recentPlaces)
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
                label = { Text("نام مکان یا نشانی", style = MaterialTheme.typography.bodySmall) },
                shape = RoundedCornerShape(13.dp)
            )
            Button(
                onClick = { submittedSearch = searchText.trim() },
                modifier = Modifier.align(androidx.compose.ui.Alignment.CenterVertically).height(52.dp),
                shape = RoundedCornerShape(13.dp),
                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 8.dp)
            ) { Text("جست‌وجو", style = MaterialTheme.typography.labelLarge) }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            nearbyCategories.forEach { category ->
                FilterChip(
                    selected = selectedCategory == category,
                    onClick = { selectedCategory = category },
                    label = { Text(category.label, style = MaterialTheme.typography.labelSmall) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(38.dp)
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val center = mapView?.mapCenter as? GeoPoint
                    if (center == null || isLoadingNearby) return@Button
                    isLoadingNearby = true
                    status = "در حال دریافت مکان‌های اطراف…"
                    coroutineScope.launch {
                        try {
                            val places = withContext(Dispatchers.IO) {
                                fetchNearbyPlaces(center.latitude, center.longitude, selectedCategory)
                            }
                            nearbyPlaces = places
                            status = if (places.isEmpty()) "مکانی در این دسته‌بندی و شعاع ۱۲۰۰ متری پیدا نشد."
                                else "${places.size} مکان در اطراف پیدا شد. برای دیدن جزئیات، نشانگرها را لمس کن."
                        } catch (_: Exception) {
                            status = "دریافت مکان‌های اطراف ممکن نشد. کمی بعد دوباره تلاش کن."
                        } finally {
                            isLoadingNearby = false
                        }
                    }
                },
                enabled = !isLoadingNearby,
                modifier = Modifier.weight(1f).height(44.dp),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
            ) { Text(if (isLoadingNearby) "در حال جست‌وجو…" else "جست‌وجوی اطراف نقشه", style = MaterialTheme.typography.labelMedium) }
            OutlinedButton(onClick = { nearbyPlaces = emptyList(); status = "نشانگرهای مکان‌های اطراف پاک شدند." }, modifier = Modifier.height(44.dp), shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                Text("پاک‌کردن", style = MaterialTheme.typography.labelMedium)
            }
        }
        Button(
            onClick = {
                val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                if (fine || coarse) {
                    requestCurrentLocation(context) { point ->
                        if (point != null) {
                            currentPoint = point
                            originPoint = point
                            mapView?.controller?.animateTo(point)
                            status = "موقعیت فعلی دستگاه دریافت و به‌عنوان مبدأ ثبت شد."
                        } else status = "موقعیت فعلی دریافت نشد؛ GPS یا خدمات مکان‌یابی را بررسی کن."
                    }
                } else locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(46.dp),
            shape = RoundedCornerShape(13.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
        ) { Text("◎  موقعیت فعلی من؛ ثبت به‌عنوان مبدأ", style = MaterialTheme.typography.labelLarge) }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    val center = mapView?.mapCenter as? GeoPoint
                    if (center != null) {
                        originPoint = GeoPoint(center.latitude, center.longitude)
                        roadRoute = null
                        status = "مبدأ مسیر از مرکز فعلی نقشه ثبت شد."
                    }
                },
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
            ) { Text("ثبت مرکز نقشه به‌عنوان مبدأ", style = MaterialTheme.typography.labelMedium) }
            Button(
                onClick = {
                    val origin = originPoint
                    val destination = selectedPoint
                    if (origin != null && destination != null && !isRouting) {
                        isRouting = true
                        status = "در حال محاسبه مسیر جاده‌ای…"
                        coroutineScope.launch {
                            try {
                                val calculated = withContext(Dispatchers.IO) { fetchRoadRoute(origin, destination) }
                                roadRoute = calculated
                                val historyItem = RouteHistoryItem(
                                    GeoPoint(origin.latitude, origin.longitude),
                                    GeoPoint(destination.latitude, destination.longitude),
                                    calculated.distanceMeters,
                                    calculated.durationSeconds,
                                    System.currentTimeMillis()
                                )
                                routeHistory = (listOf(historyItem) + routeHistory.filterNot {
                                    kotlin.math.abs(it.origin.latitude - historyItem.origin.latitude) < 0.00001 &&
                                        kotlin.math.abs(it.origin.longitude - historyItem.origin.longitude) < 0.00001 &&
                                        kotlin.math.abs(it.destination.latitude - historyItem.destination.latitude) < 0.00001 &&
                                        kotlin.math.abs(it.destination.longitude - historyItem.destination.longitude) < 0.00001
                                }).take(20)
                                persistRouteHistory(context, routeHistory)
                                status = "مسیر جاده‌ای محاسبه و در سوابق مسیرها ذخیره شد؛ این مسیر خودرو است، نه مترو یا اتوبوس."
                            } catch (_: Exception) {
                                status = "سرویس محاسبه مسیر فعلاً پاسخ نداد؛ دوباره تلاش کن."
                            } finally {
                                isRouting = false
                            }
                        }
                    }
                },
                enabled = !isRouting && originPoint != null && selectedPoint != null,
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
            ) { Text(if (isRouting) "در حال محاسبه…" else "محاسبه مسیر", style = MaterialTheme.typography.labelLarge) }
        }
        roadRoute?.let { route ->
            Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Text("مسیر جاده‌ای آزمایشی", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    Text("فاصله: %.1f کیلومتر | زمان تخمینی: %d دقیقه".format(route.distanceMeters / 1000.0, (route.durationSeconds / 60.0).toInt()))
                    Text("راهنمای مرحله‌به‌مرحله مسیر خودرو:", fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                    if (route.steps.isEmpty()) {
                        Text("راهنمای جزئی برای این مسیر دریافت نشد.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        route.steps.take(8).forEachIndexed { index, step ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("${index + 1}.", color = MaterialTheme.colorScheme.primary, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                                Column(Modifier.weight(1f)) {
                                    Text(step.instruction, style = MaterialTheme.typography.bodySmall)
                                    if (step.roadName.isNotBlank()) Text(step.roadName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                }
                                if (step.distanceMeters > 0) Text(if (step.distanceMeters >= 1000) "%.1f km".format(step.distanceMeters / 1000.0) else "%d m".format(step.distanceMeters.toInt()), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (route.steps.size > 8) Text("ادامه مسیر شامل ${route.steps.size - 8} مرحله دیگر است.", style = MaterialTheme.typography.labelSmall)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val spokenSteps = route.steps.mapIndexed { index, step ->
                                    val road = if (step.roadName.isBlank()) "" else "، در خیابان ${step.roadName}"
                                    "${index + 1}. ${step.instruction}$road"
                                }.joinToString("؛ ")
                                val speechText = if (spokenSteps.isBlank()) "راهنمای صوتی برای این مسیر موجود نیست." else "راهنمای مسیر راه‌یار. $spokenSteps. به مقصد می‌رسی."
                                routeSpeaker.speak(speechText, TextToSpeech.QUEUE_FLUSH, null, "rahyar-route-guide")
                                speechMessage = "در حال پخش دستورهای مسیر؛ این پخش دستی است و راهنمای زنده هنگام حرکت نیست."
                            },
                            enabled = speechAvailable && route.steps.isNotEmpty(),
                            modifier = Modifier.weight(1f)
                        ) { Text("▶ پخش راهنمای صوتی") }
                        OutlinedButton(
                            onClick = {
                                routeSpeaker.stop()
                                speechMessage = "پخش راهنمای صوتی متوقف شد."
                            }
                        ) { Text("توقف") }
                    }
                    Text(speechMessage, style = MaterialTheme.typography.bodySmall)
                    Text("برآورد OSRM؛ ترافیک لحظه‌ای و حمل‌ونقل عمومی را شامل نمی‌شود.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (routeHistory.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("سوابق مسیرهای محاسبه‌شده", style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = {
                        routeHistory = emptyList()
                        persistRouteHistory(context, routeHistory)
                        status = "سوابق مسیرها پاک شد."
                    }) { Text("پاک‌کردن سوابق") }
                }
                Text(
                    "این فهرست مسیرهای محاسبه‌شده را نشان می‌دهد، نه سفرهای واقعاً طی‌شده.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 14.dp)
                )
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    routeHistory.forEach { item ->
                        Card(
                            modifier = Modifier.width(220.dp).clickable {
                                originPoint = GeoPoint(item.origin.latitude, item.origin.longitude)
                                selectedPoint = GeoPoint(item.destination.latitude, item.destination.longitude)
                                selectedPointName = "مقصد از سوابق مسیر"
                                roadRoute = null
                                mapView?.controller?.animateTo(item.destination)
                                status = "مبدأ و مقصد از سوابق بازیابی شدند؛ برای دریافت مسیر تازه، «محاسبه مسیر» را بزن."
                            }
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("مسیر ذخیره‌شده", style = MaterialTheme.typography.titleSmall)
                                Text("مبدأ: %.4f, %.4f".format(item.origin.latitude, item.origin.longitude), style = MaterialTheme.typography.bodySmall)
                                Text("مقصد: %.4f, %.4f".format(item.destination.latitude, item.destination.longitude), style = MaterialTheme.typography.bodySmall)
                                Text("%.1f کیلومتر • حدود %d دقیقه".format(item.distanceMeters / 1000.0, (item.durationSeconds / 60.0).toInt()), style = MaterialTheme.typography.bodySmall)
                                Text(java.text.SimpleDateFormat("yyyy/MM/dd  HH:mm", java.util.Locale.getDefault()).format(java.util.Date(item.savedAt)), style = MaterialTheme.typography.labelSmall)
                                Text("بازیابی مبدأ و مقصد ←", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
        Text(status, style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        selectedPoint?.let { point ->
            val alreadySaved = savedPlaces.any {
                kotlin.math.abs(it.point.latitude - point.latitude) < 0.00001 &&
                    kotlin.math.abs(it.point.longitude - point.longitude) < 0.00001
            }
            OutlinedButton(
                onClick = {
                    val place = NearbyPlace(selectedPointName.ifBlank { searchText.trim() }.ifBlank { "نقطه انتخاب‌شده روی نقشه" }, "مکان دلخواه", point)
                    if (!alreadySaved) {
                        savedPlaces = (savedPlaces + place).takeLast(100)
                        persistSavedPlaces(context, savedPlaces)
                        status = "مکان در فهرست ذخیره‌شده‌ها ثبت شد."
                    }
                },
                enabled = !alreadySaved,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
            ) { Text(if (alreadySaved) "★ این مکان ذخیره شده است" else "☆ ذخیره این مکان") }
        }
        if (recentPlaces.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("جست‌وجوهای اخیر", style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = {
                        recentPlaces = emptyList()
                        persistRecentPlaces(context, recentPlaces)
                        status = "تاریخچه جست‌وجو پاک شد."
                    }) { Text("پاک‌کردن تاریخچه") }
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    recentPlaces.forEach { place ->
                        Card(
                            modifier = Modifier.width(190.dp).clickable {
                                selectedPoint = place.point
                                selectedPointName = place.name
                                roadRoute = null
                                status = "«${place.name}» از تاریخچه انتخاب شد."
                            }
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(place.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                Text("انتخاب مقصد از جست‌وجوهای اخیر", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
        if (savedPlaces.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                Text("مکان‌های ذخیره‌شده", style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    savedPlaces.forEachIndexed { index, place ->
                        Card(modifier = Modifier.width(190.dp)) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(place.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                Text(place.category, style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = {
                                        selectedPoint = place.point
                                        selectedPointName = place.name
                                        roadRoute = null
                                        status = "«${place.name}» به‌عنوان مقصد انتخاب شد."
                                    }) { Text("انتخاب") }
                                    TextButton(onClick = {
                                        savedPlaces = savedPlaces.toMutableList().also { it.removeAt(index) }
                                        persistSavedPlaces(context, savedPlaces)
                                        status = "مکان از فهرست ذخیره‌شده‌ها حذف شد."
                                    }) { Text("حذف") }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (nearbyPlaces.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                Text(
                    "مکان‌های پیدا‌شده؛ برای انتخاب مقصد لمس کن",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                )
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    nearbyPlaces.forEach { place ->
                        Card(
                            modifier = Modifier.width(190.dp).clickable {
                                selectedPoint = place.point
                                selectedPointName = place.name
                                roadRoute = null
                                status = "«${place.name}» به‌عنوان مقصد انتخاب شد."
                                mapView?.controller?.animateTo(place.point)
                            },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(place.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                Text(place.category, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                Text("انتخاب به‌عنوان مقصد ←", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { ctx ->
                Configuration.getInstance().userAgentValue = "RahYar-Android"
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
                                selectedPointName = "نقطه انتخاب‌شده روی نقشه"
                                roadRoute = null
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
                map.overlays.removeAll { it is Marker || it is Polyline }
                roadRoute?.let { route ->
                    map.overlays.add(Polyline(map).apply {
                        setPoints(route.points)
                        outlinePaint.strokeWidth = 8f
                    })
                }
                currentPoint?.let { point ->
                    map.overlays.add(Marker(map).apply {
                        position = point
                        title = "موقعیت فعلی من"
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    })
                }
                selectedPoint?.let { point ->
                    map.overlays.add(Marker(map).apply {
                        position = point
                        title = "مقصد انتخاب‌شده"
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    })
                }
                nearbyPlaces.forEach { place ->
                    map.overlays.add(Marker(map).apply {
                        position = place.point
                        title = place.name
                        snippet = place.category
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
                    Text("مختصات نقطه انتخاب‌شده: %.5f, %.5f".format(point.latitude, point.longitude))
                    Text("برای محاسبه مسیر جاده‌ای، ابتدا مبدأ را مشخص کن و سپس دکمه «محاسبه مسیر» را بزن.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}


private const val ROUTE_HISTORY_PREFS = "rahyar_route_history"
private const val ROUTE_HISTORY_KEY = "items"

private fun loadRouteHistory(context: android.content.Context): List<RouteHistoryItem> {
    return try {
        val raw = context.getSharedPreferences(ROUTE_HISTORY_PREFS, android.content.Context.MODE_PRIVATE)
            .getString(ROUTE_HISTORY_KEY, "[]") ?: "[]"
        val array = JSONArray(raw)
        buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val olat = item.optDouble("olat", Double.NaN)
                val olon = item.optDouble("olon", Double.NaN)
                val dlat = item.optDouble("dlat", Double.NaN)
                val dlon = item.optDouble("dlon", Double.NaN)
                if (olat.isFinite() && olon.isFinite() && dlat.isFinite() && dlon.isFinite()) {
                    add(RouteHistoryItem(
                        GeoPoint(olat, olon), GeoPoint(dlat, dlon),
                        item.optDouble("distance", 0.0), item.optDouble("duration", 0.0),
                        item.optLong("savedAt", 0L)
                    ))
                }
            }
        }
    } catch (_: Exception) { emptyList() }
}

private fun persistRouteHistory(context: android.content.Context, items: List<RouteHistoryItem>) {
    val array = JSONArray()
    items.take(20).forEach { item ->
        array.put(JSONObject().apply {
            put("olat", item.origin.latitude)
            put("olon", item.origin.longitude)
            put("dlat", item.destination.latitude)
            put("dlon", item.destination.longitude)
            put("distance", item.distanceMeters)
            put("duration", item.durationSeconds)
            put("savedAt", item.savedAt)
        })
    }
    context.getSharedPreferences(ROUTE_HISTORY_PREFS, android.content.Context.MODE_PRIVATE)
        .edit().putString(ROUTE_HISTORY_KEY, array.toString()).apply()
}

private const val SAVED_PLACES_PREFS = "rahyar_saved_places"
private const val SAVED_PLACES_KEY = "items"

private fun loadSavedPlaces(context: android.content.Context): List<NearbyPlace> {
    return try {
        val raw = context.getSharedPreferences(SAVED_PLACES_PREFS, android.content.Context.MODE_PRIVATE)
            .getString(SAVED_PLACES_KEY, "[]") ?: "[]"
        val array = JSONArray(raw)
        buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val lat = item.optDouble("lat", Double.NaN)
                val lon = item.optDouble("lon", Double.NaN)
                if (lat.isFinite() && lon.isFinite()) {
                    add(NearbyPlace(
                        item.optString("name", "مکان ذخیره‌شده"),
                        item.optString("category", "مکان دلخواه"),
                        GeoPoint(lat, lon)
                    ))
                }
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun persistSavedPlaces(context: android.content.Context, places: List<NearbyPlace>) {
    val array = JSONArray()
    places.forEach { place ->
        array.put(JSONObject().apply {
            put("name", place.name)
            put("category", place.category)
            put("lat", place.point.latitude)
            put("lon", place.point.longitude)
        })
    }
    context.getSharedPreferences(SAVED_PLACES_PREFS, android.content.Context.MODE_PRIVATE)
        .edit().putString(SAVED_PLACES_KEY, array.toString()).apply()
}

private const val RECENT_PLACES_KEY = "recent_items"

private fun loadRecentPlaces(context: android.content.Context): List<NearbyPlace> =
    loadPlaceList(context, RECENT_PLACES_KEY)

private fun persistRecentPlaces(context: android.content.Context, places: List<NearbyPlace>) =
    persistPlaceList(context, RECENT_PLACES_KEY, places.take(20))

private fun loadPlaceList(context: android.content.Context, key: String): List<NearbyPlace> {
    return try {
        val raw = context.getSharedPreferences(SAVED_PLACES_PREFS, android.content.Context.MODE_PRIVATE)
            .getString(key, "[]") ?: "[]"
        val array = JSONArray(raw)
        buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val lat = item.optDouble("lat", Double.NaN)
                val lon = item.optDouble("lon", Double.NaN)
                if (lat.isFinite() && lon.isFinite()) add(
                    NearbyPlace(item.optString("name", "مکان"), item.optString("category", "مکان"), GeoPoint(lat, lon))
                )
            }
        }
    } catch (_: Exception) { emptyList() }
}

private fun persistPlaceList(context: android.content.Context, key: String, places: List<NearbyPlace>) {
    val array = JSONArray()
    places.forEach { place ->
        array.put(JSONObject().apply {
            put("name", place.name)
            put("category", place.category)
            put("lat", place.point.latitude)
            put("lon", place.point.longitude)
        })
    }
    context.getSharedPreferences(SAVED_PLACES_PREFS, android.content.Context.MODE_PRIVATE)
        .edit().putString(key, array.toString()).apply()
}

private fun fetchNearbyPlaces(latitude: Double, longitude: Double, category: PlaceCategory): List<NearbyPlace> {
    val filters = if (category.filter.isBlank()) {
        listOf(
            """["amenity"~"cafe|restaurant|pharmacy"]""",
            """["tourism"~"museum|attraction|gallery"]""",
            """["public_transport"~"station|stop_position"]"""
        )
    } else listOf(category.filter)
    val selectors = filters.joinToString("\n") { "nwr(around:1200,$latitude,$longitude)$it;" }
    val query = """
        [out:json][timeout:20];
        (
          $selectors
        );
        out center tags 60;
    """.trimIndent()
    val connection = (URL("https://overpass-api.de/api/interpreter").openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 12000
        readTimeout = 25000
        doOutput = true
        setRequestProperty("User-Agent", "RahYar-Android/0.1")
        setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
    }
    try {
        connection.outputStream.use { output ->
            val body = "data=" + URLEncoder.encode(query, "UTF-8")
            output.write(body.toByteArray(Charsets.UTF_8))
        }
        if (connection.responseCode !in 200..299) throw IllegalStateException("Overpass HTTP ${connection.responseCode}")
        val json = connection.inputStream.bufferedReader().use { it.readText() }
        val elements = JSONObject(json).optJSONArray("elements") ?: return emptyList()
        val results = mutableListOf<NearbyPlace>()
        for (index in 0 until elements.length()) {
            val item = elements.optJSONObject(index) ?: continue
            val tags = item.optJSONObject("tags") ?: JSONObject()
            val lat = if (item.has("lat")) item.optDouble("lat") else item.optJSONObject("center")?.optDouble("lat") ?: Double.NaN
            val lon = if (item.has("lon")) item.optDouble("lon") else item.optJSONObject("center")?.optDouble("lon") ?: Double.NaN
            if (!lat.isFinite() || !lon.isFinite()) continue
            val name = tags.optString("name").takeIf { it.isNotBlank() }
                ?: tags.optString("brand").takeIf { it.isNotBlank() }
                ?: category.fallback
            val kind = tags.optString("amenity").ifBlank {
                tags.optString("tourism").ifBlank { tags.optString("public_transport").ifBlank { category.fallback } }
            }
            results.add(NearbyPlace(name, kind, GeoPoint(lat, lon)))
        }
        return results.distinctBy { "${it.name}:${it.point.latitude}:${it.point.longitude}" }.take(60)
    } finally {
        connection.disconnect()
    }
}

private fun fetchRoadRoute(origin: GeoPoint, destination: GeoPoint): RoadRoute {
    val url = "https://router.project-osrm.org/route/v1/driving/" +
        "${origin.longitude},${origin.latitude};${destination.longitude},${destination.latitude}?overview=full&geometries=geojson&steps=true"
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 12000
        readTimeout = 25000
        setRequestProperty("User-Agent", "RahYar-Android/0.1")
    }
    try {
        if (connection.responseCode !in 200..299) throw IllegalStateException("OSRM HTTP ${connection.responseCode}")
        val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        if (json.optString("code") != "Ok") throw IllegalStateException("OSRM route unavailable")
        val route = json.optJSONArray("routes")?.optJSONObject(0) ?: throw IllegalStateException("No route returned")
        val coordinates = route.optJSONObject("geometry")?.optJSONArray("coordinates") ?: throw IllegalStateException("No route geometry")
        val points = buildList {
            for (index in 0 until coordinates.length()) {
                val pair = coordinates.optJSONArray(index) ?: continue
                if (pair.length() >= 2) add(GeoPoint(pair.optDouble(1), pair.optDouble(0)))
            }
        }
        if (points.isEmpty()) throw IllegalStateException("Empty route geometry")
        val steps = buildList {
            val legs = route.optJSONArray("legs") ?: JSONArray()
            for (legIndex in 0 until legs.length()) {
                val leg = legs.optJSONObject(legIndex) ?: continue
                val legSteps = leg.optJSONArray("steps") ?: JSONArray()
                for (stepIndex in 0 until legSteps.length()) {
                    val step = legSteps.optJSONObject(stepIndex) ?: continue
                    val maneuver = step.optJSONObject("maneuver") ?: JSONObject()
                    val instruction = describeManeuver(maneuver.optString("type"), maneuver.optString("modifier"))
                    if (instruction.isNotBlank()) add(RouteStep(instruction, step.optString("name"), step.optDouble("distance", 0.0)))
                }
            }
        }
        return RoadRoute(points, route.optDouble("distance"), route.optDouble("duration"), steps)
    } finally {
        connection.disconnect()
    }
}

private fun describeManeuver(type: String, modifier: String): String {
    val direction = when (modifier) {
        "left" -> "به چپ بپیچ"
        "slight left" -> "کمی به چپ متمایل شو"
        "sharp left" -> "به‌شدت به چپ بپیچ"
        "right" -> "به راست بپیچ"
        "slight right" -> "کمی به راست متمایل شو"
        "sharp right" -> "به‌شدت به راست بپیچ"
        "straight" -> "مستقیم ادامه بده"
        "uturn" -> "دور بزن"
        else -> ""
    }
    return when (type) {
        "depart" -> "حرکت را آغاز کن"
        "arrive" -> "به مقصد می‌رسی"
        "turn" -> direction.ifBlank { "تغییر مسیر بده" }
        "continue" -> direction.ifBlank { "مسیر را ادامه بده" }
        "merge" -> "به مسیر اصلی ملحق شو"
        "on ramp" -> "وارد رمپ شو"
        "off ramp" -> "از رمپ خارج شو"
        "fork" -> if (direction.isBlank()) "در دوراهی مسیر را دنبال کن" else "در دوراهی $direction"
        "end of road" -> if (direction.isBlank()) "در انتهای خیابان تغییر مسیر بده" else "در انتهای خیابان $direction"
        "roundabout", "rotary" -> if (direction.isBlank()) "وارد میدان شو و خروجی مشخص‌شده را دنبال کن" else "در میدان $direction"
        "roundabout turn" -> "در میدان از خروجی مشخص‌شده خارج شو"
        "notification" -> "به مسیر توجه کن"
        else -> direction.ifBlank { "مسیر را ادامه بده" }
    }
}

@Suppress("MissingPermission")
private fun requestCurrentLocation(context: android.content.Context, onResult: (GeoPoint?) -> Unit) {
    val manager = context.getSystemService(android.content.Context.LOCATION_SERVICE) as LocationManager
    val mainHandler = Handler(Looper.getMainLooper())
    val completed = AtomicBoolean(false)
    var cachedLocation: Location? = null
    var listener: LocationListener? = null

    fun finish(location: Location?) {
        if (!completed.compareAndSet(false, true)) return
        mainHandler.removeCallbacksAndMessages(null)
        listener?.let { manager.removeUpdates(it) }
        onResult(location?.let { GeoPoint(it.latitude, it.longitude) })
    }

    try {
        val enabledProviders = manager.getProviders(true)
        val provider = when {
            LocationManager.GPS_PROVIDER in enabledProviders -> LocationManager.GPS_PROVIDER
            LocationManager.NETWORK_PROVIDER in enabledProviders -> LocationManager.NETWORK_PROVIDER
            else -> null
        }
        if (provider == null) {
            finish(null)
            return
        }

        cachedLocation = enabledProviders.mapNotNull { name ->
            try { manager.getLastKnownLocation(name) } catch (_: Exception) { null }
        }.maxByOrNull { it.elapsedRealtimeNanos }

        val cached = cachedLocation
        if (cached != null &&
            SystemClock.elapsedRealtimeNanos() - cached.elapsedRealtimeNanos < 120_000_000_000L
        ) {
            finish(cached)
            return
        }

        val locationListener = object : LocationListener {
            override fun onLocationChanged(location: Location) = finish(location)
            @Deprecated("Deprecated in Android")
            override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
        }
        listener = locationListener
        manager.requestLocationUpdates(provider, 0L, 0f, locationListener, Looper.getMainLooper())

        // Do not leave GPS/network listeners running indefinitely.
        mainHandler.postDelayed({ finish(null) }, 15_000L)
    } catch (_: SecurityException) {
        finish(null)
    } catch (_: Exception) {
        finish(null)
    }
}
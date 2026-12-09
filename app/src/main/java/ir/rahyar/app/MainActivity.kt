package ir.rahyar.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import org.json.JSONArray

private val Navy = Color(0xFF102A43)
private val NavyLight = Color(0xFF1E4965)
private val Teal = Color(0xFF16A6A1)
private val Pale = Color(0xFFF2F6F9)
private val Ink = Color(0xFF243B53)
private val Muted = Color(0xFF6B8192)
private val Gold = Color(0xFFE7B65A)

private data class SavedPlaceEntry(val name: String, val latitude: Double, val longitude: Double)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                RahYarApp()
            }
        }
    }
}

@Composable
private fun RahYarApp() {
    var destination by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("همسفر") }
    var tab by remember { mutableIntStateOf(0) }
    var mapCategory by remember { mutableStateOf("همه") }
    var selectedSavedPlace by remember { mutableStateOf<SavedPlaceEntry?>(null) }
    var discoverNearbyOnMap by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(listOf<String>()) }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Navy, secondary = Teal, background = Pale,
            surface = Color.White, onSurface = Ink
        )
    ) {
        Scaffold(
            containerColor = Pale,
            bottomBar = {
                NavigationBar(
                    containerColor = Color.White,
                    tonalElevation = 8.dp,
                    windowInsets = NavigationBarDefaults.windowInsets
                ) {
                    val labels = listOf("خانه", "نقشه", "مترو", "علاقه‌مندی", "رزروها", "حساب من")
                    val icons = listOf("⌂", "⌖", "🚇", "♡", "▣", "●")
                    labels.forEachIndexed { index, label ->
                        NavigationBarItem(
                            selected = tab == index,
                            onClick = { if (index == 1 && tab != 3) selectedSavedPlace = null; tab = index },
                            icon = {
                                Box(
                                    Modifier
                                        .clip(CircleShape)
                                        .background(if (tab == index) Teal.copy(alpha = 0.14f) else Color.Transparent)
                                        .padding(horizontal = 11.dp, vertical = 5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(icons[index], fontSize = 23.sp, color = if (tab == index) Teal else Muted, fontWeight = FontWeight.Bold)
                                }
                            },
                            label = { Text(label, fontSize = 10.sp, fontWeight = if (tab == index) FontWeight.Bold else FontWeight.Normal) },
                            alwaysShowLabel = true,
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = Color.Transparent,
                                selectedIconColor = Teal,
                                selectedTextColor = Navy,
                                unselectedTextColor = Muted
                            )
                        )
                    }
                }
            }
        ) { padding ->
            when (tab) {
                0 -> HomeDashboard(
                    padding = padding,
                    destination = destination,
                    onDestinationChange = { destination = it },
                    mode = mode,
                    onModeChange = { mode = it },
                    onFindRoute = { selectedSavedPlace = null; mapCategory = "همه"; tab = 1 },
                    onDiscoverNearby = { selectedSavedPlace = null; mapCategory = "همه"; discoverNearbyOnMap = true; tab = 1 },
                    onOpenAttractions = { selectedSavedPlace = null; mapCategory = "موزه و جاذبه"; tab = 1 },
                    onOpenMetro = { tab = 2 }
                )
                1 -> RahYarMapScreen(
                    initialSearch = if (selectedSavedPlace == null) destination else "",
                    initialCategory = mapCategory,
                    initialLatitude = selectedSavedPlace?.latitude,
                    initialLongitude = selectedSavedPlace?.longitude,
                    initialPlaceName = selectedSavedPlace?.name.orEmpty(),
                    initialDiscoverNearby = discoverNearbyOnMap,
                    onDiscoverNearbyHandled = { discoverNearbyOnMap = false }
                )
                2 -> MetroGuideScreen(padding)
                3 -> SavedPlacesPage(padding, onOpenPlace = { place ->
                    selectedSavedPlace = place
                    destination = ""
                    tab = 1
                })
                4 -> SimplePage(padding, "رزروهای من", "رزرو میز، بلیت جاذبه‌ها و رویدادها پس از اتصال امن به ارائه‌دهندگان نمایش داده می‌شود.", "▣")
                else -> SimplePage(padding, "حساب کاربری", "مدیریت حریم خصوصی، اعلان‌ها، دسترسی مکان و تنظیمات برنامه.", "●")
            }
        }
    }
}

@Composable
private fun HomeDashboard(
    padding: PaddingValues,
    destination: String,
    onDestinationChange: (String) -> Unit,
    mode: String,
    onModeChange: (String) -> Unit,
    onFindRoute: () -> Unit,
    onDiscoverNearby: () -> Unit,
    onOpenAttractions: () -> Unit,
    onOpenMetro: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Branded hero header
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.horizontalGradient(listOf(Navy, NavyLight)))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(54.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
                        Text("✦", color = Gold, fontSize = 31.sp, fontWeight = FontWeight.Bold)
                    }
                    Column {
                        Text("راه‌یار", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.ExtraBold)
                        Text("همراه هوشمند سفرهای تو", color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp)
                    }
                }
                Surface(color = Color.White.copy(alpha = 0.12f), shape = RoundedCornerShape(50)) {
                    Text("نسخه آزمایشی", color = Color.White, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp))
                }
            }
            Text("هر مسیر، یک تجربه تازه", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text("از رفت‌وآمد روزانه تا کشف شهرهای تازه، قدم‌به‌قدم همراهت هستیم.", color = Color.White.copy(alpha = 0.82f), fontSize = 13.sp, lineHeight = 21.sp)
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Color.White.copy(alpha = 0.12f)).padding(4.dp)) {
                listOf("همسفر", "گردشگر").forEach { item ->
                    Box(
                        Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                            .background(if (mode == item) Color.White else Color.Transparent)
                            .clickable { onModeChange(item) }.padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(item, color = if (mode == item) Navy else Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }

        // Route planner
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Teal.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                        Text("➤", color = Teal, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                    Column {
                        Text("از کجا به کجا؟", color = Navy, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("مقصدت را وارد کن تا روی نقشه بررسی کنیم.", color = Muted, fontSize = 11.sp)
                    }
                }
                OutlinedTextField(
                    value = "موقعیت فعلی من",
                    onValueChange = {},
                    readOnly = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    leadingIcon = { Text("◎", fontSize = 22.sp, color = Teal) },
                    label = { Text("مبدأ") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = destination,
                    onValueChange = onDestinationChange,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    leadingIcon = { Text("⌖", fontSize = 22.sp, color = Teal) },
                    label = { Text("مقصد یا نام مکان") },
                    placeholder = { Text("مثلاً: میدان آزادی، برج میلاد…") },
                    singleLine = true
                )
                Button(
                    onClick = onFindRoute,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Teal)
                ) {
                    Text("نمایش روی نقشه و مسیریابی", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    Text("←", fontSize = 20.sp)
                }
                Text("زمان و مسیر پس از دریافت اطلاعات واقعی محاسبه می‌شود؛ مسیر نمونه یا ساختگی نمایش نمی‌دهیم.", color = Muted, fontSize = 10.sp, lineHeight = 16.sp)
            }
        }

        Text("دسترسی سریع", color = Navy, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickTile("نقشه زنده", "⌖", "جست‌وجو و مسیر", Modifier.weight(1f), onFindRoute)
            QuickTile("کشف اطراف", "✧", "مکان‌های نزدیک", Modifier.weight(1f), onDiscoverNearby)
            QuickTile("راهنمای سفر", "✦", "دیدنی‌های شهر", Modifier.weight(1f), onOpenAttractions)
        }

        Text("روش‌های جابه‌جایی", color = Navy, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        val transport = listOf(
            "🚇" to "مترو", "🚌" to "اتوبوس", "🚍" to "BRT",
            "🚕" to "تاکسی", "🚶" to "پیاده", "🚲" to "دوچرخه"
        )
        transport.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (icon, title) ->
                    Surface(
                        Modifier.weight(1f).then(if (title == "مترو") Modifier.clickable(onClick = onOpenMetro) else Modifier),
                        color = Color.White,
                        shape = RoundedCornerShape(17.dp),
                        shadowElevation = 1.dp
                    ) {
                        Column(Modifier.padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(icon, fontSize = 27.sp)
                            Text(title, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            if (title != "مترو") Text("به‌زودی", color = Muted, fontSize = 9.sp)
                        }
                    }
                }
            }
        }

        Column(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("«بسیار سفر باید تا پخته شود خامی»", color = Navy, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text("راه‌یار؛ راه را پیدا کن، تجربه را زندگی کن.", color = Muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun QuickTile(title: String, icon: String, subtitle: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.height(112.dp).clickable(onClick = onClick),
        color = Color.White,
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 1.dp
    ) {
        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Teal.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Text(icon, color = Teal, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            Text(title, color = Navy, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(subtitle, color = Muted, fontSize = 9.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun SimplePage(padding: PaddingValues, title: String, description: String, icon: String) {
    Column(
        Modifier.fillMaxSize().padding(padding).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(Modifier.size(58.dp).clip(RoundedCornerShape(19.dp)).background(Teal.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Text(icon, color = Teal, fontSize = 31.sp, fontWeight = FontWeight.Bold)
        }
        Text(title, color = Navy, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
        Text(description, color = Ink, fontSize = 14.sp, lineHeight = 24.sp)
        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(20.dp)) {
            Text("این بخش در نسخه‌های بعدی با اتصال به سرویس‌های واقعی تکمیل می‌شود.", Modifier.padding(17.dp), color = Muted, fontSize = 12.sp, lineHeight = 20.sp)
        }
    }
}


@Composable
private fun SavedPlacesPage(padding: PaddingValues, onOpenPlace: (SavedPlaceEntry) -> Unit) {
    val context = LocalContext.current
    var places by remember { mutableStateOf(readSavedPlaces(context)) }
    Column(
        Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("علاقه‌مندی‌های من", color = Navy, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Text("مکان‌هایی که از نقشه ذخیره کرده‌ای، اینجا می‌بینی.", color = Muted, fontSize = 12.sp)
        if (places.isEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("♡", color = Teal, fontSize = 38.sp)
                    Text("هنوز مکانی ذخیره نکرده‌ای", color = Navy, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("به نقشه برو، یک مکان را جست‌وجو کن و دکمه ذخیره را بزن.", color = Muted, fontSize = 11.sp, textAlign = TextAlign.Center)
                }
            }
        } else {
            places.forEach { place ->
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(17.dp)) {
                    Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(Teal.copy(alpha = .12f)), contentAlignment = Alignment.Center) {
                            Text("⌖", color = Teal, fontSize = 23.sp)
                        }
                        Text(place.name, Modifier.weight(1f), color = Navy, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                        TextButton(onClick = { onOpenPlace(place) }) { Text("نمایش روی نقشه") }
                    }
                }
            }
            OutlinedButton(onClick = { places = readSavedPlaces(context) }, modifier = Modifier.fillMaxWidth()) {
                Text("به‌روزرسانی فهرست")
            }
        }
    }
}

private fun readSavedPlaces(context: android.content.Context): List<SavedPlaceEntry> {
    return try {
        val raw = context.getSharedPreferences("rahyar_saved_places", android.content.Context.MODE_PRIVATE)
            .getString("items", "[]") ?: "[]"
        val array = JSONArray(raw)
        buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val name = item.optString("name").trim()
                val latitude = item.optDouble("lat", Double.NaN)
                val longitude = item.optDouble("lon", Double.NaN)
                if (name.isNotBlank() && latitude.isFinite() && longitude.isFinite()) {
                    add(SavedPlaceEntry(name, latitude, longitude))
                }
            }
        }.distinctBy { "${it.latitude}:${it.longitude}" }
    } catch (_: Exception) { emptyList() }
}

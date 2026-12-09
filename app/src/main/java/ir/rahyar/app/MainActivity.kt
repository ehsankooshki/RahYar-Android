package ir.rahyar.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

private val Navy = Color(0xFF102A43)
private val Teal = Color(0xFF16A6A1)
private val Pale = Color(0xFFF3F7FA)
private val Ink = Color(0xFF243B53)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { RahYarApp() } }
    }
}

@Composable
private fun RahYarApp() {
    val context = LocalContext.current
    var origin by remember { mutableStateOf("موقعیت فعلی من") }
    var destination by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("همسفر") }
    var message by remember { mutableStateOf("برای دریافت موقعیت، دکمه زیر را بزن.") }
    var showRoutes by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(listOf<String>()) }
    var tab by remember { mutableStateOf(0) }

    fun loadLastLocation() {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) { message = "دسترسی مکان داده نشده است."; return }
        try {
            val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            var best: Location? = null
            manager.getProviders(true).forEach { provider ->
                val candidate = manager.getLastKnownLocation(provider)
                if (candidate != null && (best == null || candidate.accuracy < best!!.accuracy)) best = candidate
            }
            if (best != null) {
                origin = "موقعیت من: %.5f, %.5f".format(best!!.latitude, best!!.longitude)
                message = "آخرین موقعیت ذخیره‌شده دستگاه دریافت شد."
            } else message = "موقعیت قبلی در دسترس نیست؛ GPS را روشن کن و دوباره تلاش کن."
        } catch (_: SecurityException) { message = "برای دریافت موقعیت، اجازه مکان لازم است." }
        catch (_: Exception) { message = "دریافت موقعیت فعلاً ممکن نشد." }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result[Manifest.permission.ACCESS_FINE_LOCATION] == true || result[Manifest.permission.ACCESS_COARSE_LOCATION] == true) loadLastLocation()
        else message = "بدون اجازه تو، راه‌یار به موقعیت مکانی دسترسی پیدا نمی‌کند."
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = Navy, secondary = Teal, background = Pale)) {
        Scaffold(containerColor = Pale, bottomBar = {
            NavigationBar(containerColor = Color.White) {
                listOf("خانه", "نقشه", "علاقه‌مندی‌ها", "رزروهای من", "حساب من").forEachIndexed { index, label ->
                    NavigationBarItem(selected = tab == index, onClick = { tab = index }, icon = { Text(listOf("⌂", "⌖", "♡", "▣", "☻")[index]) }, label = { Text(label, fontSize = 10.sp) })
                }
            }
        }) { padding ->
            when (tab) {
                0 -> Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column { Text("راه‌یار", color = Navy, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold); Text("همراه هوشمند سفرهای تو", color = Ink) }
                        Text("RY", color = Color.White, modifier = Modifier.background(Navy, RoundedCornerShape(12.dp)).padding(14.dp), fontWeight = FontWeight.Bold)
                    }
                    Row(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(14.dp)).padding(5.dp)) {
                        listOf("همسفر", "گردشگر").forEach { item ->
                            Button(onClick = { mode = item }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = if (mode == item) Navy else Color.White, contentColor = if (mode == item) Color.White else Navy)) { Text(item) }
                        }
                    }
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("کجا می‌خواهی بروی؟", color = Navy, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            OutlinedTextField(origin, { origin = it; showRoutes = false }, Modifier.fillMaxWidth(), label = { Text("مبدأ") }, singleLine = true)
                            OutlinedButton(onClick = {
                                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                if (granted) loadLastLocation() else permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                            }, modifier = Modifier.fillMaxWidth()) { Text("◎ استفاده از موقعیت فعلی من") }
                            Text(message, color = Color.Gray, fontSize = 11.sp)
                            OutlinedTextField(destination, { destination = it; showRoutes = false }, Modifier.fillMaxWidth(), label = { Text("مقصد را جست‌وجو کن") }, singleLine = true)
                            Button(onClick = { showRoutes = destination.isNotBlank() }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Teal)) { Text("پیدا کردن بهترین مسیر") }
                            Text("مسیریابی و زمان‌ها هنوز به داده زنده متصل نیستند.", color = Color.Gray, fontSize = 11.sp)
                        }
                    }
                    if (showRoutes) {
                        Text("مسیرهای نمونه", color = Navy, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        listOf("مترو + پیاده‌روی", "اتوبوس").forEach { route ->
                            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("$route — زمان و هزینه آزمایشی", color = Ink, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { val item = "$origin ← $destination | $route"; if (item !in saved) saved = saved + item }) { Text("ذخیره") }
                                }
                            }
                        }
                    }
                    Text("روش‌های جابه‌جایی", color = Navy, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    listOf("🚇 مترو", "🚌 اتوبوس", "🚍 BRT", "🚕 تاکسی", "🚶 پیاده", "🚲 دوچرخه").chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { item -> Surface(Modifier.weight(1f), color = Color.White, shape = RoundedCornerShape(12.dp)) { Text(item, Modifier.padding(14.dp), color = Navy) } }
                        }
                    }
                    if (mode == "گردشگر") Text("جاذبه‌ها، کافه‌ها، رستوران‌ها و رویدادها در بخش گردشگری اضافه خواهند شد.", color = Ink)
                    Text("«بسیار سفر باید تا پخته شود خامی»", color = Navy)
                }
                1 -> RahYarMapScreen()
                2 -> Column(Modifier.fillMaxSize().padding(padding).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("علاقه‌مندی‌ها", color = Navy, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    if (saved.isEmpty()) Text("هنوز مسیری ذخیره نکرده‌ای.", color = Ink)
                    saved.forEach { item -> Card { Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) { Text(item, Modifier.weight(1f)); TextButton(onClick = { saved = saved - item }) { Text("حذف") } } } }
                }
                3 -> InfoPage(padding, "رزروهای من", "رزرو میز و خرید بلیت پس از اتصال به ارائه‌دهندگان معتبر فعال می‌شود.")
                else -> InfoPage(padding, "حساب کاربری", "تنظیمات اعلان‌ها، حریم خصوصی و دسترسی مکان در این بخش قرار می‌گیرد.")
            }
        }
    }
}

@Composable
private fun InfoPage(padding: PaddingValues, title: String, description: String) {
    Column(Modifier.fillMaxSize().padding(padding).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, color = Navy, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(description, color = Ink, fontSize = 15.sp, lineHeight = 24.sp)
        Text("در حال توسعه", color = Teal, fontWeight = FontWeight.Bold)
    }
}

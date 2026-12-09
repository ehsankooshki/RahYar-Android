package ir.rahyar.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Navy = Color(0xFF102A43)
private val Teal = Color(0xFF16A6A1)
private val Pale = Color(0xFFF3F7FA)
private val Ink = Color(0xFF243B53)

private enum class AppTab(val title: String, val symbol: String) {
    HOME("خانه", "⌂"),
    SAVED("علاقه‌مندی‌ها", "♡"),
    BOOKINGS("رزروهای من", "▣"),
    ACCOUNT("حساب من", "☻")
}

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
    var mode by remember { mutableStateOf("همسفر") }
    var origin by remember { mutableStateOf("موقعیت فعلی من") }
    var destination by remember { mutableStateOf("") }
    var showRoutes by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(AppTab.HOME) }
    var savedRoutes by remember { mutableStateOf(listOf<String>()) }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Navy,
            secondary = Teal,
            background = Pale,
            surface = Color.White
        )
    ) {
        Scaffold(
            containerColor = Pale,
            bottomBar = {
                NavigationBar(containerColor = Color.White) {
                    AppTab.values().forEach { tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            icon = { Text(tab.symbol, fontSize = 20.sp) },
                            label = { Text(tab.title, fontSize = 10.sp) }
                        )
                    }
                }
            }
        ) { padding ->
            when (selectedTab) {
                AppTab.HOME -> HomeScreen(
                    modifier = Modifier.padding(padding),
                    mode = mode,
                    onModeChange = { mode = it; showRoutes = false },
                    origin = origin,
                    onOriginChange = { origin = it; showRoutes = false },
                    destination = destination,
                    onDestinationChange = { destination = it; showRoutes = false },
                    showRoutes = showRoutes,
                    onSearch = { showRoutes = destination.isNotBlank() },
                    savedRoutes = savedRoutes,
                    onSaveRoute = { route -> if (route !in savedRoutes) savedRoutes = savedRoutes + route }
                )
                AppTab.SAVED -> SimpleListScreen(
                    modifier = Modifier.padding(padding),
                    title = "مقصدها و مسیرهای ذخیره‌شده",
                    emptyText = "هنوز مسیری ذخیره نکرده‌ای.",
                    items = savedRoutes,
                    onRemove = { item -> savedRoutes = savedRoutes - item }
                )
                AppTab.BOOKINGS -> InfoScreen(
                    modifier = Modifier.padding(padding),
                    title = "رزروهای من",
                    description = "رزرو میز، بلیت جاذبه‌ها و رویدادها در نقشه راه‌یار قرار دارد. پس از اتصال به ارائه‌دهندگان معتبر، رزروهای قطعی و کدهای پیگیری در این بخش نمایش داده می‌شوند.",
                    badge = "به‌زودی"
                )
                AppTab.ACCOUNT -> InfoScreen(
                    modifier = Modifier.padding(padding),
                    title = "حساب کاربری",
                    description = "تنظیمات حالت همسفر و گردشگر، زبان، اعلان‌ها، حریم خصوصی و دسترسی مکان در این بخش مدیریت خواهند شد.",
                    badge = "نسخه آزمایشی"
                )
            }
        }
    }
}

@Composable
private fun HomeScreen(
    modifier: Modifier,
    mode: String,
    onModeChange: (String) -> Unit,
    origin: String,
    onOriginChange: (String) -> Unit,
    destination: String,
    onDestinationChange: (String) -> Unit,
    showRoutes: Boolean,
    onSearch: () -> Unit,
    savedRoutes: List<String>,
    onSaveRoute: (String) -> Unit
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Header()
        ModeSelector(mode = mode, onModeChange = onModeChange)
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(22.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("کجا می‌خواهی بروی؟", color = Navy, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = origin, onValueChange = onOriginChange,
                    modifier = Modifier.fillMaxWidth(), label = { Text("مبدأ") },
                    singleLine = true, shape = RoundedCornerShape(14.dp)
                )
                OutlinedTextField(
                    value = destination, onValueChange = onDestinationChange,
                    modifier = Modifier.fillMaxWidth(), label = { Text("مقصد را جست‌وجو کن") },
                    singleLine = true, shape = RoundedCornerShape(14.dp)
                )
                Button(
                    onClick = onSearch,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Teal)
                ) {
                    Text("پیدا کردن بهترین مسیر", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Text("در این نسخه، جست‌وجو نمایشی است و هنوز به نقشه و داده زنده متصل نشده.", color = Color.Gray, fontSize = 11.sp)
            }
        }

        if (showRoutes) {
            Text("گزینه‌های نمونه برای مسیر", color = Navy, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            RouteCard("سریع‌ترین مسیر", "مترو + پیاده‌روی", "حدود ۲۵ دقیقه", "هزینه نمونه: ۱۵٬۰۰۰ تومان", onSave = { onSaveRoute("$origin ← $destination | مترو + پیاده‌روی") }, isSaved = savedRoutes.contains("$origin ← $destination | مترو + پیاده‌روی"))
            RouteCard("اقتصادی‌ترین مسیر", "اتوبوس", "حدود ۴۰ دقیقه", "هزینه نمونه: ۸٬۰۰۰ تومان", onSave = { onSaveRoute("$origin ← $destination | اتوبوس") }, isSaved = savedRoutes.contains("$origin ← $destination | اتوبوس"))
            Text("زمان و هزینه بالا صرفاً داده آزمایشی هستند و نباید مبنای سفر قرار گیرند.", color = Color.Gray, fontSize = 11.sp)
        }

        Text("روش‌های جابه‌جایی", color = Navy, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        TransportGrid()
        if (mode == "گردشگر") {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFE5F5F3)), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("کشف جاهای دیدنی اطراف", color = Navy, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("در گام‌های بعدی، جاذبه‌ها، کافه‌ها، رستوران‌ها و رویدادها همراه با مسیر دسترسی و امکان رزرو معرفی می‌شوند.", color = Ink, fontSize = 13.sp)
                }
            }
        }
        Text("«بسیار سفر باید تا پخته شود خامی»", modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp), color = Navy, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun Header() {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column {
            Text("راه‌یار", color = Navy, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
            Text("همراه هوشمند سفرهای تو", color = Ink, fontSize = 12.sp)
        }
        Surface(color = Navy, shape = RoundedCornerShape(16.dp)) {
            Text("RY", modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp), color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ModeSelector(mode: String, onModeChange: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(16.dp)).padding(5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("همسفر", "گردشگر").forEach { item ->
            val selected = item == mode
            Button(
                onClick = { onModeChange(item) }, modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (selected) Navy else Color.White, contentColor = if (selected) Color.White else Navy)
            ) { Text(item, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun RouteCard(title: String, method: String, duration: String, cost: String, onSave: () -> Unit, isSaved: Boolean) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(title, color = Navy, fontWeight = FontWeight.Bold)
            Text(method, color = Ink, fontSize = 14.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(duration, color = Teal, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(cost, color = Color.Gray, fontSize = 12.sp)
            }
            TextButton(onClick = onSave, enabled = !isSaved) {
                Text(if (isSaved) "به علاقه‌مندی‌ها اضافه شده" else "ذخیره مسیر")
            }
        }
    }
}

@Composable
private fun SimpleListScreen(modifier: Modifier, title: String, emptyText: String, items: List<String>, onRemove: (String) -> Unit) {
    Column(modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, color = Navy, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        if (items.isEmpty()) Text(emptyText, color = Ink)
        items.forEach { item ->
            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(item, modifier = Modifier.weight(1f), color = Ink)
                    TextButton(onClick = { onRemove(item) }) { Text("حذف") }
                }
            }
        }
    }
}

@Composable
private fun InfoScreen(modifier: Modifier, title: String, description: String, badge: String) {
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(title, color = Navy, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Surface(color = Color(0xFFE5F5F3), shape = RoundedCornerShape(30.dp)) {
            Text(badge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp), color = Teal, fontWeight = FontWeight.Bold)
        }
        Text(description, color = Ink, fontSize = 15.sp, lineHeight = 25.sp)
    }
}

@Composable
private fun TransportGrid() {
    val items = listOf("🚇 مترو", "🚌 اتوبوس", "🚍 BRT", "🚕 تاکسی", "🚶 پیاده", "🚲 دوچرخه")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { item ->
                    Surface(modifier = Modifier.weight(1f), color = Color.White, shape = RoundedCornerShape(14.dp), shadowElevation = 1.dp) {
                        Text(item, modifier = Modifier.padding(vertical = 15.dp), color = Navy, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

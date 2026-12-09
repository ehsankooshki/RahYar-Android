package ir.rahyar.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Navy = Color(0xFF102A43)
private val Teal = Color(0xFF16A6A1)
private val Pale = Color(0xFFF3F7FA)
private val Ink = Color(0xFF243B53)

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
                    NavigationBarItem(selected = true, onClick = {}, icon = { Text("⌂", fontSize = 20.sp) }, label = { Text("خانه") })
                    NavigationBarItem(selected = false, onClick = {}, icon = { Text("♡", fontSize = 20.sp) }, label = { Text("علاقه‌مندی‌ها") })
                    NavigationBarItem(selected = false, onClick = {}, icon = { Text("▣", fontSize = 20.sp) }, label = { Text("رزروهای من") })
                    NavigationBarItem(selected = false, onClick = {}, icon = { Text("☻", fontSize = 20.sp) }, label = { Text("حساب من") })
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Header()
                ModeSelector(mode = mode, onModeChange = {
                    mode = it
                    showRoutes = false
                })
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(22.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("کجا می‌خواهی بروی؟", color = Navy, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = origin,
                            onValueChange = { origin = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("مبدأ") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                        OutlinedTextField(
                            value = destination,
                            onValueChange = { destination = it; showRoutes = false },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("مقصد را جست‌وجو کن") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                        Button(
                            onClick = { showRoutes = destination.isNotBlank() },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Teal)
                        ) {
                            Text("پیدا کردن بهترین مسیر", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                        if (destination.isNotBlank() && !showRoutes) {
                            Text("مقصد وارد شد؛ برای دیدن گزینه‌های مسیر جست‌وجو را بزن.", color = Ink, fontSize = 12.sp)
                        }
                    }
                }

                if (showRoutes) {
                    Text("گزینه‌های پیشنهادی مسیر", color = Navy, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    RouteCard("سریع‌ترین مسیر", "مترو + پیاده‌روی", "حدود ۲۵ دقیقه", "هزینه نمونه: ۱۵٬۰۰۰ تومان")
                    RouteCard("اقتصادی‌ترین مسیر", "اتوبوس", "حدود ۴۰ دقیقه", "هزینه نمونه: ۸٬۰۰۰ تومان")
                    Text(
                        "این اطلاعات فعلاً نمایشی هستند؛ در نسخه متصل به سرویس‌های نقشه و حمل‌ونقل، زمان و هزینه واقعی نمایش داده می‌شود.",
                        color = Color.Gray,
                        fontSize = 11.sp
                    )
                }

                Text("روش‌های جابه‌جایی", color = Navy, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                TransportGrid()

                if (mode == "گردشگر") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFE5F5F3)),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("کشف جاهای دیدنی اطراف", color = Navy, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("در نسخه‌های بعدی می‌توانی جاذبه‌ها، کافه‌ها، رستوران‌ها و رویدادها را پیدا و برایشان بلیت یا میز رزرو کنی.", color = Ink, fontSize = 13.sp)
                        }
                    }
                }
                Text(
                    "«بسیار سفر باید تا پخته شود خامی»",
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    color = Navy,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun Header() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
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
    Row(
        modifier = Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(16.dp)).padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf("همسفر", "گردشگر").forEach { item ->
            val selected = item == mode
            Button(
                onClick = { onModeChange(item) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selected) Navy else Color.White,
                    contentColor = if (selected) Color.White else Navy
                )
            ) { Text(item, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun RouteCard(title: String, method: String, duration: String, cost: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, color = Navy, fontWeight = FontWeight.Bold)
            Text(method, color = Ink, fontSize = 14.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(duration, color = Teal, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(cost, color = Color.Gray, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun TransportGrid() {
    val items = listOf("🚇 مترو", "🚌 اتوبوس", "🚍 BRT", "🚕 تاکسی", "🚶 پیاده", "🚲 دوچرخه")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { item ->
                    Surface(
                        modifier = Modifier.weight(1f),
                        color = Color.White,
                        shape = RoundedCornerShape(14.dp),
                        shadowElevation = 1.dp
                    ) {
                        Text(item, modifier = Modifier.padding(vertical = 15.dp), color = Navy, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

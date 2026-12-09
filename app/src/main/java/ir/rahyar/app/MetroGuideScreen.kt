package ir.rahyar.app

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import android.speech.tts.TextToSpeech
import java.util.Locale

private data class MetroNode(val name: String, val line: Int)
private data class MetroLeg(val station: String, val line: Int)

private val metroLines = listOf(
    1 to "تجریش|قیطریه|شهید صدر|قلهک|دکتر شریعتی|میرداماد|شهید حقانی|شهید همت|مصلی امام خمینی|شهید بهشتی|شهید مفتح|هفت تیر|طالقانی|دروازه دولت|سعدی|امام خمینی|پانزده خرداد|خیام|میدان محمدیه|شوش|پایانه جنوب|شهید بخارایی|علی‌آباد|جوانمرد قصاب|شهرری|پالایشگاه|شاهد باقرشهر|حرم مطهر|کهریزک",
    2 to "صادقیه|طرشت|دانشگاه شریف|شادمان|شهید نواب صفوی|میدان حر|دانشگاه امام علی|حسن‌آباد|امام خمینی|ملت|بهارستان|دروازه شمیران|امام حسین|شهید مدنی|سبلان|فدک|جانبازان|سرسبز|علم و صنعت|شهید باقری|تهرانپارس|فرهنگسرا",
    3 to "قائم|شهید محلاتی|اقدسیه|نوبنیاد|حسین‌آباد|میدان هروی|شهید زین‌الدین|خواجه عبدالله انصاری|شهید صیاد شیرازی|شهید قدوسی|سهروردی|شهید بهشتی|میرزای شیرازی|میدان جهاد|میدان حضرت ولیعصر|تئاتر شهر|منیریه|مهدیه|راه‌آهن|جوادیه|زمزم|شهرک شریعتی|عبدل‌آباد|نعمت‌آباد|آزادگان",
    4 to "شهید کلاهدوز|نیروی هوایی|نبرد|پیروزی|ابن‌سینا|میدان شهدا|دروازه شمیران|دروازه دولت|فردوسی|تئاتر شهر|میدان انقلاب|توحید|شادمان|دکتر حبیب‌الله|استاد معین|میدان آزادی|بیمه|شهرک اکباتان|ارم سبز|علامه جعفری",
    5 to "صادقیه|ارم سبز|ورزشگاه آزادی|چیتگر|ایران‌خودرو|وردآورد|گرمدره|اتمسفر|کرج|محمدشهر|گلشهر|شهید سپهبد سلیمانی",
    6 to "شهدای دولت‌آباد|کیان‌شهر|بعثت|شهید رضایی|میدان خراسان|امیرکبیر|میدان شهدا|امام حسین|سرباز وطن|بهار شیراز|هفت تیر|مریم مقدس|میدان حضرت ولیعصر|بوستان لاله|کارگر|دانشگاه تربیت مدرس|شهرک آزمایش|مرزداران|یادگار امام|اشرفی اصفهانی|شهید ستاری|آیت‌الله کاشانی|شهر زیبا|شهران|شهدای کن|کوهسار",
    7 to "ورزشگاه تختی|بسیج|آهنگ|چهل‌تن دولاب|هفده شهریور|میدان قیام|مولوی|میدان محمدیه|مهدیه|هلال احمر|بریانک|کمیل|رودکی|شهید نواب صفوی|توحید|مدافعان سلامت|دانشگاه تربیت مدرس|بوستان گفتگو|برج میلاد|میدان صنعت|شهید دادمان|میدان کتاب"
).associate { (line, raw) -> line to raw.split("|") }

private val metroGraph: Map<MetroNode, List<MetroNode>> by lazy {
    val graph = mutableMapOf<MetroNode, MutableSet<MetroNode>>()
    metroLines.forEach { (line, stations) ->
        val nodes = stations.map { MetroNode(it, line) }
        nodes.forEach { graph.getOrPut(it) { mutableSetOf() } }
        nodes.zipWithNext().forEach { (a, b) ->
            graph.getValue(a).add(b)
            graph.getValue(b).add(a)
        }
    }
    // فقط ایستگاه‌های تعویض خطِ مشخص‌شده در داده‌های فعلی به هم متصل می‌شوند.
    // یکسان بودن نام به‌تنهایی برای ایجاد اتصال کافی نیست.
    val interchangeStationNames = setOf(
        "امام خمینی", "شهید بهشتی", "هفت تیر", "دروازه دولت",
        "دروازه شمیران", "امام حسین", "تئاتر شهر", "میدان محمدیه",
        "میدان حضرت ولیعصر", "شادمان", "صادقیه", "ارم سبز",
        "شهید نواب صفوی", "توحید", "دانشگاه تربیت مدرس"
    )
    graph.keys.groupBy { it.name }
        .filterKeys { it in interchangeStationNames }
        .values.forEach { interchangeNodes ->
            interchangeNodes.forEach { from ->
                interchangeNodes.filter { it != from }.forEach { to ->
                    graph.getValue(from).add(to)
                }
            }
        }
    graph.mapValues { it.value.toList() }
}

private fun findMetroRoute(start: String, end: String): List<MetroNode>? {
    if (start == end) return emptyList()
    val starts = metroGraph.keys.filter { it.name == start }
    if (starts.isEmpty()) return null

    data class Candidate(val cost: Int, val path: List<MetroNode>)
    val queue = java.util.PriorityQueue<Candidate>(compareBy { it.cost })
    val best = mutableMapOf<MetroNode, Int>()
    starts.forEach { node ->
        queue.add(Candidate(0, listOf(node)))
        best[node] = 0
    }

    while (queue.isNotEmpty()) {
        val current = queue.remove()
        val last = current.path.last()
        if (current.cost != best[last]) continue
        if (last.name == end) return current.path.drop(1)

        metroGraph[last].orEmpty().forEach { next ->
            if (current.path.contains(next)) return@forEach
            val edgeCost = if (next.name == last.name) 1000 else 1
            val newCost = current.cost + edgeCost
            if (newCost < (best[next] ?: Int.MAX_VALUE)) {
                best[next] = newCost
                queue.add(Candidate(newCost, current.path + next))
            }
        }
    }
    return null
}

@Composable
fun MetroGuideScreen(padding: PaddingValues) {
    var start by remember { mutableStateOf("تجریش") }
    var end by remember { mutableStateOf("میدان انقلاب") }
    var result by remember { mutableStateOf<List<MetroNode>?>(null) }
    var searched by remember { mutableStateOf(false) }
    var guiding by remember { mutableStateOf(false) }
    var currentStepIndex by remember { mutableIntStateOf(0) }
    var speechReady by remember { mutableStateOf(false) }
    var speechStatus by remember { mutableStateOf("در حال آماده‌سازی صدای فارسی…") }
    val context = LocalContext.current
    val speechRef = remember { mutableStateOf<TextToSpeech?>(null) }
    val speech = remember(context) {
        TextToSpeech(context) { status ->
            val languageResult = if (status == TextToSpeech.SUCCESS) {
                speechRef.value?.setLanguage(Locale("fa", "IR")) ?: TextToSpeech.LANG_NOT_SUPPORTED
            } else TextToSpeech.LANG_NOT_SUPPORTED
            speechReady = status == TextToSpeech.SUCCESS &&
                languageResult != TextToSpeech.LANG_MISSING_DATA &&
                languageResult != TextToSpeech.LANG_NOT_SUPPORTED
            speechStatus = if (speechReady) "صدای فارسی آماده است."
                else "صدای فارسی روی موتور گفتار این دستگاه در دسترس نیست؛ تنظیمات گفتار گوشی را بررسی کن."
        }
    }
    speechRef.value = speech
    DisposableEffect(speech) {
        onDispose { speech.stop(); speech.shutdown() }
    }

    Column(
        Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("راهنمای مترو تهران", color = Color(0xFF102A43), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Text("مبدأ و مقصد را انتخاب کن تا مسیر و ایستگاه‌های تعویض خط نمایش داده شود.", color = Color(0xFF6B8192), fontSize = 12.sp, lineHeight = 20.sp)
        Text(speechStatus, color = Color(0xFF6B8192), fontSize = 10.sp)
        MetroStationPicker("ایستگاه مبدأ", start, { start = it; searched = false; guiding = false; currentStepIndex = 0 })
        MetroStationPicker("ایستگاه مقصد", end, { end = it; searched = false; guiding = false; currentStepIndex = 0 })
        Button(
            onClick = { result = findMetroRoute(start, end); searched = true; guiding = false; currentStepIndex = 0 },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(15.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A6A1))
        ) { Text("محاسبه مسیر مترو", fontWeight = FontWeight.Bold) }

        if (searched) {
            when {
                start == end -> InfoCard("مبدأ و مقصد یکسان هستند؛ دو ایستگاه متفاوت انتخاب کن.")
                result == null -> InfoCard("برای این دو ایستگاه در داده فعلی مسیر پیدا نشد.")
                result!!.isEmpty() -> InfoCard("در همان ایستگاه هستی.")
                else -> {
                    val route = result!!
                    val changes = route.zipWithNext().filter { it.first.line != it.second.line }
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("مسیر پیشنهادی", color = Color(0xFF102A43), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("از $start تا $end", color = Color(0xFF6B8192), fontSize = 12.sp)
                            Text("${route.size} مرحله مسیر  •  ${changes.size} تعویض خط", color = Color(0xFF16A6A1), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            OutlinedButton(
                                onClick = {
                                    if (speechReady) {
                                        speech.language = Locale("fa", "IR")
                                        val instructions = buildString {
                                            append("از ایستگاه $start حرکت کن. ")
                                            route.forEachIndexed { index, step ->
                                                if (index > 0 && route[index - 1].line != step.line) {
                                                    append("در ایستگاه ${step.name} خط را به خط ${step.line} تغییر بده. ")
                                                } else {
                                                    append("به ایستگاه ${step.name} می‌رسی. ")
                                                }
                                            }
                                            append("مقصد تو ایستگاه $end است.")
                                        }
                                        speech.speak(instructions, TextToSpeech.QUEUE_FLUSH, null, "rahyar-metro-guide")
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = speechReady,
                                shape = RoundedCornerShape(12.dp)
                            ) { Text(if (speechReady) "پخش راهنمای صوتی مسیر" else "در حال آماده‌سازی صدای فارسی…") }
                            if (route.isNotEmpty()) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFFEAF7F6)),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                        Text("راهنمای مرحله‌ای سفر", color = Color(0xFF102A43), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                        Text(
                                            if (!guiding) "با شروع راهنما، ایستگاه بعدی اعلام می‌شود. پس از رسیدن به هر ایستگاه، دکمه مرحله بعد را بزن."
                                            else if (currentStepIndex < route.size) "ایستگاه بعدی: ${route[currentStepIndex].name}  •  خط ${route[currentStepIndex].line}"
                                            else "به ایستگاه مقصد $end رسیدی.",
                                            color = Color(0xFF315B64), fontSize = 13.sp, lineHeight = 21.sp
                                        )
                                        if (guiding) {
                                            LinearProgressIndicator(
                                                progress = { currentStepIndex.toFloat() / route.size.toFloat() },
                                                modifier = Modifier.fillMaxWidth().height(7.dp),
                                                color = Color(0xFF16A6A1),
                                                trackColor = Color(0xFFD5E9E7)
                                            )
                                            Text(
                                                if (currentStepIndex < route.size) "پیشرفت سفر: $currentStepIndex از ${route.size} مرحله"
                                                else "سفر با موفقیت به پایان رسید",
                                                color = Color(0xFF6B8192), fontSize = 11.sp
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = {
                                                    guiding = true
                                                    currentStepIndex = 0
                                                    if (speechReady) {
                                                        speech.language = Locale("fa", "IR")
                                                        speech.speak("راهنمای سفر شروع شد. ایستگاه بعدی ${route[0].name}، خط ${route[0].line}", TextToSpeech.QUEUE_FLUSH, null, "rahyar-step-start")
                                                    }
                                                },
                                                modifier = Modifier.weight(1f),
                                                enabled = speechReady && !guiding,
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A6A1))
                                            ) { Text("شروع راهنما") }
                                            OutlinedButton(
                                                onClick = {
                                                    if (guiding && currentStepIndex < route.size) {
                                                        currentStepIndex += 1
                                                        if (speechReady) {
                                                            speech.language = Locale("fa", "IR")
                                                            val announcement = if (currentStepIndex < route.size) {
                                                                val next = route[currentStepIndex]
                                                                val previous = route[currentStepIndex - 1]
                                                                if (next.line != previous.line) "اینجا خط را عوض کن. سوار خط ${next.line} شو. ایستگاه بعدی ${next.name} است."
                                                                else "ایستگاه بعدی ${next.name} است."
                                                            } else "به مقصد، ایستگاه $end رسیدی."
                                                            speech.speak(announcement, TextToSpeech.QUEUE_FLUSH, null, "rahyar-step-next")
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.weight(1f),
                                                enabled = guiding && currentStepIndex < route.size
                                            ) { Text("رسیدم؛ ایستگاه بعد") }
                                        }
                                        if (guiding) {
                                            TextButton(onClick = { guiding = false; speech.stop() }, modifier = Modifier.align(Alignment.End)) {
                                                Text("توقف راهنما")
                                            }
                                        }
                                        Text("این نسخه با تأیید دستی رسیدن به ایستگاه بعدی کار می‌کند و هنوز موقعیت قطار یا گوشی را خودکار ردیابی نمی‌کند.", color = Color(0xFF6B8192), fontSize = 10.sp, lineHeight = 17.sp)
                                    }
                                }
                            }
                            HorizontalDivider()
                            route.forEachIndexed { index, step ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(Modifier.size(34.dp).background(lineColor(step.line), RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
                                        Text(step.line.toString(), color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(step.name, color = Color(0xFF243B53), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                        Text("خط ${step.line}", color = Color(0xFF6B8192), fontSize = 11.sp)
                                    }
                                    if (index > 0 && route[index - 1].line != step.line) {
                                        Text("تعویض خط", color = Color(0xFFB7791F), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        MetroNearbyStationFinder()
        InfoCard("این راهنما فعلاً بر پایه ترتیب ایستگاه‌های ثبت‌شده و اتصال‌های خطوط کار می‌کند؛ زمان حرکت قطار، اختلال، تعطیلی ایستگاه و وضعیت لحظه‌ای را نشان نمی‌دهد. پیش از سفر، نقشه و اطلاعیه‌های رسمی مترو را بررسی کن.")
        Text("داده ایستگاه‌ها نسخه اولیه است و ممکن است نام‌گذاری یا ترتیب برخی ایستگاه‌ها نیازمند بازبینی اپراتور باشد.", color = Color(0xFF6B8192), fontSize = 10.sp, lineHeight = 17.sp)
    }
}

@Composable
private fun MetroStationPicker(label: String, selected: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var query by remember(selected) { mutableStateOf(selected) }
    val allStations = remember { metroLines.values.flatten().distinct().sorted() }
    val filtered = allStations.filter { it.contains(query.trim(), ignoreCase = true) }.take(12)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = Color(0xFF243B53), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Box {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it; expanded = true },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                placeholder = { Text("نام ایستگاه را جست‌وجو کن") },
                trailingIcon = { TextButton(onClick = { expanded = !expanded }) { Text("⌄") } }
            )
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 280.dp)) {
                filtered.forEach { station ->
                    DropdownMenuItem(text = { Text(station) }, onClick = { onSelect(station); query = station; expanded = false })
                }
            }
        }
    }
}

@Composable
private fun InfoCard(message: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
        Text(message, Modifier.fillMaxWidth().padding(15.dp), color = Color(0xFF6B8192), fontSize = 12.sp, lineHeight = 20.sp)
    }
}

private fun lineColor(line: Int): Color = when (line) {
    1 -> Color(0xFFD94343)
    2 -> Color(0xFF244D9B)
    3 -> Color(0xFF43A9D6)
    4 -> Color(0xFFF0C52E)
    5 -> Color(0xFF39A66B)
    6 -> Color(0xFFE56CA7)
    else -> Color(0xFF8456B3)
}

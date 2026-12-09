package com.nooralislam.app.ui.screens

import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nooralislam.app.R
import com.nooralislam.app.data.*
import com.nooralislam.app.notifications.NotificationScheduler
import com.nooralislam.app.notifications.PrayerAlarmReceiver
import com.nooralislam.app.service.AdhanForegroundService
import com.nooralislam.app.ui.EmeraldPrimary
import com.nooralislam.app.ui.GoldAccent
import com.nooralislam.app.utils.PrayerQiblaMath
import com.nooralislam.app.widget.PrayerWidgetProvider
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorshipScreen(
    prefs: AppPrefsState,
    subTabIndex: Int,
    onChangeSubTab: (Int) -> Unit,
    isAdhanPlaying: Boolean
) {
    val context = LocalContext.current
    val tick by AppStateStore.stateTick.collectAsState()
    val citiesBundle = remember { QuranRepository.getCities(context) }
    val adhkarBundle = remember { QuranRepository.getAdhkar(context) }
    val hadiths = remember { QuranRepository.getHadiths(context) }
    val names = remember { QuranRepository.getNamesOfAllah(context) }

    val city = citiesBundle.cities.find { it.id == prefs.cityId } ?: citiesBundle.cities.first()
    val method = citiesBundle.methods.find { it.id == prefs.methodId } ?: citiesBundle.methods.first()
    val adjustments = remember(tick) { AppStateStore.getMinutesAdjustmentMap(context) }
    val times = PrayerQiblaMath.calculatePrayerTimes(
        Calendar.getInstance(), city.lat, city.lng, city.timezoneOffsetHours,
        method.fajrAngle, method.ishaAngle, method.id == "umm_alqura",
        if (prefs.asrHanafi) 2 else 1, adjustments
    )

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale("ar", "SA")
            }
        }
        tts = engine
        onDispose { runCatching { tts?.shutdown() } }
    }

    val subTitles = listOf("القبلة والأذان", "الإحصائيات", "الأذكار", "السبحة", "الأحاديث والأسماء", "الزكاة والختمة", "التنبيهات")

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = subTabIndex, edgePadding = 8.dp) {
            subTitles.forEachIndexed { idx, title ->
                Tab(
                    selected = subTabIndex == idx,
                    onClick = { onChangeSubTab(idx) },
                    text = { Text(title, fontSize = 12.sp) }
                )
            }
        }

        when (subTabIndex) {
            0 -> {
                val bearing = PrayerQiblaMath.calculateQiblaBearing(city.lat, city.lng)
                val dist = PrayerQiblaMath.distanceToKaabaKm(city.lat, city.lng).roundToInt()
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("المدينة المختارة: ${city.nameAr} (${city.countryAr})", fontWeight = FontWeight.Bold)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    citiesBundle.cities.take(8).forEach { c ->
                                        FilterChip(
                                            selected = c.id == city.id,
                                            onClick = {
                                                AppStateStore.updatePrefs(context) { it.copy(cityId = c.id, methodId = c.method) }
                                                NotificationScheduler.rescheduleAll(context)
                                                PrayerWidgetProvider.updateAllWidgets(context)
                                            },
                                            label = { Text(c.nameAr, fontSize = 11.sp) }
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = {
                                        AdhanForegroundService.startAdhan(
                                            context, "تجربة صوت الأذان", "أذان تجريبي من تطبيق نور الإسلام", prefs.adhanSoundId
                                        )
                                    }) {
                                        Icon(Icons.Default.VolumeUp, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("تجربة الأذان", fontSize = 12.sp)
                                    }
                                    Button(
                                        onClick = { AdhanForegroundService.stopPlayback(context) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                                    ) {
                                        Icon(Icons.Default.VolumeOff, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isAdhanPlaying) "كتم الأذان الآن" else "كتم الأذان", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("بوصلة القبلة نحو مكة المكرمة", fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                                Image(
                                    painter = painterResource(id = R.drawable.kaaba_qibla_compass),
                                    contentDescription = "القبلة",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(14.dp))
                                )
                                Text("زاوية القبلة: ${bearing.roundToInt()}° من الشمال الحقيقي · المسافة للكعبة: $dist كم", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    item {
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("تعديل الدقائق يدوياً", fontWeight = FontWeight.Bold)
                                listOf("fajr", "sunrise", "dhuhr", "asr", "maghrib", "isha").forEach { k ->
                                    val adj = adjustments[k] ?: 0
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(PrayerQiblaMath.PRAYER_NAMES_AR[k] ?: k, fontWeight = FontWeight.SemiBold)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            OutlinedButton(onClick = {
                                                AppStateStore.adjustPrayerMinutes(context, k, -1)
                                                NotificationScheduler.rescheduleAll(context)
                                                PrayerWidgetProvider.updateAllWidgets(context)
                                            }) { Text("-") }
                                            Text("${if (adj > 0) "+$adj" else adj} د")
                                            OutlinedButton(onClick = {
                                                AppStateStore.adjustPrayerMinutes(context, k, 1)
                                                NotificationScheduler.rescheduleAll(context)
                                                PrayerWidgetProvider.updateAllWidgets(context)
                                            }) { Text("+") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                val todayPrayers = remember(tick) { AppStateStore.getTodayPrayers(context) }
                val (count, pct) = remember(tick) { AppStateStore.getTodayCommitmentStats(context) }
                val loggedDays = remember(tick) { AppStateStore.getAllLoggedDaysCount(context) }
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("إحصائيات صلوات اليوم", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                                Text("الصلوات المسجلة اليوم: $count / 5 · الالتزام في الوقت: $pct% · إجمالي XP: ${prefs.xp} · أيام مسجلة: $loggedDays")
                            }
                        }
                    }
                    items(FardPrayerKey.entries) { fard ->
                        val status = todayPrayers[fard.key] ?: PrayerLogStatus.NONE
                        Card(shape = RoundedCornerShape(14.dp)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("صلاة ${fard.labelAr} (${status.labelAr})", fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(PrayerLogStatus.ON_TIME, PrayerLogStatus.LATE, PrayerLogStatus.MISSED).forEach { st ->
                                        FilterChip(
                                            selected = status == st,
                                            onClick = {
                                                AppStateStore.setPrayerStatus(context, fard, st)
                                                PrayerWidgetProvider.updateAllWidgets(context)
                                            },
                                            label = { Text(st.labelAr, fontSize = 11.sp) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                var catId by remember { mutableStateOf("morning") }
                var adhkarCounts by remember { mutableStateOf(mapOf<String, Int>()) }
                Column(modifier = Modifier.fillMaxSize()) {
                    ScrollableTabRow(selectedTabIndex = adhkarBundle.categories.indexOfFirst { it.id == catId }.coerceAtLeast(0)) {
                        adhkarBundle.categories.forEach { cat ->
                            Tab(selected = catId == cat.id, onClick = { catId = cat.id }, text = { Text(cat.labelAr, fontSize = 11.sp) })
                        }
                    }
                    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(adhkarBundle.items.filter { it.category == catId }, key = { it.id }) { item ->
                            val cur = adhkarCounts[item.id] ?: 0
                            val done = cur >= item.targetCount
                            Card(shape = RoundedCornerShape(16.dp)) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("${item.title} ($cur/${item.targetCount})", fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                                    Text(item.text, fontSize = 17.sp, lineHeight = 28.sp)
                                    Text(item.virtue, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Button(
                                        onClick = { if (!done) adhkarCounts = adhkarCounts + (item.id to cur + 1) },
                                        enabled = !done,
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text(if (done) "أُتم الذكر ✓" else "عد (${item.targetCount - cur} متبقية)") }
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                val progress = (prefs.tasbihCount.toFloat() / maxOf(1, prefs.tasbihTarget)).coerceIn(0f, 1f)
                Column(
                    modifier = Modifier.fillMaxSize().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("إجمالي التسبيحات: ${prefs.tasbihLifetime}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(14.dp))
                    Text("سبحان الله والحمد لله ولا إله إلا الله والله أكبر", fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(20.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(210.dp)
                            .clip(CircleShape)
                            .background(EmeraldPrimary.copy(alpha = 0.1f))
                            .border(5.dp, EmeraldPrimary, CircleShape)
                            .clickable {
                                AppStateStore.updatePrefs(context) {
                                    it.copy(
                                        tasbihCount = it.tasbihCount + 1,
                                        tasbihLifetime = it.tasbihLifetime + 1
                                    )
                                }
                            }
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${prefs.tasbihCount}", fontSize = 44.sp, fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                            Text("الهدف: ${prefs.tasbihTarget} (${(progress * 100).roundToInt()}%)", fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(33, 99, 100).forEach { t ->
                            FilterChip(
                                selected = prefs.tasbihTarget == t,
                                onClick = { AppStateStore.updatePrefs(context) { it.copy(tasbihTarget = t) } },
                                label = { Text("$t") }
                            )
                        }
                        OutlinedButton(onClick = { AppStateStore.updatePrefs(context) { it.copy(tasbihCount = 0) } }) {
                            Text("تصفير")
                        }
                    }
                }
            }

            4 -> {
                var qHadith by remember { mutableStateOf("") }
                var showNames by remember { mutableStateOf(false) }
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !showNames, onClick = { showNames = false }, label = { Text("الأحاديث (${hadiths.size})") })
                        FilterChip(selected = showNames, onClick = { showNames = true }, label = { Text("أسماء الله الحسنى (${names.size})") })
                    }
                    if (!showNames) {
                        OutlinedTextField(
                            value = qHadith,
                            onValueChange = { qHadith = it },
                            label = { Text("ابحث في الأحاديث الصحيحة...") },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                        )
                        LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(hadiths.filter {
                                qHadith.isBlank() || it.title.contains(qHadith) || it.text.contains(qHadith)
                            }, key = { it.id }) { h ->
                                Card(shape = RoundedCornerShape(16.dp)) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("${h.id}. ${h.title} (${h.source})", fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                                        Text("الراوي: ${h.narrator}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("«${h.text}»", fontSize = 16.sp, lineHeight = 26.sp)
                                        Text("الفائدة: ${h.lesson}", fontSize = 12.sp, color = GoldAccent)
                                        TextButton(onClick = {
                                            tts?.speak(h.text, TextToSpeech.QUEUE_FLUSH, null, "h_${h.id}")
                                        }) {
                                            Icon(Icons.Default.VolumeUp, null, Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("استماع للحديث", fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(names, key = { it.number }) { n ->
                                Card(shape = RoundedCornerShape(14.dp)) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text("${n.number}. ${n.name}", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                                        Text(n.meaning, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            5 -> {
                var cashStr by remember { mutableStateOf("100000") }
                var goldPriceStr by remember { mutableStateOf("4000") }
                val completedJuz = remember(tick) { AppStateStore.getCompletedJuzSet(context) }
                val cashVal = cashStr.toDoubleOrNull() ?: 0.0
                val goldVal = (goldPriceStr.toDoubleOrNull() ?: 4000.0) * 85.0
                val zakatDue = if (cashVal >= goldVal) cashVal * 0.025 else 0.0

                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Card(shape = RoundedCornerShape(16.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("حاسبة الزكاة (٢.٥٪)", fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                                OutlinedTextField(value = cashStr, onValueChange = { cashStr = it }, label = { Text("إجمالي المال والمدخرات") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = goldPriceStr, onValueChange = { goldPriceStr = it }, label = { Text("سعر جرام الذهب عيار ٢٤") }, modifier = Modifier.fillMaxWidth())
                                Text("النصاب (٨٥ جم): ${goldVal.roundToInt()} · الزكاة الواجبة: ${zakatDue.roundToInt()}", fontWeight = FontWeight.Bold, color = GoldAccent)
                            }
                        }
                    }
                    item {
                        Card(shape = RoundedCornerShape(16.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("متابع ختمة القرآن (${completedJuz.size}/30 جزء)", fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    (1..30).forEach { j ->
                                        FilterChip(
                                            selected = completedJuz.contains(j),
                                            onClick = { AppStateStore.toggleJuz(context, j) },
                                            label = { Text("ج $j", fontSize = 11.sp) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("تذكير بالصلاة على النبي ﷺ بصوت مسموع", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = GoldAccent)
                                Text("ينطق في الخلفية بصوت واضح «اللهم صلِّ وسلِّم على نبينا محمد» مع إشعار وزر كتم حتى لو التطبيق مغلق.", fontSize = 12.sp)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("تفعيل التذكير الدوري", fontWeight = FontWeight.SemiBold)
                                    Switch(checked = prefs.salawatEnabled, onCheckedChange = { v ->
                                        AppStateStore.updatePrefs(context) { it.copy(salawatEnabled = v) }
                                        NotificationScheduler.rescheduleAll(context)
                                    })
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("نطق التذكير صوتياً مثل الأذان", fontWeight = FontWeight.SemiBold)
                                    Switch(checked = prefs.salawatPlayVoice, onCheckedChange = { v ->
                                        AppStateStore.updatePrefs(context) { it.copy(salawatPlayVoice = v) }
                                    })
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(15 to "١٥ د", 30 to "٣٠ د", 60 to "ساعة", 120 to "ساعتين").forEach { (m, lbl) ->
                                        FilterChip(
                                            selected = prefs.salawatIntervalMinutes == m,
                                            onClick = {
                                                AppStateStore.updatePrefs(context) { it.copy(salawatIntervalMinutes = m) }
                                                NotificationScheduler.rescheduleAll(context)
                                            },
                                            label = { Text(lbl, fontSize = 11.sp) }
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = {
                                        AdhanForegroundService.startSalawatVoice(
                                            context,
                                            "تذكير بالصلاة على النبي ﷺ",
                                            "اللهم صلِّ وسلِّم وبارك على نبينا محمد وعلى آله وصحبه أجمعين"
                                        )
                                    }) { Text("تجربة التذكير الصوتي الآن", fontSize = 12.sp) }

                                    OutlinedButton(onClick = { AdhanForegroundService.stopPlayback(context) }) {
                                        Text("كتم الصوت", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("إشعار «هل صليت؟» بعد ثلث ساعة (٢٠ دقيقة)", fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                                Text("يصلك بعد كل فرض بـ ٢٠ دقيقة سؤال مباشر بأزرار (صليت ✓ / متأخرة / لم أصلِّ) تُضاف فوراً للإحصائيات والويدجت.", fontSize = 12.sp)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("تفعيل متابعة ما بعد الصلاة", fontWeight = FontWeight.SemiBold)
                                    Switch(checked = prefs.postPrayerCheckInEnabled, onCheckedChange = { v ->
                                        AppStateStore.updatePrefs(context) { it.copy(postPrayerCheckInEnabled = v, postPrayerCheckInMinutes = 20) }
                                        NotificationScheduler.rescheduleAll(context)
                                    })
                                }
                                Button(onClick = {
                                    val i = Intent(context, PrayerAlarmReceiver::class.java).apply {
                                        action = PrayerAlarmReceiver.ACTION_POST_PRAYER_CHECKIN
                                        putExtra(PrayerAlarmReceiver.EXTRA_PRAYER_KEY, "dhuhr")
                                        putExtra(PrayerAlarmReceiver.EXTRA_TIME_TEXT, PrayerQiblaMath.formatPrayerTime(times.dhuhr, prefs.use12Hour))
                                    }
                                    context.sendBroadcast(i)
                                }) { Text("تجربة إشعار «هل صليت؟» الآن", fontSize = 12.sp) }
                            }
                        }
                    }

                    item {
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("المظهر والتوقيت", fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text("الوضع الليلي")
                                    Switch(checked = prefs.isDark, onCheckedChange = { v ->
                                        AppStateStore.updatePrefs(context) { it.copy(isDark = v) }
                                    })
                                }
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text("نظام ١٢ ساعة")
                                    Switch(checked = prefs.use12Hour, onCheckedChange = { v ->
                                        AppStateStore.updatePrefs(context) { it.copy(use12Hour = v) }
                                        PrayerWidgetProvider.updateAllWidgets(context)
                                    })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

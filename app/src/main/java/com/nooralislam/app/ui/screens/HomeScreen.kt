package com.nooralislam.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nooralislam.app.R
import com.nooralislam.app.data.AppPrefsState
import com.nooralislam.app.data.AppStateStore
import com.nooralislam.app.data.FardPrayerKey
import com.nooralislam.app.data.PrayerLogStatus
import com.nooralislam.app.data.QuranRepository
import com.nooralislam.app.service.AdhanForegroundService
import com.nooralislam.app.ui.EmeraldDark
import com.nooralislam.app.ui.EmeraldPrimary
import com.nooralislam.app.ui.GoldAccent
import com.nooralislam.app.ui.GoldBright
import com.nooralislam.app.utils.PrayerQiblaMath
import com.nooralislam.app.widget.PrayerWidgetProvider
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    prefs: AppPrefsState,
    isAdhanPlaying: Boolean,
    onNavigateTab: (Int) -> Unit,
    onOpenWorshipSubTab: (Int) -> Unit
) {
    val context = LocalContext.current
    val stateTick by AppStateStore.stateTick.collectAsState()
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val citiesBundle = remember { QuranRepository.getCities(context) }
    val city = citiesBundle.cities.find { it.id == prefs.cityId } ?: citiesBundle.cities.first()
    val method = citiesBundle.methods.find { it.id == prefs.methodId } ?: citiesBundle.methods.first()
    val adjustments = remember(stateTick) { AppStateStore.getMinutesAdjustmentMap(context) }

    val cal = remember(nowMillis) { Calendar.getInstance().apply { timeInMillis = nowMillis } }
    val times = PrayerQiblaMath.calculatePrayerTimes(
        cal = cal,
        lat = city.lat,
        lng = city.lng,
        tzHours = city.timezoneOffsetHours,
        fajrAngle = method.fajrAngle,
        ishaAngle = method.ishaAngle,
        isUmmAlQura = method.id == "umm_alqura",
        asrFactor = if (prefs.asrHanafi) 2 else 1,
        adjustments = adjustments
    )
    val nextPrayer = PrayerQiblaMath.getNextPrayer(times, cal)
    val todayPrayers = remember(stateTick, nowMillis / 60000L) { AppStateStore.getTodayPrayers(context) }
    val (loggedCount, commitPct) = remember(stateTick) { AppStateStore.getTodayCommitmentStats(context) }
    val completedJuz = remember(stateTick) { AppStateStore.getCompletedJuzSet(context).size }
    val readStories = remember(stateTick) { AppStateStore.getReadStories(context).size }
    val passedStages = remember(stateTick) { AppStateStore.getStageScores(context).count { it.value >= 3 } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.hero_mosque_arch),
                    contentDescription = "نور الإسلام",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x99062C23), Color(0xEE0B4A3C))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = PrayerQiblaMath.getHijriFormatted(cal),
                            color = Color(0xFFFDE68A),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${city.nameAr} · قبلة ${PrayerQiblaMath.calculateQiblaBearing(city.lat, city.lng).roundToInt()}°",
                            color = Color(0xFFD1FAE5),
                            fontSize = 12.sp
                        )
                    }

                    Column {
                        Text(
                            text = "نور الإسلام — رفيقك اليومي الكامل بدون إنترنت",
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "المصحف الشامل · التسميع المباشر بالمايك · الأحاديث والسيرة · ويدجت ومتابعة الصلاة",
                            color = Color(0xFFE2F5EE),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = EmeraldDark),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "الصلاة القادمة: ${nextPrayer.labelAr}",
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = PrayerQiblaMath.formatPrayerTime(nextPrayer.timeHours, prefs.use12Hour),
                                color = GoldBright,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text("الوقت المتبقي", color = Color(0xFFD1FAE5), fontSize = 11.sp)
                            Text(
                                text = PrayerQiblaMath.formatCountdown(nextPrayer.remainingMillis),
                                color = GoldBright,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val list = listOf(
                            "fajr" to times.fajr,
                            "sunrise" to times.sunrise,
                            "dhuhr" to times.dhuhr,
                            "asr" to times.asr,
                            "maghrib" to times.maghrib,
                            "isha" to times.isha
                        )
                        list.forEach { (k, h) ->
                            val isNext = k == nextPrayer.key
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isNext) Color(0x33FBBF24) else Color(0x18FFFFFF))
                                    .padding(vertical = 6.dp, horizontal = 2.dp)
                            ) {
                                Text(
                                    text = (PrayerQiblaMath.PRAYER_NAMES_AR[k] ?: k).removePrefix("ال"),
                                    color = if (isNext) GoldBright else Color(0xFFD1FAE5),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = PrayerQiblaMath.formatPrayerTime(h, prefs.use12Hour),
                                    color = Color.White,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = Color(0x33FFFFFF))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "متابعة صلوات اليوم ($loggedCount/5 · التزام $commitPct%)",
                            color = Color(0xFFFDE68A),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Button(
                            onClick = { AdhanForegroundService.stopPlayback(context) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isAdhanPlaying) Color(0xFFDC2626) else Color(0x33FFFFFF)
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(Icons.Default.VolumeOff, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isAdhanPlaying) "كتم الأذان الآن" else "كتم الأذان", fontSize = 11.sp)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FardPrayerKey.entries.forEach { fard ->
                            val st = todayPrayers[fard.key] ?: PrayerLogStatus.NONE
                            val bg = when (st) {
                                PrayerLogStatus.ON_TIME -> Color(0xFF198754)
                                PrayerLogStatus.LATE -> GoldAccent
                                PrayerLogStatus.MISSED -> Color(0xFFB91C1C)
                                PrayerLogStatus.NONE -> Color(0x22FFFFFF)
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(bg)
                                    .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(12.dp))
                                    .clickable {
                                        AppStateStore.setPrayerStatus(context, fard, st.nextCycle())
                                        PrayerWidgetProvider.updateAllWidgets(context)
                                    }
                                    .padding(vertical = 8.dp, horizontal = 2.dp)
                            ) {
                                Text(
                                    text = fard.labelAr.removePrefix("ال"),
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = st.labelAr,
                                    color = Color(0xFFFDFDFD),
                                    fontSize = 9.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                    Text(
                        text = "اضغط على أي صلاة لتسجيل: في وقتها / متأخرة / فاتتني — وتُضاف فوراً لإحصائياتك وويدجت الهاتف.",
                        color = Color(0xFFD1FAE5),
                        fontSize = 10.sp
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile("نقاط الطاعة XP", "${prefs.xp}", Modifier.weight(1f)) { onOpenWorshipSubTab(1) }
                MetricTile("الختمة", "$completedJuz/30 جزء", Modifier.weight(1f)) { onOpenWorshipSubTab(5) }
                MetricTile("المراحل", "$passedStages/100", Modifier.weight(1f)) { onNavigateTab(3) }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "الأقسام الرئيسية",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionCard("المصحف والتسميع", "١١٤ سورة + مايك حي يكتب التلاوة", Icons.Default.MenuBook, Modifier.weight(1f)) {
                        onNavigateTab(1)
                    }
                    QuickActionCard("إحصائيات الصلوات", "تتبع الفروض والرواتب والشارات", Icons.Default.CheckCircle, Modifier.weight(1f)) {
                        onOpenWorshipSubTab(1)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionCard("القصص والسيرة", "٢٥ نبياً + ٥٥ صحابياً ($readStories مقروءة)", Icons.Default.AutoStories, Modifier.weight(1f)) {
                        onNavigateTab(2)
                    }
                    QuickActionCard("تذكير الصلاة على النبي ﷺ", "إعدادات الصوت والويدجت والأذان", Icons.Default.NotificationsActive, Modifier.weight(1f)) {
                        onOpenWorshipSubTab(6)
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = EmeraldPrimary)
        }
    }
}

@Composable
private fun QuickActionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null, tint = EmeraldPrimary)
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp)
        }
    }
}

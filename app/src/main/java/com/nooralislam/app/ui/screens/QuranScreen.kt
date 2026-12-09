package com.nooralislam.app.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.core.content.ContextCompat
import com.nooralislam.app.R
import com.nooralislam.app.audio.OfflineReciterManager
import com.nooralislam.app.data.AppPrefsState
import com.nooralislam.app.data.AppStateStore
import com.nooralislam.app.data.QuranRepository
import com.nooralislam.app.ui.EmeraldPrimary
import com.nooralislam.app.ui.GoldAccent
import com.nooralislam.app.utils.TasmeeEvalResult
import com.nooralislam.app.utils.TasmeeNormalizer
import com.nooralislam.app.utils.TasmeeWordResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuranScreen(prefs: AppPrefsState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val surahs = remember { QuranRepository.getSurahs(context) }
    val quran = remember { QuranRepository.getQuran(context) }
    val reciters = remember { QuranRepository.getReciters(context) }

    var subTab by remember { mutableIntStateOf(0) }
    var selectedSurahId by remember(prefs.selectedSurahId) { mutableIntStateOf(prefs.selectedSurahId) }
    var searchQuery by remember { mutableStateOf("") }
    var showTafsirForAyah by remember { mutableStateOf<Int?>(null) }

    var playerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var isAudioPlaying by remember { mutableStateOf(false) }
    var audioStatusMsg by remember { mutableStateOf("") }

    var downloadProgress by remember { mutableStateOf<String?>(null) }
    var offlineRefreshTick by remember { mutableIntStateOf(0) }

    var tasmeeStartAyah by remember { mutableIntStateOf(1) }
    var tasmeeEndAyah by remember { mutableIntStateOf(5) }
    var hideTextDuringTasmee by remember { mutableStateOf(true) }
    var committedSpoken by remember { mutableStateOf("") }
    var partialSpoken by remember { mutableStateOf("") }
    var isMicListening by remember { mutableStateOf(false) }
    var micStatusMsg by remember { mutableStateOf("") }
    var tasmeeResult by remember { mutableStateOf<TasmeeEvalResult?>(null) }

    val activeSurah = surahs.find { it.id == selectedSurahId } ?: surahs.first()
    val ayahs = quran[activeSurah.id.toString()].orEmpty()
    val activeReciter = reciters.find { it.id == prefs.selectedReciterId } ?: reciters.first()

    val liveCombinedSpoken = remember(committedSpoken, partialSpoken) {
        listOf(committedSpoken, partialSpoken).filter { it.isNotBlank() }.joinToString(" ").trim()
    }

    val expectedSegmentText = remember(ayahs, tasmeeStartAyah, tasmeeEndAyah) {
        ayahs.filter { it.n in tasmeeStartAyah..tasmeeEndAyah }.joinToString(" ") { it.t }
    }

    val liveEval = remember(expectedSegmentText, liveCombinedSpoken) {
        if (liveCombinedSpoken.isBlank()) null
        else TasmeeNormalizer.compare(expectedSegmentText, liveCombinedSpoken)
    }

    var speechRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { playerRef?.release() }
            runCatching { speechRecognizer?.destroy() }
        }
    }

    fun startSpeechCycle(recognizer: SpeechRecognizer, shouldContinue: () -> Boolean) {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 4500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L)
        }
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                micStatusMsg = "المايكروفون مفتوح — اقرأ وسأكتب كلامك مباشرة..."
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                if (shouldContinue()) {
                    runCatching { recognizer.startListening(intent) }
                } else {
                    isMicListening = false
                }
            }
            override fun onResults(results: Bundle?) {
                val best = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
                if (best.isNotBlank()) {
                    committedSpoken = listOf(committedSpoken, best).filter { it.isNotBlank() }.joinToString(" ").trim()
                }
                partialSpoken = ""
                if (shouldContinue()) {
                    runCatching { recognizer.startListening(intent) }
                } else {
                    isMicListening = false
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
                if (partial.isNotBlank()) {
                    partialSpoken = partial
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        runCatching { recognizer.startListening(intent) }
            .onFailure {
                isMicListening = false
                micStatusMsg = "تعذر تشغيل خدمة التعرف على الكلام في هذا الجهاز — يمكنك الكتابة يدوياً للتقييم."
            }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            if (SpeechRecognizer.isRecognitionAvailable(context)) {
                val sr = speechRecognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also { speechRecognizer = it }
                isMicListening = true
                startSpeechCycle(sr) { isMicListening }
            } else {
                micStatusMsg = "لا توجد خدمة تعرف صوتي مفعّلة على الجهاز."
            }
        } else {
            micStatusMsg = "يرجى منح إذن المايكروفون لتفعيل التسميع المباشر."
        }
    }

    fun toggleSurahPlay() {
        if (isAudioPlaying) {
            runCatching {
                playerRef?.stop()
                playerRef?.release()
            }
            playerRef = null
            isAudioPlaying = false
            audioStatusMsg = "تم إيقاف التلاوة."
            return
        }
        val localFile = OfflineReciterManager.localSurahFile(context, activeReciter.id, activeSurah.id)
        val source = if (OfflineReciterManager.isSurahDownloaded(context, activeReciter.id, activeSurah.id)) {
            audioStatusMsg = "جاري التشغيل بدون إنترنت (${activeReciter.nameAr})..."
            localFile.absolutePath
        } else {
            audioStatusMsg = "جاري البث من الإنترنت (${activeReciter.nameAr})..."
            OfflineReciterManager.buildSurahUrl(activeReciter, activeSurah.id)
        }
        runCatching {
            playerRef?.release()
            val mp = MediaPlayer().apply {
                setDataSource(source)
                setOnPreparedListener {
                    it.start()
                    isAudioPlaying = true
                }
                setOnCompletionListener {
                    isAudioPlaying = false
                }
                setOnErrorListener { _, _, _ ->
                    isAudioPlaying = false
                    audioStatusMsg = "تعذر التشغيل — تأكد من الاتصال بالإنترنت أو نزّل السورة مسبقاً."
                    true
                }
                prepareAsync()
            }
            playerRef = mp
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = subTab) {
            Tab(selected = subTab == 0, onClick = { subTab = 0 }, text = { Text("المصحف", fontSize = 12.sp) })
            Tab(selected = subTab == 1, onClick = { subTab = 1 }, text = { Text("القراء والتنزيل", fontSize = 12.sp) })
            Tab(selected = subTab == 2, onClick = { subTab = 2 }, text = { Text("التسميع بالمايك", fontSize = 12.sp) })
            Tab(selected = subTab == 3, onClick = { subTab = 3 }, text = { Text("البحث", fontSize = 12.sp) })
        }

        when (subTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .clip(RoundedCornerShape(18.dp))
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.quran_manuscript_art),
                                contentDescription = "المصحف الشريف",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0x99062C23))
                                    .padding(14.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxSize()) {
                                    Text(
                                        text = "سورة ${activeSurah.nameAr} (${activeSurah.ayahCount} آية)",
                                        color = Color.White,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { toggleSurahPlay() },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                            modifier = Modifier.height(34.dp)
                                        ) {
                                            Icon(if (isAudioPlaying) Icons.Default.Stop else Icons.Default.PlayArrow, null, Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (isAudioPlaying) "إيقاف التلاوة" else "استماع للسورة", fontSize = 12.sp)
                                        }
                                        Text(activeReciter.nameAr, color = Color(0xFFFDE68A), fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterVertically))
                                    }
                                }
                            }
                        }
                        if (audioStatusMsg.isNotBlank()) {
                            Text(audioStatusMsg, fontSize = 11.sp, color = EmeraldPrimary, modifier = Modifier.padding(top = 4.dp))
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val prev = if (selectedSurahId > 1) selectedSurahId - 1 else 114
                                    selectedSurahId = prev
                                    AppStateStore.updatePrefs(context) { it.copy(selectedSurahId = prev) }
                                }
                            ) { Text("السورة السابقة", fontSize = 11.sp) }

                            Text(
                                text = "${activeSurah.id}. ${activeSurah.nameAr}",
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center
                            )

                            OutlinedButton(
                                onClick = {
                                    val nxt = if (selectedSurahId < 114) selectedSurahId + 1 else 1
                                    selectedSurahId = nxt
                                    AppStateStore.updatePrefs(context) { it.copy(selectedSurahId = nxt) }
                                }
                            ) { Text("السورة التالية", fontSize = 11.sp) }
                        }
                    }

                    items(ayahs, key = { it.n }) { ayah ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "آية ${ayah.n} · صفحة ${ayah.p} · جزء ${ayah.j}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    TextButton(
                                        onClick = { showTafsirForAyah = if (showTafsirForAyah == ayah.n) null else ayah.n }
                                    ) {
                                        Text(if (showTafsirForAyah == ayah.n) "إخفاء التفسير" else "التفسير الميسر", fontSize = 11.sp)
                                    }
                                }
                                Text(
                                    text = "${ayah.t} ﴿${ayah.n}﴾",
                                    fontSize = prefs.quranFontSizeSp.sp,
                                    lineHeight = (prefs.quranFontSizeSp + 14).sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (showTafsirForAyah == ayah.n && ayah.f.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                            .padding(10.dp)
                                    ) {
                                        Text(ayah.f, fontSize = 13.sp, lineHeight = 20.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("تنزيل أصوات القراء للعمل بدون إنترنت", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(
                                    "السورة المختارة حالياً: ${activeSurah.nameAr} — يمكنك تنزيلها أو تنزيل قصار السور لأي قارئ.",
                                    fontSize = 12.sp
                                )
                                downloadProgress?.let {
                                    Text(it, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                                }
                            }
                        }
                    }

                    items(reciters, key = { it.id }) { rec ->
                        val isSelected = rec.id == prefs.selectedReciterId
                        val cachedCount = remember(offlineRefreshTick, rec.id) {
                            OfflineReciterManager.downloadedCount(context, rec.id)
                        }
                        val currentSurahCached = remember(offlineRefreshTick, rec.id, activeSurah.id) {
                            OfflineReciterManager.isSurahDownloaded(context, rec.id, activeSurah.id)
                        }

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) EmeraldPrimary.copy(alpha = 0.1f) else MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rec.nameAr, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        Text("${rec.styleAr} · ${rec.countryAr} · محفوظ: $cachedCount سورة", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Button(
                                        onClick = { AppStateStore.updatePrefs(context) { it.copy(selectedReciterId = rec.id) } },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.height(34.dp)
                                    ) {
                                        Text(if (isSelected) "المختار ✓" else "اختيار", fontSize = 11.sp)
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                downloadProgress = "جاري تنزيل سورة ${activeSurah.nameAr} بصوت ${rec.nameAr}..."
                                                val ok = withContext(Dispatchers.IO) {
                                                    OfflineReciterManager.downloadSurah(context, rec, activeSurah.id)
                                                }
                                                offlineRefreshTick++
                                                downloadProgress = if (ok) "تم تنزيل سورة ${activeSurah.nameAr} للعمل بدون إنترنت." else "تعذر التنزيل — تحقق من الشبكة."
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Default.Download, null, Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (currentSurahCached) "${activeSurah.nameAr} محفوظة ✓" else "تنزيل ${activeSurah.nameAr}", fontSize = 11.sp)
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                var count = 0
                                                for (sid in listOf(1, 108, 109, 110, 111, 112, 113, 114)) {
                                                    downloadProgress = "تنزيل سورة $sid / 114 (${rec.nameAr})..."
                                                    val ok = withContext(Dispatchers.IO) {
                                                        OfflineReciterManager.downloadSurah(context, rec, sid)
                                                    }
                                                    if (ok) count++
                                                }
                                                offlineRefreshTick++
                                                downloadProgress = "اكتمل تنزيل $count سور للمحفوظات بدون نت."
                                            }
                                        }
                                    ) {
                                        Text("تنزيل الفاتحة والمعوذات", fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "التسميع الذكي بالمايكروفون — سورة ${activeSurah.nameAr}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = EmeraldPrimary
                                )
                                Text(
                                    "تحدث بصوت واضح؛ سيقوم التطبيق بكتابة الآيات التي تقرؤها مباشرة على الشاشة كلمة بكلمة مع التلوين الفوري.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("من آية:", fontSize = 12.sp)
                                    OutlinedButton(onClick = { tasmeeStartAyah = maxOf(1, tasmeeStartAyah - 1) }) { Text("-") }
                                    Text("$tasmeeStartAyah", fontWeight = FontWeight.Bold)
                                    OutlinedButton(onClick = { tasmeeStartAyah = minOf(tasmeeEndAyah, tasmeeStartAyah + 1) }) { Text("+") }
                                    Spacer(Modifier.width(8.dp))
                                    Text("إلى آية:", fontSize = 12.sp)
                                    OutlinedButton(onClick = { tasmeeEndAyah = maxOf(tasmeeStartAyah, tasmeeEndAyah - 1) }) { Text("-") }
                                    Text("$tasmeeEndAyah", fontWeight = FontWeight.Bold)
                                    OutlinedButton(onClick = { tasmeeEndAyah = minOf(activeSurah.ayahCount, tasmeeEndAyah + 1) }) { Text("+") }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(checked = hideTextDuringTasmee, onCheckedChange = { hideTextDuringTasmee = it })
                                    Spacer(Modifier.width(8.dp))
                                    Text("إخفاء الآيات أثناء التسميع وإظهار ما يُقرأ باللون الأخضر", fontSize = 12.sp)
                                }

                                if (liveEval != null || !hideTextDuringTasmee) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                            .padding(10.dp)
                                    ) {
                                        val words = liveEval?.wordResults
                                            ?: expectedSegmentText.split(Regex("\\s+")).filter { it.isNotBlank() }
                                                .map { TasmeeWordResult(it, false) }
                                        words.forEach { w ->
                                            val bg = if (w.matched) Color(0xFF198754) else Color.Transparent
                                            val fg = if (w.matched) Color.White else MaterialTheme.colorScheme.onSurface
                                            Text(
                                                text = if (hideTextDuringTasmee && !w.matched) "••••" else w.expected,
                                                color = fg,
                                                fontSize = 15.sp,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(bg)
                                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = liveCombinedSpoken,
                                    onValueChange = {
                                        committedSpoken = it
                                        partialSpoken = ""
                                    },
                                    label = {
                                        Text(
                                            if (isMicListening) "يكتب المايك ما تقرأه مباشرة الآن..."
                                            else "ما قرأه المايك (أو اكتب التسميع هنا)"
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 110.dp)
                                )

                                if (micStatusMsg.isNotBlank()) {
                                    Text(micStatusMsg, fontSize = 11.sp, color = GoldAccent, fontWeight = FontWeight.SemiBold)
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            if (isMicListening) {
                                                isMicListening = false
                                                runCatching { speechRecognizer?.stopListening() }
                                                micStatusMsg = "تم إيقاف المايكروفون."
                                            } else {
                                                val granted = ContextCompat.checkSelfPermission(
                                                    context, Manifest.permission.RECORD_AUDIO
                                                ) == PackageManager.PERMISSION_GRANTED
                                                if (granted) {
                                                    if (SpeechRecognizer.isRecognitionAvailable(context)) {
                                                        val sr = speechRecognizer ?: SpeechRecognizer.createSpeechRecognizer(context)
                                                            .also { speechRecognizer = it }
                                                        isMicListening = true
                                                        startSpeechCycle(sr) { isMicListening }
                                                    } else {
                                                        micStatusMsg = "خدمة التعرف الصوتي غير متوفرة في الجهاز."
                                                    }
                                                } else {
                                                    permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isMicListening) Color(0xFFDC2626) else EmeraldPrimary
                                        )
                                    ) {
                                        Icon(if (isMicListening) Icons.Default.Stop else Icons.Default.Mic, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isMicListening) "إيقاف المايك" else "ابدأ التسميع بالمايك")
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            val ev = TasmeeNormalizer.compare(expectedSegmentText, liveCombinedSpoken)
                                            tasmeeResult = ev
                                            if (ev.passed) {
                                                AppStateStore.updatePrefs(context) { it.copy(xp = it.xp + 25) }
                                            }
                                        },
                                        enabled = liveCombinedSpoken.isNotBlank()
                                    ) {
                                        Text("تقييم الحفظ")
                                    }

                                    TextButton(onClick = {
                                        committedSpoken = ""
                                        partialSpoken = ""
                                        tasmeeResult = null
                                    }) { Text("مسح") }
                                }

                                tasmeeResult?.let { res ->
                                    Card(
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (res.passed) Color(0x1A198754) else Color(0x1AB68A35)
                                        )
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                "النتيجة: ${res.accuracyPercent}% (${res.matchedCount} من ${res.totalTargetWords} كلمة)",
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (res.passed) {
                                                Text("تسميع متقن ما شاء الله (+25 نقطة XP).", color = EmeraldPrimary, fontSize = 12.sp)
                                            } else if (res.missedWords.isNotEmpty()) {
                                                Text("كلمات بحاجة لمراجعة: ${res.missedWords.take(10).joinToString(" · ")}", fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                val results = remember(searchQuery) {
                    val q = TasmeeNormalizer.normalize(searchQuery)
                    if (q.length < 2) emptyList()
                    else {
                        val list = mutableListOf<Triple<Int, String, Pair<Int, String>>>()
                        for (s in surahs) {
                            val ayList = quran[s.id.toString()].orEmpty()
                            for (a in ayList) {
                                if (TasmeeNormalizer.normalize(a.t).contains(q)) {
                                    list.add(Triple(s.id, s.nameAr, a.n to a.t))
                                    if (list.size >= 80) break
                                }
                            }
                            if (list.size >= 80) break
                        }
                        list
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("ابحث في آيات القرآن الكريم (٦٢٣٦ آية بدون نت)") },
                            leadingIcon = { Icon(Icons.Default.Search, null) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    items(results) { (sId, sName, ayPair) ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedSurahId = sId
                                    subTab = 0
                                },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("سورة $sName — الآية ${ayPair.first}", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = EmeraldPrimary)
                                Text(ayPair.second, fontSize = 16.sp, lineHeight = 26.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

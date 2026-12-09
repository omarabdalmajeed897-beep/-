package com.nooralislam.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nooralislam.app.data.AppPrefsState
import com.nooralislam.app.data.AppStateStore
import com.nooralislam.app.data.QuizStage
import com.nooralislam.app.data.QuranRepository
import com.nooralislam.app.ui.EmeraldPrimary
import com.nooralislam.app.ui.GoldAccent
import kotlinx.coroutines.delay

@Composable
fun GamesScreen(prefs: AppPrefsState) {
    val context = LocalContext.current
    val stages = remember { QuranRepository.getQuizStages(context) }
    val puzzles = remember { QuranRepository.getVersePuzzles(context) }
    val tick by AppStateStore.stateTick.collectAsState()
    val stageScores = remember(tick) { AppStateStore.getStageScores(context) }

    var subTab by remember { mutableIntStateOf(0) }
    var activeStage by remember { mutableStateOf<QuizStage?>(null) }
    var qIdx by remember { mutableIntStateOf(0) }
    var stageCorrect by remember { mutableIntStateOf(0) }
    var selectedOpt by remember { mutableStateOf<Int?>(null) }

    var puzzleIdx by remember { mutableIntStateOf(0) }
    var puzzleChoice by remember { mutableStateOf<Int?>(null) }
    var puzzleShowHint by remember { mutableStateOf(false) }

    val allQuestions = remember(stages) { stages.flatMap { it.questions }.shuffled() }
    var speedRunning by remember { mutableStateOf(false) }
    var speedSeconds by remember { mutableIntStateOf(60) }
    var speedIdx by remember { mutableIntStateOf(0) }
    var speedScore by remember { mutableIntStateOf(0) }

    LaunchedEffect(speedRunning) {
        if (speedRunning) {
            while (speedSeconds > 0 && speedRunning) {
                delay(1000L)
                speedSeconds--
            }
            speedRunning = false
        }
    }

    if (activeStage != null) {
        val st = activeStage!!
        if (qIdx >= st.questions.size) {
            Column(modifier = Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("النتيجة في ${st.titleAr}: $stageCorrect / ${st.questions.size}", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                Text(if (stageCorrect >= 3) "أحسنت! فُتحت المرحلة التالية." else "أجب على 3 أسئلة على الأقل لفتح المرحلة التالية.", fontSize = 14.sp)
                Button(onClick = { activeStage = null }) { Text("العودة للمراحل") }
            }
            return
        }
        val q = st.questions[qIdx]
        Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { activeStage = null }) { Text("خروج") }
                Text("السؤال ${qIdx + 1}/${st.questions.size} — المرحلة ${st.stageNumber}", fontWeight = FontWeight.Bold)
            }
            Card(shape = RoundedCornerShape(16.dp)) {
                Text(q.question, modifier = Modifier.padding(16.dp), fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            q.options.forEachIndexed { idx, opt ->
                val bg = when {
                    selectedOpt == null -> MaterialTheme.colorScheme.surface
                    idx == q.correctIndex -> Color(0xFF198754)
                    idx == selectedOpt -> Color(0xFFB91C1C)
                    else -> MaterialTheme.colorScheme.surface
                }
                val fg = if (selectedOpt != null && (idx == q.correctIndex || idx == selectedOpt)) Color.White else MaterialTheme.colorScheme.onSurface
                Card(
                    colors = CardDefaults.cardColors(containerColor = bg),
                    modifier = Modifier.fillMaxWidth().clickable(enabled = selectedOpt == null) {
                        selectedOpt = idx
                        if (idx == q.correctIndex) stageCorrect++
                    }
                ) {
                    Text(opt, color = fg, modifier = Modifier.padding(14.dp), fontSize = 14.sp)
                }
            }
            if (selectedOpt != null) {
                Text(q.explanation, fontSize = 13.sp, color = GoldAccent)
                Button(onClick = {
                    if (qIdx + 1 == st.questions.size) {
                        AppStateStore.saveStageScore(context, st.stageNumber, stageCorrect)
                        AppStateStore.updatePrefs(context) { it.copy(xp = it.xp + stageCorrect * 10) }
                    }
                    qIdx++
                    selectedOpt = null
                }) {
                    Text(if (qIdx + 1 == st.questions.size) "إنهاء المرحلة" else "السؤال التالي")
                }
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = subTab) {
            Tab(selected = subTab == 0, onClick = { subTab = 0 }, text = { Text("١٠٠ مرحلة") })
            Tab(selected = subTab == 1, onClick = { subTab = 1 }, text = { Text("تحدي ٦٠ ثانية") })
            Tab(selected = subTab == 2, onClick = { subTab = 2 }, text = { Text("أكمل الآية") })
        }

        when (subTab) {
            0 -> {
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(stages, key = { it.stageNumber }) { st ->
                        val unlocked = st.stageNumber == 1 || (stageScores[st.stageNumber - 1] ?: 0) >= 3
                        val best = stageScores[st.stageNumber] ?: 0
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable(enabled = unlocked) {
                                activeStage = st
                                qIdx = 0
                                stageCorrect = 0
                                selectedOpt = null
                            }
                        ) {
                            Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${st.stageNumber}. ${st.titleAr}", fontWeight = FontWeight.Bold, color = if (unlocked) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(st.chapterTitleAr, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(if (unlocked) "أفضل درجة: $best/5" else "مقفلة", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            1 -> {
                Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("تحدي السرعة الإيماني (٦٠ ثانية)", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                    Text("الوقت المتبقي: $speedSeconds ثانية · النقاط: $speedScore · XP الكلي: ${prefs.xp}", fontWeight = FontWeight.Bold, color = GoldAccent)
                    if (!speedRunning) {
                        Button(onClick = {
                            speedSeconds = 60
                            speedScore = 0
                            speedIdx = 0
                            speedRunning = true
                        }) { Text("ابدأ التحدي الآن") }
                    } else if (allQuestions.isNotEmpty()) {
                        val q = allQuestions[speedIdx % allQuestions.size]
                        Card { Text(q.question, modifier = Modifier.padding(14.dp), fontWeight = FontWeight.Bold) }
                        q.options.forEachIndexed { idx, opt ->
                            OutlinedButton(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    if (idx == q.correctIndex) {
                                        speedScore += 20
                                        AppStateStore.updatePrefs(context) { it.copy(xp = it.xp + 20) }
                                    }
                                    speedIdx++
                                }
                            ) { Text(opt) }
                        }
                    }
                }
            }

            else -> {
                val p = puzzles[puzzleIdx % puzzles.size]
                Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("أكمل الآية أو الأثر (${puzzleIdx % puzzles.size + 1}/${puzzles.size})", fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                    Card { Text(p.prompt, modifier = Modifier.padding(16.dp), fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                    p.options.forEachIndexed { idx, opt ->
                        val bg = when {
                            puzzleChoice == null -> MaterialTheme.colorScheme.surface
                            idx == p.correctIndex -> Color(0xFF198754)
                            idx == puzzleChoice -> Color(0xFFB91C1C)
                            else -> MaterialTheme.colorScheme.surface
                        }
                        val fg = if (puzzleChoice != null && (idx == p.correctIndex || idx == puzzleChoice)) Color.White else MaterialTheme.colorScheme.onSurface
                        Card(
                            colors = CardDefaults.cardColors(containerColor = bg),
                            modifier = Modifier.fillMaxWidth().clickable(enabled = puzzleChoice == null) {
                                puzzleChoice = idx
                                if (idx == p.correctIndex) {
                                    AppStateStore.updatePrefs(context) { it.copy(xp = it.xp + 15) }
                                }
                            }
                        ) {
                            Text(opt, color = fg, modifier = Modifier.padding(14.dp))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { puzzleShowHint = !puzzleShowHint }) { Text("تلميح") }
                        Button(onClick = {
                            puzzleIdx++
                            puzzleChoice = null
                            puzzleShowHint = false
                        }) { Text("اللغز التالي") }
                    }
                    if (puzzleShowHint) Text("التلميح: ${p.hint} (${p.ref})", fontSize = 12.sp, color = GoldAccent)
                }
            }
        }
    }
}

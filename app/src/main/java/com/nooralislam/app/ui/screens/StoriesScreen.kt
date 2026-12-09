package com.nooralislam.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nooralislam.app.data.AppStateStore
import com.nooralislam.app.data.ProphetStory
import com.nooralislam.app.data.QuranRepository
import com.nooralislam.app.data.SahabiStory
import com.nooralislam.app.ui.EmeraldPrimary

@Composable
fun StoriesScreen() {
    val context = LocalContext.current
    val prophets = remember { QuranRepository.getProphets(context) }
    val sahaba = remember { QuranRepository.getSahaba(context) }
    val tick by AppStateStore.stateTick.collectAsState()
    val readIds = remember(tick) { AppStateStore.getReadStories(context) }

    var tabIndex by remember { mutableIntStateOf(0) }
    var selectedProphet by remember { mutableStateOf<ProphetStory?>(null) }
    var selectedSahabi by remember { mutableStateOf<SahabiStory?>(null) }

    if (selectedProphet != null) {
        val p = selectedProphet!!
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { selectedProphet = null }) { Text("رجوع لقائمة الأنبياء") }
                    Button(onClick = { AppStateStore.toggleReadStory(context, p.id) }) {
                        Text(if (readIds.contains(p.id)) "مقروءة ✓" else "تحديد كمقروءة")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("${p.nameAr} — ${p.titleAr}", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                Text("${p.eraOrPeople} · ذُكر في القرآن ${p.quranMentions} مرة · (${p.keySurahs})", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(p.paragraphs) { para ->
                Text(para, fontSize = 15.sp, lineHeight = 25.sp)
            }
            item {
                Card(shape = RoundedCornerShape(14.dp)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("المعجزات والدروس المستفادة", fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                        p.miracles.forEach { Text("• $it", fontSize = 13.sp) }
                        p.lessons.forEach { Text("★ $it", fontSize = 13.sp) }
                    }
                }
            }
        }
        return
    }

    if (selectedSahabi != null) {
        val s = selectedSahabi!!
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { selectedSahabi = null }) { Text("رجوع للصحابة") }
                    Button(onClick = { AppStateStore.toggleReadStory(context, s.id) }) {
                        Text(if (readIds.contains(s.id)) "مقروءة ✓" else "تحديد كمقروءة")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("${s.nameAr} — ${s.titleAr}", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                Text("${s.category} · ${s.keyVirtue}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(s.story) { para ->
                Text(para, fontSize = 15.sp, lineHeight = 25.sp)
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tabIndex) {
            Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("قصص الأنبياء (${prophets.size})") })
            Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("سير الصحابة (${sahaba.size})") })
        }

        if (tabIndex == 0) {
            LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(prophets, key = { it.id }) { p ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { selectedProphet = p },
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${p.order}. ${p.nameAr}", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = EmeraldPrimary)
                                Text(p.titleAr, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text(p.summary, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                            }
                            if (readIds.contains(p.id)) {
                                Icon(Icons.Default.CheckCircle, null, tint = EmeraldPrimary)
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(sahaba, key = { it.id }) { s ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { selectedSahabi = s },
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${s.order}. ${s.nameAr}", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = EmeraldPrimary)
                                Text("${s.titleAr} · ${s.category}", fontSize = 12.sp)
                                Text(s.summary, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                            }
                            if (readIds.contains(s.id)) {
                                Icon(Icons.Default.CheckCircle, null, tint = EmeraldPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}

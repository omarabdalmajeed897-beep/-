package com.nooralislam.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.nooralislam.app.data.AppStateStore
import com.nooralislam.app.notifications.NotificationScheduler
import com.nooralislam.app.service.AdhanForegroundService
import com.nooralislam.app.ui.EmeraldPrimary
import com.nooralislam.app.ui.NoorTheme
import com.nooralislam.app.ui.screens.*
import com.nooralislam.app.widget.PrayerWidgetProvider

class MainActivity : ComponentActivity() {

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        NotificationScheduler.rescheduleAll(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleShortcutIntent(intent)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        NotificationScheduler.rescheduleAll(this)
        PrayerWidgetProvider.updateAllWidgets(this)

        setContent {
            val tick by AppStateStore.stateTick.collectAsState()
            val prefs = remember(tick) { AppStateStore.loadPrefs(this) }
            val isAdhanPlaying by AdhanForegroundService.isPlaying.collectAsState()

            var selectedTab by remember { mutableIntStateOf(0) }
            var worshipSubTab by remember { mutableIntStateOf(0) }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                NoorTheme(darkTheme = prefs.isDark) {
                    Scaffold(
                        topBar = {
                            @OptIn(ExperimentalMaterial3Api::class)
                            TopAppBar(
                                title = {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Image(
                                            painter = painterResource(id = R.drawable.noor_logo),
                                            contentDescription = "شعار نور الإسلام",
                                            modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp))
                                        )
                                        Text("نور الإسلام", fontWeight = FontWeight.Bold, color = EmeraldPrimary, fontSize = 18.sp)
                                    }
                                },
                                actions = {
                                    TextButton(
                                        onClick = { AdhanForegroundService.stopPlayback(this@MainActivity) },
                                        colors = ButtonDefaults.textButtonColors(
                                            contentColor = if (isAdhanPlaying) Color(0xFFDC2626) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    ) {
                                        Icon(Icons.Default.VolumeOff, contentDescription = "كتم الأذان", modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isAdhanPlaying) "كتم الآن" else "كتم الأذان", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    IconButton(onClick = {
                                        AppStateStore.updatePrefs(this@MainActivity) { it.copy(isDark = !it.isDark) }
                                    }) {
                                        Icon(if (prefs.isDark) Icons.Default.LightMode else Icons.Default.DarkMode, contentDescription = "المظهر")
                                    }
                                }
                            )
                        },
                        bottomBar = {
                            NavigationBar {
                                val navs = listOf(
                                    Triple(0, "الرئيسية", Icons.Default.Home),
                                    Triple(1, "القرآن", Icons.Default.MenuBook),
                                    Triple(2, "القصص", Icons.Default.AutoStories),
                                    Triple(3, "المسابقات", Icons.Default.Quiz),
                                    Triple(4, "العبادات", Icons.Default.Explore)
                                )
                                navs.forEach { (idx, lbl, icon) ->
                                    NavigationBarItem(
                                        selected = selectedTab == idx,
                                        onClick = { selectedTab = idx },
                                        icon = { Icon(icon, contentDescription = lbl) },
                                        label = { Text(lbl, fontSize = 10.sp) }
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                            when (selectedTab) {
                                0 -> HomeScreen(
                                    prefs = prefs,
                                    isAdhanPlaying = isAdhanPlaying,
                                    onNavigateTab = { selectedTab = it },
                                    onOpenWorshipSubTab = { sub ->
                                        worshipSubTab = sub
                                        selectedTab = 4
                                    }
                                )
                                1 -> QuranScreen(prefs = prefs)
                                2 -> StoriesScreen()
                                3 -> GamesScreen(prefs = prefs)
                                4 -> WorshipScreen(
                                    prefs = prefs,
                                    subTabIndex = worshipSubTab,
                                    onChangeSubTab = { worshipSubTab = it },
                                    isAdhanPlaying = isAdhanPlaying
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShortcutIntent(intent)
    }

    private fun handleShortcutIntent(intent: Intent?) {
        if (intent?.action == "com.nooralislam.app.ACTION_SHORTCUT_MUTE_ADHAN") {
            AdhanForegroundService.stopPlayback(this)
            PrayerWidgetProvider.updateAllWidgets(this)
        }
    }
}

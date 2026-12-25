package com.ferefit.libre

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ferefit.libre.ble.BleManager
import com.ferefit.libre.data.AppRepository
import com.ferefit.libre.data.LocationHelper
import com.ferefit.libre.module.women.WomenHealthStore
import com.ferefit.libre.module.women.toProtocolFrame
import com.ferefit.libre.notifications.WatchLink
import com.ferefit.libre.sync.BleDeviceTransport
import com.ferefit.libre.sync.SyncManager
import com.ferefit.libre.ui.AppModule
import com.ferefit.libre.ui.screens.AiModuleScreen
import com.ferefit.libre.ui.screens.DeviceScreen
import com.ferefit.libre.ui.screens.HealthScreen
import com.ferefit.libre.ui.screens.HomeScreen
import com.ferefit.libre.ui.screens.MapsScreen
import com.ferefit.libre.ui.screens.OnboardingScreen
import com.ferefit.libre.ui.screens.PrayerScreen
import com.ferefit.libre.ui.screens.SettingsScreen
import com.ferefit.libre.ui.screens.SportScreen
import com.ferefit.libre.ui.screens.WatchFaceStoreScreen
import com.ferefit.libre.ui.screens.WhiteNoiseScreen
import com.ferefit.libre.ui.screens.WomenHealthScreen
import com.ferefit.libre.ui.theme.FereFitTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = AppRepository(applicationContext)
        setContent {
            FereFitTheme {
                MainApp(repository)
            }
        }
    }
}

private enum class AppTab(val label: String) {
    Home("Inicio"),
    Health("Salud"),
    Sport("Deporte"),
    Device("Reloj"),
    Settings("Ajustes"),
}

@Composable
private fun MainApp(repo: AppRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bleManager = remember { BleManager(context) }
    val womenHealthStore = remember { WomenHealthStore(context) }
    val syncManager = remember {
        SyncManager(
            repo = repo,
            transport = BleDeviceTransport(bleManager),
            scope = scope,
            locationProvider = { LocationHelper.resolveLocation(context) },
            womenHealthProvider = { womenHealthStore.settings.toProtocolFrame() },
        )
    }
    var tab by remember { mutableStateOf(AppTab.Home) }
    var openModule by remember { mutableStateOf<AppModule?>(null) }

    DisposableEffect(bleManager, syncManager) {
        bleManager.onData = { frame -> syncManager.onDeviceData(frame) }
        bleManager.onConnected = { address, name -> repo.connectDevice(address, name) }
        bleManager.onReady = { syncManager.onDeviceReady() }
        bleManager.onDisconnected = {
            repo.disconnectDevice()
            syncManager.onDeviceDisconnected()
        }
        WatchLink.attach(
            send = { frame -> bleManager.write(frame) },
            ready = { bleManager.isFreeFitReady },
            notificationsEnabled = { repo.notificationsEnabled },
        )
        onDispose {
            WatchLink.detach()
            bleManager.onData = null
            bleManager.onConnected = null
            bleManager.onReady = null
            bleManager.onDisconnected = null
            bleManager.disconnect()
            syncManager.onDeviceDisconnected()
        }
    }

    if (!repo.onboardingDone) {
        OnboardingScreen(repo)
        return
    }

    BackHandler(enabled = openModule != null) {
        openModule = null
    }

    Scaffold(
        bottomBar = {
            if (openModule == null) {
                NavigationBar {
                    AppTab.entries.forEach { item ->
                        NavigationBarItem(
                            selected = tab == item,
                            onClick = { tab = item },
                            icon = {
                                Icon(
                                    imageVector = when (item) {
                                        AppTab.Home -> Icons.Filled.Home
                                        AppTab.Health -> Icons.Filled.Favorite
                                        AppTab.Sport -> Icons.Filled.DirectionsRun
                                        AppTab.Device -> Icons.Filled.Watch
                                        AppTab.Settings -> Icons.Filled.Settings
                                    },
                                    contentDescription = item.label,
                                )
                            },
                            label = { Text(item.label) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            val module = openModule
            if (module != null) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.padding(start = 6.dp, top = 6.dp, end = 12.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(onClick = { openModule = null }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Volver",
                            )
                        }
                        Text(
                            text = module.title,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    when (module) {
                        AppModule.Ai -> AiModuleScreen(repo = repo, modifier = Modifier.weight(1f))
                        AppModule.Maps -> MapsScreen(
                            repo = repo,
                            syncManager = syncManager,
                            modifier = Modifier.weight(1f),
                        )
                        AppModule.Prayer -> PrayerScreen(
                            repo = repo,
                            syncManager = syncManager,
                            modifier = Modifier.weight(1f),
                        )
                        AppModule.WhiteNoise -> WhiteNoiseScreen(modifier = Modifier.weight(1f))
                        AppModule.WomenHealth -> WomenHealthScreen(
                            modifier = Modifier.weight(1f),
                            onSettingsSaved = { syncManager.syncWomenHealthNow() },
                        )
                        AppModule.WatchFaces -> WatchFaceStoreScreen(
                            repo = repo,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            } else {
                when (tab) {
                    AppTab.Home -> HomeScreen(
                        repo = repo,
                        syncManager = syncManager,
                        onOpenDevice = { tab = AppTab.Device },
                    )
                    AppTab.Health -> HealthScreen(repo, syncManager)
                    AppTab.Sport -> SportScreen(repo)
                    AppTab.Device -> DeviceScreen(
                        repo = repo,
                        bleManager = bleManager,
                        syncManager = syncManager,
                    )
                    AppTab.Settings -> SettingsScreen(
                        repo = repo,
                        syncManager = syncManager,
                        onOpenModule = { openModule = it },
                    )
                }
            }
        }
    }
}

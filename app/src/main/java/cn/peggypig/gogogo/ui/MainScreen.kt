package cn.peggypig.gogogo.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.peggypig.gogogo.R
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val config by viewModel.config.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val certSnapshot by viewModel.certSnapshot.collectAsStateWithLifecycle()
    val diagnosticOutput by viewModel.diagnosticOutput.collectAsStateWithLifecycle()
    val binaryStatus = remember { viewModel.binaryStatus() }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        Tab(R.string.nav_home, Icons.Default.Home),
        Tab(R.string.nav_forwards, Icons.AutoMirrored.Filled.List),
        Tab(R.string.nav_exposes, Icons.Default.Share),
        Tab(R.string.nav_logs, Icons.Default.Info),
        Tab(R.string.nav_settings, Icons.Default.Settings),
    )

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            scope.launch {
                snackbarHostState.showSnackbar(context.getString(R.string.msg_notification_denied))
            }
        }
        viewModel.startEngine()
    }

    val startEngine = {
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            viewModel.startEngine()
        } else {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val showMessage: (String) -> Unit = { message ->
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.app_name)) })
        },
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(stringResource(tab.labelRes)) },
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        val modifier = Modifier.padding(innerPadding)
        when (selectedTab) {
            0 -> HomeScreen(
                modifier = modifier,
                config = config,
                status = status,
                certSnapshot = certSnapshot,
                onStart = startEngine,
                onStop = viewModel::stopEngine,
                onOpenSettings = { selectedTab = 4 },
                onOpenForwards = { selectedTab = 1 },
                onOpenExposes = { selectedTab = 2 },
            )

            1 -> ForwardsScreen(
                modifier = modifier,
                config = config,
                status = status,
                onSave = viewModel::saveForwards,
                onMessage = showMessage,
            )

            2 -> ExposesScreen(
                modifier = modifier,
                config = config,
                status = status,
                onSaveExposes = viewModel::saveExposes,
                onSaveAllowClients = viewModel::saveAllowClients,
                onMessage = showMessage,
            )

            3 -> LogsScreen(
                modifier = modifier,
                logs = logs,
                logFile = viewModel.logFile(),
                onClear = viewModel::clearLogs,
                onMessage = showMessage,
            )

            else -> SettingsScreen(
                modifier = modifier,
                config = config,
                certSnapshot = certSnapshot,
                binaryStatus = binaryStatus,
                diagnosticOutput = diagnosticOutput,
                onSave = { viewModel.saveConfig(it) },
                onImportCertificate = viewModel::importCertificate,
                onDeleteCertificate = viewModel::deleteCertificate,
                onRunVersion = viewModel::runVersionCheck,
                onResolveRelay = viewModel::resolveRelay,
                onMessage = showMessage,
            )
        }
    }
}

private data class Tab(
    val labelRes: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

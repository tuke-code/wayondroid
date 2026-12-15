package com.hexadecinull.vineos.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hexadecinull.vineos.R
import com.hexadecinull.vineos.data.models.GuestResolution
import com.hexadecinull.vineos.data.models.VMInstance
import com.hexadecinull.vineos.data.models.VMStatus
import com.hexadecinull.vineos.domain.StorageSizing
import com.hexadecinull.vineos.helper.SnapshotInfo
import com.hexadecinull.vineos.ui.components.displayName
import com.hexadecinull.vineos.ui.viewmodel.InstanceDetailViewModel
import com.hexadecinull.vineos.ui.viewmodel.SnapshotsUiState
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstanceDetailScreen(
    instanceId: String,
    onBack: () -> Unit,
    onLaunch: (String) -> Unit,
    onDeleted: () -> Unit,
    onImportApps: () -> Unit,
    modifier: Modifier = Modifier,
    vm: InstanceDetailViewModel = hiltViewModel(),
) {
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val snapshots by vm.snapshots.collectAsStateWithLifecycle()
    val appResolution by vm.appResolution.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    var showDiagnostics by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(instanceId) {
        vm.load(instanceId)
        vm.loadSnapshots()
    }
    LaunchedEffect(instanceId) { vm.observeSnapshotEvents() }
    LaunchedEffect(snapshots.message) {
        val message = snapshots.message ?: return@LaunchedEffect
        snackbarHost.showSnackbar(message)
        vm.clearSnapshotMessage()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(uiState.instance?.name ?: stringResource(R.string.instance_fallback)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    IconButton(onClick = onImportApps) {
                        Icon(Icons.Filled.Download, contentDescription = stringResource(R.string.import_apps_title))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHost) },
        modifier = modifier,
    ) { padding ->
        val instance = uiState.instance
        if (instance == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(instance.iconEmoji, style = MaterialTheme.typography.displaySmall)
                Column {
                    Text(instance.androidVersionDisplay, style = MaterialTheme.typography.titleMedium)
                    Text(
                        instance.status.displayName(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            DetailRow(stringResource(R.string.detail_ram), stringResource(R.string.label_ram_mb, instance.ramMb))
            DetailRow(stringResource(R.string.detail_storage), StorageSizing.format(instance.storageMb))
            DetailRow(
                stringResource(R.string.detail_root_access),
                stringResource(if (instance.isRooted) R.string.label_enabled else R.string.label_disabled),
            )
            DetailRow(stringResource(R.string.detail_created), DateFormat.getDateTimeInstance().format(Date(instance.createdAt)))
            DetailRow(stringResource(R.string.detail_last_used), DateFormat.getDateTimeInstance().format(Date(instance.lastUsedAt)))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (instance.status == VMStatus.STOPPED || instance.status == VMStatus.ERROR) {
                    Button(
                        onClick = {
                            vm.launch(instance)
                            onLaunch(instance.id)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_launch))
                    }
                } else {
                    OutlinedButton(onClick = { vm.stop(instance) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_stop))
                    }
                }
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    enabled = instance.status == VMStatus.STOPPED || instance.status == VMStatus.ERROR,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete))
                }
            }

            DisplaySection(
                instance = instance,
                appResolution = appResolution,
                onRefreshHz = vm::setRefreshHz,
                onResolution = vm::setResolution,
            )

            SnapshotsSection(
                state = snapshots,
                running = instance.status != VMStatus.STOPPED && instance.status != VMStatus.ERROR,
                onCreate = vm::createSnapshot,
                onRestore = vm::restoreSnapshot,
                onDelete = vm::deleteSnapshot,
            )

            TextButton(onClick = {
                showDiagnostics = !showDiagnostics
                if (showDiagnostics) vm.refreshDiagnostics()
            }) {
                Text(stringResource(if (showDiagnostics) R.string.action_hide_diagnostics else R.string.action_show_diagnostics))
            }

            if (showDiagnostics) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    SelectionContainer {
                        Text(
                            uiState.diagnostics.ifBlank { stringResource(R.string.diagnostics_empty) },
                            modifier = Modifier.padding(12.dp),
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }

    val dialogInstance = uiState.instance
    if (showDeleteConfirm && dialogInstance != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.delete_instance_title, dialogInstance.name)) },
            text = { Text(stringResource(R.string.delete_instance_text)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.delete(dialogInstance)
                    showDeleteConfirm = false
                    onDeleted()
                }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Medium)
    }
}

private val FRAME_RATES = listOf(30, 60, 90, 120)

// The rates the phone's screen can show, plus whatever the instance already has
@Composable
private fun frameRateOptions(current: Int): List<Int> {
    val context = LocalContext.current
    val maxHz = remember(context) {
        val display = (context.getSystemService(android.content.Context.DISPLAY_SERVICE) as android.hardware.display.DisplayManager)
            .getDisplay(android.view.Display.DEFAULT_DISPLAY)
        display?.supportedModes?.maxOfOrNull { it.refreshRate } ?: 60f
    }
    return (FRAME_RATES.filter { it <= maxHz + 1 } + current).distinct().sorted()
}

@Composable
private fun DisplaySection(
    instance: VMInstance,
    appResolution: GuestResolution,
    onRefreshHz: (Int) -> Unit,
    onResolution: (GuestResolution?) -> Unit,
) {
    val resolutionLabels = GuestResolution.entries.associateWith {
        stringResource(
            when (it) {
                GuestResolution.NATIVE -> R.string.resolution_native
                GuestResolution.HIGH -> R.string.resolution_high
                GuestResolution.BALANCED -> R.string.resolution_balanced
                GuestResolution.LOW -> R.string.resolution_low
            },
        )
    }
    val resolutionDescriptions = GuestResolution.entries.associateWith {
        stringResource(
            when (it) {
                GuestResolution.NATIVE -> R.string.resolution_native_desc
                GuestResolution.HIGH -> R.string.resolution_high_desc
                GuestResolution.BALANCED -> R.string.resolution_balanced_desc
                GuestResolution.LOW -> R.string.resolution_low_desc
            },
        )
    }
    val rates = frameRateOptions(instance.refreshHz)
    val rateDescriptions = rates.associateWith {
        stringResource(
            when {
                it < 60 -> R.string.display_hz_low
                it == 60 -> R.string.display_hz_usual
                else -> R.string.display_hz_high
            },
        )
    }
    val appSettingLabel = stringResource(R.string.label_app_setting, resolutionLabels.getValue(appResolution))
    val followsSettings = stringResource(R.string.display_follows_settings)
    Column {
        Text(stringResource(R.string.display_title), style = MaterialTheme.typography.titleSmall)
        ChoiceSettingsItem(
            icon = Icons.Outlined.Speed,
            title = stringResource(R.string.display_frame_rate),
            options = rates,
            selected = instance.refreshHz,
            label = { "$it Hz" },
            description = { rateDescriptions.getValue(it) },
            onSelect = onRefreshHz,
        )
        val resolutions = listOf<GuestResolution?>(null) + GuestResolution.entries
        ChoiceSettingsItem(
            icon = Icons.Outlined.HighQuality,
            title = stringResource(R.string.display_resolution),
            options = resolutions,
            selected = instance.resolution?.let(GuestResolution::fromName),
            label = { it?.let { resolutionLabels.getValue(it) } ?: appSettingLabel },
            description = { it?.let { resolutionDescriptions.getValue(it) } ?: followsSettings },
            onSelect = onResolution,
        )
        Text(
            stringResource(R.string.display_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SnapshotsSection(
    state: SnapshotsUiState,
    running: Boolean,
    onCreate: () -> Unit,
    onRestore: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    var pendingRestore by remember { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.snapshots_title), style = MaterialTheme.typography.titleSmall)
            OutlinedButton(onClick = onCreate, enabled = state.busy == null) { Text(stringResource(R.string.action_create_snapshot)) }
        }
        if (state.busy != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Text(state.busy, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (state.items.isEmpty()) {
            Text(
                stringResource(R.string.snapshot_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        state.items.forEach { item ->
            SnapshotRow(
                item = item,
                canRestore = !running && state.busy == null,
                onRestore = { pendingRestore = item.name },
                onDelete = { onDelete(item.name) },
            )
        }
    }

    pendingRestore?.let { name ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text(stringResource(R.string.snapshot_restore_title, name)) },
            text = { Text(stringResource(R.string.snapshot_restore_text)) },
            confirmButton = {
                TextButton(onClick = {
                    onRestore(name)
                    pendingRestore = null
                }) { Text(stringResource(R.string.action_restore)) }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun SnapshotRow(item: SnapshotInfo, canRestore: Boolean, onRestore: () -> Unit, onDelete: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(item.name, style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(
                    R.string.snapshot_used,
                    StorageSizing.format((item.usedBytes / (1024 * 1024)).toInt().coerceAtLeast(1)),
                    DateFormat.getDateTimeInstance().format(Date(item.createdAtSec * 1000)),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onRestore, enabled = canRestore) { Text(stringResource(R.string.action_restore)) }
        IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.cd_delete_snapshot)) }
    }
}

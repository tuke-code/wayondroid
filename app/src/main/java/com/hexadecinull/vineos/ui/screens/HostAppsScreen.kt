package com.hexadecinull.vineos.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hexadecinull.vineos.R
import com.hexadecinull.vineos.data.models.VMStatus
import com.hexadecinull.vineos.ui.viewmodel.HostApp
import com.hexadecinull.vineos.ui.viewmodel.HostAppsUiState
import com.hexadecinull.vineos.ui.viewmodel.HostAppsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HostAppsScreen(
    instanceId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    vm: HostAppsViewModel = hiltViewModel(),
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importApk(uri)
    }

    LaunchedEffect(instanceId) { vm.load(instanceId) }
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHost.showSnackbar(message, duration = SnackbarDuration.Long)
        vm.clearMessage()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.import_apps_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
        bottomBar = { HostAppsImportBar(state, onImport = vm::importSelected) },
        snackbarHost = { SnackbarHost(snackbarHost) },
        modifier = modifier,
    ) { padding ->
        val instance = state.instance
        if (instance == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        Column(Modifier.fillMaxSize().padding(padding)) {
            Text(
                stringResource(R.string.import_apps_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            OutlinedTextField(
                value = state.query,
                onValueChange = vm::setQuery,
                singleLine = true,
                placeholder = { Text(stringResource(R.string.import_apps_search)) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
            HostAppsFilePickerRow(
                enabled = state.status == VMStatus.RUNNING && !state.importing,
                onClick = { picker.launch(arrayOf("*/*")) },
            )
            if (state.status != VMStatus.RUNNING) {
                HostAppsStartHint(
                    status = state.status,
                    onStart = vm::startInstance,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            when {
                state.loading -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(stringResource(R.string.import_apps_loading), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                state.visibleApps.isEmpty() -> {
                    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text(
                            stringResource(R.string.import_apps_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                else -> {
                    LazyColumn(Modifier.weight(1f)) {
                        items(state.visibleApps, key = { it.packageName }) { app ->
                            HostAppRow(
                                app = app,
                                selected = app.packageName in state.selected,
                                enabled = !state.importing,
                                onToggle = { vm.toggleSelection(app.packageName) },
                            )
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HostAppsFilePickerRow(enabled: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 1.dp,
    ) {
        ListItem(
            headlineContent = { Text(stringResource(R.string.import_apps_from_file)) },
            supportingContent = { Text(stringResource(R.string.import_apps_from_file_desc)) },
            trailingContent = { Icon(Icons.Outlined.KeyboardArrowRight, contentDescription = null) },
            modifier = Modifier.clickable(enabled = enabled, onClick = onClick),
        )
    }
}

@Composable
private fun HostAppsStartHint(status: VMStatus, onStart: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(
                    if (status == VMStatus.BOOTING) R.string.import_apps_booting else R.string.import_apps_stopped,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f),
            )
            if (status == VMStatus.STOPPED || status == VMStatus.ERROR) {
                TextButton(onClick = onStart) {
                    Text(stringResource(R.string.action_start_instance))
                }
            }
        }
    }
}

@Composable
private fun HostAppRow(
    app: HostApp,
    selected: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(app.label, maxLines = 1) },
        supportingContent = { Text("${app.packageName} · API ${app.targetSdk}") },
        leadingContent = { HostAppIcon(app.packageName) },
        trailingContent = {
            Checkbox(
                checked = selected,
                onCheckedChange = { onToggle() },
                enabled = enabled,
            )
        },
        modifier = Modifier.clickable(enabled = enabled, onClick = onToggle),
    )
}

@Composable
private fun HostAppsImportBar(state: HostAppsUiState, onImport: () -> Unit) {
    Surface(tonalElevation = 3.dp) {
        Column {
            if (state.importing) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            Button(
                onClick = onImport,
                enabled = state.selected.isNotEmpty() &&
                    state.status == VMStatus.RUNNING &&
                    !state.importing &&
                    !state.loading,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                val label = when {
                    state.importing -> state.currentApp?.let {
                        stringResource(R.string.import_apps_importing, it)
                    } ?: stringResource(R.string.import_apps_installing_apk)
                    state.selected.isNotEmpty() -> stringResource(R.string.import_apps_import_count, state.selected.size)
                    else -> stringResource(R.string.import_apps_import)
                }
                Text(label)
            }
        }
    }
}

@Composable
private fun HostAppIcon(packageName: String) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, packageName) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val drawable = context.packageManager.getApplicationIcon(packageName)
                val size = (48 * context.resources.displayMetrics.density).toInt()
                drawable.toBitmap(size, size, Bitmap.Config.ARGB_8888).asImageBitmap()
            }.getOrNull()
        }
    }
    val image = bitmap
    if (image != null) {
        Image(
            bitmap = image,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(40.dp),
        )
    } else {
        Icon(
            Icons.Outlined.Android,
            contentDescription = null,
            modifier = Modifier.size(40.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

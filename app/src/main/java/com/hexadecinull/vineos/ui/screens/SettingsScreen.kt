package com.hexadecinull.vineos.ui.screens

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hexadecinull.vineos.AppLanguage
import com.hexadecinull.vineos.AppLanguageStore
import com.hexadecinull.vineos.BuildConfig
import com.hexadecinull.vineos.R
import com.hexadecinull.vineos.data.models.GuestResolution
import com.hexadecinull.vineos.data.models.NavButtonsMode
import com.hexadecinull.vineos.data.models.ScreenFit
import com.hexadecinull.vineos.shizuku.ShizukuStatus
import com.hexadecinull.vineos.ui.components.StorageSizePicker
import com.hexadecinull.vineos.ui.components.rememberMaxStorageMb
import com.hexadecinull.vineos.ui.viewmodel.ProbeState

data class AppSettings(
    val dynamicColor: Boolean = true,
    val keepScreenOn: Boolean = true,
    val defaultRamMb: Int = 1024,
    val defaultStorageMb: Int = 4096,
    val defaultCpuCores: Int = 0,
    val showTechnicalInfo: Boolean = false,
    val allowRootInstances: Boolean = false,
    val navButtons: NavButtonsMode = NavButtonsMode.HIDDEN,
    val screenFit: ScreenFit = ScreenFit.FILL,
    val guestResolution: GuestResolution = GuestResolution.BALANCED,
    val avoidCutout: Boolean = false,
    val guestNetwork: Boolean = true,
    val gpuAcceleration: Boolean = false,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    onAboutClick: () -> Unit,
    onOpenShortcuts: () -> Unit,
    shizukuStatus: ShizukuStatus,
    onRequestShizukuPermission: () -> Unit,
    probeState: ProbeState,
    onRunProbe: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val maxStorageMb = rememberMaxStorageMb()
    val context = LocalContext.current
    val language = AppLanguageStore.get(context)
    val languageLabels = AppLanguage.entries.associateWith {
        stringResource(
            when (it) {
                AppLanguage.System -> R.string.language_system
                AppLanguage.Chinese -> R.string.language_chinese
                AppLanguage.English -> R.string.language_english
            },
        )
    }
    val languageDescriptions = AppLanguage.entries.associateWith {
        stringResource(
            when (it) {
                AppLanguage.System -> R.string.language_system_desc
                AppLanguage.Chinese -> R.string.language_chinese_desc
                AppLanguage.English -> R.string.language_english_desc
            },
        )
    }
    val navButtonLabels = NavButtonsMode.entries.associateWith {
        stringResource(
            when (it) {
                NavButtonsMode.HIDDEN -> R.string.nav_hidden
                NavButtonsMode.AUTO_HIDE -> R.string.nav_autohide
                NavButtonsMode.ALWAYS -> R.string.nav_always
            },
        )
    }
    val navButtonDescriptions = NavButtonsMode.entries.associateWith {
        stringResource(
            when (it) {
                NavButtonsMode.HIDDEN -> R.string.nav_hidden_desc
                NavButtonsMode.AUTO_HIDE -> R.string.nav_autohide_desc
                NavButtonsMode.ALWAYS -> R.string.nav_always_desc
            },
        )
    }
    val screenFitLabels = ScreenFit.entries.associateWith {
        stringResource(
            when (it) {
                ScreenFit.FILL -> R.string.screen_fit_fill
                ScreenFit.KEEP_ASPECT -> R.string.screen_fit_keep
            },
        )
    }
    val screenFitDescriptions = ScreenFit.entries.associateWith {
        stringResource(
            when (it) {
                ScreenFit.FILL -> R.string.screen_fit_fill_desc
                ScreenFit.KEEP_ASPECT -> R.string.screen_fit_keep_desc
            },
        )
    }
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
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                )
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            SettingsSection(title = stringResource(R.string.settings_language)) {
                ChoiceSettingsItem(
                    icon = Icons.Outlined.Language,
                    title = stringResource(R.string.app_language),
                    options = AppLanguage.entries,
                    selected = language,
                    label = { languageLabels.getValue(it) },
                    description = { languageDescriptions.getValue(it) },
                    onSelect = {
                        AppLanguageStore.set(context, it)
                        (context as? Activity)?.recreate()
                    },
                )
            }

            SettingsSection(title = stringResource(R.string.settings_appearance)) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SwitchSettingsItem(
                        icon = Icons.Outlined.Palette,
                        title = stringResource(R.string.settings_material_you),
                        subtitle = stringResource(R.string.settings_material_you_desc),
                        checked = settings.dynamicColor,
                        onCheckedChange = { onSettingsChange(settings.copy(dynamicColor = it)) }
                    )
                }
            }

            SettingsSection(title = stringResource(R.string.settings_vm_defaults)) {
                SliderSettingsItem(
                    icon = Icons.Outlined.Memory,
                    title = stringResource(R.string.settings_default_ram),
                    subtitle = stringResource(R.string.label_ram_mb, settings.defaultRamMb),
                    value = settings.defaultRamMb.toFloat(),
                    valueRange = 512f..4096f,
                    steps = 6,  // 512, 768, 1024, 1536, 2048, 3072, 4096
                    onValueChange = { onSettingsChange(settings.copy(defaultRamMb = it.toInt())) }
                )
                StorageSettingsItem(
                    icon = Icons.Outlined.Storage,
                    title = stringResource(R.string.settings_default_storage),
                    valueMb = settings.defaultStorageMb,
                    maxMb = maxStorageMb,
                    onValueChange = { onSettingsChange(settings.copy(defaultStorageMb = it)) }
                )
                SliderSettingsItem(
                    icon = Icons.Outlined.DeveloperBoard,
                    title = stringResource(R.string.settings_default_cpu),
                    subtitle = if (settings.defaultCpuCores == 0) stringResource(R.string.label_unlimited)
                    else stringResource(R.string.label_cores, settings.defaultCpuCores),
                    value = settings.defaultCpuCores.toFloat(),
                    valueRange = 0f..8f,
                    steps = 7,
                    onValueChange = { onSettingsChange(settings.copy(defaultCpuCores = it.toInt())) }
                )
                SwitchSettingsItem(
                    icon = Icons.Outlined.BrightnessHigh,
                    title = stringResource(R.string.settings_keep_screen_on),
                    subtitle = stringResource(R.string.settings_keep_screen_on_desc),
                    checked = settings.keepScreenOn,
                    onCheckedChange = { onSettingsChange(settings.copy(keepScreenOn = it)) }
                )
            }

            SettingsSection(title = stringResource(R.string.settings_display)) {
                ChoiceSettingsItem(
                    icon = Icons.Outlined.TouchApp,
                    title = stringResource(R.string.settings_nav_buttons),
                    options = NavButtonsMode.entries,
                    selected = settings.navButtons,
                    label = { navButtonLabels.getValue(it) },
                    description = { navButtonDescriptions.getValue(it) },
                    onSelect = { onSettingsChange(settings.copy(navButtons = it)) },
                )
                ChoiceSettingsItem(
                    icon = Icons.Outlined.Fullscreen,
                    title = stringResource(R.string.settings_screen_fit),
                    options = ScreenFit.entries,
                    selected = settings.screenFit,
                    label = { screenFitLabels.getValue(it) },
                    description = { screenFitDescriptions.getValue(it) },
                    onSelect = { onSettingsChange(settings.copy(screenFit = it)) },
                )
                ChoiceSettingsItem(
                    icon = Icons.Outlined.HighQuality,
                    title = stringResource(R.string.settings_guest_resolution),
                    options = GuestResolution.entries,
                    selected = settings.guestResolution,
                    label = { resolutionLabels.getValue(it) },
                    description = { resolutionDescriptions.getValue(it) },
                    onSelect = { onSettingsChange(settings.copy(guestResolution = it)) },
                )
                SwitchSettingsItem(
                    icon = Icons.Outlined.PhoneAndroid,
                    title = stringResource(R.string.settings_avoid_cutout),
                    subtitle = stringResource(R.string.settings_avoid_cutout_desc),
                    checked = settings.avoidCutout,
                    onCheckedChange = { onSettingsChange(settings.copy(avoidCutout = it)) }
                )
                Text(
                    stringResource(R.string.settings_display_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            SettingsSection(title = stringResource(R.string.settings_apps)) {
                NavigateSettingsItem(
                    icon = Icons.Outlined.AddToHomeScreen,
                    title = stringResource(R.string.settings_app_shortcuts),
                    subtitle = stringResource(R.string.settings_app_shortcuts_desc),
                    onClick = onOpenShortcuts,
                )
            }

            SettingsSection(title = stringResource(R.string.settings_advanced)) {
                SwitchSettingsItem(
                    icon = Icons.Outlined.Wifi,
                    title = stringResource(R.string.settings_guest_network),
                    subtitle = stringResource(R.string.settings_guest_network_desc),
                    checked = settings.guestNetwork,
                    onCheckedChange = { onSettingsChange(settings.copy(guestNetwork = it)) }
                )
                SwitchSettingsItem(
                    icon = Icons.Outlined.Memory,
                    title = stringResource(R.string.settings_gpu),
                    subtitle = stringResource(R.string.settings_gpu_desc),
                    checked = settings.gpuAcceleration,
                    onCheckedChange = { onSettingsChange(settings.copy(gpuAcceleration = it)) }
                )
                SwitchSettingsItem(
                    icon = Icons.Outlined.Code,
                    title = stringResource(R.string.settings_tech_info),
                    subtitle = stringResource(R.string.settings_tech_info_desc),
                    checked = settings.showTechnicalInfo,
                    onCheckedChange = { onSettingsChange(settings.copy(showTechnicalInfo = it)) }
                )
                SwitchSettingsItem(
                    icon = Icons.Outlined.AdminPanelSettings,
                    title = stringResource(R.string.settings_allow_root),
                    subtitle = stringResource(R.string.settings_allow_root_desc),
                    checked = settings.allowRootInstances,
                    onCheckedChange = { onSettingsChange(settings.copy(allowRootInstances = it)) }
                )
            }

            SettingsSection(title = stringResource(R.string.settings_shizuku)) {
                ShizukuSettingsContent(
                    status = shizukuStatus,
                    onRequestPermission = onRequestShizukuPermission,
                    probeState = probeState,
                    onRunProbe = onRunProbe,
                )
            }

            SettingsSection(title = stringResource(R.string.settings_about)) {
                NavigateSettingsItem(
                    icon = Icons.Outlined.Info,
                    title = stringResource(R.string.settings_about_wayondroid),
                    subtitle = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    onClick = onAboutClick,
                )
            }
        }
    }
}

@Composable
fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        content()
        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
    }
}

@Composable
fun SwitchSettingsItem(icon: ImageVector, title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        leadingContent = {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailingContent = {
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        },
    )
}

@Composable
fun SliderSettingsItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun StorageSettingsItem(icon: ImageVector, title: String, valueMb: Int, maxMb: Int, onValueChange: (Int) -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(
                    com.hexadecinull.vineos.domain.StorageSizing.format(valueMb),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        StorageSizePicker(valueMb = valueMb, maxMb = maxMb, onValueChange = onValueChange)
    }
}

@Composable
fun <T> ChoiceSettingsItem(
    icon: ImageVector,
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    description: (T) -> String,
    onSelect: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = {
            Text(
                label(selected),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        modifier = Modifier.clickable { open = true },
    )
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                Column {
                    options.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelect(option)
                                    open = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = option == selected, onClick = null)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(label(option), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    description(option),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.action_close)) } },
        )
    }
}

@Composable
fun InfoSettingsItem(icon: ImageVector, title: String, subtitle: String) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        leadingContent = {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        },
    )
}

@Composable
fun NavigateSettingsItem(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        leadingContent = {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        trailingContent = {
            Icon(
                Icons.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun ShizukuSettingsContent(status: ShizukuStatus, onRequestPermission: () -> Unit, probeState: ProbeState, onRunProbe: () -> Unit) {
    val (statusText, statusColor) = when {
        !status.isInstalled -> stringResource(R.string.settings_status_not_installed) to MaterialTheme.colorScheme.onSurfaceVariant
        !status.isRunning -> stringResource(R.string.settings_status_not_running) to MaterialTheme.colorScheme.onSurfaceVariant
        !status.isGranted -> stringResource(R.string.settings_status_no_permission) to MaterialTheme.colorScheme.error
        else -> stringResource(R.string.settings_status_connected, status.serverUid) to MaterialTheme.colorScheme.primary
    }

    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(Icons.Outlined.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(modifier = Modifier.weight(1f)) {
                Text("Shizuku", style = MaterialTheme.typography.bodyLarge)
                Text(statusText, style = MaterialTheme.typography.bodySmall, color = statusColor)
            }
        }

        Spacer(Modifier.height(8.dp))

        when {
            !status.isInstalled -> Text(
                stringResource(R.string.settings_shizuku_install),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            !status.isRunning -> Text(
                stringResource(R.string.settings_shizuku_start),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            !status.isGranted -> FilledTonalButton(onClick = onRequestPermission) { Text(stringResource(R.string.settings_grant_permission)) }
            else -> {
                FilledTonalButton(onClick = onRunProbe, enabled = probeState !is ProbeState.Running) {
                    Text(stringResource(if (probeState is ProbeState.Running) R.string.settings_testing else R.string.settings_test_namespace))
                }
                when (probeState) {
                    is ProbeState.Done -> {
                        val r = probeState.result
                        val ok = stringResource(R.string.settings_ok)
                        val unshare = if (r.unshareOk) ok else stringResource(R.string.settings_errno, r.unshareErrno)
                        val mount = if (r.mountOk) ok else stringResource(R.string.settings_errno, r.mountErrno)
                        val summary = if (r.unshareOk && r.mountOk) {
                            stringResource(R.string.settings_namespace_ok)
                        } else {
                            stringResource(R.string.settings_namespace_blocked, unshare, mount)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (r.unshareOk && r.mountOk) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        )
                    }
                    is ProbeState.Failed -> {
                        Spacer(Modifier.height(6.dp))
                        Text(probeState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    else -> {}
                }
            }
        }
    }
}

package com.hexadecinull.vineos.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hexadecinull.vineos.R
import com.hexadecinull.vineos.appString
import com.hexadecinull.vineos.data.models.VMInstance
import com.hexadecinull.vineos.data.models.VMStatus
import com.hexadecinull.vineos.data.repository.InstanceRepository
import com.hexadecinull.vineos.domain.VineVMManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HostApp(
    val packageName: String,
    val label: String,
    val targetSdk: Int,
)

data class HostAppsUiState(
    val instance: VMInstance? = null,
    val status: VMStatus = VMStatus.STOPPED,
    val apps: List<HostApp> = emptyList(),
    val loading: Boolean = true,
    val query: String = "",
    val selected: Set<String> = emptySet(),
    val importing: Boolean = false,
    val currentApp: String? = null,
    val message: String? = null,
) {
    val visibleApps: List<HostApp>
        get() = if (query.isBlank()) {
            apps
        } else {
            apps.filter { it.label.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true) }
        }
}

@HiltViewModel
class HostAppsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val instanceRepo: InstanceRepository,
    private val vmManager: VineVMManager,
) : ViewModel() {
    private val state = MutableStateFlow(HostAppsUiState())
    val uiState: StateFlow<HostAppsUiState> = state.asStateFlow()

    private var instanceId: String? = null
    private var statusJob: Job? = null

    init {
        viewModelScope.launch {
            instanceRepo.observeAll().collect { list ->
                val id = instanceId
                state.update { it.copy(instance = list.find { instance -> instance.id == id }) }
            }
        }
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) { loadHostApps() }
            state.update { it.copy(apps = apps, loading = false) }
        }
    }

    fun load(id: String) {
        if (instanceId == id) return
        instanceId = id
        state.update {
            it.copy(
                instance = null,
                status = VMStatus.STOPPED,
                query = "",
                selected = emptySet(),
                currentApp = null,
                message = null,
            )
        }
        statusJob?.cancel()
        statusJob = viewModelScope.launch {
            vmManager.statusFlow(id).collect { status -> state.update { it.copy(status = status) } }
        }
    }

    fun setQuery(query: String) = state.update { it.copy(query = query) }

    fun toggleSelection(packageName: String) {
        state.update { current ->
            current.copy(
                selected = if (packageName in current.selected) current.selected - packageName else current.selected + packageName,
            )
        }
    }

    fun startInstance() {
        val instance = state.value.instance ?: return
        viewModelScope.launch {
            instanceRepo.updateStatus(instance.id, VMStatus.BOOTING)
            instanceRepo.touchLastUsed(instance.id)
            vmManager.startInstance(instance)
        }
    }

    fun importSelected() {
        val snapshot = state.value
        val instance = snapshot.instance ?: return
        if (snapshot.importing) return
        if (snapshot.status != VMStatus.RUNNING) {
            state.update { it.copy(message = context.appString(R.string.import_apps_stopped)) }
            return
        }
        val targets = snapshot.apps.filter { it.packageName in snapshot.selected }
        if (targets.isEmpty()) return

        state.update { it.copy(importing = true, currentApp = targets.first().label, message = null) }
        viewModelScope.launch {
            var succeeded = 0
            var firstFailure: HostApp? = null
            var firstError: String? = null
            val failedPackages = mutableSetOf<String>()
            for (app in targets) {
                state.update { it.copy(currentApp = app.label) }
                val result = vmManager.installHostApp(instance, app.packageName)
                if (result.isSuccess) {
                    succeeded++
                } else {
                    failedPackages += app.packageName
                    if (firstFailure == null) {
                        firstFailure = app
                        firstError = result.exceptionOrNull()?.message.orEmpty()
                    }
                }
            }
            val message = when {
                failedPackages.isEmpty() -> context.appString(R.string.import_apps_done)
                succeeded == 0 && targets.size == 1 -> context.appString(
                    R.string.import_apps_failed,
                    firstFailure?.label.orEmpty(),
                    firstError.orEmpty(),
                )
                else -> buildString {
                    append(context.appString(R.string.import_apps_done_count, succeeded, targets.size))
                    firstFailure?.let {
                        append("\n")
                        append(context.appString(R.string.import_apps_failed, it.label, firstError.orEmpty()))
                    }
                }
            }
            state.update {
                it.copy(
                    importing = false,
                    currentApp = null,
                    selected = failedPackages,
                    message = message,
                )
            }
        }
    }

    fun importApk(uri: Uri) {
        val snapshot = state.value
        val instance = snapshot.instance ?: return
        if (snapshot.importing) return
        if (snapshot.status != VMStatus.RUNNING) {
            state.update { it.copy(message = context.appString(R.string.import_apps_stopped)) }
            return
        }
        state.update { it.copy(importing = true, currentApp = null, message = null) }
        viewModelScope.launch {
            val result = vmManager.installHostApk(instance, uri)
            val message = result.fold(
                onSuccess = { context.appString(R.string.import_apps_apk_done) },
                onFailure = {
                    context.appString(
                        R.string.import_apps_apk_failed,
                        it.message ?: context.appString(R.string.import_apps_no_apk),
                    )
                },
            )
            state.update { it.copy(importing = false, currentApp = null, message = message) }
        }
    }

    fun clearMessage() = state.update { it.copy(message = null) }

    private fun loadHostApps(): List<HostApp> {
        val pm = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(launcher, 0)
            .mapNotNull { info ->
                val activity = info.activityInfo ?: return@mapNotNull null
                val application = activity.applicationInfo ?: return@mapNotNull null
                val packageName = activity.packageName ?: return@mapNotNull null
                if (packageName == context.packageName) return@mapNotNull null
                HostApp(
                    packageName = packageName,
                    label = info.loadLabel(pm).toString(),
                    targetSdk = application.targetSdkVersion,
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }
}

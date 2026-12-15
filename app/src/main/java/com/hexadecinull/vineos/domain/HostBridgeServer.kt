package com.hexadecinull.vineos.domain

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.system.Os
import android.util.Base64
import android.util.Log
import androidx.core.graphics.drawable.toBitmap
import com.hexadecinull.vineos.R
import com.hexadecinull.vineos.appString
import com.hexadecinull.vineos.data.models.VMInstance
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * File bridge between the host app and the preinstalled guest importer.
 *
 * The guest sees this directory as /data/vine-bridge. The host publishes the
 * list of phone apps and services install requests from the guest. A guest app
 * cannot read the host's package list; that part always stays on the host.
 */
class HostBridgeServer(
    private val context: Context,
    private val instance: VMInstance,
    private val installPackage: suspend (String) -> Result<String>,
) {
    private val directory = File(instance.storagePath, "rootless/data/vine-bridge")
    private val appsFile = File(directory, "apps.json")
    private val requestFile = File(directory, "request.json")
    private val resultFile = File(directory, "result.json")
    private var job: Job? = null
    private var lastRequestId: String? = null

    fun start(scope: CoroutineScope) {
        if (job != null) return
        job = scope.launch(Dispatchers.IO) { run() }
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    private suspend fun run() {
        prepareDirectory()
        runCatching { publishApps() }.onFailure { Log.w(TAG, "could not publish host apps", it) }
        while (job?.isActive == true) {
            runCatching { processRequest() }.onFailure { Log.w(TAG, "request failed", it) }
            delay(250)
        }
    }

    private fun prepareDirectory() {
        directory.mkdirs()
        runCatching { Os.chmod(directory.path, 0x1FF) }
    }

    private fun publishApps() {
        val pm = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = JSONArray()
        pm.queryIntentActivities(launcher, 0).distinctBy { it.activityInfo?.packageName }.forEach { info ->
            val activity = info.activityInfo ?: return@forEach
            val application = activity.applicationInfo ?: return@forEach
            val packageName = activity.packageName ?: return@forEach
            if (packageName == context.packageName) return@forEach
            val icon = runCatching {
                val drawable = pm.getApplicationIcon(packageName)
                val bitmap = drawable.toBitmap(ICON_SIZE, ICON_SIZE, Bitmap.Config.ARGB_8888)
                val bytes = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, bytes)
                Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
            }.getOrDefault("")
            apps.put(JSONObject().apply {
                put("package", packageName)
                put("label", info.loadLabel(pm).toString())
                put("api", application.targetSdkVersion)
                put("icon", icon)
            })
        }
        val json = JSONObject().apply {
            put("version", PROTOCOL_VERSION)
            put("apps", apps)
        }.toString()
        writePublic(appsFile, json)
    }

    private suspend fun processRequest() {
        if (!requestFile.isFile) return
        val text = runCatching { requestFile.readText() }.getOrNull() ?: return
        val request = runCatching { JSONObject(text) }.getOrNull() ?: run {
            requestFile.delete()
            return
        }
        val id = request.optString("id")
        val packageName = request.optString("package")
        if (id.isBlank() || packageName.isBlank() || id == lastRequestId) return
        lastRequestId = id
        requestFile.delete()
        val result = installPackage(packageName)
        val response = JSONObject().apply {
            put("id", id)
            put("ok", result.isSuccess)
            put(
                "message",
                result.fold(
                    onSuccess = { it },
                    onFailure = { it.message ?: context.appString(R.string.import_apps_no_apk) },
                ),
            )
        }.toString()
        writePublic(resultFile, response)
    }

    private fun writePublic(file: File, text: String) {
        val temp = File(file.parentFile, file.name + ".tmp")
        temp.writeText(text)
        runCatching { Os.chmod(temp.path, 0x1B6) }
        if (!temp.renameTo(file)) {
            file.delete()
            temp.renameTo(file)
        }
        runCatching { Os.chmod(file.path, 0x1B6) }
    }

    companion object {
        private const val TAG = "HostBridge"
        private const val PROTOCOL_VERSION = 1
        private const val ICON_SIZE = 64
    }
}

package com.hexadecinull.vineos.ui.viewmodel

import android.app.ActivityManager
import android.content.Context
import android.content.res.Resources
import android.os.Build
import androidx.lifecycle.ViewModel
import com.hexadecinull.vineos.BuildConfig
import com.hexadecinull.vineos.R
import com.hexadecinull.vineos.appString
import com.hexadecinull.vineos.domain.VineVMManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

data class AboutInfoItem(val label: String, val value: String)
data class AboutInfoSection(val title: String, val items: List<AboutInfoItem>)

@HiltViewModel
class AboutViewModel @Inject constructor(@ApplicationContext private val context: Context, private val vmManager: VineVMManager) :
    ViewModel() {

    val sections: List<AboutInfoSection> = listOf(appSection(), hostOsSection(), deviceSection())

    private fun appSection() = AboutInfoSection(
        title = "Wayondroid",
        items = listOf(
            AboutInfoItem(context.appString(R.string.about_version), "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"),
            AboutInfoItem(context.appString(R.string.about_application_id), BuildConfig.APPLICATION_ID),
            AboutInfoItem(
                context.appString(R.string.about_build_type),
                "${BuildConfig.BUILD_TYPE}${if (BuildConfig.DEBUG) ", ${context.appString(R.string.about_debuggable)}" else ""}",
            ),
        ),
    )

    private fun hostOsSection() = AboutInfoSection(
        title = context.appString(R.string.about_host_android),
        items = listOf(
            AboutInfoItem(context.appString(R.string.about_version), "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"),
            AboutInfoItem(context.appString(R.string.about_security_patch), Build.VERSION.SECURITY_PATCH ?: context.appString(R.string.about_unknown)),
            AboutInfoItem(context.appString(R.string.about_build), Build.DISPLAY),
            AboutInfoItem(context.appString(R.string.about_fingerprint), Build.FINGERPRINT),
        ),
    )

    private fun deviceSection(): AboutInfoSection {
        val memInfo = ActivityManager.MemoryInfo()
        (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.getMemoryInfo(memInfo)
        val totalRamMb = memInfo.totalMem / (1024 * 1024)

        val metrics = Resources.getSystem().displayMetrics
        val soc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}"
        } else {
            context.appString(R.string.about_soc_unknown)
        }

        return AboutInfoSection(
            title = context.appString(R.string.about_device),
            items = listOf(
                AboutInfoItem(context.appString(R.string.about_model), "${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})"),
                AboutInfoItem(context.appString(R.string.about_soc), soc),
                AboutInfoItem(context.appString(R.string.about_board_hardware), "${Build.BOARD} / ${Build.HARDWARE}"),
                AboutInfoItem(context.appString(R.string.about_bootloader), Build.BOOTLOADER),
                AboutInfoItem(context.appString(R.string.about_cpu_cores), Runtime.getRuntime().availableProcessors().toString()),
                AboutInfoItem(context.appString(R.string.about_total_ram), "$totalRamMb MB"),
                AboutInfoItem(context.appString(R.string.about_screen), "${metrics.widthPixels}x${metrics.heightPixels} @ ${metrics.densityDpi}dpi"),
                AboutInfoItem(context.appString(R.string.about_supported_abis), Build.SUPPORTED_ABIS.joinToString(", ")),
                AboutInfoItem(
                    context.appString(R.string.about_64_abis),
                    Build.SUPPORTED_64_BIT_ABIS.joinToString(", ").ifBlank { context.appString(R.string.label_none) },
                ),
                AboutInfoItem(
                    context.appString(R.string.about_32_abis),
                    Build.SUPPORTED_32_BIT_ABIS.joinToString(", ").ifBlank { context.appString(R.string.label_none) },
                ),
                AboutInfoItem(
                    context.appString(R.string.about_aarch32),
                    context.appString(if (vmManager.hostSupports32bit) R.string.about_native else R.string.about_qemu),
                ),
            ),
        )
    }
}

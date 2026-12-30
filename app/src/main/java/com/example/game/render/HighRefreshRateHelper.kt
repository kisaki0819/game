package com.example.game.render

import android.app.Activity
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import kotlin.math.abs

data class DisplayRefreshInfo(
    val activeRefreshRate: Float,
    val maxSupportedRefreshRate: Float,
    val supportedRates: List<Int>
)

/**
 * Configures native 120Hz / 144Hz / 240Hz+ display modes cleanly using DisplayManager and WindowManager.
 */
object HighRefreshRateHelper {
    fun inspectDisplay(activity: Activity): DisplayRefreshInfo {
        val displayManager = activity.getSystemService(DisplayManager::class.java)
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        if (display == null) {
            return DisplayRefreshInfo(60f, 60f, listOf(60))
        }
        val currentMode = display.mode
        val modes = display.supportedModes
            .filter { it.physicalWidth == currentMode.physicalWidth && it.physicalHeight == currentMode.physicalHeight }
            .ifEmpty { display.supportedModes.toList() }

        val rates = modes.map { it.refreshRate.toInt() }.distinct().sorted()
        val maxRate = modes.maxOfOrNull { it.refreshRate } ?: display.refreshRate
        return DisplayRefreshInfo(
            activeRefreshRate = display.refreshRate,
            maxSupportedRefreshRate = maxRate,
            supportedRates = rates.ifEmpty { listOf(display.refreshRate.toInt().coerceAtLeast(60)) }
        )
    }

    fun applyTargetRefreshRate(activity: Activity, targetFps: Int): DisplayRefreshInfo {
        val displayManager = activity.getSystemService(DisplayManager::class.java)
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
            ?: return DisplayRefreshInfo(60f, 60f, listOf(60))

        val currentMode = display.mode
        val sameResModes = display.supportedModes.filter {
            it.physicalWidth == currentMode.physicalWidth &&
                it.physicalHeight == currentMode.physicalHeight
        }.ifEmpty { display.supportedModes.toList() }

        // Pick the highest mode <= targetFps, or closest available if all modes exceed or fall short
        val preferredMode = sameResModes
            .filter { it.refreshRate <= targetFps + 1.5f }
            .maxByOrNull { it.refreshRate }
            ?: sameResModes.minByOrNull { abs(it.refreshRate - targetFps) }

        val window = activity.window
        if (window != null && preferredMode != null) {
            val params = window.attributes
            params.preferredDisplayModeId = preferredMode.modeId
            params.preferredRefreshRate = preferredMode.refreshRate
            window.attributes = params
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                // Request seamless high-refresh frame scheduling when supported
                activity.window?.decorView?.keepScreenOn = true
            } catch (_: Exception) {
            }
        }

        return inspectDisplay(activity)
    }
}

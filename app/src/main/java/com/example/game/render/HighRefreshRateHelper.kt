package com.example.game.render

import android.app.Activity
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import kotlin.math.abs
import kotlin.math.roundToInt

data class DisplayRefreshInfo(
    val activeRefreshRate: Float,
    val maxSupportedRefreshRate: Float
)

/**
 * Configures native 120Hz / 144Hz / 240Hz+ display modes cleanly using DisplayManager and WindowManager.
 */
object HighRefreshRateHelper {
    private fun resolveDisplay(activity: Activity): Display? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity.display?.let { return it }
        }
        val displayManager = activity.getSystemService(DisplayManager::class.java)
        return displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
    }

    fun inspectDisplay(activity: Activity): DisplayRefreshInfo {
        val display = resolveDisplay(activity) ?: return DisplayRefreshInfo(60f, 60f)
        val currentMode = display.mode
        val modes = display.supportedModes
            .filter { it.physicalWidth == currentMode.physicalWidth && it.physicalHeight == currentMode.physicalHeight }
            .ifEmpty { display.supportedModes.toList() }

        val maxRate = modes.maxOfOrNull { it.refreshRate } ?: display.refreshRate
        return DisplayRefreshInfo(
            activeRefreshRate = display.refreshRate.roundToInt().toFloat(),
            maxSupportedRefreshRate = maxRate.roundToInt().toFloat()
        )
    }

    fun applyTargetRefreshRate(activity: Activity, targetFps: Int): DisplayRefreshInfo {
        val display = resolveDisplay(activity) ?: return DisplayRefreshInfo(60f, 60f)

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
            if (preferredMode.physicalWidth == currentMode.physicalWidth &&
                preferredMode.physicalHeight == currentMode.physicalHeight
            ) {
                params.preferredDisplayModeId = preferredMode.modeId
            } else {
                params.preferredDisplayModeId = 0
            }
            params.preferredRefreshRate = preferredMode.refreshRate
            window.attributes = params
        }

        val maxRate = sameResModes.maxOfOrNull { it.refreshRate } ?: display.refreshRate
        val appliedRate = preferredMode?.refreshRate ?: display.refreshRate
        return DisplayRefreshInfo(
            activeRefreshRate = appliedRate.roundToInt().toFloat(),
            maxSupportedRefreshRate = maxRate.roundToInt().toFloat()
        )
    }
}

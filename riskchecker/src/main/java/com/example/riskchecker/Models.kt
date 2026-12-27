package com.example.riskchecker

import android.graphics.drawable.Drawable
import org.json.JSONArray
import org.json.JSONObject

/** Result of [RiskChecker.getAppsByPermissions]. */
data class PermissionResult(
    val apps: List<AppInfo>,
    val unknownLabels: List<String>
)

/**
 * One app that requests at least one of the searched permissions.
 *
 * [grantedLabels] is a bonus field: the subset of [matchedLabels] where the user has
 * actually granted the permission (the rest are only requested in the manifest).
 */
data class AppInfo(
    val appName: String,
    val packageName: String,
    val icon: Drawable?,
    val matchedLabels: List<String>,
    val isSystemApp: Boolean,
    val grantedLabels: List<String> = emptyList()
)

/** One security problem found on the device. */
data class Finding(
    val id: String,
    val severity: String,
    val title: String,
    val details: String
)

/** The full result of [RiskChecker.scan]. */
data class RiskReport(
    val score: Int,
    val scannedAt: Long,
    val findings: List<Finding>
) {
    /** Turns the report into JSON with the exact keys asked for in the task. */
    fun toJson(): String {
        return try {
            val findingsArray = JSONArray()
            for (finding in findings) {
                val item = JSONObject()
                item.put("id", finding.id)
                item.put("severity", finding.severity)
                item.put("title", finding.title)
                item.put("details", finding.details)
                findingsArray.put(item)
            }

            val root = JSONObject()
            root.put("score", score)
            root.put("scannedAt", scannedAt)
            root.put("findings", findingsArray)
            root.toString()
        } catch (e: Exception) {
            // Never throw into the host app. An empty object is still valid JSON.
            "{}"
        }
    }
}

/** The three severity values used in findings. */
object Severity {
    const val HIGH = "HIGH"
    const val MEDIUM = "MEDIUM"
    const val LOW = "LOW"
}

/** The finding ids used in reports. */
object FindingIds {
    const val DEVELOPER_OPTIONS_ON = "DEVELOPER_OPTIONS_ON"
    const val USB_DEBUGGING_ON = "USB_DEBUGGING_ON"
    const val NO_SCREEN_LOCK = "NO_SCREEN_LOCK"
    const val ACCESSIBILITY_APPS = "ACCESSIBILITY_APPS"
    const val OVERLAY_APPS = "OVERLAY_APPS"
    const val CHECK_FAILED = "CHECK_FAILED"

    // Bonus checks (both LOW severity).
    const val DEVICE_ROOTED = "DEVICE_ROOTED"
    const val EMULATOR = "EMULATOR"
}

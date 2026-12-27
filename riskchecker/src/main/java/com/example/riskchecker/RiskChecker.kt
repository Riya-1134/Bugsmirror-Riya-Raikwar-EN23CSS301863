package com.example.riskchecker

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Entry point of the library. It has no screens: it only returns data to the host app.
 *
 * Rule followed everywhere in this class: never throw into the host app.
 * A problem becomes an empty result, `false`, or a CHECK_FAILED finding.
 */
class RiskChecker(context: Context) {

    // Application context, so we never keep an Activity alive by accident.
    private val appContext: Context = context.applicationContext ?: context

    private val mainHandler = Handler(Looper.getMainLooper())

    /** Runs every check on a background thread, then calls [onResult] on the main thread. */
    fun scan(onResult: (RiskReport) -> Unit) {
        backgroundExecutor.execute {
            val report = buildReport()
            mainHandler.post { onResult(report) }
        }
    }

    /** Apps that request any permission behind the given friendly names. */
    fun getAppsByPermissions(labels: List<String>): PermissionResult {
        var unknownLabels: List<String> = emptyList()
        return try {
            val resolved = PermissionMapper.resolve(labels)
            unknownLabels = resolved.unknownLabels

            val apps = ArrayList<AppInfo>()
            if (resolved.targets.isNotEmpty()) {
                for (packageInfo in installedPackagesWithPermissions()) {
                    val app = toAppInfoIfMatching(packageInfo, resolved.targets)
                    if (app != null) apps.add(app)
                }
            }
            apps.sortBy { it.appName.lowercase(Locale.ROOT) }
            PermissionResult(apps, unknownLabels)
        } catch (e: Exception) {
            PermissionResult(emptyList(), unknownLabels)
        }
    }

    /** Opens the system "App info" screen for the app. Returns false if it could not. */
    fun openAppSettings(packageName: String): Boolean {
        return try {
            if (packageName.isBlank()) return false

            // Throws NameNotFoundException when the app is not installed (or not visible to us).
            appContext.packageManager.getApplicationInfo(packageName, 0)

            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", packageName, null)
            )
            // Needed because we start the screen from an application context, not an Activity.
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }

    // ---------------------------------------------------------------------------------------
    // Part B: scan
    // ---------------------------------------------------------------------------------------

    private fun buildReport(): RiskReport {
        val findings = ArrayList<Finding>()

        runCheck("Developer options", findings) { checkDeveloperOptions() }
        runCheck("USB debugging", findings) { checkUsbDebugging() }
        runCheck("Screen lock", findings) { checkScreenLock() }
        runCheck("Accessibility apps", findings) { checkAccessibilityApps() }
        runCheck("Overlay apps", findings) { checkOverlayApps() }
        // Bonus checks.
        runCheck("Root", findings) { checkRooted() }
        runCheck("Emulator", findings) { checkEmulator() }

        return RiskReport(
            score = ScoreCalculator.calculate(findings),
            scannedAt = System.currentTimeMillis(),
            findings = findings
        )
    }

    /**
     * Runs one check. A check returns a Finding when the problem is present, or null when it
     * is not. If the check throws, we add one CHECK_FAILED finding naming that check and carry
     * on with the next one, so a single broken check never stops the scan or crashes the host.
     */
    private fun runCheck(name: String, findings: MutableList<Finding>, check: () -> Finding?) {
        try {
            val finding = check()
            if (finding != null) findings.add(finding)
        } catch (e: Exception) {
            findings.add(
                Finding(
                    id = FindingIds.CHECK_FAILED,
                    severity = Severity.LOW,
                    title = "A check could not run",
                    details = "$name check failed (${e.javaClass.simpleName})"
                )
            )
        }
    }

    private fun checkDeveloperOptions(): Finding? {
        val enabled = Settings.Global.getInt(
            appContext.contentResolver,
            Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
            0
        ) != 0
        if (!enabled) return null
        return Finding(
            FindingIds.DEVELOPER_OPTIONS_ON,
            Severity.MEDIUM,
            "Developer options are on",
            "Settings > System > Developer options"
        )
    }

    private fun checkUsbDebugging(): Finding? {
        val enabled = Settings.Global.getInt(
            appContext.contentResolver,
            Settings.Global.ADB_ENABLED,
            0
        ) != 0
        if (!enabled) return null
        return Finding(
            FindingIds.USB_DEBUGGING_ON,
            Severity.MEDIUM,
            "USB debugging is on",
            "Settings > Developer options > USB debugging"
        )
    }

    private fun checkScreenLock(): Finding? {
        val keyguard = appContext.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        // isDeviceSecure is true when a PIN, pattern or password is set.
        if (keyguard.isDeviceSecure) return null
        return Finding(
            FindingIds.NO_SCREEN_LOCK,
            Severity.MEDIUM,
            "No screen lock is set",
            "Settings > Security > Screen lock"
        )
    }

    private fun checkAccessibilityApps(): Finding? {
        val manager =
            appContext.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val enabledServices = manager.getEnabledAccessibilityServiceList(
            AccessibilityServiceInfo.FEEDBACK_ALL_MASK
        )

        // A set, because one app can have more than one accessibility service.
        val appNames = LinkedHashSet<String>()
        for (service in enabledServices) {
            val appInfo = service.resolveInfo?.serviceInfo?.applicationInfo ?: continue
            if (shouldIgnore(appInfo)) continue
            appNames.add(appLabel(appInfo))
        }

        if (appNames.isEmpty()) return null
        return Finding(
            FindingIds.ACCESSIBILITY_APPS,
            Severity.HIGH,
            "Apps have an accessibility service turned on",
            appNames.joinToString(", ")
        )
    }

    private fun checkOverlayApps(): Finding? {
        val appNames = ArrayList<String>()
        for (packageInfo in installedPackagesWithPermissions()) {
            val appInfo = packageInfo.applicationInfo ?: continue
            if (shouldIgnore(appInfo)) continue

            val requested = packageInfo.requestedPermissions ?: continue
            if (requested.contains(OVERLAY_PERMISSION)) {
                appNames.add(appLabel(appInfo))
            }
        }

        if (appNames.isEmpty()) return null
        appNames.sort()
        return Finding(
            FindingIds.OVERLAY_APPS,
            Severity.MEDIUM,
            "Apps can draw over other apps",
            appNames.joinToString(", ")
        )
    }

    private fun checkRooted(): Finding? {
        val suPath = SU_PATHS.firstOrNull { File(it).exists() } ?: return null
        return Finding(
            FindingIds.DEVICE_ROOTED,
            Severity.LOW,
            "Device looks rooted",
            "Found $suPath"
        )
    }

    private fun checkEmulator(): Finding? {
        val looksLikeEmulator = Build.FINGERPRINT.startsWith("generic") ||
            Build.FINGERPRINT.contains("emulator") ||
            Build.MODEL.contains("Emulator") ||
            Build.MODEL.contains("Android SDK built for") ||
            Build.PRODUCT.contains("sdk_gphone") ||
            Build.HARDWARE.contains("goldfish") ||
            Build.HARDWARE.contains("ranchu")
        if (!looksLikeEmulator) return null
        return Finding(
            FindingIds.EMULATOR,
            Severity.LOW,
            "Running on an emulator",
            Build.MODEL
        )
    }

    // ---------------------------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------------------------

    /**
     * Builds an AppInfo when the app requests at least one wanted permission, otherwise null.
     * `targets` maps a label to the permissions behind it.
     */
    private fun toAppInfoIfMatching(
        packageInfo: PackageInfo,
        targets: Map<String, Set<String>>
    ): AppInfo? {
        return try {
            val appInfo = packageInfo.applicationInfo ?: return null
            val requested = packageInfo.requestedPermissions ?: return null
            val flags = packageInfo.requestedPermissionsFlags

            // Split what the app requests into "all requested" and "requested AND granted".
            val requestedSet = HashSet<String>()
            val grantedSet = HashSet<String>()
            for (i in requested.indices) {
                requestedSet.add(requested[i])
                val granted = flags != null && i < flags.size &&
                    (flags[i] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
                if (granted) grantedSet.add(requested[i])
            }

            val matchedLabels = ArrayList<String>()
            val grantedLabels = ArrayList<String>()
            for ((label, permissions) in targets) {
                if (permissions.any { it in requestedSet }) matchedLabels.add(label)
                if (permissions.any { it in grantedSet }) grantedLabels.add(label)
            }
            if (matchedLabels.isEmpty()) return null

            AppInfo(
                appName = appLabel(appInfo),
                packageName = packageInfo.packageName,
                icon = loadIcon(appInfo),
                matchedLabels = matchedLabels,
                isSystemApp = isSystemApp(appInfo),
                grantedLabels = grantedLabels
            )
        } catch (e: Exception) {
            // One odd app must not break the whole search.
            null
        }
    }

    /**
     * Installed apps together with the permissions they request.
     * On Android 11+ this only returns apps allowed by the <queries> block in our manifest.
     */
    private fun installedPackagesWithPermissions(): List<PackageInfo> {
        val packageManager = appContext.packageManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getInstalledPackages(
                PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.getInstalledPackages(PackageManager.GET_PERMISSIONS)
        }
    }

    /** System apps and the host app itself are skipped in the accessibility/overlay checks. */
    private fun shouldIgnore(appInfo: ApplicationInfo): Boolean {
        return isSystemApp(appInfo) || appInfo.packageName == appContext.packageName
    }

    private fun isSystemApp(appInfo: ApplicationInfo): Boolean {
        return (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
    }

    private fun appLabel(appInfo: ApplicationInfo): String {
        return try {
            appContext.packageManager.getApplicationLabel(appInfo).toString()
        } catch (e: Exception) {
            appInfo.packageName
        }
    }

    private fun loadIcon(appInfo: ApplicationInfo) = try {
        appContext.packageManager.getApplicationIcon(appInfo)
    } catch (e: Exception) {
        null
    }

    private companion object {
        const val OVERLAY_PERMISSION = "android.permission.SYSTEM_ALERT_WINDOW"

        val SU_PATHS = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/system/su",
            "/vendor/bin/su",
            "/su/bin/su"
        )

        // One shared background thread for all scans.
        val backgroundExecutor = Executors.newSingleThreadExecutor()
    }
}

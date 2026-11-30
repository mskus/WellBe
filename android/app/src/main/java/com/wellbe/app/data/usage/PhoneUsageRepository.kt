package com.wellbe.app.data.usage

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Process
import android.provider.Settings
import com.wellbe.app.data.model.AppUsageItem
import com.wellbe.app.data.model.DataVerificationStatus
import com.wellbe.app.data.model.DigitalTrackingSettings
import java.time.LocalDate
import java.time.ZoneId

data class PhoneUsageSnapshot(
    val permissionGranted: Boolean,
    val paused: Boolean,
    val totalActiveMinutes: Int?,
    val socialMinutes: Int?,
    val topApps: List<AppUsageItem>,
    val status: DataVerificationStatus
)

/**
 * Reads Android foreground phone usage via UsageStatsManager.
 * Requires explicit user grant in System Settings -> Usage Access.
 */
class PhoneUsageRepository(private val context: Context) {

    fun hasUsageAccessPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun createUsageAccessSettingsIntent(): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun readTodayUsage(settings: DigitalTrackingSettings): PhoneUsageSnapshot {
        if (settings.paused) {
            return PhoneUsageSnapshot(
                permissionGranted = hasUsageAccessPermission(),
                paused = true,
                totalActiveMinutes = null,
                socialMinutes = null,
                topApps = emptyList(),
                status = DataVerificationStatus.MISSING
            )
        }

        val granted = hasUsageAccessPermission()
        if (!granted) {
            return PhoneUsageSnapshot(
                permissionGranted = false,
                paused = false,
                totalActiveMinutes = null,
                socialMinutes = null,
                topApps = emptyList(),
                status = DataVerificationStatus.MISSING
            )
        }

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return PhoneUsageSnapshot(true, false, null, null, emptyList(), DataVerificationStatus.MISSING)

        val zone = ZoneId.systemDefault()
        val startOfDayMs = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
        val nowMs = System.currentTimeMillis()

        val rawStats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startOfDayMs, nowMs)
            .orEmpty()

        val excluded = settings.excludedPackages.toSet()
        val social = settings.socialPackages.toSet()

        val aggregatedByPkg = rawStats
            .filter { it.totalTimeInForeground > 0L && it.packageName !in excluded }
            .groupBy { it.packageName }
            .mapValues { (_, list) -> list.sumOf { it.totalTimeInForeground } }

        val items = aggregatedByPkg
            .map { (pkg, totalMs) ->
                val minutes = (totalMs / 60_000L).toInt()
                AppUsageItem(
                    packageName = pkg,
                    label = resolveAppLabel(pkg),
                    minutes = minutes,
                    isSocial = pkg in social
                )
            }
            .filter { it.minutes > 0 }
            .sortedByDescending { it.minutes }

        val totalMinutes = items.sumOf { it.minutes }
        val socialMinutes = items.filter { it.isSocial }.sumOf { it.minutes }

        return PhoneUsageSnapshot(
            permissionGranted = true,
            paused = false,
            totalActiveMinutes = totalMinutes,
            socialMinutes = socialMinutes,
            topApps = items.take(8),
            status = DataVerificationStatus.VERIFIED
        )
    }

    private fun resolveAppLabel(packageName: String): String {
        return runCatching {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            pm.getApplicationLabel(info).toString()
        }.getOrElse {
            packageName.substringAfterLast('.')
        }
    }
}

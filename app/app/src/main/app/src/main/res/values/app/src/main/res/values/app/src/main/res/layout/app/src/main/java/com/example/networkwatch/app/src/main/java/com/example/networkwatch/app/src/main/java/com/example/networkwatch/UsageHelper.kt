package com.example.networkwatch

import android.app.usage.NetworkStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.net.ConnectivityManager
import java.util.Calendar

data class AppUsage(val name: String, val minutes: Long)

object UsageHelper {

    /** Top apps on this phone by foreground time in the last 24 hours. */
    fun topApps(context: Context, limit: Int = 10): List<AppUsage> {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val end = System.currentTimeMillis()
        val start = end - 24L * 60 * 60 * 1000
        val pm = context.packageManager

        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end)
        return stats.groupBy { it.packageName }
            .mapValues { (_, list) -> list.sumOf { it.totalTimeInForeground } }
            .filter { it.value > 0 }
            .toList()
            .sortedByDescending { it.second }
            .take(limit)
            .map { (pkg, ms) ->
                val label = try {
                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                } catch (_: Exception) {
                    pkg
                }
                AppUsage(label, ms / 60000)
            }
    }

    /** Wi-Fi data used by this phone since midnight, in bytes. -1 if unavailable. */
    fun wifiBytesToday(context: Context): Long {
        val nsm = context.getSystemService(Context.NETWORK_STATS_SERVICE) as NetworkStatsManager
        val midnight = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return try {
            val bucket = nsm.querySummaryForDevice(
                ConnectivityManager.TYPE_WIFI, null, midnight, System.currentTimeMillis()
            )
            bucket.rxBytes + bucket.txBytes
        } catch (_: Exception) {
            -1L
        }
    }
}

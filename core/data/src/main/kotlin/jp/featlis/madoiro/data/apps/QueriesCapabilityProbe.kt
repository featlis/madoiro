package jp.featlis.madoiro.data.apps

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.UserManager
import jp.featlis.madoiro.domain.model.AppKey
import jp.featlis.madoiro.domain.model.LaunchableAppSample
import jp.featlis.madoiro.domain.model.QueriesProbeResult
import java.util.Locale

object QueriesCapabilityProbe {

    private const val MAX_SAMPLE_APPS = 5

    fun inspect(context: Context): QueriesProbeResult {
        val packageManager = context.packageManager
        val selfPackageName = context.packageName
        val userHandle = Process.myUserHandle()
        val userManager = context.getSystemService(Context.USER_SERVICE) as? UserManager
        val userSerialNumber = userManager?.getSerialNumberForUser(userHandle) ?: 0L
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps

        val allActivities = launcherApps?.getActivityList(null, userHandle).orEmpty()
        val externalActivities = allActivities.filter {
            it.componentName.packageName != selfPackageName
        }

        val externalPackages = externalActivities
            .map { it.componentName.packageName }
            .distinct()

        val launchIntentResolvedCount = externalPackages.count { pkg ->
            packageManager.getLaunchIntentForPackage(pkg) != null
        }

        val sampleDeletePackage = externalPackages.firstOrNull() ?: selfPackageName
        val deleteIntent = Intent(
            Intent.ACTION_DELETE,
            Uri.fromParts("package", sampleDeletePackage, null),
        )
        val deleteIntentResolvable = resolveActivity(packageManager, deleteIntent) != null

        val sampleApps = externalActivities
            .map { info ->
                val label = info.label?.toString()?.takeIf { it.isNotBlank() }
                    ?: info.componentName.packageName
                LaunchableAppSample(
                    appKey = AppKey(
                        packageName = info.componentName.packageName,
                        className = info.componentName.className,
                        userSerialNumber = userSerialNumber,
                    ),
                    label = label,
                )
            }
            .sortedWith(
                compareBy<LaunchableAppSample> { it.label.lowercase(Locale.ROOT) }
                    .thenBy { it.appKey.packageName }
                    .thenBy { it.appKey.className },
            )
            .take(MAX_SAMPLE_APPS)

        return QueriesProbeResult(
            apiLevel = Build.VERSION.SDK_INT,
            selfPackageName = selfPackageName,
            totalLauncherActivities = allActivities.size,
            externalLauncherActivities = externalActivities.size,
            selfExcludedFromExternal = externalActivities.none {
                it.componentName.packageName == selfPackageName
            },
            launchIntentResolvedCount = launchIntentResolvedCount,
            deleteIntentResolvable = deleteIntentResolvable,
            homeRoleStatus = DefaultHomeChecker.inspect(context),
            sampleApps = sampleApps,
        )
    }

    fun launchSampleApp(
        context: Context,
        sample: LaunchableAppSample,
        sourceBounds: Rect? = null,
        activityOptions: Bundle? = null,
    ): Boolean {
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
        val userManager = context.getSystemService(Context.USER_SERVICE) as? UserManager
        val targetUser = userManager?.getUserForSerialNumber(sample.appKey.userSerialNumber)
            ?: Process.myUserHandle()
        val component = ComponentName(sample.appKey.packageName, sample.appKey.className)

        if (launcherApps != null) {
            try {
                launcherApps.startMainActivity(component, targetUser, sourceBounds, activityOptions)
                return true
            } catch (_: Exception) {
                // Fall back to PackageManager launch intent below.
            }
        }

        val launchIntent = context.packageManager.getLaunchIntentForPackage(sample.appKey.packageName)
            ?: return false
        return try {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent, activityOptions)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun resolveActivity(packageManager: PackageManager, intent: Intent): ResolveInfo? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.resolveActivity(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
    }
}

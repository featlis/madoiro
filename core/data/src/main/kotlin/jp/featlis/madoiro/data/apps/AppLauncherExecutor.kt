package jp.featlis.madoiro.data.apps

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import android.os.Process
import android.os.UserManager
import android.provider.Settings
import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.domain.model.AppKey

object AppLauncherExecutor {

    fun launchApp(
        context: Context,
        appKey: AppKey,
        sourceBounds: Rect? = null,
        activityOptions: Bundle? = null,
    ): Boolean {
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
        val userManager = context.getSystemService(Context.USER_SERVICE) as? UserManager
        val personalUser = Process.myUserHandle()
        val personalSerial = userManager?.getSerialNumberForUser(personalUser) ?: 0L
        val resolvedUser = userManager?.getUserForSerialNumber(appKey.userSerialNumber)
        // Personal-profile-only: never launch or fall back via PackageManager for foreign profiles.
        val targetUser = when {
            resolvedUser != null && resolvedUser == personalUser -> resolvedUser
            resolvedUser == null && appKey.userSerialNumber == personalSerial -> personalUser
            else -> return false
        }
        val component = ComponentName(appKey.packageName, appKey.className)

        if (launcherApps != null) {
            try {
                launcherApps.startMainActivity(component, targetUser, sourceBounds, activityOptions)
                return true
            } catch (_: Exception) {
                // Fall back to PackageManager launch intent below for personal profile.
            }
        }

        if (appKey.userSerialNumber != personalSerial) return false
        val launchIntent = context.packageManager.getLaunchIntentForPackage(appKey.packageName)
            ?: return false
        return try {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent, activityOptions)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openAppInfo(context: Context, packageName: String): Boolean {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun requestUninstallOrFallback(context: Context, appEntry: AppEntry): Boolean {
        if (appEntry.isSystemApp) {
            return openAppInfo(context, appEntry.appKey.packageName)
        }
        val deleteIntent = Intent(
            Intent.ACTION_DELETE,
            Uri.fromParts("package", appEntry.appKey.packageName, null),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(deleteIntent)
            true
        }.getOrDefault(false)
    }
}

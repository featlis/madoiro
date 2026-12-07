package jp.featlis.madoiro.data.apps

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import android.provider.Settings
import jp.featlis.madoiro.domain.model.HomeRoleStatus

object DefaultHomeChecker {

    private const val ANDROID_RESOLVER_PACKAGE = "android"

    private val homeIntent: Intent
        get() = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }

    sealed interface DefaultHomeSwitchAction {
        data class RequestRole(val intent: Intent) : DefaultHomeSwitchAction
        data class OpenHomeSettings(val intent: Intent) : DefaultHomeSwitchAction
    }

    fun evaluateResolvedHome(
        selfPackageName: String,
        resolvedPackageName: String?,
        resolvedActivityName: String?,
        isHomeRoleHeld: Boolean? = null,
    ): HomeRoleStatus {
        val normalizedPackage = resolvedPackageName
            ?.takeIf { it.isNotBlank() && it != ANDROID_RESOLVER_PACKAGE }
        val normalizedActivity = if (normalizedPackage == null) {
            null
        } else {
            resolvedActivityName?.takeIf { it.isNotBlank() }
        }
        val pmMatches = selfPackageName.isNotBlank() &&
            normalizedPackage != null &&
            normalizedPackage == selfPackageName
        val isDefault = (isHomeRoleHeld == true) || pmMatches

        return HomeRoleStatus(
            isDefaultHome = isDefault,
            currentDefaultPackage = normalizedPackage,
            currentDefaultActivity = normalizedActivity,
        )
    }

    fun inspect(context: Context): HomeRoleStatus {
        val isHomeRoleHeld = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                roleManager.isRoleHeld(RoleManager.ROLE_HOME)
            } else {
                null
            }
        } else {
            null
        }
        val resolveInfo = resolveHomeActivity(context.packageManager)
        val activityInfo = resolveInfo?.activityInfo
        return evaluateResolvedHome(
            selfPackageName = context.packageName,
            resolvedPackageName = activityInfo?.packageName,
            resolvedActivityName = activityInfo?.name,
            isHomeRoleHeld = isHomeRoleHeld,
        )
    }

    fun createSwitchToDefaultAction(context: Context): DefaultHomeSwitchAction {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null &&
                roleManager.isRoleAvailable(RoleManager.ROLE_HOME) &&
                !roleManager.isRoleHeld(RoleManager.ROLE_HOME)
            ) {
                return DefaultHomeSwitchAction.RequestRole(
                    roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME),
                )
            }
        }
        return DefaultHomeSwitchAction.OpenHomeSettings(createOpenHomeSettingsIntent())
    }

    fun createOpenHomeSettingsIntent(): Intent = Intent(Settings.ACTION_HOME_SETTINGS)

    private fun resolveHomeActivity(packageManager: PackageManager): ResolveInfo? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.resolveActivity(
                homeIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }
    }
}

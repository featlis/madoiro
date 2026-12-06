package jp.featlis.madoiro.domain.model

data class LaunchableAppSample(
    val appKey: AppKey,
    val label: String,
)

data class QueriesProbeResult(
    val apiLevel: Int,
    val selfPackageName: String,
    val totalLauncherActivities: Int,
    val externalLauncherActivities: Int,
    val selfExcludedFromExternal: Boolean,
    val launchIntentResolvedCount: Int,
    val deleteIntentResolvable: Boolean,
    val homeRoleStatus: HomeRoleStatus,
    val sampleApps: List<LaunchableAppSample>,
)

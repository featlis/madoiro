package jp.featlis.madoiro.data.apps

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import androidx.annotation.RequiresApi
import jp.featlis.madoiro.data.db.AppUsageLocalEntity
import jp.featlis.madoiro.data.db.FavoriteAppEntity
import jp.featlis.madoiro.data.db.HiddenAppEntity
import jp.featlis.madoiro.data.db.toAppKey
import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.domain.model.AppKey
import jp.featlis.madoiro.domain.search.BuiltinAliasDictionary
import jp.featlis.madoiro.domain.search.IndexBucketResolver
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.Collator
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

@OptIn(ExperimentalCoroutinesApi::class)
class LauncherAppsRepository(
    context: Context,
    refreshDispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1),
    private val onPackageInvalidated: (String) -> Unit = {},
) {
    private val appContext = context.applicationContext
    private val launcherApps = appContext.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
    private val userManager = appContext.getSystemService(Context.USER_SERVICE) as? UserManager
    private val selfPackageName = appContext.packageName

    private val refreshScope = CoroutineScope(SupervisorJob() + refreshDispatcher)
    private val refreshLock = Any()
    private val hasLoadedOnce = AtomicBoolean(false)

    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps.asStateFlow()

    @Volatile
    private var callbackRegistered = false

    @Volatile
    private var cachedTransliterator: Any? = null

    val isCallbackRegistered: Boolean
        get() = callbackRegistered

    private val launcherCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            onPackageInvalidated(packageName)
            refreshAsync()
        }

        override fun onPackageAdded(packageName: String, user: UserHandle) {
            onPackageInvalidated(packageName)
            refreshAsync()
        }

        override fun onPackageChanged(packageName: String, user: UserHandle) {
            onPackageInvalidated(packageName)
            refreshAsync()
        }

        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            packageNames.forEach(onPackageInvalidated)
            refreshAsync()
        }

        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            packageNames.forEach(onPackageInvalidated)
            refreshAsync()
        }
    }

    /**
     * Registers [LauncherApps.Callback] once and triggers initial async load if not yet loaded.
     */
    fun ensureStarted() {
        val la = launcherApps
        if (!callbackRegistered && la != null) {
            synchronized(refreshLock) {
                if (!callbackRegistered) {
                    runCatching {
                        la.registerCallback(launcherCallback, Handler(Looper.getMainLooper()))
                        callbackRegistered = true
                    }
                }
            }
        }
        if (!hasLoadedOnce.get()) {
            refreshAsync()
        }
    }

    fun start() {
        ensureStarted()
    }

    fun stop() {
        val la = launcherApps
        if (callbackRegistered && la != null) {
            runCatching {
                la.unregisterCallback(launcherCallback)
            }
            callbackRegistered = false
        }
    }

    fun refreshAsync(): Job {
        return refreshScope.launch {
            refresh()
        }
    }

    fun refresh() {
        synchronized(refreshLock) {
            val userHandle = Process.myUserHandle()
            val userSerial = userManager?.getSerialNumberForUser(userHandle) ?: 0L
            val activities = launcherApps?.getActivityList(null, userHandle).orEmpty()
            val collator = Collator.getInstance(Locale.JAPANESE).apply {
                strength = Collator.PRIMARY
            }

            val entries = activities
                .asSequence()
                .filter { it.componentName.packageName != selfPackageName }
                .map { info -> toAppEntry(info, userSerial) }
                .sortedWith { a, b ->
                    val bucketCmp = IndexBucketResolver.bucketOrder(a.indexBucket)
                        .compareTo(IndexBucketResolver.bucketOrder(b.indexBucket))
                    if (bucketCmp != 0) return@sortedWith bucketCmp

                    val readingA = a.readingHint ?: a.label
                    val readingB = b.readingHint ?: b.label
                    val readingCmp = collator.compare(readingA, readingB)
                    if (readingCmp != 0) return@sortedWith readingCmp

                    val labelCmp = collator.compare(a.label, b.label)
                    if (labelCmp != 0) return@sortedWith labelCmp

                    a.appKey.packageName.compareTo(b.appKey.packageName)
                }
                .toList()

            _apps.value = entries
            hasLoadedOnce.set(true)
        }
    }

    private fun toAppEntry(info: LauncherActivityInfo, userSerial: Long): AppEntry {
        val label = info.label?.toString()?.takeIf { it.isNotBlank() }
            ?: info.componentName.packageName
        val appFlags = info.applicationInfo.flags
        val isSystemApp = (appFlags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
            (appFlags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0

        val readingHint = resolveReadingHint(label)
        val indexBucket = IndexBucketResolver.resolveBucket(label, readingHint)

        return AppEntry(
            appKey = AppKey(
                packageName = info.componentName.packageName,
                className = info.componentName.className,
                userSerialNumber = userSerial,
            ),
            label = label,
            readingHint = readingHint,
            indexBucket = indexBucket,
            isSystemApp = isSystemApp,
        )
    }

    private fun resolveReadingHint(label: String): String? {
        BuiltinAliasDictionary.readingForLabel(label)?.let { return it }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && containsCjkIdeograph(label)) {
            return runCatching {
                val transliterator = getOrCreateTransliterator()
                Api29Transliterator.transliterate(transliterator, label)
                    .trim()
                    .takeIf { it.isNotBlank() }
            }.getOrNull()
        }
        return null
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun getOrCreateTransliterator(): android.icu.text.Transliterator {
        val existing = cachedTransliterator as? android.icu.text.Transliterator
        if (existing != null) return existing
        return Api29Transliterator.create().also { cachedTransliterator = it }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private object Api29Transliterator {
        fun create(): android.icu.text.Transliterator {
            return android.icu.text.Transliterator.getInstance("Han-Latin; Latin-Hiragana")
        }

        fun transliterate(
            transliterator: android.icu.text.Transliterator,
            input: String,
        ): String {
            return transliterator.transliterate(input)
        }
    }

    private fun containsCjkIdeograph(text: String): Boolean {
        return text.any { ch -> ch in '\u4E00'..'\u9FFF' }
    }

    companion object {
        fun mergeAppState(
            rawApps: List<AppEntry>,
            favorites: List<FavoriteAppEntity>,
            hiddenApps: List<HiddenAppEntity>,
            usage: List<AppUsageLocalEntity>,
        ): List<AppEntry> {
            val favoriteOrderByKey = favorites.associate { it.toAppKey() to it.orderIndex }
            val hiddenKeys = hiddenApps.mapTo(HashSet()) { it.toAppKey() }
            val usageByKey = usage.associateBy { it.toAppKey() }

            return rawApps.map { entry ->
                val favOrder = favoriteOrderByKey[entry.appKey]
                val usageRow = usageByKey[entry.appKey]
                entry.copy(
                    isFavorite = favOrder != null,
                    favoriteOrder = favOrder,
                    isHidden = entry.appKey in hiddenKeys,
                    launchCount = usageRow?.launchCount ?: 0,
                    lastLaunchedAtMs = usageRow?.lastLaunchedAtMs ?: 0L,
                )
            }
        }
    }
}

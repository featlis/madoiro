package jp.featlis.madoiro.data.db

import androidx.room.withTransaction
import jp.featlis.madoiro.domain.model.AppKey
import kotlinx.coroutines.flow.Flow

enum class AddFavoriteResult {
    ADDED,
    ALREADY_FAVORITE,
    LIMIT_REACHED,
}

data class HideAppResult(
    val wasFavorite: Boolean,
    val previousOrderIndex: Int?,
)

class AppStateRepository(
    private val database: MadoiroDatabase,
) {
    private val dao: MadoiroDao = database.madoiroDao()

    val favorites: Flow<List<FavoriteAppEntity>> = dao.observeFavorites()
    val hiddenApps: Flow<List<HiddenAppEntity>> = dao.observeHiddenApps()
    val usage: Flow<List<AppUsageLocalEntity>> = dao.observeUsage()

    suspend fun addFavorite(
        key: AppKey,
        maxFavorites: Int = DEFAULT_MAX_FAVORITES,
    ): AddFavoriteResult = database.withTransaction {
        val effectiveLimit = maxFavorites.coerceIn(1, HARD_MAX_FAVORITES)
        val current = dao.getFavoritesSnapshot()
        if (current.any { it.toAppKey() == key }) {
            return@withTransaction AddFavoriteResult.ALREADY_FAVORITE
        }
        if (current.size >= effectiveLimit) {
            return@withTransaction AddFavoriteResult.LIMIT_REACHED
        }
        val nextKeys = current.map { it.toAppKey() } + key
        dao.replaceFavoritesOrder(nextKeys)
        AddFavoriteResult.ADDED
    }

    suspend fun removeFavorite(key: AppKey) {
        database.withTransaction {
            val remaining = dao.getFavoritesSnapshot()
                .map { it.toAppKey() }
                .filterNot { it == key }
            dao.replaceFavoritesOrder(remaining)
        }
    }

    suspend fun reorderFavorites(
        orderedKeys: List<AppKey>,
        maxFavorites: Int = HARD_MAX_FAVORITES,
    ) {
        val effectiveLimit = maxFavorites.coerceIn(1, HARD_MAX_FAVORITES)
        val normalized = orderedKeys.distinct().take(effectiveLimit)
        dao.replaceFavoritesOrder(normalized)
    }

    suspend fun setFavorites(
        selectedKeys: List<AppKey>,
        maxFavorites: Int = DEFAULT_MAX_FAVORITES,
    ) {
        val effectiveLimit = maxFavorites.coerceIn(1, HARD_MAX_FAVORITES)
        val normalized = selectedKeys.distinct().take(effectiveLimit)
        dao.replaceFavoritesOrder(normalized)
    }

    suspend fun hideApp(
        key: AppKey,
        nowMs: Long = System.currentTimeMillis(),
    ): HideAppResult = database.withTransaction {
        val removed = dao.hideAppAndRemoveFavorite(key, nowMs)
        if (removed != null) {
            val remaining = dao.getFavoritesSnapshot().map { it.toAppKey() }
            dao.replaceFavoritesOrder(remaining)
        }
        HideAppResult(
            wasFavorite = removed != null,
            previousOrderIndex = removed?.orderIndex,
        )
    }

    suspend fun unhideApp(
        key: AppKey,
        restoreFavoriteOrderIndex: Int? = null,
        maxFavorites: Int = HARD_MAX_FAVORITES,
    ) {
        val effectiveLimit = maxFavorites.coerceIn(1, HARD_MAX_FAVORITES)
        database.withTransaction {
            dao.deleteHidden(key.packageName, key.className, key.userSerialNumber)
            if (restoreFavoriteOrderIndex != null) {
                val current = dao.getFavoritesSnapshot().map { it.toAppKey() }.toMutableList()
                if (key !in current && current.size < effectiveLimit) {
                    val insertAt = restoreFavoriteOrderIndex.coerceIn(0, current.size)
                    current.add(insertAt, key)
                    dao.replaceFavoritesOrder(current)
                }
            }
        }
    }

    suspend fun recordLaunch(
        key: AppKey,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        database.withTransaction {
            val existing = dao.getUsage(key.packageName, key.className, key.userSerialNumber)
            dao.upsertUsage(
                AppUsageLocalEntity(
                    packageName = key.packageName,
                    className = key.className,
                    userSerialNumber = key.userSerialNumber,
                    launchCount = (existing?.launchCount ?: 0) + 1,
                    lastLaunchedAtMs = nowMs,
                ),
            )
        }
    }

    companion object {
        const val DEFAULT_MAX_FAVORITES = 12
        const val HARD_MAX_FAVORITES = 20
    }
}

fun FavoriteAppEntity.toAppKey(): AppKey = AppKey(
    packageName = packageName,
    className = className,
    userSerialNumber = userSerialNumber,
)

fun HiddenAppEntity.toAppKey(): AppKey = AppKey(
    packageName = packageName,
    className = className,
    userSerialNumber = userSerialNumber,
)

fun AppUsageLocalEntity.toAppKey(): AppKey = AppKey(
    packageName = packageName,
    className = className,
    userSerialNumber = userSerialNumber,
)

package jp.featlis.madoiro.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import jp.featlis.madoiro.domain.model.AppKey
import kotlinx.coroutines.flow.Flow

@Dao
interface MadoiroDao {

    @Query("SELECT * FROM favorite_apps ORDER BY orderIndex ASC")
    fun observeFavorites(): Flow<List<FavoriteAppEntity>>

    @Query("SELECT * FROM favorite_apps ORDER BY orderIndex ASC")
    suspend fun getFavoritesSnapshot(): List<FavoriteAppEntity>

    @Query(
        "SELECT * FROM favorite_apps " +
            "WHERE packageName = :pkg AND className = :cls AND userSerialNumber = :serial LIMIT 1",
    )
    suspend fun getFavorite(pkg: String, cls: String, serial: Long): FavoriteAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavorites(items: List<FavoriteAppEntity>)

    @Query(
        "DELETE FROM favorite_apps " +
            "WHERE packageName = :pkg AND className = :cls AND userSerialNumber = :serial",
    )
    suspend fun deleteFavorite(pkg: String, cls: String, serial: Long)

    @Query("DELETE FROM favorite_apps")
    suspend fun clearFavorites()

    @Query("SELECT * FROM hidden_apps ORDER BY hiddenAtMs DESC")
    fun observeHiddenApps(): Flow<List<HiddenAppEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHidden(entity: HiddenAppEntity)

    @Query(
        "DELETE FROM hidden_apps " +
            "WHERE packageName = :pkg AND className = :cls AND userSerialNumber = :serial",
    )
    suspend fun deleteHidden(pkg: String, cls: String, serial: Long)

    @Query("SELECT * FROM app_usage_local")
    fun observeUsage(): Flow<List<AppUsageLocalEntity>>

    @Query(
        "SELECT * FROM app_usage_local " +
            "WHERE packageName = :pkg AND className = :cls AND userSerialNumber = :serial LIMIT 1",
    )
    suspend fun getUsage(pkg: String, cls: String, serial: Long): AppUsageLocalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUsage(entity: AppUsageLocalEntity)

    @Transaction
    suspend fun replaceFavoritesOrder(orderedKeys: List<AppKey>) {
        clearFavorites()
        if (orderedKeys.isEmpty()) return
        val entities = orderedKeys.mapIndexed { index, key ->
            FavoriteAppEntity(
                packageName = key.packageName,
                className = key.className,
                userSerialNumber = key.userSerialNumber,
                orderIndex = index,
            )
        }
        upsertFavorites(entities)
    }

    @Transaction
    suspend fun hideAppAndRemoveFavorite(key: AppKey, nowMs: Long): FavoriteAppEntity? {
        val existingFavorite = getFavorite(key.packageName, key.className, key.userSerialNumber)
        if (existingFavorite != null) {
            deleteFavorite(key.packageName, key.className, key.userSerialNumber)
        }
        upsertHidden(
            HiddenAppEntity(
                packageName = key.packageName,
                className = key.className,
                userSerialNumber = key.userSerialNumber,
                hiddenAtMs = nowMs,
            ),
        )
        return existingFavorite
    }

    // --- Train schedules (Step 3) ---

    @Query("SELECT * FROM train_schedules ORDER BY departureMinutes ASC")
    fun observeTrainSchedules(): Flow<List<TrainScheduleEntity>>

    @Query("SELECT * FROM train_schedules ORDER BY departureMinutes ASC")
    suspend fun getAllTrainSchedules(): List<TrainScheduleEntity>

    @Query("SELECT * FROM train_schedules WHERE origin = 'PRESET'")
    suspend fun getPresetTrainSchedules(): List<TrainScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrainSchedule(item: TrainScheduleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrainSchedules(items: List<TrainScheduleEntity>)

    @Query("DELETE FROM train_schedules WHERE id IN (:ids)")
    suspend fun deleteTrainSchedulesByIds(ids: List<Long>)

    @Query("DELETE FROM train_schedules WHERE origin = 'PRESET'")
    suspend fun deleteAllPresetTrainSchedules()

    @Query(
        "DELETE FROM train_schedules WHERE origin = 'PRESET' " +
            "AND (:direction IS NULL OR direction = :direction) " +
            "AND (:dayType IS NULL OR dayType = :dayType)",
    )
    suspend fun deletePresetTrainSchedules(direction: String?, dayType: String?)

    // --- Weather cache (Step 3) ---

    @Query("SELECT * FROM weather_cache WHERE id = 1 LIMIT 1")
    fun observeWeatherCache(): Flow<WeatherCacheEntity?>

    @Query("SELECT * FROM weather_cache WHERE id = 1 LIMIT 1")
    suspend fun getWeatherCache(): WeatherCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWeatherCache(cache: WeatherCacheEntity)
}

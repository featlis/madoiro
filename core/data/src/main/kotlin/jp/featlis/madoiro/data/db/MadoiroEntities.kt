package jp.featlis.madoiro.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(
    tableName = "favorite_apps",
    primaryKeys = ["packageName", "className", "userSerialNumber"],
)
data class FavoriteAppEntity(
    val packageName: String,
    val className: String,
    val userSerialNumber: Long,
    val orderIndex: Int,
)

@Entity(
    tableName = "hidden_apps",
    primaryKeys = ["packageName", "className", "userSerialNumber"],
)
data class HiddenAppEntity(
    val packageName: String,
    val className: String,
    val userSerialNumber: Long,
    val hiddenAtMs: Long,
)

@Entity(
    tableName = "app_usage_local",
    primaryKeys = ["packageName", "className", "userSerialNumber"],
)
data class AppUsageLocalEntity(
    val packageName: String,
    val className: String,
    val userSerialNumber: Long,
    val launchCount: Int,
    val lastLaunchedAtMs: Long,
)

@Entity(tableName = "weather_cache")
data class WeatherCacheEntity(
    @PrimaryKey val id: Int = 1,
    val locationLabel: String,
    val latitude: Double,
    val longitude: Double,
    val temperatureC: Double,
    val weatherCode: Int,
    val tempMaxC: Double,
    val tempMinC: Double,
    val hourlyJson: String,
    val fetchedAtMs: Long,
)

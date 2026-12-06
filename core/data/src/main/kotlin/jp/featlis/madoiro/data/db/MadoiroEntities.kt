package jp.featlis.madoiro.data.db

import androidx.room.Entity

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

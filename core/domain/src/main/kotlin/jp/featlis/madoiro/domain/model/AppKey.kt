package jp.featlis.madoiro.domain.model

data class AppKey(
    val packageName: String,
    val className: String,
    val userSerialNumber: Long,
)

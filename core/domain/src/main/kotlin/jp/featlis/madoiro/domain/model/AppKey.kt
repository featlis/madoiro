package jp.featlis.madoiro.domain.model

data class AppKey(
    val packageName: String,
    val className: String,
    val userSerialNumber: Long,
) {
    init {
        require(packageName.isNotBlank()) { "packageName must not be blank" }
        require(userSerialNumber >= 0L) { "userSerialNumber must be non-negative" }
    }
}

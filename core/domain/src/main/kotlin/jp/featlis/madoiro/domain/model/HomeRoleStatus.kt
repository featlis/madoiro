package jp.featlis.madoiro.domain.model

data class HomeRoleStatus(
    val isDefaultHome: Boolean,
    val currentDefaultPackage: String?,
    val currentDefaultActivity: String?,
)

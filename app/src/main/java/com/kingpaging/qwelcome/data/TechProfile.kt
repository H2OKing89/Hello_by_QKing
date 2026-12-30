package com.kingpaging.qwelcome.data

/**
 * Tech profile information - stored locally per device.
 */
data class TechProfile(
    val name: String = "",
    val title: String = "",
    val dept: String = "",
) {
    companion object
}

/** Null leaves the stored line alone. An empty string deliberately clears it. */
data class ProfileEdits(
    val name: String? = null,
    val title: String? = null,
    val dept: String? = null,
) {
    fun applyTo(profile: TechProfile): TechProfile =
        TechProfile(name ?: profile.name, title ?: profile.title, dept ?: profile.dept)
}

package com.kingpaging.qwelcome.data

/** Whether the app is light or dark. [SYSTEM] does what the phone does. */
enum class AppearanceMode { SYSTEM, LIGHT, DARK }

/**
 * How the app looks. Stays on the phone and is not part of a backup.
 *
 * @param themeId the ID of a `HelloTheme`. Empty until somebody picks one.
 */
data class Appearance(
    val themeId: String = "",
    val mode: AppearanceMode = AppearanceMode.SYSTEM,
) {
    companion object
}

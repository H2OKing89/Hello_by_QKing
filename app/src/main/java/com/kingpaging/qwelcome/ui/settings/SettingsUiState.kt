package com.kingpaging.qwelcome.ui.settings

import com.kingpaging.qwelcome.data.Appearance
import com.kingpaging.qwelcome.data.PrivacySettings
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.viewmodel.settings.ProfileReadState
import com.kingpaging.qwelcome.viewmodel.settings.UpdateState

data class SettingsUiState(
    val profile: ProfileReadState,
    val privacySettings: PrivacySettings?,
    val appearance: Appearance?,
    /** Null while loading or when the template in use could not be verified. */
    val activeTemplate: Template?,
    val updateState: UpdateState,
    val currentVersion: String,
)

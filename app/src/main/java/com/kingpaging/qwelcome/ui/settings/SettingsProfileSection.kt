@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.DEFAULT_TEMPLATE_ID
import com.kingpaging.qwelcome.data.MessageTemplate
import com.kingpaging.qwelcome.data.TechProfile
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.TemplateProblems
import com.kingpaging.qwelcome.ui.components.DrawnIcon
import com.kingpaging.qwelcome.ui.components.HelloButton
import com.kingpaging.qwelcome.ui.components.LineIcon
import com.kingpaging.qwelcome.ui.components.NeonOutlinedField
import com.kingpaging.qwelcome.viewmodel.settings.ProfileReadState

@Composable
internal fun SettingsProfileSection(
    draft: TechProfile,
    activeTemplate: Template?,
    hasUnsavedChanges: Boolean,
    onNameChange: (String) -> Unit,
    onTitleChange: (String) -> Unit,
    onDepartmentChange: (String) -> Unit,
    profileReady: Boolean = true,
) {
    val signature = MessageTemplate.buildTechSignature(draft)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        val template = activeTemplate.takeIf { profileReady }
        ProfileEditorIntro(signatureDescription(template, signature.isNotEmpty(), hasUnsavedChanges))
        SettingsTechProfileFields(draft, onNameChange, onTitleChange, onDepartmentChange)
        ProfileSignatureExample(signature, hasUnsavedChanges, profileReady)
    }
}

@Composable
private fun signatureDescription(
    template: Template?,
    hasSignature: Boolean,
    hasUnsavedChanges: Boolean,
): String {
    if (template == null) return stringResource(R.string.settings_profile_editor_description)
    // Keep the template checks independent of typing in the profile.
    val needsRepair = remember(template.content) { !TemplateProblems.of(template.content).isEmpty }
    val usesSignature =
        remember(template.content) {
            MessageTemplate.usesPlaceholder(template.content, MessageTemplate.KEY_TECH_SIGNATURE)
        }
    val description =
        when {
            needsRepair -> R.string.settings_profile_signature_blocked
            !usesSignature && template.id == DEFAULT_TEMPLATE_ID -> R.string.settings_profile_signature_builtin
            !usesSignature -> R.string.settings_profile_signature_missing
            !hasSignature && hasUnsavedChanges -> R.string.settings_profile_signature_clearing
            !hasSignature -> R.string.settings_profile_signature_setup
            hasUnsavedChanges -> R.string.settings_profile_signature_pending
            else -> R.string.settings_profile_signature_included
        }
    return stringResource(description, template.name)
}

@Composable
private fun ProfileEditorIntro(description: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.settings_profile_editor_heading),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SettingsTechProfileFields(
    draft: TechProfile,
    onNameChange: (String) -> Unit,
    onTitleChange: (String) -> Unit,
    onDepartmentChange: (String) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val nextField = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) })
    val nextOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NeonOutlinedField(
            value = draft.name,
            onValueChange = onNameChange,
            label = { Text(stringResource(R.string.label_tech_name)) },
            keyboardOptions = nextOptions.copy(autoCorrectEnabled = false),
            keyboardActions = nextField,
        )
        NeonOutlinedField(
            value = draft.title,
            onValueChange = onTitleChange,
            label = { Text(stringResource(R.string.label_title)) },
            keyboardOptions = nextOptions,
            keyboardActions = nextField,
        )
        NeonOutlinedField(
            value = draft.dept,
            onValueChange = onDepartmentChange,
            label = { Text(stringResource(R.string.label_department_line)) },
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        )
    }
}

@Composable
private fun ProfileSignatureExample(
    signature: String,
    hasUnsavedChanges: Boolean,
    profileReady: Boolean,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.settings_profile_signature_heading),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                signature.ifEmpty { stringResource(R.string.settings_profile_signature_empty) },
                style = MaterialTheme.typography.bodyLarge,
                color =
                    if (signature.isEmpty()) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
            )
            if (signature.isNotEmpty() && (hasUnsavedChanges || profileReady)) {
                Text(
                    stringResource(
                        if (hasUnsavedChanges) {
                            R.string.settings_profile_signature_draft
                        } else {
                            R.string.settings_profile_signature_saved
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun SettingsProfileReadStatus(
    state: ProfileReadState,
    onReload: () -> Unit,
) {
    val failed = state == ProfileReadState.Failed
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(if (failed) R.string.error_profile_read else R.string.settings_profile_loading),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
            color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (failed) {
            HelloButton(onClick = onReload, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_reload_profile))
            }
        }
    }
}

@Composable
internal fun SettingsProfileSaveAction(
    hasUnsavedChanges: Boolean,
    onSaveProfile: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    // Undoing an edit also ends without changes, but nothing was saved then.
    var isJustSaved by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(hasUnsavedChanges) {
        if (hasUnsavedChanges) isJustSaved = false
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!hasUnsavedChanges && isJustSaved) {
                DrawnIcon(LineIcon.CHECK, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            } else if (!hasUnsavedChanges) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                stringResource(
                    if (hasUnsavedChanges) {
                        R.string.settings_profile_unsaved_status
                    } else {
                        R.string.settings_profile_saved_status
                    },
                ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (hasUnsavedChanges) {
            HelloButton(
                onClick = {
                    focusManager.clearFocus()
                    isJustSaved = true
                    onSaveProfile()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.action_save_profile))
            }
        }
    }
}

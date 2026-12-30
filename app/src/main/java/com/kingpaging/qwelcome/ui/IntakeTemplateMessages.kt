package com.kingpaging.qwelcome.ui

import android.content.Context
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.ui.hapticfeedback.HapticFeedback
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.DEFAULT_TEMPLATE_ID
import com.kingpaging.qwelcome.data.NEW_TEMPLATE_ID
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.TemplateProblems
import com.kingpaging.qwelcome.ui.components.IconMessage
import com.kingpaging.qwelcome.ui.components.LineIcon
import com.kingpaging.qwelcome.ui.components.failed
import com.kingpaging.qwelcome.ui.components.worked
import com.kingpaging.qwelcome.ui.templates.SavedTemplate
import com.kingpaging.qwelcome.util.AndroidResourceProvider
import com.kingpaging.qwelcome.viewmodel.templates.TemplateSelectionEvent
import com.kingpaging.qwelcome.viewmodel.templates.TemplateSelectionUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Template feedback may replace earlier template feedback, but never Undo or the privacy notice. */
internal class IntakeTemplateMessages(
    private val context: Context,
    private val scope: CoroutineScope,
    private val host: SnackbarHostState,
    private val haptic: HapticFeedback,
    private val keepCurrentBar: () -> Boolean,
    private val onFix: (String) -> Unit,
) {
    private var job: Job? = null

    fun dismiss() {
        job?.cancel()
    }

    fun onSelectionEvent(event: TemplateSelectionEvent) {
        when (event) {
            is TemplateSelectionEvent.Error -> error(event.message)
            is TemplateSelectionEvent.SelectionBlocked ->
                blocked(R.string.error_template_cannot_use, event.template, event.problems)
        }
    }

    fun blocked(
        @StringRes reason: Int,
        template: Template,
        problems: TemplateProblems,
    ) {
        val message = context.getString(reason, template.name, problems.describe(AndroidResourceProvider(context)))
        val id = template.id.takeUnless { it.isBlank() || it == DEFAULT_TEMPLATE_ID || it == NEW_TEMPLATE_ID }
        error(message, id)
    }

    fun error(
        message: String,
        fixId: String? = null,
    ) {
        haptic.failed()
        dismiss()
        if (toastIfBusy(message)) return
        job =
            scope.launch {
                val result =
                    host.showSnackbar(
                        message = message,
                        actionLabel = fixId?.let { context.getString(R.string.action_fix) },
                        duration = SnackbarDuration.Long,
                    )
                if (result == SnackbarResult.ActionPerformed && fixId != null) onFix(fixId)
            }
    }

    /** Saving a rejected choice does not switch away from the message in use. */
    fun repaired(
        saved: SavedTemplate,
        picker: StateFlow<TemplateSelectionUiState>,
        onUse: (String) -> Unit,
    ) {
        dismiss()
        val toastOnly = keepCurrentBar()
        job =
            scope.launch {
                // When the editor returns, the picker may still show the broken version under the
                // same ID or be missing a new copy. Wait for a usable row in the bar's cancellable job.
                val id = saved.id
                val state =
                    picker.first { current ->
                        current.hasLoadError ||
                            current.templates.any { it.id == id && TemplateProblems.of(it.content).isEmpty }
                    }
                val template = state.templates.find { it.id == id } ?: return@launch
                val action = if (saved.isNew) R.string.toast_template_created else R.string.toast_template_updated
                val message = context.getString(action, template.name)
                haptic.worked()
                if (toastIfBusy(message, toastOnly)) return@launch
                val offerUse = id != state.activeTemplateId
                val result =
                    host.showSnackbar(
                        IconMessage(
                            message,
                            LineIcon.CHECK,
                            actionLabel = if (offerUse) context.getString(R.string.action_use_now) else null,
                            duration = if (offerUse) SnackbarDuration.Long else SnackbarDuration.Short,
                        ),
                    )
                if (result == SnackbarResult.ActionPerformed && offerUse) onUse(id)
            }
    }

    /** Replacing Undo discards a form. Replacing the privacy notice marks it read. */
    private fun toastIfBusy(
        message: String,
        toastOnly: Boolean = false,
    ): Boolean {
        if (!toastOnly && !keepCurrentBar()) return false
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        return true
    }
}

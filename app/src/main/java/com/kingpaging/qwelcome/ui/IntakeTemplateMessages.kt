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
        show(message) {
            val result =
                showSnackbar(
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
        state: TemplateSelectionUiState,
        onUse: (String) -> Unit,
    ) {
        val id = saved.id
        val template = state.templates.find { it.id == id } ?: return
        val action = if (saved.isNew) R.string.toast_template_created else R.string.toast_template_updated
        val message = context.getString(action, template.name)
        val offerUse = id != state.activeTemplateId
        haptic.worked()
        show(message) {
            val result =
                showSnackbar(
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

    private fun show(
        message: String,
        showBar: suspend SnackbarHostState.() -> Unit,
    ) {
        dismiss()
        if (keepCurrentBar()) {
            // Dismissing Undo would discard the form. Dismissing the privacy notice would mark it as read.
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        } else {
            job = scope.launch { host.showBar() }
        }
    }
}

package com.kingpaging.qwelcome.viewmodel

import android.util.Log
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.MessageSettings
import com.kingpaging.qwelcome.data.MessageTemplate
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.TemplateProblems
import com.kingpaging.qwelcome.navigation.Navigator
import com.kingpaging.qwelcome.ui.CustomerIntakeUiState
import com.kingpaging.qwelcome.util.PhoneUtils
import com.kingpaging.qwelcome.util.ResourceProvider
import com.kingpaging.qwelcome.util.TimeProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import java.io.IOException

private const val REPEAT_TAP_WINDOW_MS = 2_000L

internal enum class MessageAction { SMS, SHARE }

/** A repeat is identified without holding on to the recipient, form or generated message. */
private class HandoffStamp(
    val atMillis: Long,
    val formRevision: Int,
    val templateContent: String,
)

internal class IntakeMessageActions(
    parent: CoroutineScope,
    private val store: SettingsStore,
    private val resources: ResourceProvider,
    private val clock: TimeProvider,
    private val emit: suspend (UiEvent) -> Unit,
) {
    // Cancel just the drafts when leaving intake. The privacy timer stays in the parent scope.
    private val drafts = CoroutineScope(parent.coroutineContext + SupervisorJob(parent.coroutineContext.job))
    private val validator = CustomerMessageValidator(resources)
    private val lastHandoffs = mutableMapOf<MessageAction, HandoffStamp>()

    fun cancelPending() = drafts.coroutineContext.cancelChildren()

    fun forgetHandoffs() = lastHandoffs.clear()

    fun start(
        action: MessageAction,
        session: IntakeFormSession,
        navigator: Navigator,
        confirmTemplate: (Template) -> Boolean,
    ): Job {
        // Capture before launching. Validation, recipient and message must all use the same tap.
        val form = session.state.value
        val revision = session.revision
        session.recordActivity()
        return drafts.launch {
            val settings = readSettings()
            // A slow read (even a failed one) may outlive the screen or beat the foreground timer.
            ensureActive()
            session.checkInactivityTimeout()
            ensureActive()
            if (settings == null) {
                emit(UiEvent.ActionFailed)
                emit(UiEvent.ShowToast(resources.getString(R.string.error_message_action_failed)))
                return@launch
            }
            val template = settings.template
            if (!confirmTemplate(template)) {
                emit(UiEvent.TemplateChanged)
                return@launch
            }
            val problems = TemplateProblems.of(template.content)
            if (!problems.isEmpty) {
                emit(UiEvent.TemplateBlocked(template, problems))
                return@launch
            }
            val validation = validator.validate(form, action == MessageAction.SMS, template)
            session.showValidation(revision, validation)
            if (!validation.canSubmit) {
                emit(UiEvent.ValidationFailed)
                return@launch
            }
            if (isRepeatTap(action, revision, template)) return@launch
            val message = MessageTemplate.generate(template.content, form.toCustomerData(), settings.profile)
            if (!open(action, navigator, form, message)) {
                // Nothing opened. A second tap must try again immediately.
                lastHandoffs.remove(action)
                emit(UiEvent.ActionFailed)
            }
        }
    }

    private suspend fun readSettings(): MessageSettings? =
        try {
            store.getMessageSettings()
        } catch (exception: IOException) {
            Log.e("IntakeMessageActions", "Message settings unavailable: ${exception.javaClass.simpleName}")
            null
        }

    private fun isRepeatTap(
        action: MessageAction,
        revision: Int,
        template: Template,
    ): Boolean {
        val now = clock.elapsedRealtime()
        val last = lastHandoffs[action]
        val repeat =
            last != null &&
                last.formRevision == revision &&
                last.templateContent == template.content &&
                now - last.atMillis < REPEAT_TAP_WINDOW_MS
        if (!repeat) lastHandoffs[action] = HandoffStamp(now, revision, template.content)
        return repeat
    }

    private fun open(
        action: MessageAction,
        navigator: Navigator,
        form: CustomerIntakeUiState,
        message: String,
    ): Boolean =
        when (action) {
            MessageAction.SMS -> {
                val recipient = PhoneUtils.normalize(form.customerPhone)
                recipient != null && navigator.openSms(recipient, message)
            }
            MessageAction.SHARE -> navigator.shareText(message)
        }
}

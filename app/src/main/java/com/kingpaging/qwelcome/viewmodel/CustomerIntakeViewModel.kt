package com.kingpaging.qwelcome.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.TemplateProblems
import com.kingpaging.qwelcome.navigation.Navigator
import com.kingpaging.qwelcome.ui.CustomerIntakeUiState
import com.kingpaging.qwelcome.ui.IntakeField
import com.kingpaging.qwelcome.util.PhoneUtils
import com.kingpaging.qwelcome.util.ResourceProvider
import com.kingpaging.qwelcome.util.SystemTimeProvider
import com.kingpaging.qwelcome.util.TimeProvider
import com.kingpaging.qwelcome.util.WifiQrGenerator
import com.kingpaging.qwelcome.util.onOneLine
import com.kingpaging.qwelcome.util.withoutOuterLineBreaks
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

/** One-shot UI events emitted by the ViewModel */
sealed class UiEvent {
    data class ShowToast(
        val message: String,
    ) : UiEvent()

    /** The message in use would reach the customer with a gap or program code, so nothing was sent. */
    data class TemplateBlocked(
        val template: Template,
        val problems: TemplateProblems,
    ) : UiEvent()

    data object TemplateChanged : UiEvent()

    /** Emitted when user action is blocked by validation or other issue */
    data object ValidationFailed : UiEvent()

    /** The QR code needs another network name or password. Errors of the other details do not matter for it. */
    data object WifiDetailsInvalid : UiEvent()

    /** Emitted when an action fails after button press */
    data object ActionFailed : UiEvent()
}

class CustomerIntakeViewModel(
    savedStateHandle: SavedStateHandle,
    settingsStore: SettingsStore,
    resourceProvider: ResourceProvider,
    timeProvider: TimeProvider = SystemTimeProvider(),
    enableForegroundInactivityTimer: Boolean = true,
) : ViewModel() {
    companion object {
        // Longer than any valid phone number, network name or password, so their messages about length
        // still appear. A name or account number is just cut. Android gets the saved form in one
        // message, and an endless paste would close the app.
        private const val MAX_FIELD_LENGTH = 256

        fun validatePhoneNumber(
            phone: String,
            progressiveMode: Boolean,
            resourceProvider: ResourceProvider,
        ): String? = IntakeFieldValidator(resourceProvider).phoneError(phone, progressiveMode)
    }

    private val fields = IntakeFieldValidator(resourceProvider)
    private val _uiEvent = MutableSharedFlow<UiEvent>()
    val uiEvent: SharedFlow<UiEvent> = _uiEvent.asSharedFlow()

    private val messages by lazy {
        IntakeMessageActions(viewModelScope, settingsStore, resourceProvider, timeProvider, _uiEvent::emit)
    }

    private val session =
        IntakeFormSession(
            saved = SavedIntakeForm(savedStateHandle),
            clock = timeProvider,
            timerScope = if (enableForegroundInactivityTimer) viewModelScope else null,
            restore = fields::restored,
            onReset = {
                cancelPendingMessageActions()
                messages.forgetHandoffs()
            },
        )
    val uiState: StateFlow<CustomerIntakeUiState> = session.state
    val formNumber: StateFlow<Int> = session.formNumber

    /** Opens the QR code, or marks what it still needs. A half-typed phone number does not hold it up. */
    fun onShowQrClicked() {
        if (uiState.value.qrEnabled) {
            setShowQrSheet(true)
            return
        }
        // A message that is still being prepared must not replace these errors with its own.
        session.edit(fields::forQr)
        viewModelScope.launch { _uiEvent.emit(UiEvent.WifiDetailsInvalid) }
    }

    /** Closing the QR code is activity too, so the form then stays for the normal 10 minutes. */
    fun setShowQrSheet(show: Boolean) {
        session.recordActivity { it.copy(showQrSheet = show) }
    }

    /** A system print window may ask for the final sign long after opening the preview. */
    internal fun isQrVisitActive(expectedForm: Int): Boolean {
        checkInactivityTimeout()
        return formNumber.value == expectedForm && uiState.value.showQrSheet
    }

    /** The timer keeps running: a paused app can still be in view, for example in split screen. */
    fun onPause() {
        cancelPendingMessageActions()
        session.discardUndo()
    }

    internal fun cancelPendingMessageActions() = messages.cancelPending()

    fun onResume() {
        // Back from the other app, so the next tap is a new request and not a double tap.
        messages.forgetHandoffs()
        checkInactivityTimeout()
    }

    fun clearFormWithUndo(): Long? = session.clearWithUndo()

    fun discardClearFormUndo(token: Long) = session.discardUndo(token)

    fun undoClearForm(token: Long): Boolean = session.undo(token)

    fun onCustomerNameChanged(name: String) {
        val value = name.onOneLine().take(MAX_FIELD_LENGTH)
        session.edit { it.copy(customerName = value, customerNameError = null) }
    }

    fun onCustomerPhoneChanged(phone: String) {
        val value = phone.onOneLine().take(MAX_FIELD_LENGTH)
        session.edit { it.copy(customerPhone = value, customerPhoneError = fields.livePhoneError(value)) }
    }

    fun onSsidChanged(ssid: String) {
        val value = ssid.withoutOuterLineBreaks().take(MAX_FIELD_LENGTH)
        session.edit {
            // A password set aside for an open network belongs to the old name, never to another network.
            val password = if (it.isOpenNetwork && value != it.ssid) "" else it.password
            it.copy(ssid = value, ssidError = fields.liveSsidError(value), password = password)
        }
    }

    fun onPasswordChanged(password: String) {
        val value = password.withoutOuterLineBreaks().take(MAX_FIELD_LENGTH)
        session.edit {
            it.copy(password = value, passwordError = fields.livePasswordError(value), passwordNeededForQr = false)
        }
    }

    /** The eye button is not an edit, but the choice to hide the password has to be saved as well. */
    fun onPasswordVisibilityToggled() {
        session.recordActivity { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun onAccountNumberChanged(accountNumber: String) {
        val value = accountNumber.onOneLine().take(MAX_FIELD_LENGTH)
        session.edit { it.copy(accountNumber = value, accountNumberError = null) }
    }

    /**
     * The cursor has left [field]. Only now is a value that is too short an error, and a complete phone
     * number is written so that a wrong digit is easy to spot. Neither is an edit of the form.
     */
    fun onFieldLeft(field: IntakeField) {
        when (field) {
            IntakeField.CUSTOMER_PHONE ->
                session.saveWithoutActivity {
                    it.copy(
                        customerPhone = PhoneUtils.format(it.customerPhone),
                        customerPhoneError = it.customerPhoneError ?: fields.phoneError(it.customerPhone),
                    )
                }
            // Choosing an open network takes the cursor out of the password, which then does not matter.
            IntakeField.PASSWORD ->
                session.saveWithoutActivity {
                    if (it.isOpenNetwork) {
                        it
                    } else {
                        it.copy(passwordError = it.passwordError ?: fields.finishedPasswordError(it.password))
                    }
                }
            else -> return
        }
    }

    /** The typed password waits while the network is open, so a wrong tap in the menu does not cost it. */
    fun onSecurityTypeChanged(securityType: WifiQrGenerator.SecurityType) {
        val isOpen = securityType == WifiQrGenerator.SecurityType.OPEN
        session.edit { state ->
            state.copy(
                securityType = securityType,
                passwordError = if (isOpen) null else fields.finishedPasswordError(state.password),
                passwordNeededForQr = false,
            )
        }
    }

    fun onHiddenNetworkChanged(isHidden: Boolean) {
        session.edit { it.copy(isHiddenNetwork = isHidden) }
    }

    fun onPrivacyMessageShown() = session.saveWithoutActivity { it.copy(clearedForPrivacy = false) }

    fun recordUserActivity() = session.recordActivity()

    internal fun checkInactivityTimeout() = session.checkInactivityTimeout()

    fun onSmsClicked(
        navigator: Navigator,
        confirmTemplate: (Template) -> Boolean = { true },
    ): Job = messages.start(MessageAction.SMS, session, navigator, confirmTemplate)

    fun onShareClicked(
        navigator: Navigator,
        confirmTemplate: (Template) -> Boolean = { true },
    ): Job = messages.start(MessageAction.SHARE, session, navigator, confirmTemplate)
}

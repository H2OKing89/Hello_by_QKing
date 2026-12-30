package com.kingpaging.qwelcome.viewmodel

import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.MessageTemplate
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.ui.CustomerIntakeUiState
import com.kingpaging.qwelcome.util.ResourceProvider
import com.kingpaging.qwelcome.util.WifiQrGenerator

/** A validation result carries only error messages. It cannot put old customer details back on the form. */
internal class CustomerMessageValidation(
    private val nameError: String?,
    private val phoneError: String?,
    private val ssidError: String?,
    private val accountError: String?,
    private val passwordError: String?,
    requiresPassword: Boolean,
) {
    val canSubmit =
        nameError == null &&
            phoneError == null &&
            ssidError == null &&
            accountError == null &&
            (!requiresPassword || passwordError == null)

    fun applyTo(form: CustomerIntakeUiState): CustomerIntakeUiState =
        form.copy(
            customerNameError = nameError,
            customerPhoneError = phoneError,
            ssidError = ssidError,
            accountNumberError = accountError,
            passwordError = passwordError,
            passwordNeededForQr = false,
        )
}

/** Message requirements and live credential errors are evaluated separately. */
internal class CustomerMessageValidator(
    private val resources: ResourceProvider,
) {
    private val fields = IntakeFieldValidator(resources)

    fun validate(
        form: CustomerIntakeUiState,
        requirePhone: Boolean,
        template: Template,
    ): CustomerMessageValidation {
        val requiresPassword = MessageTemplate.usesPlaceholder(template.content, MessageTemplate.KEY_PASSWORD)
        val requiresAccount = MessageTemplate.usesPlaceholder(template.content, MessageTemplate.KEY_ACCOUNT_NUMBER)
        return CustomerMessageValidation(
            nameError = requiredError(form.customerName, R.string.error_name_empty),
            phoneError = phoneError(form.customerPhone, requirePhone),
            ssidError = fields.wifiError(WifiQrGenerator.validateSsid(form.ssid)),
            accountError =
                if (requiresAccount) requiredError(form.accountNumber, R.string.error_account_empty) else null,
            passwordError = passwordError(form, requiresPassword),
            requiresPassword = requiresPassword,
        )
    }

    private fun requiredError(
        value: String,
        message: Int,
    ): String? = if (value.isBlank()) resources.getString(message) else null

    private fun phoneError(
        phone: String,
        required: Boolean,
    ): String? =
        when {
            !required -> null
            phone.isBlank() -> resources.getString(R.string.error_phone_empty)
            else -> fields.phoneError(phone, progressiveMode = false)
        }

    private fun passwordError(
        form: CustomerIntakeUiState,
        required: Boolean,
    ): String? =
        if (form.isOpenNetwork || (!required && form.password.isEmpty())) {
            null
        } else {
            fields.wifiError(WifiQrGenerator.validatePassword(form.password))
        }
}

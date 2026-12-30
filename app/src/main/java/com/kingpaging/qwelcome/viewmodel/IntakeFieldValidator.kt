package com.kingpaging.qwelcome.viewmodel

import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.ui.CustomerIntakeUiState
import com.kingpaging.qwelcome.util.PhoneUtils
import com.kingpaging.qwelcome.util.ResourceProvider
import com.kingpaging.qwelcome.util.WifiQrGenerator
import com.kingpaging.qwelcome.util.WifiValidationRules
import com.kingpaging.qwelcome.util.hasLineBreak

/** While typing, show only problems more typing cannot fix. Leaving a field also explains short values. */
internal class IntakeFieldValidator(
    private val resources: ResourceProvider,
) {
    fun restored(form: CustomerIntakeUiState): CustomerIntakeUiState =
        form.copy(
            customerPhoneError = phoneError(form.customerPhone),
            ssidError = liveSsidError(form.ssid),
            passwordError = if (form.isOpenNetwork) null else finishedPasswordError(form.password),
        )

    fun forQr(form: CustomerIntakeUiState): CustomerIntakeUiState =
        form.copy(
            ssidError = wifiError(WifiQrGenerator.validateSsid(form.ssid)),
            passwordError =
                if (form.isOpenNetwork) {
                    null
                } else {
                    finishedPasswordError(form.password) ?: wifiError(WifiQrGenerator.validatePassword(form.password))
                },
            passwordNeededForQr = true,
        )

    fun livePhoneError(phone: String): String? =
        phoneError(phone).takeIf {
            PhoneUtils.isForeign(phone) || PhoneUtils.nationalDigits(phone).length >= PhoneUtils.NATIONAL_DIGITS
        }

    /** [PhoneUtils] decides what SMS accepts. Required fields are checked on submit. */
    fun phoneError(
        phone: String,
        progressiveMode: Boolean = true,
    ): String? =
        when {
            phone.isEmpty() || PhoneUtils.isValid(phone) -> null
            PhoneUtils.isForeign(phone) -> resources.getString(R.string.error_phone_foreign)
            progressiveMode -> phoneHint(PhoneUtils.nationalDigits(phone))
            else -> resources.getString(R.string.error_phone_invalid)
        }

    private fun phoneHint(digits: String): String =
        when {
            digits.length < PhoneUtils.NATIONAL_DIGITS ->
                resources.getString(R.string.error_phone_partial, digits.length)
            digits.length > PhoneUtils.NATIONAL_DIGITS ->
                resources.getString(R.string.error_phone_too_many_digits, digits.length)
            digits[0] !in '2'..'9' ->
                resources.getString(R.string.error_phone_area_code, digits[0])
            else ->
                resources.getString(R.string.error_phone_exchange, digits[PhoneUtils.AREA_CODE_DIGITS])
        }

    fun liveSsidError(ssid: String): String? =
        if (ssid.isEmpty()) null else wifiError(WifiQrGenerator.validateSsid(ssid))

    fun livePasswordError(password: String): String? =
        if (isPasswordUnfinished(password)) null else finishedPasswordError(password)

    fun finishedPasswordError(password: String): String? =
        when {
            password.isEmpty() -> null
            isPasswordUnfinished(password) -> resources.getString(R.string.error_password_partial, password.length)
            else -> wifiError(WifiQrGenerator.validatePassword(password))
        }

    private fun isPasswordUnfinished(password: String): Boolean =
        WifiValidationRules.isPasswordTooShort(password) && !password.hasLineBreak()

    fun wifiError(result: WifiQrGenerator.ValidationResult): String? =
        when (result) {
            WifiQrGenerator.ValidationResult.Success -> null
            is WifiQrGenerator.ValidationResult.Error -> resources.getString(result.messageResId)
        }
}

package com.kingpaging.qwelcome.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.MessageTemplate
import com.kingpaging.qwelcome.ui.components.BrandHeader
import com.kingpaging.qwelcome.ui.components.CenteredFormColumn
import com.kingpaging.qwelcome.ui.components.HelloTopAppBar
import com.kingpaging.qwelcome.ui.components.MessageHost
import com.kingpaging.qwelcome.ui.components.QrCodeBottomSheet
import com.kingpaging.qwelcome.util.WifiQrGenerator
import com.kingpaging.qwelcome.viewmodel.templates.TemplateSelectionUiState
import kotlinx.coroutines.launch

// Just above Android's 1.3 step, the last one where "New customer" leaves room for the app name at 320dp.
private const val COMPACT_HEADER_FONT_SCALE = 1.31f

internal class FormFieldFocusTarget {
    val focusRequester = FocusRequester()
    val bringIntoViewRequester = BringIntoViewRequester()
}

internal class CustomerFormFocusTargets {
    val customerName = FormFieldFocusTarget()
    val customerPhone = FormFieldFocusTarget()
    val ssid = FormFieldFocusTarget()
    val password = FormFieldFocusTarget()
    val accountNumber = FormFieldFocusTarget()

    fun of(field: IntakeField): FormFieldFocusTarget =
        when (field) {
            IntakeField.CUSTOMER_NAME -> customerName
            IntakeField.CUSTOMER_PHONE -> customerPhone
            IntakeField.ACCOUNT_NUMBER -> accountNumber
            IntakeField.SSID -> ssid
            IntakeField.PASSWORD -> password
        }

    fun firstInvalid(uiState: CustomerIntakeUiState): FormFieldFocusTarget? =
        when {
            uiState.customerNameError != null -> customerName
            uiState.customerPhoneError != null -> customerPhone
            uiState.accountNumberError != null -> accountNumber
            else -> firstInvalidForQr(uiState)
        }

    fun firstInvalidForQr(uiState: CustomerIntakeUiState): FormFieldFocusTarget? =
        when {
            uiState.ssidError != null -> ssid
            uiState.passwordError != null -> password
            else -> null
        }
}

internal data class CustomerIntakeActions(
    val onDismissQr: () -> Unit,
    val isQrVisitActive: () -> Boolean,
    val onClearForm: () -> Unit,
    val onTemplateSelected: (String) -> Unit,
    val onCustomerNameChanged: (String) -> Unit,
    val onCustomerPhoneChanged: (String) -> Unit,
    val onSsidChanged: (String) -> Unit,
    val onSecurityTypeChanged: (WifiQrGenerator.SecurityType) -> Unit,
    val onHiddenNetworkChanged: (Boolean) -> Unit,
    val onPasswordChanged: (String) -> Unit,
    val onPasswordVisibilityToggle: () -> Unit,
    val onAccountNumberChanged: (String) -> Unit,
    val onPasted: (IntakeField) -> Unit,
    val onFieldLeft: (IntakeField) -> Unit,
    val onSmsClick: () -> Unit,
    val onShareClick: () -> Unit,
    val onShowQr: () -> Unit,
)

@Suppress("FunctionNaming", "LongMethod", "LongParameterList")
@Composable
internal fun CustomerIntakeScreen(
    uiState: CustomerIntakeUiState,
    formNumber: Int,
    templateUiState: TemplateSelectionUiState,
    snackbarHostState: SnackbarHostState,
    formFocusTargets: CustomerFormFocusTargets,
    actions: CustomerIntakeActions,
    onOpenSettings: () -> Unit,
    onOpenTemplates: () -> Unit = {},
    onPasteTemplate: () -> Unit = {},
    onReloadTemplates: () -> Unit = {},
) {
    val templateContent = templateUiState.activeTemplate?.content.orEmpty()
    val compactHeader = LocalDensity.current.fontScale >= COMPACT_HEADER_FONT_SCALE
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    var advancedWifiOptionsExpanded by rememberSaveable { mutableStateOf(false) }
    var securityDropdownExpanded by remember { mutableStateOf(false) }
    var templateDropdownExpanded by remember { mutableStateOf(false) }
    var justCleared by remember { mutableStateOf(emptyList<IntakeField>()) }

    LaunchedEffect(uiState.hasCustomerData) {
        if (uiState.hasCustomerData) justCleared = emptyList()
    }

    LaunchedEffect(uiState.clearedForPrivacy) {
        if (uiState.clearedForPrivacy) {
            // The same fresh start as New customer.
            focusManager.clearFocus()
            advancedWifiOptionsExpanded = false
            securityDropdownExpanded = false
            templateDropdownExpanded = false
            scrollState.scrollTo(0)
            // Once more a frame later: without touch, Android gives the cleared focus to another field.
            // That field scrolls itself into view.
            withFrameNanos {}
            scrollState.scrollTo(0)
        }
    }

    IntakeBackdrop(uiState.hasCustomerData, uiState.showQrSheet) {
        if (uiState.showQrSheet) {
            key(formNumber) {
                QrCodeBottomSheet(
                    ssid = uiState.ssid,
                    password = if (uiState.isOpenNetwork) "" else uiState.password,
                    isOpenNetwork = uiState.isOpenNetwork,
                    securityType = uiState.securityType,
                    isHiddenNetwork = uiState.isHiddenNetwork,
                    isVisitActive = actions.isQrVisitActive,
                    onDismiss = actions.onDismissQr,
                )
            }
        }

        IntakeScaffold(
            scrollState = scrollState,
            snackbarHostState = snackbarHostState,
            topBar = {
                HelloTopAppBar(
                    title = { BrandHeader() },
                    actions = {
                        val newCustomerDescription = stringResource(R.string.content_desc_new_customer)
                        TextButton(
                            onClick = {
                                focusManager.clearFocus()
                                advancedWifiOptionsExpanded = false
                                securityDropdownExpanded = false
                                justCleared = uiState.filledFields
                                actions.onClearForm()
                                scope.launch { scrollState.animateScrollTo(0) }
                            },
                            modifier =
                                Modifier
                                    // Keeps a tap that misses Settings from clearing the form.
                                    .padding(end = 8.dp)
                                    .sizeIn(minHeight = 48.dp)
                                    .semantics { contentDescription = newCustomerDescription },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            colors =
                                ButtonDefaults.textButtonColors(
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                        ) {
                            Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                stringResource(
                                    if (compactHeader) {
                                        R.string.intake_new_customer_compact
                                    } else {
                                        R.string.intake_new_customer
                                    },
                                ),
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Settings,
                                contentDescription = stringResource(R.string.content_desc_settings),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                    actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            bottomBar = {
                CustomerIntakeActionBar(
                    customerPhone = uiState.customerPhone,
                    onSmsClick = actions.onSmsClick,
                    onShowQrClick = actions.onShowQr,
                    onShareClick = actions.onShareClick,
                )
            },
            content = {
                Column {
                    CustomerIntakeTemplateSelector(
                        onReloadTemplates = {
                            templateDropdownExpanded = false
                            onReloadTemplates()
                        },
                        templateUiState = templateUiState,
                        expanded = templateDropdownExpanded,
                        onExpandedChange = { templateDropdownExpanded = it },
                        onPasteTemplate = {
                            templateDropdownExpanded = false
                            onPasteTemplate()
                        },
                        onTemplateSelected = {
                            actions.onTemplateSelected(it)
                            templateDropdownExpanded = false
                        },
                        onManageTemplates = {
                            templateDropdownExpanded = false
                            onOpenTemplates()
                        },
                    )
                }

                // Ctrl+Z would bring the previous customer back into a field that is used again.
                key(formNumber) {
                    CompositionLocalProvider(
                        LocalJustCleared provides if (uiState.hasCustomerData) emptyList() else justCleared,
                    ) {
                        CustomerFormFields(
                            uiState = uiState,
                            focusTargets = formFocusTargets,
                            passwordVisible = uiState.isPasswordVisible,
                            onCustomerNameChanged = actions.onCustomerNameChanged,
                            onCustomerPhoneChanged = actions.onCustomerPhoneChanged,
                            onSsidChanged = actions.onSsidChanged,
                            advancedWifiOptionsExpanded = advancedWifiOptionsExpanded,
                            onAdvancedWifiOptionsExpandedChange = { expanded ->
                                advancedWifiOptionsExpanded = expanded
                                if (!expanded) securityDropdownExpanded = false
                            },
                            securityType = uiState.securityType,
                            securityDropdownExpanded = securityDropdownExpanded,
                            onSecurityDropdownExpandedChange = { securityDropdownExpanded = it },
                            onSecurityTypeChanged = actions.onSecurityTypeChanged,
                            isHiddenNetwork = uiState.isHiddenNetwork,
                            onHiddenNetworkChanged = actions.onHiddenNetworkChanged,
                            onPasswordChanged = actions.onPasswordChanged,
                            onPasswordVisibilityToggle = actions.onPasswordVisibilityToggle,
                            onAccountNumberChanged = actions.onAccountNumberChanged,
                            onPasted = actions.onPasted,
                            onFieldLeft = actions.onFieldLeft,
                            requiresAccount =
                                MessageTemplate.usesPlaceholder(templateContent, MessageTemplate.KEY_ACCOUNT_NUMBER),
                            requiresPassword =
                                MessageTemplate.usesPlaceholder(templateContent, MessageTemplate.KEY_PASSWORD),
                        )
                    }
                }
            },
        )
    }
}

/**
 * Measure the space left by the keyboard and the actions. If a 64 dp app bar would leave
 * less than a field and its hint, let New and Settings scroll up with the rest of the form.
 */
@Composable
private fun IntakeScaffold(
    scrollState: ScrollState,
    snackbarHostState: SnackbarHostState,
    topBar: @Composable () -> Unit,
    bottomBar: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        modifier = Modifier.imePadding(),
        containerColor = Color.Transparent,
        snackbarHost = { MessageHost(snackbarHostState) },
        bottomBar = bottomBar,
    ) { padding ->
        BoxWithConstraints(Modifier.padding(padding).consumeWindowInsets(padding)) {
            val pinHeader = maxHeight >= 64.dp + 120.dp
            Column {
                if (pinHeader) topBar()
                CenteredFormColumn(
                    padding = PaddingValues(0.dp),
                    contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 16.dp),
                    scrollState = scrollState,
                ) {
                    if (!pinHeader) topBar()
                    content()
                }
            }
        }
    }
}

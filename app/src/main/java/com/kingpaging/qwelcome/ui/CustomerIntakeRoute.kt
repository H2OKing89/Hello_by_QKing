package com.kingpaging.qwelcome.ui

import android.content.Context
import android.content.res.Resources
import android.os.Build
import android.view.accessibility.AccessibilityManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.flowWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.di.LocalCustomerIntakeViewModel
import com.kingpaging.qwelcome.di.LocalNavigator
import com.kingpaging.qwelcome.di.LocalTemplateSelectionViewModel
import com.kingpaging.qwelcome.ui.components.IconMessage
import com.kingpaging.qwelcome.ui.components.LineIcon
import com.kingpaging.qwelcome.ui.components.failed
import com.kingpaging.qwelcome.ui.templates.SavedTemplate
import com.kingpaging.qwelcome.viewmodel.CustomerIntakeViewModel
import com.kingpaging.qwelcome.viewmodel.UiEvent
import com.kingpaging.qwelcome.viewmodel.templates.TemplateSelectionViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Suppress("FunctionNaming", "LongMethod")
@Composable
fun CustomerIntakeRoute(
    onOpenSettings: () -> Unit,
    onOpenTemplates: () -> Unit = {},
    onPasteTemplate: () -> Unit = {},
    onFixTemplate: (String) -> Unit = {},
    repairedTemplate: SavedTemplate? = null,
    onRepairShown: () -> Unit = {},
) {
    val customerIntakeViewModel = LocalCustomerIntakeViewModel.current
    val templateSelectionViewModel = LocalTemplateSelectionViewModel.current
    val navigator = LocalNavigator.current
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by customerIntakeViewModel.uiState.collectAsStateWithLifecycle()
    // A delayed QR handoff must keep the number of the visit that opened it.
    val formNumber = customerIntakeViewModel.formNumber.collectAsStateWithLifecycle().value
    val templateUiState by templateSelectionViewModel.uiState.collectAsStateWithLifecycle()
    val shownTemplate = templateUiState.activeTemplate
    val formFocusTargets = remember { CustomerFormFocusTargets() }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val activity = LocalActivity.current
    val keyboard = LocalSoftwareKeyboardController.current
    var undoJob by remember { mutableStateOf<Job?>(null) }
    val currentOnFixTemplate by rememberUpdatedState(onFixTemplate)
    val templateMessages =
        remember(context, haptic, customerIntakeViewModel) {
            IntakeTemplateMessages(
                context,
                scope,
                snackbarHostState,
                haptic,
                keepCurrentBar = {
                    undoJob?.isActive == true || customerIntakeViewModel.uiState.value.clearedForPrivacy
                },
                onFix = { currentOnFixTemplate(it) },
            )
        }

    fun selectTemplate(id: String) {
        customerIntakeViewModel.recordUserActivity()
        templateSelectionViewModel.selectTemplate(id)
    }

    LaunchedEffect(repairedTemplate, templateUiState.isLoading) {
        if (repairedTemplate != null && !templateUiState.isLoading) {
            templateMessages.repaired(repairedTemplate, templateSelectionViewModel.uiState, ::selectTemplate)
            onRepairShown()
        }
    }

    // The copy behind Undo is dropped when the next customer is started and when the app is left,
    // so the bar must not outlive it.
    LaunchedEffect(uiState.hasCustomerData) {
        if (uiState.hasCustomerData) undoJob?.cancel()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        // Android can restore the keyboard without moving a split pane above it after Share.
        if (activity?.isInMultiWindowMode == true) keyboard?.hide()
        undoJob?.cancel()
        templateMessages.dismiss()
    }

    // Only in front of the technician, and only over once it had its time: a message sent while the app
    // is coming back is lost before anyone sees it. Typing the next detail takes it away at once.
    val canShowPrivacyNotice = uiState.clearedForPrivacy && LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(canShowPrivacyNotice, lifecycleOwner) {
        if (canShowPrivacyNotice) {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                templateMessages.dismiss()
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                    IconMessage(resources.getString(R.string.intake_cleared_for_privacy), LineIcon.SHIELD),
                )
                customerIntakeViewModel.onPrivacyMessageShown()
            }
        }
    }

    // Android 12 and later hide the app on Back. Older versions close it, which would discard the form.
    BackHandler(enabled = Build.VERSION.SDK_INT < Build.VERSION_CODES.S && uiState.hasCustomerData) {
        activity?.moveTaskToBack(true)
    }

    CollectIntakeEvents(customerIntakeViewModel, templateSelectionViewModel, templateMessages, formFocusTargets)

    CustomerIntakeScreen(
        uiState = uiState,
        formNumber = formNumber,
        templateUiState = templateUiState,
        snackbarHostState = snackbarHostState,
        formFocusTargets = formFocusTargets,
        actions =
            CustomerIntakeActions(
                onDismissQr = { customerIntakeViewModel.setShowQrSheet(false) },
                isQrVisitActive = { customerIntakeViewModel.isQrVisitActive(formNumber) },
                onClearForm = {
                    templateMessages.dismiss()
                    customerIntakeViewModel.clearFormWithUndo()?.let { undoToken ->
                        undoJob?.cancel()
                        snackbarHostState.currentSnackbarData?.dismiss()
                        undoJob =
                            scope.launch {
                                try {
                                    snackbarHostState.offerClearUndo(resources) {
                                        customerIntakeViewModel.undoClearForm(undoToken)
                                    }
                                } finally {
                                    customerIntakeViewModel.discardClearFormUndo(undoToken)
                                }
                            }
                    }
                },
                onTemplateSelected = {
                    templateMessages.dismiss()
                    selectTemplate(it)
                },
                onCustomerNameChanged = customerIntakeViewModel::onCustomerNameChanged,
                onCustomerPhoneChanged = customerIntakeViewModel::onCustomerPhoneChanged,
                onSsidChanged = customerIntakeViewModel::onSsidChanged,
                onSecurityTypeChanged = customerIntakeViewModel::onSecurityTypeChanged,
                onHiddenNetworkChanged = customerIntakeViewModel::onHiddenNetworkChanged,
                onPasswordChanged = customerIntakeViewModel::onPasswordChanged,
                onPasswordVisibilityToggle = customerIntakeViewModel::onPasswordVisibilityToggled,
                onAccountNumberChanged = customerIntakeViewModel::onAccountNumberChanged,
                // Not the uiState of this screen: that one is still from before the paste.
                onPasted = { formFocusTargets.moveOn(customerIntakeViewModel.uiState.value, pasted = it, context) },
                onFieldLeft = customerIntakeViewModel::onFieldLeft,
                onSmsClick = { customerIntakeViewModel.onSmsClicked(navigator) { shownTemplate.matches(it) } },
                onShareClick = { customerIntakeViewModel.onShareClicked(navigator) { shownTemplate.matches(it) } },
                onShowQr = customerIntakeViewModel::onShowQrClicked,
            ),
        onOpenSettings = onOpenSettings,
        onOpenTemplates = onOpenTemplates,
        onPasteTemplate = onPasteTemplate,
        onReloadTemplates = templateSelectionViewModel::retryLoadingTemplates,
    )
}

@Composable
private fun CollectIntakeEvents(
    customerIntakeViewModel: CustomerIntakeViewModel,
    templateSelectionViewModel: TemplateSelectionViewModel,
    templateMessages: IntakeTemplateMessages,
    formFocusTargets: CustomerFormFocusTargets,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(customerIntakeViewModel, lifecycleOwner, resources, templateMessages) {
        customerIntakeViewModel.uiEvent
            .flowWithLifecycle(lifecycleOwner.lifecycle, Lifecycle.State.STARTED)
            .collect { event ->
                when (event) {
                    is UiEvent.ShowToast -> {
                        Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                    }
                    is UiEvent.TemplateBlocked ->
                        templateMessages.blocked(R.string.error_template_cannot_send, event.template, event.problems)
                    UiEvent.TemplateChanged -> {
                        templateSelectionViewModel.retryLoadingTemplates()
                        templateMessages.error(resources.getString(R.string.error_intake_template_changed))
                    }
                    is UiEvent.ValidationFailed -> {
                        haptic.failed()
                        formFocusTargets.firstInvalid(customerIntakeViewModel.uiState.value)?.show()
                    }
                    is UiEvent.WifiDetailsInvalid -> {
                        haptic.failed()
                        formFocusTargets.firstInvalidForQr(customerIntakeViewModel.uiState.value)?.show()
                    }
                    is UiEvent.ActionFailed -> haptic.failed()
                }
            }
    }

    LaunchedEffect(templateSelectionViewModel, lifecycleOwner, templateMessages) {
        templateSelectionViewModel
            .events
            .flowWithLifecycle(lifecycleOwner.lifecycle, Lifecycle.State.STARTED)
            .collect(templateMessages::onSelectionEvent)
    }
}

private fun Template?.matches(actual: Template): Boolean =
    this?.id == actual.id && name == actual.name && content == actual.content

private suspend fun SnackbarHostState.offerClearUndo(
    resources: Resources,
    onUndo: () -> Unit,
) {
    val result =
        showSnackbar(
            message = resources.getString(R.string.toast_form_cleared),
            actionLabel = resources.getString(R.string.action_undo),
            duration = SnackbarDuration.Long,
        )
    if (result == SnackbarResult.ActionPerformed) onUndo()
}

private suspend fun FormFieldFocusTarget.show() {
    focusRequester.requestFocus()
    bringIntoViewRequester.bringIntoView()
}

private fun CustomerFormFocusTargets.moveOn(
    form: CustomerIntakeUiState,
    pasted: IntakeField,
    context: Context,
) {
    // With a screen reader the cursor must not leave the field that is being read out.
    val accessibility = context.getSystemService(AccessibilityManager::class.java)
    if (accessibility?.isTouchExplorationEnabled == true) return
    form.fieldToFillAfter(pasted)?.let { of(it).focusRequester.requestFocus() }
}

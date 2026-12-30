package com.kingpaging.qwelcome.viewmodel

import com.kingpaging.qwelcome.ui.CustomerIntakeUiState
import com.kingpaging.qwelcome.util.TimeProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val FORM_TIMEOUT_MS = 10 * 60 * 1000L
private const val OPEN_QR_TIMEOUT_MS = 30 * 60 * 1000L

/** Owns the current form and its single, in-memory Undo for the lifetime of the intake ViewModel. */
internal class IntakeFormSession(
    private val saved: SavedIntakeForm,
    private val clock: TimeProvider,
    private val timerScope: CoroutineScope?,
    restore: (CustomerIntakeUiState) -> CustomerIntakeUiState,
    private val onReset: () -> Unit,
) {
    private val current = MutableStateFlow(restore(saved.read()))
    val state = current.asStateFlow()

    // A new set of text fields prevents Ctrl+Z from bringing back the previous customer.
    private val resets = MutableStateFlow(0)
    val formNumber = resets.asStateFlow()

    // Formatting, visibility and the QR sheet do not make a tap a different message.
    var revision = 0
        private set

    private var inactivityJob: Job? = null
    private var undoForm: CustomerIntakeUiState? = null
    private var undoToken = 0L

    init {
        // Restoring is not activity. Expired details must be gone before the first frame.
        checkInactivityTimeout()
    }

    /** Editing invalidates pending validation results, but the draft still uses the form that was tapped. */
    fun edit(change: (CustomerIntakeUiState) -> CustomerIntakeUiState) {
        revision++
        recordActivity(change)
    }

    /** A tap can renew the deadline without changing the message. */
    fun recordActivity(change: (CustomerIntakeUiState) -> CustomerIntakeUiState = { it }) {
        update(change)
        if (current.value.hasCustomerData) {
            // An older Undo must never replace the next customer's details.
            undoForm = null
            current.update { it.copy(clearedForPrivacy = false) }
        }
        val form = current.value
        // Options alone expire on reopening, never while someone is choosing them.
        saved.write(form, lastActivityAt = clock.elapsedRealtime())
        if (form.hasCustomerData) scheduleCheck(form.timeoutMillis) else inactivityJob?.cancel()
    }

    /** Formatting a field or acknowledging the privacy notice keeps the original deadline. */
    fun saveWithoutActivity(change: (CustomerIntakeUiState) -> CustomerIntakeUiState) {
        update(change)
        saved.write(current.value, saved.lastActivityAt)
    }

    /** The phone may have been formatted since the tap. A real edit makes these errors obsolete. */
    fun showValidation(
        tappedRevision: Int,
        result: CustomerMessageValidation,
    ) {
        if (revision == tappedRevision) update(result::applyTo)
    }

    private fun update(change: (CustomerIntakeUiState) -> CustomerIntakeUiState) {
        current.update {
            val next = change(it)
            if (next.showQrSheet && !next.qrEnabled) next.copy(showQrSheet = false) else next
        }
    }

    fun clearWithUndo(): Long? {
        val previous = current.value
        reset(clearedForPrivacy = false)
        // A second tap on New customer must leave the first Undo available.
        if (!previous.hasCustomerData) return null
        undoForm = previous
        undoToken++
        return undoToken
    }

    fun discardUndo(token: Long = undoToken) {
        if (token == undoToken) undoForm = null
    }

    fun undo(token: Long): Boolean {
        val previous = undoForm
        if (previous == null || token != undoToken) return false
        undoForm = null
        // A password hidden since the clear stays hidden. Only the form returns, never the QR sheet.
        edit { empty ->
            previous.copy(
                showQrSheet = false,
                isPasswordVisible = previous.isPasswordVisible && empty.isPasswordVisible,
            )
        }
        return true
    }

    private fun reset(clearedForPrivacy: Boolean) {
        onReset()
        inactivityJob?.cancel()
        inactivityJob = null
        revision++
        val empty = CustomerIntakeUiState(clearedForPrivacy = clearedForPrivacy)
        current.value = empty
        resets.update { it + 1 }
        saved.write(empty, lastActivityAt = null)
    }

    private val CustomerIntakeUiState.timeoutMillis: Long
        get() = if (showQrSheet) OPEN_QR_TIMEOUT_MS else FORM_TIMEOUT_MS

    private fun scheduleCheck(delayMillis: Long) {
        inactivityJob?.cancel()
        inactivityJob =
            timerScope?.launch {
                delay(delayMillis)
                checkInactivityTimeout()
            }
    }

    fun checkInactivityTimeout() {
        val lastActivityAt = saved.lastActivityAt ?: return
        val form = current.value
        val elapsed = clock.elapsedRealtime() - lastActivityAt
        if (elapsed < 0L || elapsed >= form.timeoutMillis) {
            undoForm = null
            reset(clearedForPrivacy = form.hasCustomerData || form.clearedForPrivacy)
        } else if (form.hasCustomerData) {
            scheduleCheck(form.timeoutMillis - elapsed)
        }
    }
}

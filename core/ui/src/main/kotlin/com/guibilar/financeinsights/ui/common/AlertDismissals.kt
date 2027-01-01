package com.guibilar.financeinsights.ui.common

import com.guibilar.financeinsights.core.api.apiCall
import com.guibilar.financeinsights.core.api.apiError
import com.guibilar.financeinsights.core.logic.DataChanges
import com.guibilar.financeinsights.core.today.AlertsApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Dismisses "Needs attention" items, one rule for Today and the Money page. An item goes away at once, and the server
 * keeps it away until there is news about it. It then comes back as a new alert with a new id, so [hidden] never hides
 * it. "Undo" in the message brings it back. [reload] loads the screen again, without a spinner.
 */
class AlertDismissals(
    private val api: AlertsApi,
    private val scope: CoroutineScope,
    private val send: suspend (UiMessage) -> Unit,
    private val reload: () -> Unit,
) {
    private val _hidden = MutableStateFlow(emptySet<String>())

    /** The alerts dismissed here: an answer from before the dismissal can still have them. */
    val hidden: StateFlow<Set<String>> = _hidden.asStateFlow()

    fun dismiss(alertId: String) {
        _hidden.update { it + alertId }
        scope.launch {
            val result = apiCall { api.dismiss(alertId) }
            if (result.isSuccess) {
                // The other screens ask for a new answer: the server's short cache can still have the item.
                DataChanges.changed()
                send(UiMessage("Dismissed. It comes back if something changes.", "Undo") { undo(alertId) })
            } else {
                _hidden.update { it - alertId }
                send(UiMessage(result.apiError?.loadMessage(FAILED) ?: FAILED))
            }
        }
    }

    private fun undo(alertId: String) {
        scope.launch {
            val result = apiCall { api.restore(alertId) }
            if (result.isSuccess) {
                _hidden.update { it - alertId }
                DataChanges.changed()
                reload()
            } else {
                send(UiMessage(result.apiError?.loadMessage(UNDO_FAILED) ?: UNDO_FAILED))
            }
        }
    }

    private companion object {
        const val FAILED = "Could not dismiss this."
        const val UNDO_FAILED = "Could not bring this back."
    }
}

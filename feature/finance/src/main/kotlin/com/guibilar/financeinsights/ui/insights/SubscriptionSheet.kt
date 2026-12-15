package com.guibilar.financeinsights.ui.insights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.guibilar.financeinsights.core.logic.Money
import com.guibilar.financeinsights.core.model.Subscription
import com.guibilar.financeinsights.core.model.SubscriptionDecision
import com.guibilar.financeinsights.core.model.SubscriptionInput
import com.guibilar.financeinsights.ui.common.DropdownPicker
import kotlinx.coroutines.launch

/** The reminders to pick from, in days before the charge (null for none), with their labels. */
internal val REMINDER_CHOICES: List<Pair<Int?, String>> = listOf(
    null to "No reminder",
    0 to "On the day",
    1 to "1 day before",
    3 to "3 days before",
    7 to "1 week before",
    14 to "2 weeks before",
    30 to "30 days before",
)

/** The label of a reminder [days] before the charge. */
internal fun reminderLabel(days: Int?): String =
    REMINDER_CHOICES.firstOrNull { it.first == days }?.second ?: "$days days before"

/**
 * Tracks a recurring payment, or changes a tracked one: its name, a reminder before each charge (an alert on Today, a
 * notification), and notes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SubscriptionSheet(item: Subscription, model: RecurringViewModel, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf(if (item.name == item.merchant) "" else item.name) }
    var reminder by rememberSaveable { mutableStateOf(item.remindDaysBefore) }
    var notes by rememberSaveable { mutableStateOf(item.notes.orEmpty()) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    // A reminder set on another device can be a day count that is not in the list.
    val choices = remember(item.remindDaysBefore) {
        if (REMINDER_CHOICES.any { it.first == item.remindDaysBefore }) REMINDER_CHOICES
        else REMINDER_CHOICES + (item.remindDaysBefore to reminderLabel(item.remindDaysBefore))
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.padding(horizontal = 20.dp).navigationBarsPadding().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(if (item.decision == SubscriptionDecision.Tracked) "Edit ${item.name}" else "Track ${item.name}", style = MaterialTheme.typography.titleLarge)
            Text(
                "${item.merchant} · ${if (item.variableAmount) "~" else ""}${Money.format(item.amount)} ${item.cadence.label}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(SubscriptionInput.MAX_NAME) },
                label = { Text("Name") },
                placeholder = { Text(item.merchant) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            DropdownPicker(
                label = "Reminder",
                options = choices,
                selected = choices.firstOrNull { it.first == reminder },
                text = { it?.second ?: "No reminder" },
                onPick = { reminder = it.first },
                supportingText = "An alert on Today, and a notification.",
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(SubscriptionInput.MAX_NOTES) },
                label = { Text("Notes") },
                placeholder = { Text("How to cancel it, the plan, who uses it") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, androidx.compose.ui.Alignment.End)) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Button(
                    enabled = !saving,
                    onClick = {
                        saving = true
                        scope.launch {
                            error = model.track(item, name, reminder, notes)
                            saving = false
                            if (error == null) onDismiss()
                        }
                    },
                ) { Text(if (item.decision == SubscriptionDecision.Tracked) "Save" else "Track") }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

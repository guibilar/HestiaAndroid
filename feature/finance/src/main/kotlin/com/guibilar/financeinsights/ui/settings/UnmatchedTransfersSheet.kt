package com.guibilar.financeinsights.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.guibilar.financeinsights.core.logic.Money
import com.guibilar.financeinsights.core.logic.formatDay
import com.guibilar.financeinsights.core.model.Flow
import com.guibilar.financeinsights.core.model.Transaction
import com.guibilar.financeinsights.core.model.TransactionType
import com.guibilar.financeinsights.core.model.UnmatchedTransfer
import com.guibilar.financeinsights.core.model.UnmatchedTransfersReport
import com.guibilar.financeinsights.ui.common.EmptyState
import kotlinx.coroutines.launch

/** "2 transfers have no other side.", or that every one has. */
fun unmatchedSummary(report: UnmatchedTransfersReport): String {
    val open = report.transfers.count { !it.transaction.transferChecked }
    return when (open) {
        0 -> "Every transfer has its other side."
        1 -> "1 transfer has no other side."
        else -> "$open transfers have no other side."
    }
}

/** "Oct 1 · out of Chequing · $500.00". */
private fun transferLine(transaction: Transaction): String =
    listOf(
        formatDay(transaction.day),
        (if (transaction.transactionType == TransactionType.Credit) "into " else "out of ") + transaction.accountName,
        Money.format(transaction.amount),
    ).joinToString(" · ")

private fun Flow.word() = when (this) {
    Flow.Spending -> "spending"
    Flow.Refund -> "a refund"
    Flow.Income -> "income"
    Flow.Transfer -> "a transfer"
    Flow.Ignored -> "ignored"
}

/** Under the accounts: how many transfers have no other side; opens the list. */
@Composable
internal fun UnmatchedTransfersCard(report: UnmatchedTransfersReport, onOpen: () -> Unit) {
    Card(
        onClick = onOpen,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                unmatchedSummary(report) + " A statement can be missing, or the row is not a transfer.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text("Check them", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
    }
}

/**
 * Transfers whose other side is missing: no row of the same amount, the other way, on another account, within a few
 * days. The net worth needs no pairing; the list helps to find a statement not imported yet, or a row that is no
 * transfer. "OK" marks one whose other side is not in Hestia; a possible match can be made a transfer.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun UnmatchedTransfersSheet(
    report: UnmatchedTransfersReport,
    showChecked: Boolean,
    model: AccountsViewModel,
    canWrite: Boolean,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    fun run(id: String, action: suspend () -> String?) {
        busy = id
        error = null
        scope.launch {
            error = action()
            busy = null
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Text("Transfers with no other side", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp))
        Text(
            "${unmatchedSummary(report)} Each has no row of the same amount on another account within ${report.windowDays} days. " +
                "Your net worth is right once both accounts have their rows.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 20.dp)) }
        if (report.checkedCount > 0) {
            TextButton(onClick = { model.showChecked(!showChecked) }, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text("${if (showChecked) "Hide" else "Show"} the ${report.checkedCount} checked")
            }
        }
        if (report.transfers.isEmpty()) EmptyState("Nothing to check.")
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp), modifier = Modifier.navigationBarsPadding()) {
            items(report.transfers, key = { it.transaction.id }) { row ->
                UnmatchedRow(row, canWrite, enabled = busy == null,
                    onChecked = { checked -> run(row.transaction.id) { model.setTransferChecked(row.transaction, checked) } },
                    onMakeTransfer = { match -> run(match.id) { model.makeTransfer(match) } },
                )
                HorizontalDivider()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnmatchedRow(
    row: UnmatchedTransfer,
    canWrite: Boolean,
    enabled: Boolean,
    onChecked: (Boolean) -> Unit,
    onMakeTransfer: (Transaction) -> Unit,
) {
    val transaction = row.transaction
    Column(Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(transaction.description, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            listOfNotNull(
                transferLine(transaction),
                "The other side can still arrive".takeIf { row.recent },
                "Checked".takeIf { transaction.transferChecked },
            ).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        row.possibleMatch?.let { match ->
            Text(
                "Maybe “${match.description}” on ${match.accountName}, ${formatDay(match.day)}: it counts as ${match.flow.word()}.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (canWrite) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.possibleMatch?.let { match ->
                    OutlinedButton(onClick = { onMakeTransfer(match) }, enabled = enabled) { Text("Make it a transfer") }
                }
                if (transaction.transferChecked) {
                    OutlinedButton(onClick = { onChecked(false) }, enabled = enabled) { Text("List again") }
                } else {
                    OutlinedButton(onClick = { onChecked(true) }, enabled = enabled) { Text("OK") }
                }
            }
        }
    }
}

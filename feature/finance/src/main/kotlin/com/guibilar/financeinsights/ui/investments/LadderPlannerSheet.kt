package com.guibilar.financeinsights.ui.investments

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.guibilar.financeinsights.core.logic.Money
import com.guibilar.financeinsights.core.logic.amountError
import com.guibilar.financeinsights.core.logic.formatDay
import com.guibilar.financeinsights.core.logic.parseAmount
import com.guibilar.financeinsights.core.model.GicInput
import com.guibilar.financeinsights.core.model.GicInterest
import com.guibilar.financeinsights.core.model.GicLadderPreview
import com.guibilar.financeinsights.core.model.GicLadderPreviewInput
import com.guibilar.financeinsights.core.model.GicLadderRungInput
import com.guibilar.financeinsights.core.model.formatRate
import com.guibilar.financeinsights.ui.common.DropdownPicker
import kotlinx.coroutines.launch

/** One rung as typed: its term in years and its rate. */
internal data class RungDraft(val years: Int, val rate: String = "")

/** Why the plan can't be calculated, or null when it can. */
internal fun ladderError(amount: String, rungs: List<RungDraft>): String? {
    amountError(amount)?.let { return it }
    if (rungs.any { parseRate(it.rate)?.let { rate -> rate in 0.0..GicInput.MAX_RATE } != true }) {
        return "Enter a rate from 0 to ${GicInput.MAX_RATE.toInt()} for each rung."
    }
    return null
}

/**
 * "Plan a ladder": one amount split equally over GICs of different terms, at the rates that the user enters. The server
 * calculates what each rung returns; nothing is stored.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LadderPlannerSheet(model: InvestmentsViewModel, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var amount by remember { mutableStateOf("") }
    var interest by remember { mutableStateOf(GicInterest.CompoundAnnually) }
    val rungs = remember { mutableStateListOf(*TERM_CHOICES.map { RungDraft(it) }.toTypedArray()) }
    var tried by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<GicLadderPreview?>(null) }
    val problem = ladderError(amount, rungs)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.padding(horizontal = 20.dp).navigationBarsPadding().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Plan a ladder", style = MaterialTheme.typography.titleLarge)
            Text(
                "Split an amount equally over GICs of different terms, and see what each one returns.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text("Amount to invest") },
                prefix = { Text("$") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            DropdownPicker(
                label = "Interest",
                options = GicInterest.choices,
                selected = interest,
                text = { it?.label ?: "" },
                onPick = { interest = it },
            )
            Text("Rungs: the rate that each term pays", style = MaterialTheme.typography.titleSmall)
            rungs.forEachIndexed { index, rung ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropdownPicker(
                        label = "Term",
                        options = (1..GicInput.MAX_TERM_YEARS).toList(),
                        selected = rung.years,
                        text = { years -> years?.let { if (it == 1) "1 year" else "$it years" } ?: "" },
                        onPick = { rungs[index] = rung.copy(years = it) },
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = rung.rate,
                        onValueChange = { rungs[index] = rung.copy(rate = it) },
                        label = { Text("Rate") },
                        suffix = { Text("%") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { rungs.removeAt(index) }, enabled = rungs.size > 1) { Text("Remove") }
                }
            }
            TextButton(
                onClick = { rungs += RungDraft(minOf(GicInput.MAX_TERM_YEARS, (rungs.lastOrNull()?.years ?: 0) + 1)) },
                enabled = rungs.size < GicLadderPreviewInput.MAX_RUNGS,
            ) { Text("Add a rung") }
            if (tried) (problem ?: error)?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Button(
                enabled = !loading,
                onClick = {
                    tried = true
                    error = null
                    if (problem != null) return@Button
                    loading = true
                    val input = GicLadderPreviewInput(
                        amount = parseAmount(amount)!!,
                        interest = interest,
                        rungs = rungs.map { GicLadderRungInput(it.years, parseRate(it.rate)!!) },
                    )
                    scope.launch {
                        model.preview(input).fold(onSuccess = { preview = it }, onFailure = { error = it.message })
                        loading = false
                    }
                },
            ) { Text(if (loading) "Calculating…" else "Calculate") }
            preview?.let { PreviewResult(it) }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun PreviewResult(ladder: GicLadderPreview) {
    HorizontalDivider()
    Text(
        "${Money.format(ladder.amount)} returns ${Money.format(ladder.amount + ladder.totalInterest)}: " +
            "${Money.format(ladder.totalInterest)} of interest, at ${formatRate(ladder.averageRate)} on average.",
        style = MaterialTheme.typography.bodyLarge,
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PreviewRow("Term", "Rate", "Matures", "Returns", header = true)
        ladder.rungs.forEach { rung ->
            PreviewRow(
                if (rung.years == 1) "1 year" else "${rung.years} years",
                formatRate(rung.rate),
                formatDay(rung.maturityDate),
                Money.format(rung.principal + rung.totalInterest),
            )
        }
    }
    val paidOut = ladder.interest == GicInterest.PaidMonthly || ladder.interest == GicInterest.PaidAnnually
    Text(
        (if (paidOut) "“Returns” is the principal and all the interest. The issuer pays the interest during the term, not at maturity. " else "") +
            "Each rung gets ${Money.format(ladder.rungs.firstOrNull()?.principal ?: 0.0)}. An estimate from the rates that you entered. It stores nothing.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun PreviewRow(term: String, rate: String, matures: String, returns: String, header: Boolean = false) {
    val style = if (header) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium
    val color = if (header) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    Row(Modifier.fillMaxWidth()) {
        Text(term, style = style, color = color, modifier = Modifier.weight(1f))
        Text(rate, style = style, color = color, modifier = Modifier.weight(0.8f))
        Text(matures, style = style, color = color, modifier = Modifier.weight(1.3f))
        Text(returns, style = style, color = color, textAlign = TextAlign.End, modifier = Modifier.weight(1.2f))
    }
}

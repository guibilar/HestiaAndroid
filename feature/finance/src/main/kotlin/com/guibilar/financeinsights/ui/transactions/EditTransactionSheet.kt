package com.guibilar.financeinsights.ui.transactions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddTask
import androidx.compose.material.icons.outlined.Chair
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.guibilar.financeinsights.FinanceDocuments
import com.guibilar.financeinsights.FinanceHome
import com.guibilar.financeinsights.FinanceTasks
import com.guibilar.financeinsights.core.logic.TextLimits
import com.guibilar.financeinsights.core.logic.description
import com.guibilar.financeinsights.core.logic.flowsFor
import com.guibilar.financeinsights.core.logic.formatDay
import com.guibilar.financeinsights.core.logic.suggestRuleKeyword
import com.guibilar.financeinsights.core.model.Budget
import com.guibilar.financeinsights.core.model.CategoryReference
import com.guibilar.financeinsights.core.model.CategoryRuleInput
import com.guibilar.financeinsights.core.model.CategoryRulePreview
import com.guibilar.financeinsights.core.model.Flow
import com.guibilar.financeinsights.core.model.Tag
import com.guibilar.financeinsights.core.model.Transaction
import com.guibilar.financeinsights.core.model.TransactionType
import com.guibilar.financeinsights.core.model.TransactionUpdate
import com.guibilar.financeinsights.ui.common.DropdownPicker
import com.guibilar.financeinsights.ui.theme.LocalChartColors
import com.guibilar.financeinsights.ui.theme.parseHexColor
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val PREVIEW_DEBOUNCE_MS = 300L

/**
 * One transaction: what the bank says (date, amount, account) and what can be corrected (description, category,
 * its note and budget, and under "More" what it counts as and its tags), its documents ([documents]; none without it), and
 * deleting it. A new category can spread to similar transactions with a rule, as on the web.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditTransactionSheet(
    transaction: Transaction,
    categories: List<CategoryReference>,
    budgets: List<Budget>,
    model: TransactionsViewModel,
    onDismiss: () -> Unit,
    tags: List<Tag> = emptyList(),
    documents: FinanceDocuments? = null,
    home: FinanceHome? = null,
    tasks: FinanceTasks? = null,
    /** The documents of [transaction], from [rememberTransactionDocuments]; the section shows with [documents]. */
    documentsModel: TransactionDocumentsModel? = null,
) {
    val scope = rememberCoroutineScope()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    fun close() = scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        EditTransaction(transaction, categories, budgets, model, onClose = ::close, Modifier.navigationBarsPadding().imePadding(), tags, documents, home, tasks, documentsModel)
    }
}

/**
 * What [EditTransactionSheet] shows. [onClose] runs once it is saved, linked or deleted.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditTransaction(
    transaction: Transaction,
    categories: List<CategoryReference>,
    budgets: List<Budget>,
    model: TransactionsViewModel,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    tags: List<Tag> = emptyList(),
    documents: FinanceDocuments? = null,
    home: FinanceHome? = null,
    tasks: FinanceTasks? = null,
    documentsModel: TransactionDocumentsModel? = null,
) {
    val colors = LocalChartColors.current
    val scope = rememberCoroutineScope()
    var description by rememberSaveable { mutableStateOf(transaction.description) }
    var categoryId by rememberSaveable { mutableStateOf(transaction.category.id) }
    var flow by rememberSaveable { mutableStateOf(transaction.flow) }
    var note by rememberSaveable { mutableStateOf(transaction.note.orEmpty()) }
    var tagIds by rememberSaveable { mutableStateOf(transaction.tags.map { it.id }) }
    // The linked budget stays pickable when it is no longer an active one.
    val linkable = listOfNotNull(transaction.budget?.let { BudgetChoice(it.id, it.name) }).let { own ->
        own + budgets.map { BudgetChoice(it.id, it.name) }.filter { it !in own }
    }
    var budgetId by rememberSaveable { mutableStateOf(transaction.budget?.id) }
    var more by rememberSaveable { mutableStateOf(false) }
    var alsoSimilar by rememberSaveable { mutableStateOf(false) }
    var keyword by rememberSaveable { mutableStateOf(suggestRuleKeyword(transaction.description)) }
    var preview by remember { mutableStateOf<CategoryRulePreview?>(null) }
    var previewFailed by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    // The transaction's own category stays pickable while the list loads.
    val options = if (categories.any { it.id == transaction.category.id }) categories else listOf(transaction.category) + categories
    val flows = flowsFor(transaction.transactionType).let { if (transaction.flow in it) it else listOf(transaction.flow) + it }
    val categoryChanged = categoryId != transaction.category.id
    // The transaction's own tags stay shown while the list loads.
    val tagOptions = tags.map { it.reference }.let { known -> known + transaction.tags.filter { own -> known.none { it.id == own.id } } }
    val noteError = if (note.trim().length > TextLimits.TRANSACTION_NOTE) "At most ${TextLimits.TRANSACTION_NOTE} characters." else null
    val descriptionError = when {
        description.isBlank() -> "Enter a description."
        description.length > TextLimits.TRANSACTION_DESCRIPTION -> "At most ${TextLimits.TRANSACTION_DESCRIPTION} characters."
        else -> null
    }
    val keywordError = if (alsoSimilar && categoryChanged && keyword.isBlank()) "Enter a keyword." else null
    val rule = if (alsoSimilar && categoryChanged && keyword.isNotBlank()) CategoryRuleInput(keyword.trim().uppercase(), categoryId, 0) else null

    // What the rule would change, asked once typing pauses.
    LaunchedEffect(rule?.keyword, rule?.categoryId) {
        preview = null
        previewFailed = false
        if (rule == null) return@LaunchedEffect
        delay(PREVIEW_DEBOUNCE_MS)
        preview = model.previewRule(rule.keyword, rule.categoryId, transaction.id)
        // Unanswered, it said "Checking…" for good.
        previewFailed = preview == null
    }

    fun close() = onClose()

    Column(
        modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column {
            Text(
                signedAmount(transaction),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (transaction.transactionType == TransactionType.Credit) colors.positive else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                listOfNotNull(
                    DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US).format(transaction.day),
                    transaction.accountName.takeIf { it.isNotBlank() },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Description") },
            isError = descriptionError != null,
            supportingText = descriptionError?.let { { Text(it) } },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        DropdownPicker(
            label = "Category",
            options = options,
            selected = options.firstOrNull { it.id == categoryId },
            text = { it?.name ?: "" },
            dot = { it?.let { c -> parseHexColor(c.color) } },
            onPick = {
                categoryId = it.id
                if (it.id == transaction.category.id) alsoSimilar = false
            },
            supportingText = if (transaction.categoryLocked && !categoryChanged) "Picked by hand: the rules leave it alone." else null,
        )
        if (categoryChanged) {
            Row(
                Modifier.toggleable(value = alsoSimilar, role = Role.Switch, onValueChange = { alsoSimilar = it }),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Also categorise similar transactions", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Adds a rule, checked first, and applies the rules.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = alsoSimilar, onCheckedChange = null)
            }
            if (alsoSimilar) {
                OutlinedTextField(
                    value = keyword,
                    onValueChange = { keyword = it.take(TextLimits.CATEGORY_RULE_KEYWORD) },
                    label = { Text("Descriptions containing") },
                    isError = keywordError != null,
                    supportingText = {
                        Text(
                            keywordError ?: preview?.let { p ->
                                if (p.count == 0) "No other transaction would change."
                                else "${p.count} other ${if (p.count == 1) "transaction" else "transactions"} would change, like ${p.examples.take(2).joinToString(", ")}"
                            } ?: if (previewFailed) "Couldn't check what it would change." else "Checking what it would change…",
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Note") },
            placeholder = { Text("Anything to remember about it") },
            isError = noteError != null,
            supportingText = noteError?.let { { Text(it) } },
            minLines = 2,
            maxLines = 5,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )

        if (linkable.isNotEmpty()) {
            DropdownPicker(
                label = "Budget",
                options = listOf<BudgetChoice?>(null) + linkable,
                selected = linkable.firstOrNull { it.id == budgetId },
                text = { it?.name ?: "No budget" },
                onPick = { budgetId = it?.id },
            )
        }
        // What is seldom changed waits closed, with what it says now.
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { more = !more }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("More", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (!more) {
                    Text(
                        "Counts as ${flow.label} · " + tagOptions.filter { it.id in tagIds }.joinToString(", ") { it.name }.ifEmpty { "no tags" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(if (more) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null)
        }
        if (more) {
            Text("Counts as", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                flows.forEach { option -> FilterChip(flow == option, onClick = { flow = option }, label = { Text(option.label) }) }
            }
            Text(flow.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TagPicker(tagOptions, tagIds, onChange = { tagIds = it }, onCreate = model::createTag)
        }

        if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        Button(
            enabled = !saving && descriptionError == null && keywordError == null && noteError == null,
            onClick = {
                saving = true
                error = null
                scope.launch {
                    val update = editUpdate(transaction, description, categoryId, flow, note, tagIds)
                    error = model.saveEdit(transaction, update, rule)
                    // The edit is saved: if only the budget fails, the sheet stays open and says so.
                    if (error == null && budgetId != transaction.budget?.id) {
                        val picked = budgets.firstOrNull { it.id == budgetId }
                        error = if (picked == null) model.unlink(transaction) else model.link(transaction, picked)
                    }
                    saving = false
                    if (error == null) close()
                }
            },
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            if (saving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("Save")
        }

        if (documents != null && documentsModel != null) {
            HorizontalDivider()
            TransactionDocumentsSection(documentsModel, documents)
        }
        val inventory = home?.takeIf { it.canWrite }
        val todo = tasks?.takeIf { it.canWrite }
        if (inventory != null || todo != null) {
            HorizontalDivider()
            var adding by remember { mutableStateOf(false) }
            var failure by remember { mutableStateOf<String?>(null) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // A new item of the home with this purchase's description, price and day (T88).
                if (inventory != null) {
                    AddButton(Icons.Outlined.Chair, "Add to inventory") {
                        inventory.addToInventory(transaction)
                        close()
                    }
                }
                // A task named after the transaction, linked to it; the task then opens to change its details (T86).
                if (todo != null) {
                    AddButton(Icons.Outlined.AddTask, "Add task", enabled = !adding) {
                        adding = true
                        failure = null
                        scope.launch {
                            failure = todo.addTask(transaction)
                            adding = false
                            if (failure == null) close()
                        }
                    }
                }
            }
            failure?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
        HorizontalDivider()
        TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Outlined.Delete, null, tint = MaterialTheme.colorScheme.error)
            Spacer(Modifier.width(8.dp))
            Text("Delete transaction", color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(8.dp))
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete transaction?") },
            text = {
                Text(
                    "“${transaction.description}” leaves the lists, reports and budgets. It is kept hidden, so importing " +
                        "its statement again won't add it back, and it can be restored.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    model.delete(transaction)
                    close()
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

/**
 * What an edit changes: the description and category always; the flow, note and tags only when changed (so a flow
 * the rules gave isn't locked by saving it unchanged). An emptied note is sent empty, which clears it.
 */
fun editUpdate(
    transaction: Transaction,
    description: String,
    categoryId: String,
    flow: Flow,
    note: String,
    tagIds: List<String>,
): TransactionUpdate {
    val newNote = note.trim()
    return TransactionUpdate(
        description = description.trim(),
        categoryId = categoryId,
        flow = flow.takeIf { it != transaction.flow },
        note = newNote.takeIf { it != transaction.note.orEmpty() },
        tagIds = tagIds.takeIf { it.toSet() != transaction.tags.map { t -> t.id }.toSet() },
    )
}

/** A budget to pick for a transaction. */
private data class BudgetChoice(val id: String, val name: String)

/** A deleted transaction: what it was, and restoring it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeletedTransactionSheet(transaction: Transaction, model: TransactionsViewModel, onDismiss: () -> Unit, canWrite: Boolean = true) {
    val scope = rememberCoroutineScope()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(transaction.description, style = MaterialTheme.typography.titleMedium)
            Text(
                "${signedAmount(transaction)} · ${formatDay(transaction.day)} · ${transaction.accountName}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "Deleted: left out of lists, reports and budgets, and kept so its statement doesn't bring it back.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (canWrite) {
                Button(onClick = {
                    model.restore(transaction)
                    // Slides away like the other sheets, instead of vanishing.
                    scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() }
                }, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Restore") }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/**
 * One transaction for a read-only user (T75): the details, without fields or actions. Its documents show read-only
 * ([FinanceDocuments.canWrite] is false for that user).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionDetailsSheet(
    transaction: Transaction,
    onDismiss: () -> Unit,
    documents: FinanceDocuments? = null,
    documentsModel: TransactionDocumentsModel? = null,
) {
    val colors = LocalChartColors.current
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                signedAmount(transaction),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (transaction.transactionType == TransactionType.Credit) colors.positive else MaterialTheme.colorScheme.onSurface,
            )
            Text(transaction.description, style = MaterialTheme.typography.titleMedium)
            Text(
                listOfNotNull(
                    DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US).format(transaction.day),
                    transaction.accountName.takeIf { it.isNotBlank() },
                    transaction.category.name.takeIf { it.isNotBlank() },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            transaction.note?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            if (transaction.tags.isNotEmpty()) {
                Text(transaction.tags.joinToString(", ") { it.name }, style = MaterialTheme.typography.bodySmall)
            }
            Text(
                "This account can only read. It cannot change transactions.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (documents != null && documentsModel != null) {
                HorizontalDivider()
                TransactionDocumentsSection(documentsModel, documents)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AddButton(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, enabled = enabled) {
        Icon(icon, null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}

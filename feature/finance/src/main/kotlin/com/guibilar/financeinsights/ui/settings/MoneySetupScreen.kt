package com.guibilar.financeinsights.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.guibilar.financeinsights.ui.AccountsRoute
import com.guibilar.financeinsights.ui.CategoriesRoute
import com.guibilar.financeinsights.ui.RulesRoute
import com.guibilar.financeinsights.ui.TagsRoute
import kotlinx.coroutines.flow.emptyFlow

/** What Money is set up with: a row for each page. [open] takes the route of the page. */
@Composable
fun MoneySetupScreen(contentPadding: PaddingValues, onBack: () -> Unit, open: (Any) -> Unit) {
    SettingsScaffold("Setup", onBack, contentPadding, emptyFlow()) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Entry(Icons.Outlined.AccountBalance, "Accounts", "The bank accounts statements are imported into") { open(AccountsRoute) }
            Entry(Icons.Outlined.Palette, "Categories", "Names and colours, everywhere they show") { open(CategoriesRoute) }
            Entry(Icons.Outlined.Tag, "Tags", "Your own labels across categories") { open(TagsRoute) }
            Entry(Icons.AutoMirrored.Outlined.Rule, "Rules", "What sets each transaction's category, and what it counts as") { open(RulesRoute) }
        }
    }
}

@Composable
private fun Entry(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

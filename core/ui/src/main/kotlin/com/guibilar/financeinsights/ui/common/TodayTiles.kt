package com.guibilar.financeinsights.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.guibilar.financeinsights.core.today.TodayCard
import com.guibilar.financeinsights.core.today.TodaySeverity
import com.guibilar.financeinsights.core.today.TodayTrend
import com.guibilar.financeinsights.core.today.filledText
import com.guibilar.financeinsights.core.today.valueText
import com.guibilar.financeinsights.ui.theme.LocalChartColors

// The tiles of `GET /api/today`, on Today and on the Money pages. The server owns the rules and the words.

/** One tile of the server. [moduleIcon] is for a kind without an icon of its own; [onClick] opens the tile's page. */
@Composable
fun TodayTile(card: TodayCard, modifier: Modifier = Modifier, moduleIcon: ImageVector? = null, onClick: (() -> Unit)? = null) {
    StatTile(
        card.title,
        card.valueText,
        tileIcon(card.kind) ?: moduleIcon ?: Icons.Outlined.Dashboard,
        modifier,
        hint = card.filledText.ifEmpty { null },
        hintColor = severityColor(card.severity),
        hintIcon = when (card.trend) {
            TodayTrend.Up -> Icons.AutoMirrored.Outlined.TrendingUp
            TodayTrend.Down -> Icons.AutoMirrored.Outlined.TrendingDown
            null -> null
        },
        onClick = onClick,
    )
}

/**
 * Tiles two a row, as tall as the taller one; one a row when the text is large, so amounts are not cut off. On a
 * tablet, four in one row (two when the text is large).
 */
@Composable
fun TileGrid(tiles: List<@Composable (Modifier) -> Unit>) {
    if (tiles.isEmpty()) return
    BoxWithConstraints {
        val wide = maxWidth >= ALL_IN_A_ROW_WIDTH
        val perRow = when {
            isLargeText -> if (wide) 2 else 1
            wide -> 4
            else -> 2
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            tiles.chunked(perRow).forEach { row ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { tile -> tile(Modifier.weight(1f).fillMaxHeight()) }
                    // A short last row keeps the tile width.
                    repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Four grey tiles while the first answer loads. */
@Composable
fun LoadingTiles() {
    TileGrid(
        List<@Composable (Modifier) -> Unit>(4) {
            { m ->
                Card(
                    modifier = m,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Skeleton(Modifier.padding(14.dp))
                }
            }
        },
    )
}

/** From this width on, four tiles fit in one row. */
private val ALL_IN_A_ROW_WIDTH = 700.dp

/** Tile icons by card kind. */
private fun tileIcon(kind: String): ImageVector? = when (kind) {
    "spent" -> Icons.Outlined.CalendarMonth
    "left-over" -> Icons.Outlined.Savings
    "net-worth" -> Icons.AutoMirrored.Outlined.ShowChart
    "budgets" -> Icons.Outlined.AccountBalanceWallet
    "gics" -> Icons.Outlined.AccountBalance
    // Tasks (T19): the tasks due today.
    "due-today" -> Icons.Outlined.CheckBox
    else -> null
}

@Composable
private fun severityColor(severity: TodaySeverity): Color {
    val colors = LocalChartColors.current
    return when (severity) {
        TodaySeverity.Good -> colors.positive
        TodaySeverity.Bad -> colors.negative
        TodaySeverity.Warning -> colors.orange
        TodaySeverity.Neutral -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

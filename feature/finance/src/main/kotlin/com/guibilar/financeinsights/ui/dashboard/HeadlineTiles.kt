package com.guibilar.financeinsights.ui.dashboard

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.guibilar.financeinsights.core.today.TodayCard
import com.guibilar.financeinsights.ui.common.ErrorState
import com.guibilar.financeinsights.ui.common.LoadState
import com.guibilar.financeinsights.ui.common.LoadingTiles
import com.guibilar.financeinsights.ui.common.TileGrid
import com.guibilar.financeinsights.ui.common.TodayTile

/**
 * The headline numbers of Money: the server's Money tiles, the same as on Today. [open] takes the route of the page that
 * a tile opens.
 */
@Composable
internal fun HeadlineTiles(tiles: LoadState<List<TodayCard>>, retry: () -> Unit, open: (Any) -> Unit) {
    when (tiles) {
        LoadState.Loading -> LoadingTiles()
        is LoadState.Failed -> ErrorState(tiles.message, retry)
        is LoadState.Loaded -> TileGrid(
            tiles.value.map<TodayCard, @Composable (Modifier) -> Unit> { card ->
                // No tile opens the import.
                { m -> TodayTile(card, m, onClick = alertAction(card.link, open, openImport = {})) }
            },
        )
    }
}

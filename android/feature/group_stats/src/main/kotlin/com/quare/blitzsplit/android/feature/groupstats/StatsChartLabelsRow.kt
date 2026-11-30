package com.quare.blitzsplit.android.feature.groupstats

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import com.quare.blitzsplit.feature.groupstats.presentation.model.StatsBar

private val labelGap = 6.dp // Why: the least room between two labels under the chart.

/*
 * Why: each label centered under its bar, so a few labels of many bars still line up with them. A label that would
 * touch the one after it is left out, from the end, so the last (the newest, in bold) always shows and no two ever
 * overlap, whatever the width and the language (beta feedback of 2026-11-14).
 */
@Composable
internal fun StatsChartLabelsRow(
    bars: List<StatsBar>,
    boldsLast: Boolean,
    labelOf: (StatsBar) -> String,
    modifier: Modifier = Modifier,
) {
    val labeled = bars.withIndex().filter { it.value.showsLabel }
    val colors = MaterialTheme.colorScheme
    Layout(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 20.dp),
        content = {
            labeled.forEach { (index, bar) ->
                val isLast = boldsLast && index == bars.lastIndex
                Text(
                    text = labelOf(bar),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isLast) FontWeight.SemiBold else null,
                    color = if (isLast) colors.onSurface else colors.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        },
    ) { measurables, constraints ->
        val placeables = measurables.map {
            it.measure(
                constraints.copy(
                    minWidth = 0,
                    minHeight = 0,
                ),
            )
        }
        val slot = constraints.maxWidth.toFloat() / bars.size.coerceAtLeast(1)
        val xs = placeables.mapIndexed { position, placeable ->
            val center = (labeled[position].index + 0.5f) * slot
            (center - placeable.width / 2f).toInt().coerceIn(
                0,
                (constraints.maxWidth - placeable.width).coerceAtLeast(0),
            )
        }
        val gap = labelGap.roundToPx()
        var nextStart = Int.MAX_VALUE
        val shown = mutableListOf<Int>()
        for (position in placeables.indices.reversed()) {
            if (xs[position] + placeables[position].width + gap <= nextStart) {
                shown += position
                nextStart = xs[position]
            }
        }
        // Why: as tall as its tallest label, so a large font never clips them.
        val top = 2.dp.roundToPx()
        val height = (placeables.maxOfOrNull { it.height } ?: 0) + top
        layout(constraints.maxWidth, constraints.constrainHeight(height)) {
            shown.forEach { position -> placeables[position].place(xs[position], top) }
        }
    }
}

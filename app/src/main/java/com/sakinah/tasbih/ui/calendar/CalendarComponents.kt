@file:OptIn(ExperimentalMaterial3Api::class)

package com.sakinah.tasbih.ui.calendar

import androidx.compose.foundation.layout.Column
import com.sakinah.tasbih.ui.KhatamDivider
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sakinah.tasbih.R
import com.sakinah.tasbih.ui.SakinahContentMaxWidth
import com.sakinah.tasbih.ui.SakinahScreenBackground

/**
 * A calendar page: the parchment background, a bar with a way back, and a centered column.
 * A page opened from the bottom bar has nowhere to go back to, so [onBack] is null there.
 */
@Composable
internal fun CalendarPage(
    title: String,
    tag: String,
    onBack: (() -> Unit)?,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    SakinahScreenBackground {
        Scaffold(
            modifier = Modifier.testTag(tag),
            containerColor = Color.Transparent,
            // The rule is drawn below, inside the page's width, so the bar leaves it out.
            topBar = { com.sakinah.tasbih.ui.AnaaTopBar(title, onBack = onBack, showRule = false, actions = actions) },
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .consumeWindowInsets(padding),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(Modifier.widthIn(max = SakinahContentMaxWidth).fillMaxSize()) {
                    // The rule that sits under the date on the home screen, here under every page's title.
                    KhatamDivider(Modifier.padding(horizontal = 20.dp))
                    Box(modifier = Modifier.fillMaxSize(), content = content)
                }
            }
        }
    }
}

@Composable
internal fun <T> CalendarChoices(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: (T) -> Boolean = { true },
) {
    val direction = LocalLayoutDirection.current
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onSelect(option) },
                enabled = option == selected || enabled(option),
                shape = remember(index, options.size, direction) { segmentShape(index, options.size, direction) },
                icon = {},
                colors = com.sakinah.tasbih.ui.approvedSegmentedColors(),
                label = {
                    Text(
                        label(option),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
}

/**
 * The segment's rounded side, fixed to the left or the right for the direction the row is laid out in.
 * SegmentedButtonDefaults.itemShape rounds "start" and "end" and leaves the side to the drawing; in a
 * bottom sheet the first frame is drawn left to right, and the outline keeps that until the button is
 * pressed (seen December 13, 2026: the share sheets opened with every segment's corners on the wrong
 * side). A shape that names its sides is redrawn whenever the direction changes.
 */
private fun segmentShape(index: Int, count: Int, direction: LayoutDirection): Shape {
    val round = CornerSize(50)
    val square = CornerSize(0)
    if (count == 1) return AbsoluteRoundedCornerShape(round)
    val first = index == 0
    val last = index == count - 1
    if (!first && !last) return RectangleShape
    val roundsLeft = first == (direction == LayoutDirection.Ltr)
    return if (roundsLeft) {
        AbsoluteRoundedCornerShape(topLeft = round, topRight = square, bottomRight = square, bottomLeft = round)
    } else {
        AbsoluteRoundedCornerShape(topLeft = square, topRight = round, bottomRight = round, bottomLeft = square)
    }
}

@Composable
internal fun CalendarHint(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(top = 4.dp),
    )
}

package com.sakinah.tasbih.share

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sakinah.tasbih.R
import com.sakinah.tasbih.ui.approvedFilterChipColors
import kotlinx.coroutines.launch

/**
 * What every share sheet has: its title, the picture as it will arrive, the choices the card
 * offers, and the ways to send it: as a picture, as words, or kept in the phone's photos.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ShareSheetFrame(
    title: String,
    picture: Bitmap?,
    rendering: Boolean,
    previewDescription: String,
    onDismiss: () -> Unit,
    /** The card in words, or null where words would not serve, as for a month's timetable. */
    text: (() -> String)?,
    previewHeight: Int = 380,
    tooLong: String = stringResource(R.string.share_too_long),
    options: @Composable ColumnScope.() -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .testTag("share_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })

            Box(Modifier.fillMaxWidth().height(previewHeight.dp), contentAlignment = Alignment.Center) {
                when {
                    picture != null -> Image(
                        bitmap = picture.asImageBitmap(),
                        contentDescription = previewDescription,
                        modifier = Modifier
                            .fillMaxHeight()
                            .aspectRatio(picture.width.toFloat() / picture.height)
                            .clip(RoundedCornerShape(10.dp))
                            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                            .testTag("share_preview"),
                    )
                    rendering -> CircularProgressIndicator()
                    else -> Text(
                        tooLong,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp).testTag("share_too_long"),
                    )
                }
            }

            options()

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {
                        val shown = picture ?: return@Button
                        scope.launch {
                            runCatching { CardSharing.save(context, shown) }
                                .onSuccess { CardSharing.shareImage(context, it) }
                                .onFailure { Toast.makeText(context, R.string.share_failed, Toast.LENGTH_SHORT).show() }
                        }
                    },
                    enabled = picture != null,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("share_send"),
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.share_send))
                }
                if (text != null) {
                    OutlinedButton(
                        onClick = { CardSharing.shareText(context, text()) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("share_send_text"),
                    ) {
                        Text(stringResource(R.string.share_send_text))
                    }
                }
                if (CardSharing.canSaveToGallery) {
                    OutlinedIconButton(
                        onClick = {
                            val shown = picture ?: return@OutlinedIconButton
                            scope.launch {
                                val saved = runCatching { CardSharing.saveToGallery(context, shown) }.isSuccess
                                Toast.makeText(context, if (saved) R.string.share_saved else R.string.share_save_failed, Toast.LENGTH_SHORT).show()
                            }
                        },
                        enabled = picture != null,
                        modifier = Modifier.size(48.dp).testTag("share_save"),
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = stringResource(R.string.share_save))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
internal fun OptionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A choice that is on or off, as each of the card's lines. */
@Composable
internal fun OptionChip(label: String, selected: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    FilterChip(
        selected = selected,
        onClick = { onChange(!selected) },
        label = { Text(label) },
        colors = approvedFilterChipColors(),
        modifier = Modifier.testTag(tag),
    )
}

/** One of several, where the names are too long or too many for a segmented row. */
@Composable
internal fun <T> ChoiceChips(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    tag: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(label(option)) },
                colors = approvedFilterChipColors(),
                modifier = Modifier.testTag(tag(option)),
            )
        }
    }
}

/**
 * The paper and the ornament, each as a row of small pictures in the card's colours, so the
 * user sees what they choose: the paper alone, then each frame on the chosen paper.
 */
@Composable
internal fun PaperChoices(
    theme: CardTheme,
    backdrop: CardBackdrop,
    frame: CardFrame,
    onBackdrop: (CardBackdrop) -> Unit,
    onFrame: (CardFrame) -> Unit,
) {
    val backdrops = remember(theme) { CardBackdrop.entries.associateWith { CardPaper.swatch(theme, it, SWATCH_WIDTH, SWATCH_HEIGHT) } }
    val frames = remember(theme, backdrop) {
        CardFrame.entries.associateWith { CardPaper.frameSwatch(theme, backdrop, it, SWATCH_WIDTH, SWATCH_HEIGHT) }
    }
    OptionLabel(stringResource(R.string.share_backdrop))
    SwatchRow(
        options = CardBackdrop.entries,
        selected = backdrop,
        picture = { backdrops.getValue(it) },
        label = { stringResource(it.labelRes) },
        tag = { "share_backdrop_${it.name.lowercase()}" },
        onSelect = onBackdrop,
        modifier = Modifier.testTag("share_backdrops"),
    )
    OptionLabel(stringResource(R.string.share_frame))
    SwatchRow(
        options = CardFrame.entries,
        selected = frame,
        picture = { frames.getValue(it) },
        label = { stringResource(it.labelRes) },
        tag = { "share_frame_${it.name.lowercase()}" },
        onSelect = onFrame,
        modifier = Modifier.testTag("share_frames"),
    )
}

private const val SWATCH_WIDTH = 168
private const val SWATCH_HEIGHT = 210

@Composable
private fun <T> SwatchRow(
    options: List<T>,
    selected: T,
    picture: (T) -> Bitmap,
    label: @Composable (T) -> String,
    tag: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    // All in one row across the sheet, none hidden past its edge, and no larger than a thumbnail on a wide screen.
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        options.forEach { option ->
            val chosen = option == selected
            val name = label(option)
            val shape = RoundedCornerShape(12.dp)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 76.dp)
                    .clip(shape)
                    // Its name below is what is read out; the picture says nothing more.
                    .selectable(selected = chosen, role = Role.RadioButton, onClick = { onSelect(option) })
                    .testTag(tag(option)),
            ) {
                Image(
                    bitmap = picture(option).asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .padding(top = 3.dp, start = 2.dp, end = 2.dp)
                        .fillMaxWidth()
                        .aspectRatio(SWATCH_WIDTH / SWATCH_HEIGHT.toFloat())
                        .clip(shape)
                        .border(
                            width = if (chosen) 2.5.dp else 1.dp,
                            color = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            shape = shape,
                        ),
                )
                Text(
                    name,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
                    color = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                )
            }
        }
    }
}

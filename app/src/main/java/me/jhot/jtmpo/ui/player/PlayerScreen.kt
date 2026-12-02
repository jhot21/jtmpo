package me.jhot.jtmpo.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.gestures.AnchoredDraggableDefaults
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.offset
import me.jhot.jtmpo.ui.components.TempoCardMinHeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import kotlin.math.roundToInt
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import me.jhot.jtmpo.AppGraph
import me.jhot.jtmpo.R
import me.jhot.jtmpo.domain.EffectiveSong
import me.jhot.jtmpo.ui.components.JtmpoSnackbarHost
import me.jhot.jtmpo.ui.components.TempoCard
import me.jhot.jtmpo.ui.components.TempoCardStyle
import me.jhot.jtmpo.ui.components.artworkButtonColors
import me.jhot.jtmpo.ui.components.coverAccent
import me.jhot.jtmpo.ui.components.coverColors
import me.jhot.jtmpo.ui.edit.EditSongSheet
import me.jhot.jtmpo.ui.edit.EditSongViewModel
import me.jhot.jtmpo.ui.setlists.AddSongsSheet
import me.jhot.jtmpo.ui.theme.Accent
import me.jhot.jtmpo.ui.theme.LocalAccent
import me.jhot.jtmpo.ui.theme.SurfaceCard
import me.jhot.jtmpo.ui.theme.SurfaceRaised
import me.jhot.jtmpo.ui.theme.TextSecondary
import me.jhot.jtmpo.ui.theme.accentContainer
import me.jhot.jtmpo.ui.theme.onAccentContainer

@Composable
fun PlayerScreen(graph: AppGraph, onBack: () -> Unit, topInset: Dp, modifier: Modifier = Modifier) {
    val vm: PlayerViewModel = viewModel(factory = PlayerViewModel.Factory(graph.playback, graph.repository, graph.settings))
    // The player's accent (playing dot, "set" markers, drag bubble and thumb) follows the setlist's gradient; everywhere
    // else keeps the global pink. Until the name has loaded it is the global pink too.
    val setlistName by remember(vm) { vm.ui.map { it.setlistName } }.collectAsStateWithLifecycle("")
    val accent by animateColorAsState(if (setlistName.isBlank()) Accent else coverAccent(setlistName), tween(200), label = "accent")
    CompositionLocalProvider(LocalAccent provides accent) {
        PlayerContent(vm, graph, graph.audioOutput.pulses, onBack, topInset, modifier)
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun PlayerContent(
    vm: PlayerViewModel,
    graph: AppGraph,
    pulses: SharedFlow<Unit>,
    onBack: () -> Unit,
    topInset: Dp,
    modifier: Modifier,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val entries by vm.entries.collectAsStateWithLifecycle()
    val library by vm.library.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    // The setlist's gradient, as on its cover. Until the name has loaded the artwork is a neutral surface that fades to
    // the gradient, so it does not flash another colour first.
    val artworkColors = if (ui.setlistName.isBlank()) SurfaceCard to SurfaceCard else coverColors(ui.setlistName)
    val artworkFrom by animateColorAsState(artworkColors.first, tween(200), label = "artworkFrom")
    val artworkTo by animateColorAsState(artworkColors.second, tween(200), label = "artworkTo")
    val background = MaterialTheme.colorScheme.background
    val scrollState = rememberScrollState()
    // The queue is a non-modal sheet with three stops: collapsed (the "Up next" bar), half (five rows) and full. It
    // follows the finger, and the player stays usable at half.
    val sheet = remember { AnchoredDraggableState(QueueStop.Collapsed) }
    // The same sheet also shows the full notes of the current song (opened by tapping truncated notes). It goes back to
    // the setlist once it is collapsed again.
    var mode by remember { mutableStateOf(SheetContentMode.Queue) }
    var notesBodyPx by remember { mutableIntStateOf(0) }
    LaunchedEffect(sheet.settledValue) { if (sheet.settledValue == QueueStop.Collapsed) mode = SheetContentMode.Queue }
    val listState = rememberLazyListState()
    var headerPx by remember { mutableIntStateOf(0) }
    var rowPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val headerDp = if (headerPx > 0) with(density) { headerPx.toDp() } else 72.dp
    val rowDp = if (rowPx > 0) with(density) { rowPx.toDp() } else 56.dp
    val peek = queuePeekHeight(QueueHandleHeight, headerDp, rowDp, entries.size)
    BackHandler(enabled = sheet.currentValue != QueueStop.Collapsed) { scope.launch { sheet.animateTo(QueueStop.Collapsed) } }
    // The next song may have no notes: nothing left to show, so close the notes sheet.
    LaunchedEffect(mode, ui.notes) {
        if (mode == SheetContentMode.Notes && ui.notes == null) sheet.animateTo(QueueStop.Collapsed)
    }
    // At the half stop the playing song must be on screen. Keyed on the settled stop and the current entry only, so
    // reordering or editing the list does not undo the user's own scrolling, and only scrolls when it is out of view.
    val currentIndex = entries.indexOfFirst { it.entryId == ui.entryId }
    LaunchedEffect(sheet.settledValue == QueueStop.Half, ui.entryId) {
        if (sheet.settledValue != QueueStop.Half || mode != SheetContentMode.Queue) return@LaunchedEffect
        val info = listState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == currentIndex }
        val fullyVisible = item != null && item.offset >= info.viewportStartOffset &&
            item.offset + item.size <= info.viewportEndOffset
        queueScrollTarget(currentIndex, listState.firstVisibleItemIndex, fullyVisible)?.let { listState.animateScrollToItem(it) }
    }
    var adding by remember { mutableStateOf(false) }
    var editingOther by remember { mutableStateOf<EffectiveSong?>(null) }
    // Bumped on every open so each sheet gets a fresh view model (no stale draft, no leftover "finished").
    var otherOpens by remember { mutableIntStateOf(0) }
    var chipEditing by remember { mutableStateOf<EditSongViewModel?>(null) }

    // One edit view model for the current entry drives the tempo control, the unsaved-change bar and
    // the chips' sheet, so every change goes through the same live preview and save path. It is rebuilt
    // when the entry changes, when its saved values change elsewhere, and after a revert or sheet close.
    var generation by remember { mutableIntStateOf(0) }
    val current = entries.firstOrNull { it.entryId == ui.entryId }
    val editVm: EditSongViewModel? = current?.let { c ->
        viewModel(
            key = "player-edit-${c.entryId}-${listOf(c.rhythm, c.notes, c.rhythmOverridden, c.notesOverridden).hashCode()}-$generation",
            factory = EditSongViewModel.Factory(c.entryId, c.songId, graph.repository, graph.playback),
        )
    }
    val editUi = editVm?.ui?.collectAsStateWithLifecycle()?.value
    LaunchedEffect(editUi?.activeOverrideText) {
        editUi?.activeOverrideText?.let { snackbar.showSnackbar(it) }
    }

    DisposableEffect(graph) {
        graph.playerOpen.value = true
        onDispose { graph.playerOpen.value = false }
    }

    // The app's Scaffold pads this screen by the navigation bar but not the status bar: the artwork draws behind it, and
    // the header takes [topInset] itself. The sheet needs no insets of its own; clipping keeps the collapsed sheet from
    // drawing into the navigation bar.
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val containerPx = constraints.maxHeight.toFloat()
        // Fixed height: the full size, or less when the setlist is short.
        // The setlist sheet is as tall as its rows (up to the screen); the notes sheet as tall as the notes, but at least
        // as tall as the setlist's half stop and at most the screen. Same half stop in both.
        val notesPeek = queuePeekHeight(QueueHandleHeight, headerDp, rowDp, QUEUE_VISIBLE_ROWS)
        val notesBodyDp = with(density) { notesBodyPx.toDp() }
        // The sheet stops below the status bar even though this box reaches the top of the window.
        val sheetMaxHeight = maxHeight - topInset
        val sheetHeight = if (mode == SheetContentMode.Notes) {
            minOf(sheetMaxHeight, maxOf(notesPeek, QueueHandleHeight + headerDp + notesBodyDp))
        } else minOf(sheetMaxHeight, QueueHandleHeight + headerDp + rowDp * entries.size)
        val collapsedPx = with(density) { (QueueHandleHeight + QueueCollapsedLabelHeight).toPx() }
        val halfPx = with(density) { minOf(if (mode == SheetContentMode.Notes) notesPeek else peek, sheetHeight).toPx() }
        val fullPx = with(density) { sheetHeight.toPx() }
        val gapPx = with(density) { 20.dp.toPx() }
        val minFlingVelocity = with(density) { 500.dp.toPx() }
        val baseFling = AnchoredDraggableDefaults.flingBehavior(sheet)
        val fling = remember(sheet, baseFling, minFlingVelocity) { DistanceFirstFling(sheet, baseFling, minFlingVelocity) }
        val anchors = remember(containerPx, collapsedPx, halfPx, fullPx) {
            DraggableAnchors {
                QueueStop.Collapsed at containerPx - collapsedPx
                if (halfPx > collapsedPx + 1f) QueueStop.Half at containerPx - halfPx
                if (fullPx > halfPx + 1f) QueueStop.Full at containerPx - fullPx
            }
        }
        // Applied before layout; until then sheetOffset() falls back to the collapsed position.
        SideEffect { sheet.updateAnchors(anchors) }
        val collapsedOffset = containerPx - collapsedPx
        val halfOffset = containerPx - halfPx
        // Read in layout and draw lambdas only, so a drag does not recompose the player.
        fun sheetOffset() = sheet.offset.takeUnless { it.isNaN() } ?: collapsedOffset
        fun openProgress() = if (collapsedOffset - halfOffset < 1f) 1f
        else ((collapsedOffset - sheetOffset()) / (collapsedOffset - halfOffset)).coerceIn(0f, 1f)

        // Pulling the list down from the top at full height drags the sheet down with it. At half the list just scrolls,
        // so a stray drag on the songs cannot close the sheet.
        val pullDown = remember(sheet, fling) {
            object : NestedScrollConnection {
                // currentValue flips to the nearest stop while dragging, so "pulling" is tracked here instead.
                private var pulling = false

                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
                    if (pulling && source == NestedScrollSource.UserInput && available.y < 0f) {
                        Offset(0f, sheet.dispatchRawDelta(available.y))
                    } else Offset.Zero

                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                    if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
                    if (!pulling && sheet.settledValue != QueueStop.Full) return Offset.Zero
                    pulling = true
                    return Offset(0f, sheet.dispatchRawDelta(available.y))
                }

                override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                    if (!pulling) return Velocity.Zero
                    pulling = false
                    fling.settleAfterPull(available.y)
                    return available
                }
            }
        }

        // The player, with room kept below it for however much of the sheet is showing.
        Box(
            Modifier.fillMaxSize().layout { measurable, c ->
                val visible = containerPx - sheetOffset()
                val pad = (minOf(visible, halfPx) + gapPx).roundToInt()
                val placeable = measurable.measure(Constraints.fixed(c.maxWidth, (c.maxHeight - pad).coerceAtLeast(0)))
                layout(c.maxWidth, c.maxHeight) { placeable.place(0, 0) }
            },
        ) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val viewportHeight = maxHeight
                    if (!ui.hasSong) {
                        Column(
                            Modifier.fillMaxWidth().verticalScroll(scrollState).heightIn(min = viewportHeight),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Header(ui, onBack, topInset, progress = ::openProgress)
                            Text(
                                "Nothing loaded. Open a setlist and tap a song.",
                                color = TextSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 16.dp).padding(top = 48.dp),
                            )
                        }
                    } else {
                        // The header and tempo area share the artwork behind them. It is at most the natural size of the
                        // tempo area and takes whatever the other pieces leave when that is less, so it only ever shrinks
                        // as the sheet opens (never grows). The floor keeps it from collapsing when everything else
                        // overflows and the player scrolls.
                        ArtworkColumn(
                            artworkFloor = PlayerHeaderHeight + topInset + TempoCardMinHeight,
                            // Children after the artwork: title block, pills, notes.
                            // On a small screen the notes go first, then the pills, then the title block.
                            dropOrder = listOf(3, 2, 1),
                            modifier = Modifier.fillMaxWidth().verticalScroll(scrollState).heightIn(min = viewportHeight),
                        ) {
                            Column(
                                Modifier.fillMaxWidth().playerArtwork(
                                    colors = { artworkFrom to artworkTo },
                                    background = background,
                                    topInset = topInset,
                                    progress = ::openProgress,
                                ),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Header(ui, onBack, topInset, progress = ::openProgress)
                                Box(Modifier.weight(1f, fill = false).heightIn(min = TempoCardMinHeight), propagateMinConstraints = true) {
                                    TempoCard(
                                        modifier = Modifier.padding(horizontal = 28.dp),
                                        tempo = ui.tempo,
                                        unitLabel = ui.tempoUnit,
                                        pulses = pulses,
                                        style = TempoCardStyle.OnArtwork,
                                        onTempo = { tempo -> if (editUi?.loaded == true) editVm.setTempo(tempo) },
                                    )
                                    // Drawn over the artwork's corners, so showing or hiding them moves nothing. Its own box,
                                    // because the one around it passes its minimum size on to every child.
                                    Box(Modifier.matchParentSize()) {
                                        UnsavedActions(
                                            visible = ui.unsaved && editVm != null,
                                            enabled = editUi?.loaded == true,
                                            setlistName = ui.setlistName,
                                            onRevert = {
                                                editVm?.revert()
                                                generation++
                                            },
                                            // A save finishes the view model; a fresh one takes over once it is done.
                                            onSaveSetlist = { scope.launch { editVm?.saveToSetlist()?.join(); generation++ } },
                                            onSaveLibrary = { scope.launch { editVm?.saveToLibrary()?.join(); generation++ } },
                                        )
                                    }
                                }
                            }
                            TitleBlock(ui, progress = ::openProgress)
                            Chips(
                                ui,
                                progress = ::openProgress,
                                onEdit = { if (editUi?.loaded == true) chipEditing = editVm },
                            )
                            NotesBlock(
                                ui,
                                progress = ::openProgress,
                                onNotesTap = {
                                    mode = SheetContentMode.Notes
                                    scope.launch {
                                        // Let the sheet's new stops be applied before it starts moving.
                                        withFrameNanos { }
                                        sheet.animateTo(QueueStop.Half)
                                    }
                                },
                            )
                        }
                    }
                }
                // Outside the scroll area so it sits right above the sheet on tall screens.
                if (ui.hasSong) Transport(ui, vm, progress = ::openProgress)
            }
        }

        // The sheet: fixed height, positioned by its drag state. A drag on the handle, header or collapsed bar moves
        // it; the song list scrolls on its own.
        val next = entries.getOrNull(currentIndex + 1)
        val collapsedLabel = buildString {
            append(stringResource(R.string.up_next).uppercase())
            if (next != null) append(" \u2014 ${next.title} \u00b7 ${next.rhythm.tempo}")
        }
        Box(
            Modifier.fillMaxWidth().height(sheetHeight)
                .offset { IntOffset(0, sheetOffset().roundToInt()) }
                .anchoredDraggable(
                    sheet,
                    Orientation.Vertical,
                    flingBehavior = fling,
                )
                .nestedScroll(pullDown)
                .background(BottomSheetDefaults.ContainerColor, BottomSheetDefaults.ExpandedShape),
        ) {
            QueueSheetContent(
                setlistName = ui.setlistName,
                entries = entries,
                currentEntryId = ui.entryId,
                listState = listState,
                visibleHeight = { with(density) { (containerPx - sheetOffset()).toDp() } },
                collapsed = sheet.settledValue == QueueStop.Collapsed,
                openProgress = ::openProgress,
                collapsedLabel = collapsedLabel,
                onOpen = { scope.launch { sheet.animateTo(QueueStop.Half) } },
                notes = if (mode == SheetContentMode.Notes) ui.notes else null,
                notesSubtitle = ui.title,
                onNotesMeasured = { notesBodyPx = it },
                onMeasured = { h, r -> if (h > 0) headerPx = h; if (r > 0) rowPx = r },
                onSelect = vm::select,
                onMove = vm::moveEntry,
                onEdit = { entry ->
                    // The current song is edited through the player's own view model, so the tempo drag,
                    // the chips and the pencil all share one draft.
                    if (entry.entryId == ui.entryId && editUi?.loaded == true) chipEditing = editVm
                    else { otherOpens++; editingOther = entry }
                },
                onAdd = { adding = true },
            )
        }
        // One host, drawn above the sheet, so "songs added" and override notices are visible at half.
        JtmpoSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    chipEditing?.let { sheetVm ->
        EditSongSheet(sheetVm, onClose = { chipEditing = null; generation++ })
    }

    editingOther?.let { entry ->
        val otherVm: EditSongViewModel = viewModel(
            key = "queue-edit-${entry.entryId}-$otherOpens",
            factory = EditSongViewModel.Factory(entry.entryId, entry.songId, graph.repository, graph.playback),
        )
        EditSongSheet(otherVm, onClose = { editingOther = null })
    }

    if (adding) {
        AddSongsSheet(
            library = library,
            inSetlist = entries.mapTo(HashSet()) { it.songId },
            onAdd = { ids ->
                adding = false
                vm.addSongs(ids)
                scope.launch {
                    snackbar.showSnackbar(resources.getQuantityString(R.plurals.songs_added, ids.size, ids.size))
                }
            },
            onDismiss = { adding = false },
        )
    }
}

/** The artist and notes finish sliding away during the first part of the sheet's movement. */
private fun slideProgress(progress: Float): Float = (progress / 0.5f).coerceAtMost(1f)

/** Vertical padding that moves from [from] to [to] with [progress]; read at layout time, so a drag never recomposes. */
private fun Modifier.verticalPaddingLerp(from: Dp, to: Dp, progress: () -> Float): Modifier = layout { measurable, constraints ->
    val pad = lerp(from, to, progress()).roundToPx()
    val placeable = measurable.measure(constraints.offset(vertical = -2 * pad))
    layout(placeable.width, placeable.height + 2 * pad) { placeable.place(0, pad) }
}

/** A fixed height that moves from [from] to [to] with [progress]. */
private fun Modifier.heightLerp(from: Dp, to: Dp, progress: () -> Float): Modifier = layout { measurable, constraints ->
    val h = lerp(from, to, progress()).roundToPx()
    val placeable = measurable.measure(Constraints(constraints.minWidth, constraints.maxWidth, h, h))
    layout(placeable.width, h) { placeable.place(0, 0) }
}

@Composable
private fun Header(ui: PlayerUi, onBack: () -> Unit, topInset: Dp, progress: () -> Float) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = topInset).heightLerp(PlayerHeaderHeight, PlayerHeaderCompactHeight, progress),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val closeLabel = stringResource(R.string.close_player)
        IconButton(onBack, Modifier.semantics { contentDescription = closeLabel }) { Icon(painterResource(R.drawable.ic_chevron_down), null, Modifier.size(32.dp)) }
        // Gray on the plain background, white with a soft shadow once it is over the artwork: two copies cross-fade on the
        // sheet's progress, in a graphics layer, so a drag never recomposes.
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Text(
                ui.positionText,
                Modifier.graphicsLayer { alpha = 1f - progress() }.clearAndSetSemantics { },
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                ui.positionText,
                Modifier.graphicsLayer { alpha = progress() },
                style = MaterialTheme.typography.labelLarge.copy(
                    shadow = Shadow(Color.Black.copy(alpha = 0.35f), Offset(0f, 2f), blurRadius = 8f),
                ),
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // Balances the close button so the position stays centred.
        Spacer(Modifier.size(48.dp))
    }
}

private val SongInfoEnter = fadeIn(tween(SongInfoSlideMillis)) + expandVertically(tween(SongInfoSlideMillis), expandFrom = Alignment.Top)
private val SongInfoExit = fadeOut(tween(SongInfoSlideMillis)) + shrinkVertically(tween(SongInfoSlideMillis), shrinkTowards = Alignment.Top)

/**
 * Slides [content] up and fades it out during the first part of the sheet's movement, taking its height with it. Read at
 * layout and draw time, so a drag never recomposes.
 */
private fun Modifier.slideAwayWith(progress: () -> Float): Modifier = this
    .clipToBounds()
    .layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
        val p = slideProgress(progress())
        val h = (placeable.height * (1f - p)).roundToInt()
        layout(placeable.width, h) { placeable.place(0, h - placeable.height) }
    }
    .graphicsLayer { alpha = 1f - slideProgress(progress()) }

/** Title and artist, left-aligned under the artwork. The title stays when the sheet opens; the artist slides away. */
@Composable
private fun TitleBlock(ui: PlayerUi, progress: () -> Float) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).verticalPaddingLerp(16.dp, 4.dp, progress),
        horizontalAlignment = Alignment.Start,
    ) {
        Text(
            ui.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Start,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
        // When the song changes, an artist that appears or disappears slides the same way as the notes (each on its own),
        // and everything below follows because this block's height is part of the column. The last text is kept while
        // the line slides out, so it does not blank before it is gone.
        var shownArtist by remember { mutableStateOf(ui.artist) }
        if (ui.artist != null) shownArtist = ui.artist
        Column(Modifier.fillMaxWidth().slideAwayWith(progress)) {
            AnimatedVisibility(ui.artist != null, enter = SongInfoEnter, exit = SongInfoExit) {
                shownArtist?.let { Text(it, Modifier.fillMaxWidth(), color = TextSecondary, textAlign = TextAlign.Start, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
}

/** The song's notes, below the pills. Only notes that are cut off are tappable; a tap opens them in full in the sheet. */
@Composable
private fun NotesBlock(ui: PlayerUi, progress: () -> Float, onNotesTap: () -> Unit) {
    var shownNotes by remember { mutableStateOf(ui.notes) }
    if (ui.notes != null) shownNotes = ui.notes
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).slideAwayWith(progress)) {
        AnimatedVisibility(ui.notes != null, enter = SongInfoEnter, exit = SongInfoExit) {
            shownNotes?.let { notes ->
                var truncated by remember(notes) { mutableStateOf(false) }
                val showFull = stringResource(R.string.show_full_notes)
                Text(
                    notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Start,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { truncated = it.hasVisualOverflow },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = truncated, onClickLabel = showFull, onClick = onNotesTap)
                        .padding(top = 6.dp),
                )
            }
        }
    }
}

private const val SongInfoSlideMillis = 350

@Composable
private fun Chips(ui: PlayerUi, progress: () -> Float, onEdit: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).verticalPaddingLerp(12.dp, 2.dp, progress),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val chipColors = AssistChipDefaults.assistChipColors(containerColor = SurfaceRaised)
        val sigLabel = stringResource(R.string.edit_time_signature, ui.timeSignature)
        AssistChip(onClick = onEdit, label = { Text(ui.timeSignature) }, colors = chipColors, border = null, modifier = Modifier.semantics { contentDescription = sigLabel })
        val patLabel = stringResource(R.string.edit_click_pattern, ui.patternLabel)
        AssistChip(onClick = onEdit, label = { Text("Click ${ui.patternLabel}") }, colors = chipColors, border = null, modifier = Modifier.semantics { contentDescription = patLabel })
        if (ui.overridden) {
            val badge = stringResource(R.string.overridden_here)
            val accent = LocalAccent.current
            Surface(
                color = accentContainer(accent),
                contentColor = onAccentContainer(accent),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.semantics { contentDescription = badge },
            ) { Text("set", Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.labelLarge) }
        }
    }
}

/**
 * Revert (top left) and Save (top right) for an unsaved tempo or rhythm change, styled like the -/+ buttons. They fade in
 * and out over the artwork, so the layout never moves when the first tap makes a change. Save opens a menu with the two
 * places to keep it.
 */
@Composable
private fun BoxScope.UnsavedActions(
    visible: Boolean,
    enabled: Boolean,
    setlistName: String,
    onRevert: () -> Unit,
    onSaveSetlist: () -> Unit,
    onSaveLibrary: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    LaunchedEffect(visible) { if (!visible) menuOpen = false }
    val fade = tween<Float>(150)
    AnimatedVisibility(
        visible,
        Modifier.align(Alignment.TopStart).padding(start = 24.dp, top = 8.dp),
        enter = fadeIn(fade),
        exit = fadeOut(fade),
    ) {
        ArtworkIconButton(R.drawable.ic_revert, stringResource(R.string.revert_changes), enabled, onRevert)
    }
    AnimatedVisibility(
        visible,
        Modifier.align(Alignment.TopEnd).padding(end = 24.dp, top = 8.dp),
        enter = fadeIn(fade),
        exit = fadeOut(fade),
    ) {
        Box {
            ArtworkIconButton(R.drawable.ic_save, stringResource(R.string.save_changes), enabled) { menuOpen = true }
            DropdownMenu(menuOpen, onDismissRequest = { menuOpen = false }) {
                SaveMenuItem(stringResource(R.string.save_to_setlist), stringResource(R.string.save_to_setlist_hint, setlistName)) {
                    menuOpen = false
                    onSaveSetlist()
                }
                SaveMenuItem(stringResource(R.string.save_to_library), stringResource(R.string.save_to_library_hint)) {
                    menuOpen = false
                    onSaveLibrary()
                }
            }
        }
    }
}

@Composable
private fun ArtworkIconButton(icon: Int, description: String, enabled: Boolean, onClick: () -> Unit) {
    FilledTonalIconButton(
        onClick,
        Modifier.size(52.dp).semantics { contentDescription = description },
        enabled = enabled,
        colors = artworkButtonColors(),
    ) { Icon(painterResource(icon), null, Modifier.size(24.dp)) }
}

@Composable
private fun SaveMenuItem(label: String, hint: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Column {
                Text(label)
                Text(hint, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        },
        onClick = onClick,
    )
}

@Composable
private fun Transport(ui: PlayerUi, vm: PlayerViewModel, progress: () -> Float) {
    Row(
        Modifier.fillMaxWidth().widthIn(max = 480.dp).padding(horizontal = 16.dp).verticalPaddingLerp(16.dp, 8.dp, progress),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(vm::previous, Modifier.size(64.dp)) {
            Icon(painterResource(R.drawable.ic_next), stringResource(R.string.previous), Modifier.size(36.dp).graphicsLayer { rotationZ = 180f })
        }
        FilledIconButton(
            vm::togglePlay,
            Modifier.size(84.dp),
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
            Icon(
                painterResource(if (ui.isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                stringResource(if (ui.isPlaying) R.string.pause else R.string.play),
                Modifier.size(44.dp),
            )
        }
        IconButton(vm::next, Modifier.size(64.dp)) {
            Icon(painterResource(R.drawable.ic_next), stringResource(R.string.next), Modifier.size(36.dp))
        }
    }
}

package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.ReaderThemeMode
import com.example.ui.theme.DayReaderPalette
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.NightReaderPalette
import com.example.ui.theme.PaperReaderPalette
import com.example.ui.theme.ReaderPalette
import com.example.ui.viewmodel.ReaderUiState
import com.example.ui.viewmodel.ReaderViewModel
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun ReaderScreen(
    bookId: Long,
    viewModel: ReaderViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current

    var showSettingsSheet by remember { mutableStateOf(false) }
    var showTocSheet by remember { mutableStateOf(false) }
    var isHeaderVisible by remember { mutableStateOf(true) }
    var headerActivityTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(bookId) {
        viewModel.loadBook(bookId)
    }

    // Auto-hide header after 1.5s of inactivity when no bottom sheet is open
    LaunchedEffect(isHeaderVisible, headerActivityTick, showSettingsSheet, showTocSheet) {
        if (isHeaderVisible && !showSettingsSheet && !showTocSheet) {
            delay(1500L)
            isHeaderVisible = false
        }
    }

    // Track active reading duration offline
    DisposableEffect(bookId) {
        val startedAt = System.currentTimeMillis()
        onDispose {
            val elapsed = System.currentTimeMillis() - startedAt
            viewModel.recordSessionDuration(elapsed)
        }
    }

    LaunchedEffect(uiState.bookmarkMessage) {
        if (uiState.bookmarkMessage != null) {
            delay(1400L)
            viewModel.clearBookmarkMessage()
        }
    }

    val palette = when (uiState.preferences.themeMode) {
        ReaderThemeMode.PAPER -> PaperReaderPalette
        ReaderThemeMode.DAY -> DayReaderPalette
        ReaderThemeMode.NIGHT -> NightReaderPalette
    }

    val animatedBg by animateColorAsState(
        targetValue = palette.background,
        animationSpec = tween(250),
        label = "reader_bg"
    )

    // Detect real user scroll-up (finger dragging down, available.y > 0) to reveal header
    val headerScrollConnection = remember {
        object : NestedScrollConnection {
            private var accumulatedUpPx = 0f
            private val revealThresholdPx = 28f

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    if (available.y > 0f) {
                        accumulatedUpPx += available.y
                        if (accumulatedUpPx >= revealThresholdPx) {
                            isHeaderVisible = true
                            headerActivityTick++
                            accumulatedUpPx = 0f
                        }
                    } else if (available.y < -4f) {
                        accumulatedUpPx = 0f
                        if (isHeaderVisible) {
                            isHeaderVisible = false
                        }
                    }
                }
                return Offset.Zero
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(animatedBg)
            .nestedScroll(headerScrollConnection)
    ) {
        // Full-bleed Interactive Spotlight Reading Canvas (header overlays on top so center never jumps)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .pointerInput(viewModel) {
                    detectTapGestures(
                        onTap = {
                            isHeaderVisible = false
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.nextParagraph()
                        },
                        onDoubleTap = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.previousParagraph()
                        }
                    )
                }
                .testTag("spotlight_reading_canvas")
        ) {
            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = palette.spotlightAccent)
                    }
                }

                uiState.book == null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Không tìm thấy nội dung sách.",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textSecondary
                        )
                    }
                }

                uiState.isImageOnlyPdfPage && uiState.pdfPageBitmap != null -> {
                    ScannedPdfSpotlightCanvas(
                        uiState = uiState,
                        palette = palette,
                        onSelectBand = { bandIdx ->
                            isHeaderVisible = false
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.selectParagraph(bandIdx)
                        },
                        onNextParagraph = {
                            isHeaderVisible = false
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.nextParagraph()
                        },
                        onPreviousParagraph = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.previousParagraph()
                        },
                        onScrollUpRevealHeader = {
                            isHeaderVisible = true
                            headerActivityTick++
                        }
                    )
                }

                else -> {
                    SpotlightParagraphList(
                        uiState = uiState,
                        palette = palette,
                        onSelectParagraph = { index ->
                            isHeaderVisible = false
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.selectParagraph(index)
                        },
                        onNextParagraph = {
                            isHeaderVisible = false
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.nextParagraph()
                        },
                        onPreviousParagraph = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.previousParagraph()
                        }
                    )
                }
            }

            // Floating bookmark confirmation pill only (no paragraph-switch pill)
            val toastText = uiState.bookmarkMessage
            androidx.compose.animation.AnimatedVisibility(
                visible = toastText != null,
                enter = fadeIn(tween(150)) + slideInVertically { -it / 2 },
                exit = fadeOut(tween(200)) + slideOutVertically { -it / 2 },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp)
            ) {
                Surface(
                    color = palette.textActive.copy(alpha = 0.88f),
                    shape = CircleShape,
                    shadowElevation = 4.dp
                ) {
                    Text(
                        text = toastText.orEmpty(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = palette.background,
                            fontWeight = FontWeight.SemiBold
                        ),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            // Finished book overlay card
            androidx.compose.animation.AnimatedVisibility(
                visible = uiState.isFinishedBook,
                enter = fadeIn(tween(240)),
                exit = fadeOut(tween(180)),
                modifier = Modifier.align(Alignment.Center)
            ) {
                BookFinishedCard(
                    bookTitle = uiState.book?.title.orEmpty(),
                    palette = palette,
                    onRestart = { viewModel.restartBook() },
                    onBackToLibrary = onNavigateBack
                )
            }
        }

        // Auto-hiding Header Overlay (slides in only on user scroll-up, hides on next paragraph or after 1.5s idle)
        androidx.compose.animation.AnimatedVisibility(
            visible = isHeaderVisible,
            enter = slideInVertically(animationSpec = tween(220)) { -it } + fadeIn(tween(180)),
            exit = slideOutVertically(animationSpec = tween(220)) { -it } + fadeOut(tween(180)),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            ReaderTopBar(
                uiState = uiState,
                palette = palette,
                onBack = onNavigateBack,
                onToggleBookmark = {
                    headerActivityTick++
                    viewModel.toggleCurrentBookmark()
                },
                onOpenToc = {
                    headerActivityTick++
                    showTocSheet = true
                },
                onOpenSettings = {
                    headerActivityTick++
                    showSettingsSheet = true
                }
            )
        }
    }

    if (showSettingsSheet) {
        ReaderSettingsSheet(
            preferences = uiState.preferences,
            onDismiss = { showSettingsSheet = false },
            onSpotlightToggle = { viewModel.updateSpotlightEnabled(it) },
            onThemeSelected = { viewModel.updateTheme(it) },
            onDimAlphaChanged = { viewModel.updateDimAlpha(it) },
            onFontSizeChanged = { viewModel.updateFontSize(it) },
            onLineHeightChanged = { viewModel.updateLineHeight(it) }
        )
    }

    if (showTocSheet) {
        ReaderTocAndBookmarksSheet(
            pageSummaries = uiState.pageSummaries,
            bookmarks = uiState.bookmarks,
            currentPageIndex = uiState.currentPageIndex,
            onSelectPage = { pageIdx -> viewModel.jumpToLocation(pageIdx, 0) },
            onSelectBookmark = { bm -> viewModel.jumpToLocation(bm.pageIndex, bm.paragraphIndex) },
            onDeleteBookmark = { id -> viewModel.deleteBookmark(id) },
            onDismiss = { showTocSheet = false }
        )
    }
}

@Composable
private fun ReaderTopBar(
    uiState: ReaderUiState,
    palette: ReaderPalette,
    onBack: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenToc: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Surface(
        color = palette.hudBackground,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("reader_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.textActive
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = uiState.book?.title.orEmpty(),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textActive,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val totalPages = uiState.book?.totalPages ?: 1
                    val paraCount = uiState.paragraphs.size.coerceAtLeast(1)
                    val percentInt = (uiState.progressPercent * 100f).roundToInt().coerceIn(0, 100)
                    Text(
                        text = "Trang ${uiState.currentPageIndex + 1}/$totalPages · Đoạn ${uiState.currentParagraphIndex + 1}/$paraCount · $percentInt%",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1
                    )
                }

                IconButton(
                    onClick = onToggleBookmark,
                    modifier = Modifier.testTag("reader_bookmark_button")
                ) {
                    Icon(
                        imageVector = if (uiState.isCurrentBookmarked) {
                            Icons.Filled.Bookmark
                        } else {
                            Icons.Filled.BookmarkBorder
                        },
                        contentDescription = stringResource(R.string.cd_bookmark),
                        tint = if (uiState.isCurrentBookmarked) palette.spotlightAccent else palette.textActive
                    )
                }

                IconButton(
                    onClick = onOpenToc,
                    modifier = Modifier.testTag("reader_toc_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.List,
                        contentDescription = stringResource(R.string.cd_toc),
                        tint = palette.textActive
                    )
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("reader_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = stringResource(R.string.cd_reader_settings),
                        tint = palette.textActive
                    )
                }
            }
            LinearProgressIndicator(
                progress = { uiState.progressPercent },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .testTag("reader_header_progress"),
                color = palette.spotlightAccent,
                trackColor = palette.divider,
                strokeCap = StrokeCap.Butt
            )
        }
    }
}

@Composable
private fun SpotlightParagraphList(
    uiState: ReaderUiState,
    palette: ReaderPalette,
    onSelectParagraph: (Int) -> Unit,
    onNextParagraph: () -> Unit,
    onPreviousParagraph: () -> Unit
) {
    val listState = rememberLazyListState()
    val density = LocalDensity.current

    val spotlightEnabled = uiState.preferences.spotlightEnabled
    val dimAlpha = uiState.preferences.dimAlpha
    val fontSizeSp = uiState.preferences.fontSizeSp
    val lineHeightSp = fontSizeSp * uiState.preferences.lineHeightMultiplier

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val viewportHeightPx = with(density) { maxHeight.roundToPx() }
        val halfViewportDp = (maxHeight / 2f).coerceAtLeast(160.dp)

        val paragraphHeightsPx = remember(
            uiState.currentPageIndex,
            fontSizeSp,
            uiState.preferences.lineHeightMultiplier
        ) {
            mutableStateMapOf<Int, Int>()
        }
        val activeParagraphHeight = paragraphHeightsPx[uiState.currentParagraphIndex]

        // Always keep the active highlighted paragraph vertically centered in the reading viewport
        LaunchedEffect(
            uiState.currentPageIndex,
            uiState.currentParagraphIndex,
            viewportHeightPx,
            activeParagraphHeight
        ) {
            if (uiState.paragraphs.isNotEmpty() && viewportHeightPx > 0) {
                // Item 0 is the chapter header; paragraphs start at index 1
                val targetItemIndex = uiState.currentParagraphIndex + 1
                val measuredHeight = activeParagraphHeight
                    ?: listState.layoutInfo.visibleItemsInfo
                        .firstOrNull { it.index == targetItemIndex }
                        ?.size
                    ?: (viewportHeightPx / 6)
                val maxSafeOffset = (viewportHeightPx / 2 - 48).coerceAtLeast(0)
                val centerScrollOffset = (measuredHeight / 2).coerceIn(0, maxSafeOffset)
                listState.animateScrollToItem(
                    index = targetItemIndex,
                    scrollOffset = centerScrollOffset
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = halfViewportDp,
                bottom = halfViewportDp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Chapter / Page Heading
            item(key = "chapter_header_${uiState.currentPageIndex}") {
                val headerAlpha by animateFloatAsState(
                    targetValue = if (!spotlightEnabled || uiState.currentParagraphIndex == 0) {
                        0.9f
                    } else {
                        (dimAlpha + 0.14f).coerceAtMost(0.55f)
                    },
                    animationSpec = tween(260),
                    label = "chapter_header_alpha"
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 10.dp)
                        .alpha(headerAlpha)
                ) {
                    Text(
                        text = uiState.chapterTitle.uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            letterSpacing = 1.4.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = palette.spotlightAccent
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(2.dp)
                            .background(palette.spotlightAccent.copy(alpha = 0.55f))
                    )
                }
            }

            // All paragraphs on the current page: active paragraph illuminated, others softly dimmed
            itemsIndexed(
                items = uiState.paragraphs,
                key = { idx, _ -> "p_${uiState.currentPageIndex}_$idx" }
            ) { index, paragraphText ->
                val isActive = index == uiState.currentParagraphIndex
                val targetAlpha = when {
                    !spotlightEnabled -> 1f
                    isActive -> 1f
                    else -> dimAlpha
                }
                val animatedAlpha by animateFloatAsState(
                    targetValue = targetAlpha,
                    animationSpec = tween(durationMillis = 240),
                    label = "para_alpha_$index"
                )
                val highlightBg by animateColorAsState(
                    targetValue = if (spotlightEnabled && isActive) {
                        palette.spotlightFill
                    } else {
                        Color.Transparent
                    },
                    animationSpec = tween(durationMillis = 240),
                    label = "para_bg_$index"
                )
                val accentBarWidth by animateDpAsState(
                    targetValue = if (spotlightEnabled && isActive) 3.5.dp else 0.dp,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "para_accent_bar_$index"
                )

                val paragraphShape = RoundedCornerShape(14.dp)
                val latestIsActive by rememberUpdatedState(isActive)
                val latestOnSelect by rememberUpdatedState(onSelectParagraph)
                val latestOnNext by rememberUpdatedState(onNextParagraph)
                val latestOnPrev by rememberUpdatedState(onPreviousParagraph)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { size ->
                            if (size.height > 0 && paragraphHeightsPx[index] != size.height) {
                                paragraphHeightsPx[index] = size.height
                            }
                        }
                        .clip(paragraphShape)
                        .background(highlightBg)
                        .pointerInput(uiState.currentPageIndex, index) {
                            detectTapGestures(
                                onTap = {
                                    if (latestIsActive) {
                                        latestOnNext()
                                    } else {
                                        latestOnSelect(index)
                                    }
                                },
                                onDoubleTap = {
                                    latestOnPrev()
                                }
                            )
                        }
                        .testTag(if (isActive) "active_spotlight_paragraph" else "dimmed_paragraph_$index")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = 10.dp,
                                end = 14.dp,
                                top = if (spotlightEnabled && isActive) 14.dp else 8.dp,
                                bottom = if (spotlightEnabled && isActive) 14.dp else 8.dp
                            ),
                        verticalAlignment = Alignment.Top
                    ) {
                        // Warm editorial spotlight indicator bar on the left of active paragraph
                        if (accentBarWidth > 0.dp) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 4.dp, end = 12.dp)
                                    .width(accentBarWidth)
                                    .height(26.dp)
                                    .clip(CircleShape)
                                    .background(palette.spotlightAccent)
                            )
                        } else {
                            Spacer(modifier = Modifier.width(12.dp))
                        }

                        Text(
                            text = paragraphText,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = LoraFontFamily,
                                fontSize = fontSizeSp.sp,
                                lineHeight = lineHeightSp.sp,
                                fontWeight = FontWeight.Normal,
                                color = palette.textActive
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .alpha(animatedAlpha)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScannedPdfSpotlightCanvas(
    uiState: ReaderUiState,
    palette: ReaderPalette,
    onSelectBand: (Int) -> Unit,
    onNextParagraph: () -> Unit,
    onPreviousParagraph: () -> Unit,
    onScrollUpRevealHeader: () -> Unit
) {
    val bitmap = uiState.pdfPageBitmap ?: return
    val totalBands = uiState.paragraphs.size.coerceAtLeast(1)
    val activeBand = uiState.currentParagraphIndex.coerceIn(0, totalBands - 1)
    val spotlightEnabled = uiState.preferences.spotlightEnabled
    val maskAlpha = (1f - uiState.preferences.dimAlpha).coerceIn(0.45f, 0.88f)
    val latestActiveBand by rememberUpdatedState(activeBand)
    val latestOnSelectBand by rememberUpdatedState(onSelectBand)
    val latestOnNext by rememberUpdatedState(onNextParagraph)
    val latestOnPrev by rememberUpdatedState(onPreviousParagraph)

    val animatedBandTopFraction by animateFloatAsState(
        targetValue = activeBand.toFloat() / totalBands.toFloat(),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pdf_band_top"
    )
    val bandHeightFraction = 1f / totalBands.toFloat()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var dragAccumulated = 0f
                detectVerticalDragGestures(
                    onDragEnd = { dragAccumulated = 0f },
                    onDragCancel = { dragAccumulated = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        if (dragAmount > 0f) {
                            dragAccumulated += dragAmount
                            if (dragAccumulated >= 28f) {
                                onScrollUpRevealHeader()
                                dragAccumulated = 0f
                            }
                        } else {
                            dragAccumulated = 0f
                        }
                    }
                )
            }
            .padding(horizontal = 12.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(12.dp))
                .pointerInput(totalBands) {
                    detectTapGestures(
                        onTap = { offset ->
                            val height = size.height.coerceAtLeast(1)
                            val tappedBand = ((offset.y / height.toFloat()) * totalBands)
                                .toInt()
                                .coerceIn(0, totalBands - 1)
                            if (tappedBand == latestActiveBand) {
                                latestOnNext()
                            } else {
                                latestOnSelectBand(tappedBand)
                            }
                        },
                        onDoubleTap = {
                            latestOnPrev()
                        }
                    )
                }
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Trang PDF ${uiState.currentPageIndex + 1}",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )

            if (spotlightEnabled) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val bandTop = size.height * animatedBandTopFraction
                    val bandHeight = size.height * bandHeightFraction
                    val maskColor = palette.background.copy(alpha = maskAlpha)

                    // Dim upper portion
                    if (bandTop > 0f) {
                        drawRect(
                            color = maskColor,
                            topLeft = Offset.Zero,
                            size = Size(size.width, bandTop)
                        )
                    }
                    // Dim lower portion
                    val bottomTop = bandTop + bandHeight
                    if (bottomTop < size.height) {
                        drawRect(
                            color = maskColor,
                            topLeft = Offset(0f, bottomTop),
                            size = Size(size.width, size.height - bottomTop)
                        )
                    }
                    // Spotlight accent line on the left of active band
                    drawRect(
                        color = palette.spotlightAccent,
                        topLeft = Offset(0f, bandTop),
                        size = Size(8f, bandHeight)
                    )
                }
            }
        }
    }
}

@Composable
private fun BookFinishedCard(
    bookTitle: String,
    palette: ReaderPalette,
    onRestart: () -> Unit,
    onBackToLibrary: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = Modifier
            .padding(24.dp)
            .widthIn(max = 360.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = palette.spotlightAccent,
                modifier = Modifier.size(48.dp)
            )
            Text(
                text = stringResource(R.string.book_finished_title),
                style = MaterialTheme.typography.headlineSmall,
                color = palette.textActive,
                textAlign = TextAlign.Center
            )
            Text(
                text = bookTitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRestart,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Replay,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Đọc lại", color = palette.textActive)
                }
                Button(
                    onClick = onBackToLibrary,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.spotlightAccent,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Thư viện")
                }
            }
        }
    }
}

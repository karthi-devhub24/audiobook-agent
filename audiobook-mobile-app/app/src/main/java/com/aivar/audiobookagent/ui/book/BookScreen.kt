package com.aivar.audiobookagent.ui.book

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import com.aivar.audiobookagent.data.entity.Chapter
import com.aivar.audiobookagent.ui.library.ImportState
import com.aivar.audiobookagent.ui.library.LibraryViewModel
import com.aivar.audiobookagent.ui.library.ResumeImportDialog
import com.aivar.audiobookagent.utils.ChunkMode
import com.aivar.audiobookagent.utils.VoiceUi
import com.aivar.audiobookagent.ui.theme.*
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookScreen(
    bookId: String,
    onBack: () -> Unit,
    viewModel: BookViewModel = hiltViewModel(),
    libraryViewModel: LibraryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val importState by libraryViewModel.importState.collectAsStateWithLifecycle()
    var showChapterDrawer by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showResumeDialog by remember { mutableStateOf(false) }
    var barsVisible by remember { mutableStateOf(true) }
    val readerListState = rememberLazyListState()

    Scaffold(
        containerColor = Background,
        topBar = {
            AnimatedVisibility(
                visible = barsVisible,
                enter = slideInVertically(tween(550)) { -it } + expandVertically(tween(550), expandFrom = Alignment.Top),
                exit = slideOutVertically(tween(550)) { -it } + shrinkVertically(tween(550), shrinkTowards = Alignment.Top)
            ) {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = OnBackground)
                    }
                },
                title = {
                    Column {
                        Text(
                            uiState.book?.title ?: "Loading...",
                            color = OnBackground,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (uiState.activeChapter != null) {
                            Text(
                                uiState.activeChapter!!.title,
                                color = OnSurfaceVariant,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.updateDarkMode(!uiState.settings.darkMode) }) {
                        Icon(
                            if (uiState.settings.darkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = if (uiState.settings.darkMode) "Switch to light mode" else "Switch to dark mode",
                            tint = OnBackground
                        )
                    }
                    IconButton(onClick = { showChapterDrawer = true }) {
                        Icon(Icons.Default.List, contentDescription = "Chapters", tint = OnBackground)
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = OnBackground)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Surface)
            )
            } // AnimatedVisibility
        },
        bottomBar = {
            AnimatedVisibility(
                visible = barsVisible,
                enter = slideInVertically(tween(550)) { it } + expandVertically(tween(550), expandFrom = Alignment.Bottom),
                exit = slideOutVertically(tween(550)) { it } + shrinkVertically(tween(550), shrinkTowards = Alignment.Bottom)
            ) {
                PlaybackBar(
                    uiState = uiState,
                    onTogglePlay = viewModel::togglePlay,
                    onStop = viewModel::stop,
                    onPrevSentence = viewModel::prevSentence,
                    onNextSentence = viewModel::nextSentence,
                    onPrevChapter = viewModel::prevChapter,
                    onNextChapter = viewModel::nextChapter,
                    onRateChange = viewModel::updateRate
                )
            }
        }
    ) { paddingValues ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize().padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Amber)
            }
        } else {
            ReaderPanel(
                uiState = uiState,
                fontSize = uiState.settings.fontSize,
                fontFamily = fontFamilyFor(uiState.settings.fontFamily),
                listState = readerListState,
                onTap = { barsVisible = !barsVisible },
                modifier = Modifier.fillMaxSize().padding(paddingValues),
                onImportMore = { showResumeDialog = true }
            )
        }
    }

    // Chapter list as a modal bottom sheet — overlays the reader instead of squishing it
    if (showChapterDrawer) {
        val chapterSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showChapterDrawer = false },
            sheetState = chapterSheetState,
            containerColor = Surface
        ) {
            ChapterDrawer(
                chapters = uiState.chapters,
                activeChapterId = uiState.activeChapter?.id,
                onSelectChapter = { chapter ->
                    viewModel.selectChapter(chapter)
                    showChapterDrawer = false
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.75f)
            )
        }
    }

    if (showResumeDialog && uiState.book != null) {
        ResumeImportDialog(
            book = uiState.book!!,
            importState = importState,
            onStartResume = { url, from, to ->
                libraryViewModel.resumeImport(uiState.book!!.id, url, from, to)
            },
            onCancel = {
                libraryViewModel.cancelImport()
                showResumeDialog = false
            },
            onDismiss = {
                if (importState !is ImportState.Importing) {
                    libraryViewModel.resetImportState()
                    showResumeDialog = false
                }
            }
        )
    }

    if (showSettings) {
        val configuration = LocalConfiguration.current
        val uiLocale = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            configuration.locales[0]
        } else {
            @Suppress("DEPRECATION")
            configuration.locale
        }
        val rawVoices = viewModel.getAvailableVoices()
        val voiceOptionKey = rawVoices.joinToString(" ") { it.name }
        val voiceOptions = remember(voiceOptionKey, uiLocale) {
            VoiceUi.optionsForVoices(rawVoices, uiLocale)
        }

        SettingsBottomSheet(
            uiState = uiState,
            voiceOptions = voiceOptions,
            onDismiss = { showSettings = false },
            onRateChange = viewModel::updateRate,
            onPitchChange = viewModel::updatePitch,
            onVolumeChange = viewModel::updateVolume,
            onVoiceChange = viewModel::updateVoice,
            onAutoPlayNextChange = viewModel::updateAutoPlayNext,
            onHighlightSentencesChange = viewModel::updateHighlightSentences,
            onChunkModeChange = viewModel::updateChunkMode,
            onFontSizeChange = viewModel::updateFontSize,
            onFontFamilyChange = viewModel::updateFontFamily,
            onSleepTimerSet = viewModel::setSleepTimer
        )
    }
}

@Composable
fun ChapterDrawer(
    chapters: List<Chapter>,
    activeChapterId: String?,
    onSelectChapter: (Chapter) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val activeIndex = remember(activeChapterId, chapters) {
        chapters.indexOfFirst { it.id == activeChapterId }.coerceAtLeast(0)
    }

    LaunchedEffect(activeChapterId) {
        listState.scrollToItem(activeIndex)
    }

    Column(modifier = modifier) {
        Text(
            "Chapters",
            color = Amber,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )
        HorizontalDivider(color = Border)
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            itemsIndexed(chapters) { index, chapter ->
                val isActive = chapter.id == activeChapterId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isActive) AmberContainer else Color.Transparent)
                        .clickable { onSelectChapter(chapter) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${index + 1}",
                        color = if (isActive) Amber else OnSurfaceVariant,
                        fontSize = 12.sp,
                        modifier = Modifier.width(28.dp)
                    )
                    Text(
                        chapter.title,
                        color = if (isActive) Amber else OnSurface,
                        fontSize = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                        modifier = Modifier.weight(1f)
                    )
                    if (isActive) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Amber,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                HorizontalDivider(color = Border.copy(alpha = 0.4f))
            }
        }
    }
}

@Composable
fun ReaderPanel(
    uiState: BookUiState,
    fontSize: Float = 16f,
    fontFamily: FontFamily = FontFamily.Default,
    listState: LazyListState = rememberLazyListState(),
    onTap: () -> Unit = {},
    modifier: Modifier = Modifier,
    onImportMore: () -> Unit = {}
) {
    val onTapState = rememberUpdatedState(onTap)

    if (uiState.activeChapter == null) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text("No chapter selected", color = OnSurfaceVariant)
        }
        return
    }

    val paragraphSentences = uiState.paragraphSentences

    val sentenceMap = remember(paragraphSentences) {
        var globalIdx = 0
        val map = mutableMapOf<Int, Pair<Int, Int>>()
        paragraphSentences.forEachIndexed { pIdx, sentences ->
            sentences.forEachIndexed { sIdx, _ ->
                map[globalIdx] = Pair(pIdx, sIdx)
                globalIdx++
            }
        }
        map
    }

    // Key on both index AND chapter ID: chapter changes reset scroll even when index stays at 0.
    // No scope.launch wrapper — animateScrollToItem runs inside the LaunchedEffect coroutine so
    // Compose cancels the in-progress animation the moment the key changes. Without this,
    // scope.launch() spawns un-cancellable coroutines that pile up and fight each other,
    // freezing the scroll and making the highlighted sentence drift off-screen.
    LaunchedEffect(uiState.currentSentenceIndex, uiState.activeChapter.id) {
        val (pIdx, _) = sentenceMap[uiState.currentSentenceIndex] ?: return@LaunchedEffect
        listState.animateScrollToItem(pIdx + 1)
    }

    LazyColumn(
        state = listState,
        modifier = modifier.pointerInput(Unit) {
            detectTapGestures { onTapState.value() }
        },
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                uiState.activeChapter.title,
                color = Amber,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        var globalSentenceOffset = 0
        paragraphSentences.forEachIndexed { pIdx, sentences ->
            val paragraphStartOffset = globalSentenceOffset
            item(key = "para_$pIdx") {
                ParagraphView(
                    sentences = sentences,
                    paragraphStartIndex = paragraphStartOffset,
                    activeSentenceIndex = uiState.currentSentenceIndex,
                    highlightEnabled = uiState.settings.highlightSentences,
                    fontSize = fontSize,
                    fontFamily = fontFamily
                )
            }
            globalSentenceOffset += sentences.size
        }

        item {
            Text(
                "${uiState.activeChapter.wordCount} words",
                color = OnSurfaceVariant,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 16.dp)
            )
        }

        val isLastChapter = uiState.chapters.isNotEmpty() &&
            uiState.activeChapter.id == uiState.chapters.last().id
        if (isLastChapter && uiState.book?.endChapterNumber != null) {
            item {
                ResumeImportCard(
                    startChapter = uiState.book.startChapterNumber,
                    endChapter = uiState.book.endChapterNumber,
                    onImportMore = onImportMore,
                    modifier = Modifier.padding(top = 24.dp)
                )
            }
        }
    }
}

@Composable
fun ResumeImportCard(
    startChapter: Int?,
    endChapter: Int?,
    onImportMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "You've reached the end",
                color = OnBackground,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (startChapter != null && endChapter != null) {
                Text(
                    "Ch. $startChapter – $endChapter downloaded",
                    color = OnSurfaceVariant,
                    fontSize = 12.sp
                )
            }
            Spacer(Modifier.height(4.dp))
            OutlinedButton(
                onClick = onImportMore,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Amber),
                border = ButtonDefaults.outlinedButtonBorder
            ) {
                Text("Import more chapters")
            }
        }
    }
}

@Composable
fun ParagraphView(
    sentences: List<String>,
    paragraphStartIndex: Int,
    activeSentenceIndex: Int,
    highlightEnabled: Boolean,
    fontSize: Float = 16f,
    fontFamily: FontFamily = FontFamily.Default
) {
    val annotatedString = buildAnnotatedString {
        sentences.forEachIndexed { i, sentence ->
            val globalIdx = paragraphStartIndex + i
            val isActive = highlightEnabled && globalIdx == activeSentenceIndex
            if (isActive) {
                withStyle(SpanStyle(background = AmberContainer, color = AmberLight)) {
                    append(sentence)
                }
            } else {
                withStyle(SpanStyle(color = OnSurface)) {
                    append(sentence)
                }
            }
            if (i < sentences.size - 1) append(" ")
        }
    }

    Text(
        text = annotatedString,
        fontSize = fontSize.sp,
        lineHeight = (fontSize * 1.6f).sp,
        fontFamily = fontFamily,
        modifier = Modifier.fillMaxWidth()
    )
}

private val SPEED_PRESETS = listOf(
    0.75f to "0.75×",
    1.0f to "1×",
    1.25f to "1.25×",
    1.5f to "1.5×",
    1.75f to "1.75×",
    2.0f to "2×"
)

private val FONT_SIZE_OPTIONS = listOf(16f, 18f, 20f, 22f, 24f, 26f, 28f, 30f, 32f, 34f, 36f, 38f, 40f)

private val FONT_FAMILY_OPTIONS = listOf(
    "" to "Default (Roboto)",
    "serif" to "Serif (Noto Serif)",
    "sans-serif-light" to "Roboto Light",
    "sans-serif-medium" to "Roboto Medium",
    "sans-serif-condensed" to "Roboto Condensed",
    "monospace" to "Monospace",
    "cursive" to "Cursive",
    "casual" to "Casual"
)

fun fontFamilyFor(name: String): FontFamily = when (name) {
    "" -> FontFamily.Default
    "serif" -> FontFamily.Serif
    "monospace" -> FontFamily.Monospace
    "cursive" -> FontFamily.Cursive
    else -> FontFamily(Font(DeviceFontFamilyName(name)))
}

@Composable
fun PlaybackBar(
    uiState: BookUiState,
    onTogglePlay: () -> Unit,
    onStop: () -> Unit,
    onPrevSentence: () -> Unit,
    onNextSentence: () -> Unit,
    onPrevChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onRateChange: (Float) -> Unit
) {
    val total = uiState.sentences.size
    val current = uiState.currentSentenceIndex
    val progress = if (total > 0) current.toFloat() / total else 0f
    val progressPct = if (total > 0) (progress * 100).toInt() else 0

    Surface(color = Surface, tonalElevation = 8.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Progress bar with percentage label
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.weight(1f).height(4.dp),
                    color = Amber,
                    trackColor = SurfaceVariant
                )
                Text(
                    "$progressPct%",
                    color = OnSurfaceVariant,
                    fontSize = 11.sp,
                    modifier = Modifier.width(32.dp)
                )
            }

            // Playback controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPrevChapter) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Prev Chapter", tint = OnSurface)
                }
                IconButton(onClick = onPrevSentence) {
                    Icon(Icons.Default.FastRewind, contentDescription = "Prev Sentence", tint = OnSurface)
                }
                FilledIconButton(
                    onClick = onTogglePlay,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Amber)
                ) {
                    Icon(
                        if (uiState.playerState == PlayerState.PLAYING) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (uiState.playerState == PlayerState.PLAYING) "Pause" else "Play",
                        tint = Background
                    )
                }
                IconButton(onClick = onNextSentence) {
                    Icon(Icons.Default.FastForward, contentDescription = "Next Sentence", tint = OnSurface)
                }
                IconButton(onClick = onNextChapter) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Next Chapter", tint = OnSurface)
                }
            }

            // Speed quick-select chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SPEED_PRESETS.forEach { (speed, label) ->
                    val isSelected = abs(uiState.settings.rate - speed) < 0.05f
                    FilterChip(
                        selected = isSelected,
                        onClick = { onRateChange(speed) },
                        label = { Text(label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Amber,
                            selectedLabelColor = Background,
                            containerColor = SurfaceVariant,
                            labelColor = OnSurface
                        )
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(
    uiState: BookUiState,
    voiceOptions: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onRateChange: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onVoiceChange: (String) -> Unit,
    onAutoPlayNextChange: (Boolean) -> Unit,
    onHighlightSentencesChange: (Boolean) -> Unit,
    onChunkModeChange: (ChunkMode) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onFontFamilyChange: (String) -> Unit,
    onSleepTimerSet: (Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showVoicePicker by remember { mutableStateOf(false) }
    var showFontSizePicker by remember { mutableStateOf(false) }
    var showFontFamilyPicker by remember { mutableStateOf(false) }

    val selectedVoiceLabel = remember(uiState.settings.voiceName, voiceOptions) {
        when {
            uiState.settings.voiceName.isBlank() -> "System Default"
            else -> voiceOptions.find { it.first == uiState.settings.voiceName }?.second
                ?: uiState.settings.voiceName
        }
    }
    val selectedFontSizeLabel = "${uiState.settings.fontSize.toInt()}"
    val selectedFontFamilyLabel = remember(uiState.settings.fontFamily) {
        FONT_FAMILY_OPTIONS.find { it.first == uiState.settings.fontFamily }?.second ?: "Default"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "Playback Settings",
                color = OnBackground,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            HorizontalDivider(color = Border)

            // Voice
            Text("Voice", color = OnSurfaceVariant, fontSize = 13.sp)
            SettingsPickerCard(
                icon = { Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = Amber, modifier = Modifier.size(22.dp)) },
                label = selectedVoiceLabel,
                onClick = { showVoicePicker = true }
            )

            HorizontalDivider(color = Border)

            // Speed
            SettingsSliderRow(
                label = "Speed",
                value = uiState.settings.rate,
                onValueChange = onRateChange,
                valueRange = 0.5f..3.0f,
                displayText = "${String.format("%.1f", uiState.settings.rate)}×"
            )

            // Pitch
            SettingsSliderRow(
                label = "Pitch",
                value = uiState.settings.pitch,
                onValueChange = onPitchChange,
                valueRange = 0.5f..2.0f,
                displayText = String.format("%.1f", uiState.settings.pitch)
            )

            // Volume
            SettingsSliderRow(
                label = "Volume",
                value = uiState.settings.volume,
                onValueChange = onVolumeChange,
                valueRange = 0.0f..1.0f,
                displayText = "${(uiState.settings.volume * 100).toInt()}%"
            )

            HorizontalDivider(color = Border)

            // Font size
            Text("Font size", color = OnSurfaceVariant, fontSize = 13.sp)
            SettingsPickerCard(
                icon = { Icon(Icons.Default.FormatSize, contentDescription = null, tint = Amber, modifier = Modifier.size(22.dp)) },
                label = selectedFontSizeLabel,
                onClick = { showFontSizePicker = true }
            )

            // Font family
            Text("Font family", color = OnSurfaceVariant, fontSize = 13.sp)
            SettingsPickerCard(
                icon = { Icon(Icons.Default.TextFields, contentDescription = null, tint = Amber, modifier = Modifier.size(22.dp)) },
                label = selectedFontFamilyLabel,
                onClick = { showFontFamilyPicker = true }
            )

            HorizontalDivider(color = Border)

            // Auto-play toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                    Text("Auto-play next chapter", color = OnSurface, fontSize = 14.sp)
                    Text(
                        "Continue to the next chapter automatically",
                        color = OnSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
                Switch(
                    checked = uiState.settings.autoPlayNext,
                    onCheckedChange = onAutoPlayNextChange,
                    colors = SwitchDefaults.colors(checkedThumbColor = Background, checkedTrackColor = Amber)
                )
            }

            // Highlight sentences toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                    Text("Highlight sentences", color = OnSurface, fontSize = 14.sp)
                    Text(
                        "Follow along as each sentence is read",
                        color = OnSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
                Switch(
                    checked = uiState.settings.highlightSentences,
                    onCheckedChange = onHighlightSentencesChange,
                    colors = SwitchDefaults.colors(checkedThumbColor = Background, checkedTrackColor = Amber)
                )
            }

            HorizontalDivider(color = Border)

            // Sleep timer
            Text("Sleep timer", color = OnSurfaceVariant, fontSize = 13.sp)
            SleepTimerRow(
                endsAtMs = uiState.sleepTimerEndsAtMs,
                selectedMinutes = uiState.sleepTimerMinutes,
                onSet = onSleepTimerSet
            )

            HorizontalDivider(color = Border)

            // Reading mode
            Text("Reading mode", color = OnSurfaceVariant, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ChunkMode.entries.forEach { mode ->
                    val isSelected = uiState.settings.chunkMode == mode
                    FilterChip(
                        selected = isSelected,
                        onClick = { onChunkModeChange(mode) },
                        label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Amber,
                            selectedLabelColor = Background,
                            containerColor = SurfaceVariant,
                            labelColor = OnSurface
                        )
                    )
                }
            }
        }
    }

    if (showVoicePicker) {
        VoicePickerSheet(
            voiceOptions = voiceOptions,
            selectedVoiceName = uiState.settings.voiceName,
            onVoiceChange = onVoiceChange,
            onDismiss = { showVoicePicker = false }
        )
    }

    if (showFontSizePicker) {
        FontSizePickerSheet(
            selectedSize = uiState.settings.fontSize,
            onSizeChange = onFontSizeChange,
            onDismiss = { showFontSizePicker = false }
        )
    }

    if (showFontFamilyPicker) {
        FontFamilyPickerSheet(
            selectedFamily = uiState.settings.fontFamily,
            onFamilyChange = onFontFamilyChange,
            onDismiss = { showFontFamilyPicker = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoicePickerSheet(
    voiceOptions: List<Pair<String, String>>,
    selectedVoiceName: String,
    onVoiceChange: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()

    val filtered = remember(voiceOptions, searchQuery) {
        if (searchQuery.isBlank()) voiceOptions
        else voiceOptions.filter { it.second.contains(searchQuery, ignoreCase = true) }
    }
    val onDeviceVoices = filtered.filter { it.second.contains("on-device", ignoreCase = true) }
    val onlineVoices = filtered.filter { it.second.contains("online", ignoreCase = true) }
    val otherVoices = filtered.filter {
        !it.second.contains("on-device", ignoreCase = true) &&
        !it.second.contains("online", ignoreCase = true)
    }

    // Compute the LazyColumn index of the selected voice using the unfiltered list
    // (searchQuery is blank on open, so this matches the initial layout exactly).
    // Layout: 0=SystemDefault, then for each non-empty category: 1 header + N rows.
    val scrollTarget = remember(selectedVoiceName, voiceOptions) {
        if (selectedVoiceName.isBlank()) return@remember 0
        val allOnDevice = voiceOptions.filter { it.second.contains("on-device", ignoreCase = true) }
        val allOnline = voiceOptions.filter { it.second.contains("online", ignoreCase = true) }
        val allOther = voiceOptions.filter {
            !it.second.contains("on-device", ignoreCase = true) &&
            !it.second.contains("online", ignoreCase = true)
        }
        var idx = 1  // index 0 = System Default
        if (allOnDevice.isNotEmpty()) {
            idx++  // ON-DEVICE header
            val i = allOnDevice.indexOfFirst { it.first == selectedVoiceName }
            if (i >= 0) return@remember idx + i
            idx += allOnDevice.size
        }
        if (allOnline.isNotEmpty()) {
            idx++  // ONLINE header
            val i = allOnline.indexOfFirst { it.first == selectedVoiceName }
            if (i >= 0) return@remember idx + i
            idx += allOnline.size
        }
        val i = allOther.indexOfFirst { it.first == selectedVoiceName }
        if (i >= 0) return@remember idx + i
        0
    }

    LaunchedEffect(Unit) {
        listState.scrollToItem(scrollTarget)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Choose Voice",
                    color = OnBackground,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = OnSurfaceVariant)
                }
            }

            // Search field
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search voices…", color = OnSurfaceVariant) },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = OnSurfaceVariant)
                },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Clear",
                                tint = OnSurfaceVariant
                            )
                        }
                    }
                } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = OnBackground,
                    unfocusedTextColor = OnBackground,
                    focusedBorderColor = Amber,
                    unfocusedBorderColor = Border,
                    cursorColor = Amber
                ),
                singleLine = true
            )

            HorizontalDivider(color = Border)

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                // System default option
                item {
                    VoiceRow(
                        label = "System Default",
                        sublabel = "Use the device's default voice",
                        isSelected = selectedVoiceName.isBlank(),
                        onClick = { onVoiceChange(""); onDismiss() }
                    )
                    HorizontalDivider(color = Border.copy(alpha = 0.3f))
                }

                if (onDeviceVoices.isNotEmpty()) {
                    item {
                        Text(
                            "ON-DEVICE",
                            color = Amber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Background.copy(alpha = 0.6f))
                                .padding(horizontal = 20.dp, vertical = 8.dp)
                        )
                    }
                    itemsIndexed(onDeviceVoices) { _, (id, label) ->
                        val displayLabel = label
                            .replace(" (on-device)", "", ignoreCase = true)
                            .replace("(on-device)", "", ignoreCase = true)
                            .trim()
                        VoiceRow(
                            label = displayLabel,
                            sublabel = "On-device · No internet needed",
                            isSelected = selectedVoiceName == id,
                            onClick = { onVoiceChange(id); onDismiss() }
                        )
                        HorizontalDivider(color = Border.copy(alpha = 0.3f))
                    }
                }

                if (onlineVoices.isNotEmpty()) {
                    item {
                        Text(
                            "ONLINE",
                            color = OnSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Background.copy(alpha = 0.6f))
                                .padding(horizontal = 20.dp, vertical = 8.dp)
                        )
                    }
                    itemsIndexed(onlineVoices) { _, (id, label) ->
                        val displayLabel = label
                            .replace(" (online)", "", ignoreCase = true)
                            .replace("(online)", "", ignoreCase = true)
                            .trim()
                        VoiceRow(
                            label = displayLabel,
                            sublabel = "Online · Requires internet",
                            isSelected = selectedVoiceName == id,
                            onClick = { onVoiceChange(id); onDismiss() }
                        )
                        HorizontalDivider(color = Border.copy(alpha = 0.3f))
                    }
                }

                if (otherVoices.isNotEmpty()) {
                    itemsIndexed(otherVoices) { _, (id, label) ->
                        VoiceRow(
                            label = label,
                            sublabel = null,
                            isSelected = selectedVoiceName == id,
                            onClick = { onVoiceChange(id); onDismiss() }
                        )
                        HorizontalDivider(color = Border.copy(alpha = 0.3f))
                    }
                }
            }
        }
    }
}

@Composable
fun VoiceRow(
    label: String,
    sublabel: String?,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(if (isSelected) AmberContainer else Color.Transparent)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                label,
                color = if (isSelected) Amber else OnSurface,
                fontSize = 15.sp,
                fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
            )
            if (sublabel != null) {
                Text(sublabel, color = OnSurfaceVariant, fontSize = 12.sp)
            }
        }
        if (isSelected) {
            Icon(
                Icons.Default.Check,
                contentDescription = null,
                tint = Amber,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FontSizePickerSheet(
    selectedSize: Float,
    onSizeChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    val selectedIndex = remember(selectedSize) {
        FONT_SIZE_OPTIONS.indexOf(selectedSize).coerceAtLeast(0)
    }
    LaunchedEffect(Unit) { listState.scrollToItem(selectedIndex) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = Surface) {
        Column(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.75f)) {
            PickerSheetHeader(title = "Font Size", onDismiss = onDismiss)
            HorizontalDivider(color = Border)
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
                itemsIndexed(FONT_SIZE_OPTIONS) { _, size ->
                    RadioPickerRow(
                        label = "${size.toInt()}",
                        isSelected = selectedSize == size,
                        labelFontSize = 20.sp,
                        onClick = { onSizeChange(size); onDismiss() }
                    )
                    HorizontalDivider(color = Border.copy(alpha = 0.25f))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FontFamilyPickerSheet(
    selectedFamily: String,
    onFamilyChange: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    val selectedIndex = remember(selectedFamily) {
        FONT_FAMILY_OPTIONS.indexOfFirst { it.first == selectedFamily }.coerceAtLeast(0)
    }
    LaunchedEffect(Unit) { listState.scrollToItem(selectedIndex) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = Surface) {
        Column(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.85f)) {
            PickerSheetHeader(title = "Font Family", onDismiss = onDismiss)
            HorizontalDivider(color = Border)
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
                itemsIndexed(FONT_FAMILY_OPTIONS) { _, (key, name) ->
                    RadioPickerRow(
                        label = name,
                        isSelected = selectedFamily == key,
                        labelFontFamily = fontFamilyFor(key),
                        onClick = { onFamilyChange(key); onDismiss() }
                    )
                    HorizontalDivider(color = Border.copy(alpha = 0.25f))
                }
            }
        }
    }
}

@Composable
fun PickerSheetHeader(title: String, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, color = OnBackground, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, contentDescription = "Close", tint = OnSurfaceVariant)
        }
    }
}

@Composable
fun RadioPickerRow(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    labelFontSize: androidx.compose.ui.unit.TextUnit = 18.sp,
    labelFontFamily: FontFamily = FontFamily.Default
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = OnSurface,
            fontSize = labelFontSize,
            fontFamily = labelFontFamily,
            modifier = Modifier.weight(1f)
        )
        RadioButton(
            selected = isSelected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(
                selectedColor = Amber,
                unselectedColor = OnSurfaceVariant
            )
        )
    }
}

private val SLEEP_TIMER_OPTIONS = listOf(0 to "Off", 15 to "15 min", 30 to "30 min", 60 to "60 min")

@Composable
fun SleepTimerRow(
    endsAtMs: Long,
    selectedMinutes: Int,
    onSet: (Int) -> Unit
) {
    var remainingLabel by remember(endsAtMs) {
        mutableStateOf(
            if (endsAtMs <= 0L) ""
            else {
                val mins = ((endsAtMs - System.currentTimeMillis()) / 60_000L + 1).coerceAtLeast(0)
                "$mins min left"
            }
        )
    }

    if (endsAtMs > 0L) {
        LaunchedEffect(endsAtMs) {
            while (true) {
                delay(30_000L)
                val remaining = endsAtMs - System.currentTimeMillis()
                if (remaining <= 0L) { remainingLabel = ""; break }
                remainingLabel = "${(remaining / 60_000L + 1).coerceAtLeast(0)} min left"
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SLEEP_TIMER_OPTIONS.forEach { (minutes, label) ->
                val isSelected = if (minutes == 0) selectedMinutes == 0 else selectedMinutes == minutes
                FilterChip(
                    selected = isSelected,
                    onClick = { onSet(minutes) },
                    label = { Text(label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Amber,
                        selectedLabelColor = Background,
                        containerColor = SurfaceVariant,
                        labelColor = OnSurface
                    )
                )
            }
        }
        if (endsAtMs > 0L && remainingLabel.isNotEmpty()) {
            Text(
                "Playback stops in $remainingLabel",
                color = Amber,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
fun SettingsPickerCard(
    icon: @Composable () -> Unit,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        color = SurfaceVariant,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon()
            Spacer(Modifier.width(12.dp))
            Text(label, color = OnSurface, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = OnSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun SettingsSliderRow(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    displayText: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = OnSurface, fontSize = 14.sp)
            Text(displayText, color = Amber, fontSize = 14.sp)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(
                thumbColor = Amber,
                activeTrackColor = Amber,
                inactiveTrackColor = SurfaceVariant
            )
        )
    }
}

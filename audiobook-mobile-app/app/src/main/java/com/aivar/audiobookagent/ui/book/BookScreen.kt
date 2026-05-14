package com.aivar.audiobookagent.ui.book

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aivar.audiobookagent.data.entity.Chapter
import com.aivar.audiobookagent.utils.ChunkMode
import com.aivar.audiobookagent.utils.TextSplitter
import com.aivar.audiobookagent.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookScreen(
    bookId: String,
    onBack: () -> Unit,
    viewModel: BookViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showChapterDrawer by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Background,
        topBar = {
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
                    IconButton(onClick = { showChapterDrawer = !showChapterDrawer }) {
                        Icon(Icons.Default.List, contentDescription = "Chapters", tint = OnBackground)
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = OnBackground)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Surface)
            )
        },
        bottomBar = {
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
    ) { paddingValues ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize().padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Amber)
            }
        } else {
            Row(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
                // Chapter drawer
                if (showChapterDrawer) {
                    ChapterDrawer(
                        chapters = uiState.chapters,
                        activeChapterId = uiState.activeChapter?.id,
                        onSelectChapter = { chapter ->
                            viewModel.selectChapter(chapter)
                            showChapterDrawer = false
                        },
                        modifier = Modifier
                            .width(220.dp)
                            .fillMaxHeight()
                            .background(Surface)
                    )
                    Divider(
                        modifier = Modifier.fillMaxHeight().width(1.dp),
                        color = Border
                    )
                }

                // Reader panel
                ReaderPanel(
                    uiState = uiState,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }
    }

    if (showSettings) {
        SettingsBottomSheet(
            uiState = uiState,
            availableVoices = viewModel.getAvailableVoices().map { it.name },
            onDismiss = { showSettings = false },
            onRateChange = viewModel::updateRate,
            onPitchChange = viewModel::updatePitch,
            onVolumeChange = viewModel::updateVolume,
            onVoiceChange = viewModel::updateVoice,
            onAutoPlayNextChange = viewModel::updateAutoPlayNext,
            onHighlightSentencesChange = viewModel::updateHighlightSentences,
            onChunkModeChange = viewModel::updateChunkMode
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
    Column(modifier = modifier) {
        Text(
            "Chapters",
            color = Amber,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        )
        HorizontalDivider(color = Border)
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            itemsIndexed(chapters) { index, chapter ->
                val isActive = chapter.id == activeChapterId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isActive) AmberContainer else Color.Transparent)
                        .clickable { onSelectChapter(chapter) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${index + 1}",
                        color = if (isActive) Amber else OnSurfaceVariant,
                        fontSize = 11.sp,
                        modifier = Modifier.width(24.dp)
                    )
                    Text(
                        chapter.title,
                        color = if (isActive) Amber else OnSurface,
                        fontSize = 13.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal
                    )
                }
                HorizontalDivider(color = Border.copy(alpha = 0.4f))
            }
        }
    }
}

@Composable
fun ReaderPanel(
    uiState: BookUiState,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    if (uiState.activeChapter == null) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text("No chapter selected", color = OnSurfaceVariant)
        }
        return
    }

    // Build paragraph-sentence mapping for rendering
    val paragraphSentences = remember(uiState.activeChapter.id, uiState.settings.chunkMode) {
        TextSplitter.splitTextByParagraphs(uiState.activeChapter.body, uiState.settings.chunkMode)
    }

    // Map global sentence index to (paragraphIdx, sentenceIdx)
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

    // Scroll active sentence into view
    // +1 offset because item(0) is the chapter title header
    LaunchedEffect(uiState.currentSentenceIndex) {
        val (pIdx, _) = sentenceMap[uiState.currentSentenceIndex] ?: return@LaunchedEffect
        scope.launch {
            listState.animateScrollToItem(pIdx + 1)
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Chapter title header
        item {
            Text(
                uiState.activeChapter.title,
                color = Amber,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        // Paragraphs with sentence highlighting
        var globalSentenceOffset = 0
        paragraphSentences.forEachIndexed { pIdx, sentences ->
            val paragraphStartOffset = globalSentenceOffset
            item(key = "para_$pIdx") {
                ParagraphView(
                    sentences = sentences,
                    paragraphStartIndex = paragraphStartOffset,
                    activeSentenceIndex = uiState.currentSentenceIndex,
                    highlightEnabled = uiState.settings.highlightSentences
                )
            }
            globalSentenceOffset += sentences.size
        }

        // Word count footer
        item {
            Text(
                "${uiState.activeChapter.wordCount} words",
                color = OnSurfaceVariant,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 16.dp)
            )
        }
    }
}

@Composable
fun ParagraphView(
    sentences: List<String>,
    paragraphStartIndex: Int,
    activeSentenceIndex: Int,
    highlightEnabled: Boolean
) {
    val annotatedString = buildAnnotatedString {
        sentences.forEachIndexed { i, sentence ->
            val globalIdx = paragraphStartIndex + i
            val isActive = highlightEnabled && globalIdx == activeSentenceIndex
            if (isActive) {
                withStyle(
                    SpanStyle(
                        background = AmberContainer,
                        color = AmberLight
                    )
                ) {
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
        fontSize = 16.sp,
        lineHeight = 26.sp,
        modifier = Modifier.fillMaxWidth()
    )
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

    Surface(color = Surface, tonalElevation = 8.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Progress bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("$current", color = OnSurfaceVariant, fontSize = 11.sp)
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.weight(1f).height(4.dp),
                    color = Amber,
                    trackColor = SurfaceVariant
                )
                Text("$total", color = OnSurfaceVariant, fontSize = 11.sp)
            }

            // Controls row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Prev chapter
                IconButton(onClick = onPrevChapter) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Prev Chapter", tint = OnSurface)
                }
                // Prev sentence
                IconButton(onClick = onPrevSentence) {
                    Icon(Icons.Default.FastRewind, contentDescription = "Prev Sentence", tint = OnSurface)
                }
                // Play/pause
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
                // Next sentence
                IconButton(onClick = onNextSentence) {
                    Icon(Icons.Default.FastForward, contentDescription = "Next Sentence", tint = OnSurface)
                }
                // Next chapter
                IconButton(onClick = onNextChapter) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Next Chapter", tint = OnSurface)
                }
            }

            // Speed slider
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Speed", color = OnSurfaceVariant, fontSize = 12.sp)
                Slider(
                    value = uiState.settings.rate,
                    onValueChange = onRateChange,
                    valueRange = 0.5f..3.0f,
                    steps = 24,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = Amber,
                        activeTrackColor = Amber,
                        inactiveTrackColor = SurfaceVariant
                    )
                )
                Text(
                    "${String.format("%.1f", uiState.settings.rate)}x",
                    color = OnSurfaceVariant,
                    fontSize = 12.sp,
                    modifier = Modifier.width(36.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(
    uiState: BookUiState,
    availableVoices: List<String>,
    onDismiss: () -> Unit,
    onRateChange: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onVoiceChange: (String) -> Unit,
    onAutoPlayNextChange: (Boolean) -> Unit,
    onHighlightSentencesChange: (Boolean) -> Unit,
    onChunkModeChange: (ChunkMode) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var expandVoiceList by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Playback Settings", color = OnBackground, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            HorizontalDivider(color = Border)

            // Speed
            SettingsSliderRow(
                label = "Speed",
                value = uiState.settings.rate,
                onValueChange = onRateChange,
                valueRange = 0.5f..3.0f,
                displayText = "${String.format("%.1f", uiState.settings.rate)}x"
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

            // Auto-play toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Auto-play next chapter", color = OnSurface)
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
                Text("Highlight sentences", color = OnSurface)
                Switch(
                    checked = uiState.settings.highlightSentences,
                    onCheckedChange = onHighlightSentencesChange,
                    colors = SwitchDefaults.colors(checkedThumbColor = Background, checkedTrackColor = Amber)
                )
            }

            HorizontalDivider(color = Border)

            // Chunk mode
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

            HorizontalDivider(color = Border)

            // Voice selector
            Text("Voice", color = OnSurfaceVariant, fontSize = 13.sp)
            if (availableVoices.isEmpty()) {
                Text("No voices available", color = OnSurfaceVariant, fontSize = 12.sp)
            } else {
                TextButton(
                    onClick = { expandVoiceList = !expandVoiceList },
                    colors = ButtonDefaults.textButtonColors(contentColor = Amber)
                ) {
                    Text(
                        uiState.settings.voiceName.ifBlank { "Default" },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        if (expandVoiceList) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (expandVoiceList) {
                    LazyColumn(modifier = Modifier.heightIn(max = 200.dp)) {
                        items(availableVoices.size) { idx ->
                            val voice = availableVoices[idx]
                            val isSelected = uiState.settings.voiceName == voice
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onVoiceChange(voice)
                                        expandVoiceList = false
                                    }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    voice,
                                    color = if (isSelected) Amber else OnSurface,
                                    fontSize = 13.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSelected) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = Amber, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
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

package com.aivar.audiobookagent.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aivar.audiobookagent.data.entity.Book
import com.aivar.audiobookagent.data.entity.COVER_COLORS
import com.aivar.audiobookagent.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onOpenBook: (String) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val books by viewModel.books.collectAsStateWithLifecycle()
    val importState by viewModel.importState.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showImportDialog by remember { mutableStateOf(false) }
    var bookForResume by remember { mutableStateOf<BookWithChapterInfo?>(null) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    val filteredBooks = remember(books, searchQuery) {
        if (searchQuery.isBlank()) books
        else books.filter { it.book.title.contains(searchQuery, ignoreCase = true) }
    }

    Scaffold(
        containerColor = Background,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = Surface,
                    contentColor = OnSurface,
                    actionColor = Amber
                )
            }
        },
        topBar = {
            if (showSearch) {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = {
                            showSearch = false
                            searchQuery = ""
                        }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Close search", tint = OnBackground)
                        }
                    },
                    title = {
                        TextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search books…", color = OnSurfaceVariant, fontSize = 14.sp) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                            shape = RoundedCornerShape(24.dp),
                            colors = TextFieldDefaults.colors(
                                focusedTextColor = OnBackground,
                                unfocusedTextColor = OnBackground,
                                focusedContainerColor = SurfaceVariant,
                                unfocusedContainerColor = SurfaceVariant,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                cursorColor = Amber
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {})
                        )
                    },
                    actions = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", tint = OnSurfaceVariant)
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Surface)
                )
            } else {
                TopAppBar(
                    title = {
                        Text(
                            "Audiobook Library",
                            color = OnBackground,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    actions = {
                        IconButton(onClick = { showSearch = true }) {
                            Icon(Icons.Default.Search, contentDescription = "Search", tint = OnBackground)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Surface)
                )
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showImportDialog = true },
                containerColor = Amber,
                contentColor = Background
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Book")
            }
        }
    ) { paddingValues ->
        if (filteredBooks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (searchQuery.isNotBlank()) {
                        Text(
                            "No results for \"$searchQuery\"",
                            color = OnSurfaceVariant,
                            fontSize = 16.sp
                        )
                    } else {
                        Text("No books yet", color = OnSurfaceVariant, fontSize = 18.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Tap + to import a novel", color = OnSurfaceVariant, fontSize = 14.sp)
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 160.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                items(filteredBooks, key = { it.book.id }) { bookInfo ->
                    BookCard(
                        bookInfo = bookInfo,
                        onClick = { onOpenBook(bookInfo.book.id) },
                        onDelete = {
                            val title = bookInfo.book.title
                            viewModel.deleteBook(bookInfo.book.id)
                            scope.launch {
                                val result = snackbarHostState.showSnackbar(
                                    message = "\"$title\" deleted",
                                    actionLabel = "Undo",
                                    duration = SnackbarDuration.Long
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    viewModel.undoDelete()
                                }
                            }
                        },
                        onResume = { bookForResume = bookInfo }
                    )
                }
            }
        }
    }

    // Auto-focus the search field when search mode opens
    LaunchedEffect(showSearch) {
        if (showSearch) focusRequester.requestFocus()
    }

    bookForResume?.let { bookInfo ->
        ResumeImportDialog(
            book = bookInfo.book,
            importState = importState,
            onStartResume = { url, from, to ->
                viewModel.resumeImport(bookInfo.book.id, url, from, to)
            },
            onCancel = {
                viewModel.cancelImport()
                bookForResume = null
            },
            onDismiss = {
                if (importState !is ImportState.Importing) {
                    viewModel.resetImportState()
                    bookForResume = null
                }
            }
        )
    }

    if (showImportDialog) {
        ImportDialog(
            importState = importState,
            onPreview = { url -> viewModel.previewUrl(url) },
            onStartImport = { url, title, color, coverImageUrl, from, to ->
                viewModel.createBook(url, title, color, coverImageUrl, from, to)
            },
            onCancel = {
                viewModel.cancelImport()
                showImportDialog = false
            },
            onDismiss = {
                if (importState !is ImportState.Importing) {
                    viewModel.resetImportState()
                    showImportDialog = false
                }
            }
        )
    }
}

@Composable
fun BookCard(
    bookInfo: BookWithChapterInfo,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onResume: () -> Unit
) {
    val coverColor = Color(bookInfo.book.coverColor)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Surface)
    ) {
        Column {
            // Cover — real image if available, color tile as fallback
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f),
                contentAlignment = Alignment.Center
            ) {
                if (bookInfo.book.coverImageUrl != null) {
                    AsyncImage(
                        model = bookInfo.book.coverImageUrl,
                        contentDescription = bookInfo.book.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        onError = { /* falls through to color tile rendered below */ }
                    )
                    // Dim overlay so the title initials stay readable on any image
                    Box(modifier = Modifier.fillMaxSize().background(Color(0x33000000)))
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize().background(coverColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = bookInfo.book.title.take(2).uppercase(),
                            color = Color.White,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bookInfo.book.title,
                        color = OnBackground,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val start = bookInfo.book.startChapterNumber
                    val end = bookInfo.book.endChapterNumber
                    if (start != null && end != null) {
                        Text(
                            text = "Ch. $start – $end",
                            color = OnSurfaceVariant,
                            fontSize = 11.sp
                        )
                    }
                }
                if (bookInfo.book.endChapterNumber != null) {
                    IconButton(
                        onClick = onResume,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Default.FileDownload,
                            contentDescription = "Resume import",
                            tint = Amber,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = OnSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ImportDialog(
    importState: ImportState,
    onPreview: (String) -> Unit,
    onStartImport: (url: String, title: String, color: Int, coverImageUrl: String?, fromChapter: Int?, toChapter: Int?) -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit
) {
    var url by remember { mutableStateOf("") }
    var bookTitle by remember { mutableStateOf("") }
    var fromChapter by remember { mutableStateOf("") }
    var toChapter by remember { mutableStateOf("") }
    var selectedColor by remember { mutableIntStateOf(COVER_COLORS[0]) }
    var coverImageUrl by remember { mutableStateOf<String?>(null) }
    val scrollState = rememberScrollState()

    LaunchedEffect(importState) {
        if (importState is ImportState.Preview) {
            bookTitle = importState.suggestedTitle
            fromChapter = importState.detectedChapter.toString()
            coverImageUrl = importState.coverImageUrl
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .padding(8.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "Import Novel",
                    color = OnBackground,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )

                // URL field
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Chapter URL", color = OnSurfaceVariant) },
                    placeholder = { Text("https://...chapter-1...", color = OnSurfaceVariant) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = OnBackground,
                        unfocusedTextColor = OnBackground,
                        focusedBorderColor = Amber,
                        unfocusedBorderColor = Border,
                        cursorColor = Amber
                    ),
                    enabled = importState !is ImportState.Importing && importState !is ImportState.Previewing
                )

                // Auto-fill helper — fetches suggested title and starting chapter from the URL
                if (importState is ImportState.Previewing) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(color = Amber, modifier = Modifier.size(20.dp))
                        Text("Fetching preview...", color = OnSurfaceVariant)
                    }
                } else if (importState !is ImportState.Importing && importState !is ImportState.Done) {
                    OutlinedButton(
                        onClick = { onPreview(url) },
                        enabled = url.isNotBlank(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Amber),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Auto-fill from URL")
                    }
                }

                if (importState is ImportState.Error) {
                    Text(
                        importState.message,
                        color = Error,
                        fontSize = 13.sp
                    )
                }

                // Book title
                OutlinedTextField(
                    value = bookTitle,
                    onValueChange = { bookTitle = it },
                    label = { Text("Book Title", color = OnSurfaceVariant) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = OnBackground,
                        unfocusedTextColor = OnBackground,
                        focusedBorderColor = Amber,
                        unfocusedBorderColor = Border,
                        cursorColor = Amber
                    ),
                    enabled = importState !is ImportState.Importing
                )

                // Chapter range
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = fromChapter,
                        onValueChange = { fromChapter = it },
                        label = { Text("From Ch.", color = OnSurfaceVariant) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = OnBackground,
                            unfocusedTextColor = OnBackground,
                            focusedBorderColor = Amber,
                            unfocusedBorderColor = Border,
                            cursorColor = Amber
                        ),
                        enabled = importState !is ImportState.Importing
                    )
                    OutlinedTextField(
                        value = toChapter,
                        onValueChange = { toChapter = it },
                        label = { Text("To Ch.", color = OnSurfaceVariant) },
                        placeholder = { Text("optional", color = OnSurfaceVariant) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = OnBackground,
                            unfocusedTextColor = OnBackground,
                            focusedBorderColor = Amber,
                            unfocusedBorderColor = Border,
                            cursorColor = Amber
                        ),
                        enabled = importState !is ImportState.Importing
                    )
                }
                Text(
                    "Leave To empty for no upper limit. Leave From empty to start from this URL's chapter.",
                    color = OnSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 14.sp
                )

                // Color picker
                Text("Cover Color", color = OnSurfaceVariant, fontSize = 13.sp)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    COVER_COLORS.forEach { color ->
                        val isSelected = selectedColor == color
                        Box(
                            modifier = Modifier
                                .size(if (isSelected) 34.dp else 28.dp)
                                .clip(CircleShape)
                                .background(Color(color))
                                .clickable(enabled = importState !is ImportState.Importing) {
                                    selectedColor = color
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Text("✓", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Import progress
                if (importState is ImportState.Importing) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Importing: ${importState.fetched} chapters saved",
                            color = Amber,
                            fontSize = 13.sp
                        )
                        Text(
                            importState.currentTitle,
                            color = OnSurfaceVariant,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = Amber,
                            trackColor = SurfaceVariant
                        )
                    }
                }

                if (importState is ImportState.Done) {
                    Text("Import complete!", color = Success, fontWeight = FontWeight.Medium)
                }

                // Action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (importState is ImportState.Importing) {
                        OutlinedButton(
                            onClick = onCancel,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Error),
                            border = ButtonDefaults.outlinedButtonBorder
                        ) {
                            Text("Stop")
                        }
                    } else if (importState is ImportState.Done) {
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Background)
                        ) {
                            Text("Done")
                        }
                    } else {
                        OutlinedButton(
                            onClick = onCancel,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = OnSurfaceVariant)
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                val from = fromChapter.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
                                val to = toChapter.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
                                onStartImport(url, bookTitle, selectedColor, coverImageUrl, from, to)
                            },
                            enabled = bookTitle.isNotBlank() && url.isNotBlank(),
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Background)
                        ) {
                            Text("Start Import")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResumeImportDialog(
    book: Book,
    importState: ImportState,
    onStartResume: (url: String, fromChapter: Int?, toChapter: Int?) -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit
) {
    val nextFrom = (book.endChapterNumber ?: 0) + 1
    var url by remember { mutableStateOf(book.nextImportUrl ?: "") }
    var fromChapter by remember { mutableStateOf(nextFrom.toString()) }
    var toChapter by remember { mutableStateOf("") }
    val scrollState = rememberScrollState()

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "Resume Import",
                    color = OnBackground,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    book.title,
                    color = OnSurfaceVariant,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Next chapter URL", color = OnSurfaceVariant) },
                    placeholder = { Text("https://…", color = OnSurfaceVariant) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = OnBackground,
                        unfocusedTextColor = OnBackground,
                        focusedBorderColor = Amber,
                        unfocusedBorderColor = Border,
                        cursorColor = Amber
                    ),
                    enabled = importState !is ImportState.Importing
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = fromChapter,
                        onValueChange = { fromChapter = it },
                        label = { Text("From Ch.", color = OnSurfaceVariant) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = OnBackground,
                            unfocusedTextColor = OnBackground,
                            focusedBorderColor = Amber,
                            unfocusedBorderColor = Border,
                            cursorColor = Amber
                        ),
                        enabled = importState !is ImportState.Importing
                    )
                    OutlinedTextField(
                        value = toChapter,
                        onValueChange = { toChapter = it },
                        label = { Text("To Ch.", color = OnSurfaceVariant) },
                        placeholder = { Text("optional", color = OnSurfaceVariant) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = OnBackground,
                            unfocusedTextColor = OnBackground,
                            focusedBorderColor = Amber,
                            unfocusedBorderColor = Border,
                            cursorColor = Amber
                        ),
                        enabled = importState !is ImportState.Importing
                    )
                }

                if (importState is ImportState.Importing) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Importing: ${importState.fetched} chapters saved",
                            color = Amber,
                            fontSize = 13.sp
                        )
                        Text(
                            importState.currentTitle,
                            color = OnSurfaceVariant,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = Amber,
                            trackColor = SurfaceVariant
                        )
                    }
                }

                if (importState is ImportState.Error) {
                    Text(importState.message, color = Error, fontSize = 13.sp)
                }

                if (importState is ImportState.Done) {
                    Text("Import complete!", color = Success, fontWeight = FontWeight.Medium)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (importState is ImportState.Importing) {
                        OutlinedButton(
                            onClick = onCancel,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Error),
                            border = ButtonDefaults.outlinedButtonBorder
                        ) {
                            Text("Stop")
                        }
                    } else if (importState is ImportState.Done) {
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Background)
                        ) {
                            Text("Done")
                        }
                    } else {
                        OutlinedButton(
                            onClick = onCancel,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = OnSurfaceVariant)
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                val from = fromChapter.trim().toIntOrNull()
                                val to = toChapter.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
                                onStartResume(url, from, to)
                            },
                            enabled = url.isNotBlank(),
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Background)
                        ) {
                            Text("Resume Import", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

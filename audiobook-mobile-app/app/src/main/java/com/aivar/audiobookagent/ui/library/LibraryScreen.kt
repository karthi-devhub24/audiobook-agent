package com.aivar.audiobookagent.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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

    var showImportDialog by remember { mutableStateOf(false) }
    var bookToDelete by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = Background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Audiobook Library",
                        color = OnBackground,
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Surface
                )
            )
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
        if (books.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "No books yet",
                        color = OnSurfaceVariant,
                        fontSize = 18.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Tap + to import a novel",
                        color = OnSurfaceVariant,
                        fontSize = 14.sp
                    )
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
                items(books, key = { it.book.id }) { bookInfo ->
                    BookCard(
                        bookInfo = bookInfo,
                        onClick = { onOpenBook(bookInfo.book.id) },
                        onDelete = { bookToDelete = bookInfo.book.id }
                    )
                }
            }
        }
    }

    // Delete confirmation dialog
    bookToDelete?.let { bookId ->
        AlertDialog(
            onDismissRequest = { bookToDelete = null },
            containerColor = Surface,
            title = {
                Text("Delete Book", color = OnBackground)
            },
            text = {
                Text("Are you sure you want to delete this book and all its chapters?", color = OnSurface)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteBook(bookId)
                        bookToDelete = null
                    }
                ) {
                    Text("Delete", color = Error)
                }
            },
            dismissButton = {
                TextButton(onClick = { bookToDelete = null }) {
                    Text("Cancel", color = OnSurfaceVariant)
                }
            }
        )
    }

    if (showImportDialog) {
        ImportDialog(
            importState = importState,
            onPreview = { url -> viewModel.previewUrl(url) },
            onStartImport = { url, title, color, from, to ->
                viewModel.createBook(url, title, color, from, to)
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
    onDelete: () -> Unit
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
            // Cover
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .background(coverColor),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = bookInfo.book.title.take(2).uppercase(),
                    color = Color.White,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = bookInfo.book.title,
                    color = OnBackground,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportDialog(
    importState: ImportState,
    onPreview: (String) -> Unit,
    onStartImport: (url: String, title: String, color: Int, fromChapter: Int, toChapter: Int) -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit
) {
    var url by remember { mutableStateOf("") }
    var bookTitle by remember { mutableStateOf("") }
    var fromChapter by remember { mutableStateOf("1") }
    var toChapter by remember { mutableStateOf("50") }
    var selectedColor by remember { mutableIntStateOf(COVER_COLORS[0]) }

    LaunchedEffect(importState) {
        if (importState is ImportState.Preview) {
            bookTitle = importState.suggestedTitle
            fromChapter = importState.detectedChapter.toString()
        }
    }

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

                // Preview button
                if (importState is ImportState.Idle || importState is ImportState.Error) {
                    Button(
                        onClick = { onPreview(url) },
                        enabled = url.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Background),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Preview")
                    }
                }

                if (importState is ImportState.Previewing) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(color = Amber, modifier = Modifier.size(20.dp))
                        Text("Fetching preview...", color = OnSurfaceVariant)
                    }
                }

                if (importState is ImportState.Error) {
                    Text(
                        (importState as ImportState.Error).message,
                        color = Error,
                        fontSize = 13.sp
                    )
                }

                // Show form when preview is ready or done/error after importing
                val showForm = importState is ImportState.Preview ||
                        importState is ImportState.Importing ||
                        importState is ImportState.Done

                if (showForm) {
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

                    // Color picker
                    Text("Cover Color", color = OnSurfaceVariant, fontSize = 13.sp)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                            val state = importState as ImportState.Importing
                            Text(
                                "Importing: ${state.fetched} chapters saved",
                                color = Amber,
                                fontSize = 13.sp
                            )
                            Text(
                                state.currentTitle,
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
                                    val from = fromChapter.toIntOrNull() ?: 1
                                    val to = toChapter.toIntOrNull() ?: 50
                                    onStartImport(url, bookTitle, selectedColor, from, to)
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
}

package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.auth.signOut
import com.example.data.Lesson
import com.example.data.LessonProgress
import com.example.data.MediaType
import com.example.data.Subject
import com.example.data.UiState
import com.example.ui.theme.SuccessGreen
import com.example.util.MediaUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: Class6ViewModel,
    displayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val lessonsState by viewModel.lessonsState.collectAsStateWithLifecycle()
    val filteredLessons by viewModel.filteredLessons.collectAsStateWithLifecycle()
    val progressMap by viewModel.progressMap.collectAsStateWithLifecycle()
    val selectedSubject by viewModel.selectedSubject.collectAsStateWithLifecycle()
    val selectedMediaType by viewModel.selectedMediaType.collectAsStateWithLifecycle()
    val bookmarkedOnly by viewModel.bookmarkedOnly.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    var selectedLessonId by remember { mutableStateOf<String?>(null) }
    var showUploadSheet by remember { mutableStateOf(false) }
    var editingLesson by remember { mutableStateOf<Lesson?>(null) }
    var deleteCandidate by remember { mutableStateOf<Lesson?>(null) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val allLessons = (lessonsState as? UiState.Success)?.data ?: emptyList()
    val activeDetailLesson = selectedLessonId?.let { id -> allLessons.firstOrNull { it.id == id } }

    if (activeDetailLesson != null) {
        LessonDetailScreen(
            lesson = activeDetailLesson,
            progress = progressMap[activeDetailLesson.id],
            isAdmin = viewModel.isAdmin,
            onBack = { selectedLessonId = null },
            onToggleCompleted = { viewModel.toggleCompleted(activeDetailLesson.id) },
            onToggleBookmarked = { viewModel.toggleBookmarked(activeDetailLesson.id) },
            onEdit = {
                editingLesson = activeDetailLesson
                showUploadSheet = true
            },
            onDelete = {
                viewModel.deleteLesson(activeDetailLesson.id) {
                    selectedLessonId = null
                }
            }
        )
    } else {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (viewModel.isAdmin) {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (viewModel.isAdmin) Icons.Filled.AdminPanelSettings else Icons.Filled.School,
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp),
                                        tint = if (viewModel.isAdmin) {
                                            MaterialTheme.colorScheme.onTertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        }
                                    )
                                    Text(
                                        text = if (viewModel.isAdmin) {
                                            stringResource(R.string.admin_mode)
                                        } else {
                                            stringResource(R.string.student_mode)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (viewModel.isAdmin) {
                                            MaterialTheme.colorScheme.onTertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        }
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { viewModel.toggleBookmarkedFilter() },
                            modifier = Modifier.testTag("filter_bookmarked_button")
                        ) {
                            Icon(
                                imageVector = if (bookmarkedOnly) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = "Toggle saved lessons",
                                tint = if (bookmarkedOnly) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = { showSignOutDialog = true },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = stringResource(R.string.sign_out)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            floatingActionButton = {
                if (viewModel.isAdmin) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            editingLesson = null
                            showUploadSheet = true
                        },
                        icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                        text = { Text(stringResource(R.string.add_lesson)) },
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary,
                        modifier = Modifier.testTag("admin_add_lesson_fab")
                    )
                }
            }
        ) { innerPadding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                val columns = if (maxWidth >= 680.dp) 2 else 1

                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier
                        .widthIn(max = 1040.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = if (viewModel.isAdmin) 96.dp else 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item(span = { GridItemSpan(columns) }) {
                        HeroSummaryCard(
                            displayName = displayName,
                            isAdmin = viewModel.isAdmin,
                            totalLessons = allLessons.size,
                            studiedCount = allLessons.count { progressMap[it.id]?.completed == true },
                            onAdminUploadClick = {
                                editingLesson = null
                                showUploadSheet = true
                            }
                        )
                    }

                    item(span = { GridItemSpan(columns) }) {
                        FilterSection(
                            searchQuery = searchQuery,
                            onSearchChange = viewModel::updateSearchQuery,
                            selectedSubject = selectedSubject,
                            onSelectSubject = viewModel::selectSubject,
                            selectedMediaType = selectedMediaType,
                            onSelectMediaType = viewModel::selectMediaType
                        )
                    }

                    when (val state = lessonsState) {
                        is UiState.Loading -> {
                            item(span = { GridItemSpan(columns) }) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            }
                        }

                        is UiState.Error -> {
                            item(span = { GridItemSpan(columns) }) {
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        }

                        is UiState.Success -> {
                            if (filteredLessons.isEmpty()) {
                                item(span = { GridItemSpan(columns) }) {
                                    EmptyLessonsCard(
                                        isAdmin = viewModel.isAdmin,
                                        hasActiveFilters = selectedSubject != null || selectedMediaType != null || bookmarkedOnly || searchQuery.isNotBlank(),
                                        onClearFilters = {
                                            viewModel.selectSubject(null)
                                            viewModel.selectMediaType(null)
                                            if (bookmarkedOnly) viewModel.toggleBookmarkedFilter()
                                            viewModel.updateSearchQuery("")
                                        },
                                        onUploadClick = {
                                            editingLesson = null
                                            showUploadSheet = true
                                        }
                                    )
                                }
                            } else {
                                items(
                                    items = filteredLessons,
                                    key = { it.id }
                                ) { lesson ->
                                    LessonCard(
                                        lesson = lesson,
                                        progress = progressMap[lesson.id],
                                        isAdmin = viewModel.isAdmin,
                                        onOpen = { selectedLessonId = lesson.id },
                                        onToggleBookmark = { viewModel.toggleBookmarked(lesson.id) },
                                        onEdit = {
                                            editingLesson = lesson
                                            showUploadSheet = true
                                        },
                                        onDelete = { deleteCandidate = lesson }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showUploadSheet && viewModel.isAdmin) {
        AdminUploadSheet(
            editingLesson = editingLesson,
            isSaving = isSaving,
            onDismiss = {
                showUploadSheet = false
                editingLesson = null
            },
            onSave = { id, title, desc, subject, chapter, mediaType, mediaUrl, thumbUrl, duration ->
                viewModel.saveLesson(
                    editingLessonId = id,
                    title = title,
                    description = desc,
                    subject = subject,
                    chapterNumber = chapter,
                    mediaType = mediaType,
                    mediaUrl = mediaUrl,
                    thumbnailUrl = thumbUrl,
                    durationMinutes = duration,
                    onSuccess = {
                        showUploadSheet = false
                        editingLesson = null
                    }
                )
            }
        )
    }

    val pendingDelete = deleteCandidate
    if (pendingDelete != null && viewModel.isAdmin) {
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Delete Lesson?") },
            text = { Text("Remove \"${pendingDelete.title}\" from Class 6 Hub?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val targetId = pendingDelete.id
                        deleteCandidate = null
                        viewModel.deleteLesson(targetId)
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text(stringResource(R.string.sign_out)) },
            text = {
                Text("Signed in as ${viewModel.userEmail}. Do you want to sign out?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutDialog = false
                        signOut(credentialManager, scope)
                    }
                ) {
                    Text(stringResource(R.string.sign_out))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun HeroSummaryCard(
    displayName: String,
    isAdmin: Boolean,
    totalLessons: Int,
    studiedCount: Int,
    onAdminUploadClick: () -> Unit
) {
    val firstName = displayName.substringBefore(" ").ifBlank { "Learner" }
    val progressRatio = if (totalLessons > 0) studiedCount.toFloat() / totalLessons.toFloat() else 0f

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_class6_hero),
                contentDescription = null,
                modifier = Modifier
                    .matchParentSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xEA122546),
                                Color(0xBF1A3863)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isAdmin) "Welcome, Admin $firstName" else "Hello, $firstName!",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isAdmin) {
                        "Upload Class 6 videos and photo notes. Students can watch & learn but cannot upload."
                    } else {
                        "Explore Class 6 video lectures and photo study notes curated by your teacher."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.9f)
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (totalLessons == 0) "Waiting for first lesson" else "$studiedCount of $totalLessons lessons studied",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                        Text(
                            text = "${(progressRatio * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFFFD18A),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progressRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(50)),
                        color = Color(0xFFF4A261),
                        trackColor = Color.White.copy(alpha = 0.25f)
                    )
                }

                AnimatedVisibility(visible = isAdmin) {
                    Button(
                        onClick = onAdminUploadClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("hero_admin_upload_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Upload Video / Photo")
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterSection(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    selectedSubject: Subject?,
    onSelectSubject: (Subject?) -> Unit,
    selectedMediaType: MediaType?,
    onSelectMediaType: (MediaType?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search Class 6 chapters, topics...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("lesson_search_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedSubject == null,
                onClick = { onSelectSubject(null) },
                label = { Text("All Subjects") }
            )
            Subject.entries.forEach { subject ->
                FilterChip(
                    selected = selectedSubject == subject,
                    onClick = {
                        onSelectSubject(if (selectedSubject == subject) null else subject)
                    },
                    label = { Text(subject.shortLabel) }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedMediaType == null,
                onClick = { onSelectMediaType(null) },
                label = { Text("All Media") }
            )
            FilterChip(
                selected = selectedMediaType == MediaType.VIDEO,
                onClick = {
                    onSelectMediaType(if (selectedMediaType == MediaType.VIDEO) null else MediaType.VIDEO)
                },
                leadingIcon = {
                    Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = { Text("Videos") }
            )
            FilterChip(
                selected = selectedMediaType == MediaType.PHOTO,
                onClick = {
                    onSelectMediaType(if (selectedMediaType == MediaType.PHOTO) null else MediaType.PHOTO)
                },
                leadingIcon = {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = { Text("Photos & Notes") }
            )
        }
    }
}

@Composable
private fun LessonCard(
    lesson: Lesson,
    progress: LessonProgress?,
    isAdmin: Boolean,
    onOpen: () -> Unit,
    onToggleBookmark: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val subject = lesson.subjectEnum
    val isVideo = lesson.mediaTypeEnum == MediaType.VIDEO
    val isCompleted = progress?.completed == true
    val isBookmarked = progress?.bookmarked == true
    val thumbModel = remember(lesson.id, lesson.thumbnailUrl, lesson.mediaUrl) {
        MediaUtils.resolveCardThumbnailModel(lesson)
    }
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onOpen)
            .testTag("lesson_card_${lesson.id}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
                    .background(subject.accentColor.copy(alpha = 0.14f))
            ) {
                if (thumbModel != null) {
                    AsyncImage(
                        model = thumbModel,
                        contentDescription = lesson.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isVideo) Icons.Filled.Videocam else Icons.Filled.PhotoLibrary,
                            contentDescription = null,
                            tint = subject.accentColor,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                }

                if (isVideo) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.62f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Play video",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                // Top badges
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = subject.accentColor
                    ) {
                        Text(
                            text = "${subject.shortLabel} • Ch ${lesson.chapterNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.68f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isVideo) Icons.Filled.Videocam else Icons.Filled.PhotoLibrary,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (isVideo && (lesson.durationMinutes ?: 0L) > 0L) {
                                    "${lesson.durationMinutes}m"
                                } else {
                                    lesson.mediaTypeEnum.displayName
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }

                if (isCompleted) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = SuccessGreen,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = "Studied",
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Studied",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = lesson.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (lesson.description.isNotBlank()) {
                        Text(
                            text = lesson.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onToggleBookmark,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                        contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark lesson",
                        tint = if (isBookmarked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (isAdmin) {
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "Admin lesson options"
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Edit Lesson") },
                                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onEdit()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onDelete()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLessonsCard(
    isAdmin: Boolean,
    hasActiveFilters: Boolean,
    onClearFilters: () -> Unit,
    onUploadClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_lessons),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Fit
            )
            Text(
                text = if (hasActiveFilters) "No matching Class 6 lessons" else stringResource(R.string.no_lessons_yet),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Text(
                text = when {
                    hasActiveFilters -> "Try clearing your subject or search filter."
                    isAdmin -> "Tap \"Add Lesson\" below to upload your first Class 6 video lecture or photo study note."
                    else -> "Your Class 6 Admin teacher hasn't uploaded lessons here yet. Check back soon!"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (hasActiveFilters) {
                TextButton(onClick = onClearFilters) {
                    Text("Show All Lessons")
                }
            } else if (isAdmin) {
                Button(onClick = onUploadClick) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Upload First Lesson")
                }
            }
        }
    }
}

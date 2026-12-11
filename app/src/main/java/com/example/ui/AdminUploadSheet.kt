package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.Lesson
import com.example.data.MediaType
import com.example.data.Subject
import com.example.util.MediaUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminUploadSheet(
    editingLesson: Lesson?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        editingLessonId: String?,
        title: String,
        description: String,
        subject: Subject,
        chapterNumber: Long,
        mediaType: MediaType,
        mediaUrl: String,
        thumbnailUrl: String?,
        durationMinutes: Long?
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var mediaType by remember(editingLesson) {
        mutableStateOf(editingLesson?.mediaTypeEnum ?: MediaType.VIDEO)
    }
    var selectedSubject by remember(editingLesson) {
        mutableStateOf(editingLesson?.subjectEnum ?: Subject.MATHEMATICS)
    }
    var chapterText by remember(editingLesson) {
        mutableStateOf((editingLesson?.chapterNumber ?: 1L).toString())
    }
    var title by remember(editingLesson) { mutableStateOf(editingLesson?.title ?: "") }
    var description by remember(editingLesson) { mutableStateOf(editingLesson?.description ?: "") }
    var mediaUrl by remember(editingLesson) { mutableStateOf(editingLesson?.mediaUrl ?: "") }
    var thumbnailUrl by remember(editingLesson) { mutableStateOf(editingLesson?.thumbnailUrl ?: "") }
    var durationText by remember(editingLesson) {
        mutableStateOf(editingLesson?.durationMinutes?.toString() ?: "")
    }

    var isProcessingMedia by remember { mutableStateOf(false) }
    var mediaNotice by remember { mutableStateOf<String?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessingMedia = true
            mediaNotice = null
            validationError = null
            MediaUtils.compressPhotoToDataUri(context, uri)
                .onSuccess { dataUri ->
                    mediaUrl = dataUri
                    mediaNotice = "Photo ready to publish for Class 6 students."
                }
                .onFailure { err ->
                    validationError = err.localizedMessage ?: "Failed to process selected photo."
                }
            isProcessingMedia = false
        }
    }

    val thumbnailPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessingMedia = true
            mediaNotice = null
            MediaUtils.compressPhotoToDataUri(context, uri)
                .onSuccess { dataUri ->
                    thumbnailUrl = dataUri
                    mediaNotice = "Video thumbnail attached."
                }
                .onFailure { err ->
                    validationError = err.localizedMessage ?: "Failed to process thumbnail."
                }
            isProcessingMedia = false
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessingMedia = true
            mediaNotice = null
            validationError = null
            MediaUtils.processPickedVideo(context, uri)
                .onSuccess { result ->
                    if (!result.thumbnailDataUri.isNullOrBlank()) {
                        thumbnailUrl = result.thumbnailDataUri
                    }
                    if (result.dataUri != null) {
                        mediaUrl = result.dataUri
                        mediaNotice = "Short video clip (${result.fileSizeBytes / 1024} KB) attached!"
                    } else if (result.tooLargeForCloudDoc) {
                        val sizeMb = String.format("%.1f", result.fileSizeBytes / (1024.0 * 1024.0))
                        mediaNotice = "Video is $sizeMb MB. Cloud documents hold up to 900 KB, so we extracted the thumbnail — please paste a YouTube, Google Drive, or MP4 link below."
                    }
                }
                .onFailure { err ->
                    validationError = err.localizedMessage ?: "Failed to read selected video."
                }
            isProcessingMedia = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (editingLesson == null) "Upload Class 6 Lesson" else "Edit Lesson",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Admin-only publishing • Visible to all Class 6 students",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { if (!isSaving) onDismiss() }) {
                    Icon(Icons.Filled.Close, contentDescription = "Close upload sheet")
                }
            }

            // Video vs Photo selector
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                MediaType.entries.forEachIndexed { index, type ->
                    SegmentedButton(
                        selected = mediaType == type,
                        onClick = {
                            if (mediaType != type) {
                                mediaType = type
                                mediaNotice = null
                                validationError = null
                                if (editingLesson == null) {
                                    mediaUrl = ""
                                }
                            }
                        },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = MediaType.entries.size
                        ),
                        icon = {
                            Icon(
                                imageVector = if (type == MediaType.VIDEO) Icons.Filled.Videocam else Icons.Filled.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("media_type_${type.name.lowercase()}")
                    ) {
                        Text(if (type == MediaType.VIDEO) "Video Lesson" else "Photo / Notes")
                    }
                }
            }

            // Subject Chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Subject",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Subject.entries.forEach { subject ->
                        FilterChip(
                            selected = selectedSubject == subject,
                            onClick = { selectedSubject = subject },
                            label = { Text(subject.displayName) }
                        )
                    }
                }
            }

            // Title & Chapter Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text("Lesson Title *") },
                    placeholder = { Text("e.g. Fractions Explained") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("upload_title_input")
                )
                OutlinedTextField(
                    value = chapterText,
                    onValueChange = { input ->
                        if (input.all { it.isDigit() } && input.length <= 2) {
                            chapterText = input
                        }
                    },
                    label = { Text("Ch #") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .width(86.dp)
                        .testTag("upload_chapter_input")
                )
            }

            OutlinedTextField(
                value = description,
                onValueChange = { if (it.length <= 1000) description = it },
                label = { Text("Study Notes / Summary") },
                placeholder = { Text("Key points for Class 6 students...") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("upload_description_input")
            )

            // Media Input Section
            if (mediaType == MediaType.PHOTO) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isProcessingMedia && !isSaving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pick_photo_button")
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (mediaUrl.startsWith("data:image/")) "Change Selected Photo" else "Pick Photo from Gallery")
                        }

                        if (mediaUrl.startsWith("data:image/")) {
                            val previewModel = remember(mediaUrl) { MediaUtils.decodeImageModel(mediaUrl) }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                            ) {
                                AsyncImage(
                                    model = previewModel,
                                    contentDescription = "Selected photo preview",
                                    modifier = Modifier.fillMaxWidth().height(160.dp),
                                    contentScale = ContentScale.Crop
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                        Text("Photo Ready", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = mediaUrl,
                                onValueChange = { mediaUrl = it },
                                label = { Text("Or Paste Photo URL (https://...)") },
                                leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("upload_media_url_input")
                            )
                        }
                    }
                }
            } else {
                // VIDEO section
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = if (mediaUrl.startsWith("data:video/")) "[Short video clip attached from device]" else mediaUrl,
                            onValueChange = { mediaUrl = it },
                            enabled = !mediaUrl.startsWith("data:video/"),
                            label = { Text("Video Link (YouTube, Drive, or MP4 URL) *") },
                            placeholder = { Text("https://youtube.com/watch?v=...") },
                            leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                            trailingIcon = {
                                if (mediaUrl.isNotEmpty()) {
                                    IconButton(onClick = { mediaUrl = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear video link")
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("upload_media_url_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    videoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                enabled = !isProcessingMedia && !isSaving,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pick_video_button")
                            ) {
                                Icon(Icons.Filled.VideoFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Pick Clip", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    thumbnailPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = !isProcessingMedia && !isSaving,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pick_thumbnail_button")
                            ) {
                                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Thumbnail", maxLines = 1)
                            }
                        }

                        OutlinedTextField(
                            value = durationText,
                            onValueChange = { input ->
                                if (input.all { it.isDigit() } && input.length <= 3) {
                                    durationText = input
                                }
                            },
                            label = { Text("Duration (minutes, optional)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (thumbnailUrl.isNotBlank()) {
                            val thumbModel = remember(thumbnailUrl) { MediaUtils.decodeImageModel(thumbnailUrl) }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(8.dp)
                            ) {
                                AsyncImage(
                                    model = thumbModel,
                                    contentDescription = "Video thumbnail preview",
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Text(
                                    text = "Custom thumbnail attached",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "Remove",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier
                                        .clickable { thumbnailUrl = "" }
                                        .padding(8.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (isProcessingMedia) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("Preparing media...", style = MaterialTheme.typography.bodySmall)
                }
            }

            if (mediaNotice != null) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = mediaNotice!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (validationError != null) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val ch = chapterText.toLongOrNull() ?: 0L
                    val dur = durationText.toLongOrNull()
                    when {
                        cleanTitle.length < 3 -> validationError = "Please enter a title (at least 3 characters)."
                        ch !in 1L..50L -> validationError = "Chapter number must be between 1 and 50."
                        mediaUrl.isBlank() -> validationError = if (mediaType == MediaType.PHOTO) {
                            "Please pick a photo from gallery or paste an image URL."
                        } else {
                            "Please paste a video link or pick a short video clip."
                        }
                        dur != null && dur !in 0L..300L -> validationError = "Duration must be between 0 and 300 minutes."
                        else -> {
                            validationError = null
                            onSave(
                                editingLesson?.id,
                                cleanTitle,
                                description.trim(),
                                selectedSubject,
                                ch,
                                mediaType,
                                mediaUrl.trim(),
                                thumbnailUrl.trim().takeIf { it.isNotEmpty() },
                                dur
                            )
                        }
                    }
                },
                enabled = !isSaving && !isProcessingMedia,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("upload_submit_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Publishing...")
                } else {
                    Text(
                        text = if (editingLesson == null) "Publish for Class 6" else "Save Changes",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

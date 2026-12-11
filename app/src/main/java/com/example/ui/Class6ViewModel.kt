package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Class6Repository
import com.example.data.Lesson
import com.example.data.LessonProgress
import com.example.data.MediaType
import com.example.data.Subject
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class Class6ViewModel(
    private val repository: Class6Repository,
    private val currentUserId: String,
    private val displayName: String,
    val userEmail: String
) : ViewModel() {

    val isAdmin: Boolean = repository.isCurrentUserAdmin()

    private val _selectedSubject = MutableStateFlow<Subject?>(null)
    val selectedSubject: StateFlow<Subject?> = _selectedSubject.asStateFlow()

    private val _selectedMediaType = MutableStateFlow<MediaType?>(null)
    val selectedMediaType: StateFlow<MediaType?> = _selectedMediaType.asStateFlow()

    private val _bookmarkedOnly = MutableStateFlow(false)
    val bookmarkedOnly: StateFlow<Boolean> = _bookmarkedOnly.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    val lessonsState: StateFlow<UiState<List<Lesson>>> = repository.observeLessons()
        .map<List<Lesson>, UiState<List<Lesson>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing Class 6 lessons", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Unable to load Class 6 lessons"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val progressMap: StateFlow<Map<String, LessonProgress>> = repository.observeProgress(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing student progress", firestoreError ?: error)
            emit(emptyMap())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyMap()
        )

    val filteredLessons: StateFlow<List<Lesson>> = combine(
        lessonsState,
        progressMap,
        selectedSubject,
        selectedMediaType,
        bookmarkedOnly,
        searchQuery
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val state = values[0] as UiState<List<Lesson>>
        @Suppress("UNCHECKED_CAST")
        val progress = values[1] as Map<String, LessonProgress>
        val subjectFilter = values[2] as Subject?
        val mediaFilter = values[3] as MediaType?
        val onlyBookmarked = values[4] as Boolean
        val query = (values[5] as String).trim().lowercase()

        val list = (state as? UiState.Success)?.data ?: emptyList()
        list.filter { lesson ->
            val matchesSubject = subjectFilter == null || lesson.subjectEnum == subjectFilter
            val matchesMedia = mediaFilter == null || lesson.mediaTypeEnum == mediaFilter
            val matchesBookmark = !onlyBookmarked || (progress[lesson.id]?.bookmarked == true)
            val matchesQuery = query.isEmpty() ||
                lesson.title.lowercase().contains(query) ||
                lesson.description.lowercase().contains(query) ||
                lesson.subjectEnum.displayName.lowercase().contains(query) ||
                "chapter ${lesson.chapterNumber}".contains(query)
            matchesSubject && matchesMedia && matchesBookmark && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    init {
        viewModelScope.launch {
            repository.syncUserProfile(currentUserId, displayName)
        }
    }

    fun selectSubject(subject: Subject?) {
        _selectedSubject.value = subject
    }

    fun selectMediaType(mediaType: MediaType?) {
        _selectedMediaType.value = mediaType
    }

    fun toggleBookmarkedFilter() {
        _bookmarkedOnly.value = !_bookmarkedOnly.value
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun saveLesson(
        editingLessonId: String?,
        title: String,
        description: String,
        subject: Subject,
        chapterNumber: Long,
        mediaType: MediaType,
        mediaUrl: String,
        thumbnailUrl: String?,
        durationMinutes: Long?,
        onSuccess: () -> Unit
    ) {
        if (!isAdmin) {
            _snackbarMessage.value = "Only the Class 6 Admin can add or edit lessons."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (editingLessonId == null) {
                repository.createLesson(
                    title = title,
                    description = description,
                    subject = subject,
                    chapterNumber = chapterNumber,
                    mediaType = mediaType,
                    mediaUrl = mediaUrl,
                    thumbnailUrl = thumbnailUrl,
                    durationMinutes = durationMinutes
                ).map { Unit }
            } else {
                repository.updateLesson(
                    lessonId = editingLessonId,
                    title = title,
                    description = description,
                    subject = subject,
                    chapterNumber = chapterNumber,
                    mediaType = mediaType,
                    mediaUrl = mediaUrl,
                    thumbnailUrl = thumbnailUrl,
                    durationMinutes = durationMinutes
                )
            }
            _isSaving.value = false
            result.onSuccess {
                _snackbarMessage.value = if (editingLessonId == null) {
                    "Lesson published for Class 6!"
                } else {
                    "Lesson updated!"
                }
                onSuccess()
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Failed to save lesson."
            }
        }
    }

    fun deleteLesson(lessonId: String, onSuccess: () -> Unit = {}) {
        if (!isAdmin) {
            _snackbarMessage.value = "Only the Class 6 Admin can delete lessons."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteLesson(lessonId)
            _isSaving.value = false
            result.onSuccess {
                _snackbarMessage.value = "Lesson deleted."
                onSuccess()
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Failed to delete lesson."
            }
        }
    }

    fun toggleCompleted(lessonId: String) {
        val current = progressMap.value[lessonId]
        val nextCompleted = !(current?.completed ?: false)
        val bookmarked = current?.bookmarked ?: false
        viewModelScope.launch {
            repository.updateLessonProgress(currentUserId, lessonId, nextCompleted, bookmarked)
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Could not update progress."
                }
        }
    }

    fun toggleBookmarked(lessonId: String) {
        val current = progressMap.value[lessonId]
        val completed = current?.completed ?: false
        val nextBookmarked = !(current?.bookmarked ?: false)
        viewModelScope.launch {
            repository.updateLessonProgress(currentUserId, lessonId, completed, nextBookmarked)
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Could not update bookmark."
                }
        }
    }

    private companion object {
        const val TAG = "Class6VM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}

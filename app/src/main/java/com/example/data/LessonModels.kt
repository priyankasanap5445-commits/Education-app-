package com.example.data

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.SubjectComputerColor
import com.example.ui.theme.SubjectEnglishColor
import com.example.ui.theme.SubjectHindiColor
import com.example.ui.theme.SubjectMathColor
import com.example.ui.theme.SubjectScienceColor
import com.example.ui.theme.SubjectSocialColor
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val ADMIN_EMAIL = "priyankasanap5445@gmail.com"
const val GRADE_CLASS_6 = "CLASS_6"

enum class Subject(
    val displayName: String,
    val shortLabel: String,
    val accentColor: Color
) {
    MATHEMATICS("Mathematics", "Maths", SubjectMathColor),
    SCIENCE("Science", "Science", SubjectScienceColor),
    ENGLISH("English", "English", SubjectEnglishColor),
    SOCIAL_STUDIES("Social Studies", "SST", SubjectSocialColor),
    HINDI("Hindi", "Hindi", SubjectHindiColor),
    COMPUTER("Computer", "Computer", SubjectComputerColor);

    companion object {
        fun fromRaw(raw: String?): Subject =
            entries.firstOrNull { it.name == raw } ?: MATHEMATICS
    }
}

enum class MediaType(val displayName: String) {
    VIDEO("Video"),
    PHOTO("Photo");

    companion object {
        fun fromRaw(raw: String?): MediaType =
            entries.firstOrNull { it.name == raw } ?: VIDEO
    }
}

@Keep
@IgnoreExtraProperties
data class Lesson(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val subject: String = Subject.MATHEMATICS.name,
    val chapterNumber: Long = 1L,
    val mediaType: String = MediaType.VIDEO.name,
    val mediaUrl: String = "",
    val thumbnailUrl: String? = null,
    val durationMinutes: Long? = null,
    val grade: String = GRADE_CLASS_6,
    val published: Boolean = true,
    val authorId: String = "",
    val authorName: String = "Class 6 Admin",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val subjectEnum: Subject get() = Subject.fromRaw(subject)
    val mediaTypeEnum: MediaType get() = MediaType.fromRaw(mediaType)
}

@Keep
@IgnoreExtraProperties
data class LessonProgress(
    @DocumentId val id: String = "",
    val lessonId: String = "",
    val completed: Boolean = false,
    val bookmarked: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

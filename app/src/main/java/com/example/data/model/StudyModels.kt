package com.example.data.model

data class Course(
    val id: String,
    val title: String,
    val instructor: String,
    val instructorRole: String,
    val category: String,
    val rating: Float,
    val studentCount: Int,
    val totalHours: String,
    val lessonsCount: Int,
    val progressPercent: Int,
    val description: String,
    val modules: List<CourseModule>,
    val tags: List<String>
)

data class CourseModule(
    val id: String,
    val title: String,
    val lessons: List<Lesson>
)

data class Lesson(
    val id: String,
    val title: String,
    val duration: String,
    val isCompleted: Boolean,
    val summary: String,
    val keyTakeaways: List<String>
)

data class StudyRoom(
    val id: String,
    val name: String,
    val topic: String,
    val category: String,
    val onlineCount: Int,
    val ambientSound: String,
    val tags: List<String>,
    val participants: List<RoomParticipant>,
    val messages: List<RoomMessage>
)

data class RoomParticipant(
    val id: String,
    val name: String,
    val avatarInitials: String,
    val status: String,
    val focusMinutes: Int,
    val isMicOn: Boolean = false
)

data class RoomMessage(
    val id: String,
    val senderName: String,
    val message: String,
    val timestamp: String,
    val isSystem: Boolean = false
)

data class FlashcardDeck(
    val id: String,
    val title: String,
    val category: String,
    val cardCount: Int,
    val masteredCount: Int,
    val cards: List<Flashcard>
)

data class Flashcard(
    val id: String,
    val front: String,
    val back: String,
    val explanation: String = "",
    var isMastered: Boolean = false
)

data class Quiz(
    val id: String,
    val title: String,
    val subject: String,
    val timeLimitMinutes: Int,
    val questions: List<QuizQuestion>
)

data class QuizQuestion(
    val id: String,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class StudyNote(
    val id: String,
    val title: String,
    val subject: String,
    val content: String,
    val tags: List<String>,
    val updatedAt: String,
    val isPinned: Boolean = false
)

data class LeaderboardUser(
    val rank: Int,
    val name: String,
    val avatarInitials: String,
    val studyHoursThisWeek: Float,
    val xp: Int,
    val streakDays: Int,
    val isCurrentUser: Boolean = false
)

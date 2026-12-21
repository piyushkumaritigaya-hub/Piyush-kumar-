package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.*
import com.example.data.repository.StudyRepository
import com.example.util.ProfilePhotoStorage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class AppTab {
    EXPLORE,
    ROOMS,
    FLASHCARDS,
    QUIZ,
    TIMER,
    NOTES,
    PROFILE
}

enum class TimerMode(val title: String, val defaultMinutes: Int) {
    POMODORO("Pomodoro", 25),
    DEEP_FOCUS("Deep Focus", 50),
    SHORT_BREAK("Short Break", 5),
    LONG_BREAK("Long Break", 15)
}

data class QuizSessionState(
    val quiz: Quiz,
    val currentQuestionIndex: Int = 0,
    val selectedAnswers: Map<Int, Int> = emptyMap(), // questionIndex -> optionIndex
    val isSubmitted: Boolean = false,
    val score: Int = 0
)

data class FlashcardStudyState(
    val deck: FlashcardDeck,
    val currentIndex: Int = 0,
    val isFlipped: Boolean = false,
    val masteredInSession: Set<String> = emptySet(),
    val reviewLaterInSession: Set<String> = emptySet(),
    val isCompleted: Boolean = false
)

data class AiMessage(
    val query: String,
    val response: String,
    val timestamp: Long = System.currentTimeMillis()
)

class StudyViewModel(
    private val repository: StudyRepository = StudyRepository()
) : ViewModel() {

    // Navigation
    private val _currentTab = MutableStateFlow(AppTab.EXPLORE)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    // Data streams
    val courses = repository.courses
    val studyRooms = repository.studyRooms
    val flashcardDecks = repository.flashcardDecks
    val quizzes = repository.quizzes
    val notes = repository.notes
    val leaderboard = repository.leaderboard
    val todayFocusMinutes = repository.todayFocusMinutes
    val currentStreak = repository.currentStreak
    val totalXp = repository.totalXp

    // User profile photo (stored locally in app internal storage)
    private val _profilePhoto = MutableStateFlow<ImageBitmap?>(null)
    val profilePhoto: StateFlow<ImageBitmap?> = _profilePhoto.asStateFlow()
    private var profilePhotoLoaded = false

    // Search and filters
    private val _courseSearchQuery = MutableStateFlow("")
    val courseSearchQuery: StateFlow<String> = _courseSearchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    val filteredCourses: StateFlow<List<Course>> = combine(
        courses,
        _courseSearchQuery,
        _selectedCategory
    ) { list, query, category ->
        list.filter { course ->
            val matchesCategory = category == "All" || course.category.equals(category, ignoreCase = true)
            val matchesQuery = query.isBlank() ||
                    course.title.contains(query, ignoreCase = true) ||
                    course.description.contains(query, ignoreCase = true) ||
                    course.instructor.contains(query, ignoreCase = true) ||
                    course.tags.any { it.contains(query, ignoreCase = true) }
            matchesCategory && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Course Detail
    private val _selectedCourse = MutableStateFlow<Course?>(null)
    val selectedCourse: StateFlow<Course?> = _selectedCourse.asStateFlow()

    private val _activeLesson = MutableStateFlow<Lesson?>(null)
    val activeLesson: StateFlow<Lesson?> = _activeLesson.asStateFlow()

    private val _isPlayingSimulatedVideo = MutableStateFlow(false)
    val isPlayingSimulatedVideo: StateFlow<Boolean> = _isPlayingSimulatedVideo.asStateFlow()

    private val _videoProgress = MutableStateFlow(0.35f)
    val videoProgress: StateFlow<Float> = _videoProgress.asStateFlow()

    // Study Room Detail
    private val _selectedRoom = MutableStateFlow<StudyRoom?>(null)
    val selectedRoom: StateFlow<StudyRoom?> = _selectedRoom.asStateFlow()

    private val _activeAmbientSound = MutableStateFlow("Rain & Lofi")
    val activeAmbientSound: StateFlow<String> = _activeAmbientSound.asStateFlow()

    private val _isAmbientPlaying = MutableStateFlow(false)
    val isAmbientPlaying: StateFlow<Boolean> = _isAmbientPlaying.asStateFlow()

    // Flashcard Study Session & Management
    private val _flashcardSession = MutableStateFlow<FlashcardStudyState?>(null)
    val flashcardSession: StateFlow<FlashcardStudyState?> = _flashcardSession.asStateFlow()

    private val _managingDeckId = MutableStateFlow<String?>(null)
    val managingDeckId: StateFlow<String?> = _managingDeckId.asStateFlow()

    val managingDeck: StateFlow<FlashcardDeck?> = combine(
        flashcardDecks,
        _managingDeckId
    ) { decks, id ->
        decks.firstOrNull { it.id == id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _deckSearchQuery = MutableStateFlow("")
    val deckSearchQuery: StateFlow<String> = _deckSearchQuery.asStateFlow()

    private val _deckCategoryFilter = MutableStateFlow("All")
    val deckCategoryFilter: StateFlow<String> = _deckCategoryFilter.asStateFlow()

    val filteredDecks: StateFlow<List<FlashcardDeck>> = combine(
        flashcardDecks,
        _deckSearchQuery,
        _deckCategoryFilter
    ) { list, query, category ->
        list.filter { deck ->
            val matchesCategory = category == "All" || deck.category.equals(category, ignoreCase = true)
            val matchesQuery = query.isBlank() ||
                    deck.title.contains(query, ignoreCase = true) ||
                    deck.category.contains(query, ignoreCase = true) ||
                    deck.cards.any { card ->
                        card.front.contains(query, ignoreCase = true) ||
                        card.back.contains(query, ignoreCase = true) ||
                        card.explanation.contains(query, ignoreCase = true)
                    }
            matchesCategory && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Quiz Session
    private val _quizSession = MutableStateFlow<QuizSessionState?>(null)
    val quizSession: StateFlow<QuizSessionState?> = _quizSession.asStateFlow()

    // Timer State
    private val _timerMode = MutableStateFlow(TimerMode.POMODORO)
    val timerMode: StateFlow<TimerMode> = _timerMode.asStateFlow()

    private val _timerSecondsLeft = MutableStateFlow(25 * 60)
    val timerSecondsLeft: StateFlow<Int> = _timerSecondsLeft.asStateFlow()

    private val _isTimerRunning = MutableStateFlow(false)
    val isTimerRunning: StateFlow<Boolean> = _isTimerRunning.asStateFlow()

    private var timerJob: Job? = null

    // AI Study Companion
    private val _aiHistory = MutableStateFlow<List<AiMessage>>(
        listOf(
            AiMessage(
                query = "What is the fastest way to learn with Spaced Repetition?",
                response = "🧠 **Spaced Repetition Mastery:**\nReview information at gradually expanding intervals right when retrieval requires effort. Focus on **Active Recall** (testing yourself before flipping the card) rather than passive rereading!"
            )
        )
    )
    val aiHistory: StateFlow<List<AiMessage>> = _aiHistory.asStateFlow()

    private val _isAiLoading = MutableStateFlow(false)
    val isAiLoading: StateFlow<Boolean> = _isAiLoading.asStateFlow()

    fun navigateToTab(tab: AppTab) {
        _currentTab.value = tab
    }

    fun setCourseSearchQuery(query: String) {
        _courseSearchQuery.value = query
    }

    fun setSelectedCategory(category: String) {
        _selectedCategory.value = category
    }

    fun openCourse(course: Course) {
        _selectedCourse.value = course
        val firstLesson = course.modules.firstOrNull()?.lessons?.firstOrNull()
        _activeLesson.value = firstLesson
        _isPlayingSimulatedVideo.value = false
        _videoProgress.value = 0.2f
    }

    fun closeCourse() {
        _selectedCourse.value = null
        _activeLesson.value = null
        _isPlayingSimulatedVideo.value = false
    }

    fun selectLesson(lesson: Lesson) {
        _activeLesson.value = lesson
        _isPlayingSimulatedVideo.value = true
        _videoProgress.value = 0.05f
    }

    fun toggleVideoPlay() {
        _isPlayingSimulatedVideo.value = !_isPlayingSimulatedVideo.value
    }

    fun markCurrentLessonComplete() {
        val course = _selectedCourse.value ?: return
        val lesson = _activeLesson.value ?: return
        repository.completeLesson(course.id, lesson.id)
        // Refresh selected course reference
        _selectedCourse.value = repository.courses.value.firstOrNull { it.id == course.id }
    }

    // Room actions
    fun openRoom(room: StudyRoom) {
        _selectedRoom.value = room
        _activeAmbientSound.value = room.ambientSound
        _isAmbientPlaying.value = true
    }

    fun closeRoom() {
        _selectedRoom.value = null
        _isAmbientPlaying.value = false
    }

    fun sendRoomMessage(message: String) {
        val room = _selectedRoom.value ?: return
        if (message.isBlank()) return
        repository.sendRoomMessage(room.id, message)
        _selectedRoom.value = repository.studyRooms.value.firstOrNull { it.id == room.id }
    }

    fun toggleAmbientSound() {
        _isAmbientPlaying.value = !_isAmbientPlaying.value
    }

    fun setAmbientSound(soundName: String) {
        _activeAmbientSound.value = soundName
        _isAmbientPlaying.value = true
    }

    // Flashcards
    fun startFlashcardSession(deck: FlashcardDeck) {
        _flashcardSession.value = FlashcardStudyState(
            deck = deck,
            currentIndex = 0,
            isFlipped = false
        )
    }

    fun flipFlashcard() {
        val session = _flashcardSession.value ?: return
        _flashcardSession.value = session.copy(isFlipped = !session.isFlipped)
    }

    fun rateCard(mastered: Boolean) {
        val session = _flashcardSession.value ?: return
        val currentCard = session.deck.cards.getOrNull(session.currentIndex) ?: return

        repository.updateCardMastery(session.deck.id, currentCard.id, mastered)

        val updatedMastered = if (mastered) session.masteredInSession + currentCard.id else session.masteredInSession
        val updatedReviewLater = if (!mastered) session.reviewLaterInSession + currentCard.id else session.reviewLaterInSession

        if (session.currentIndex + 1 < session.deck.cards.size) {
            _flashcardSession.value = session.copy(
                currentIndex = session.currentIndex + 1,
                isFlipped = false,
                masteredInSession = updatedMastered,
                reviewLaterInSession = updatedReviewLater
            )
        } else {
            _flashcardSession.value = session.copy(
                isCompleted = true,
                masteredInSession = updatedMastered,
                reviewLaterInSession = updatedReviewLater
            )
        }
    }

    fun closeFlashcardSession() {
        _flashcardSession.value = null
    }

    fun openDeckManager(deckId: String) {
        _managingDeckId.value = deckId
    }

    fun closeDeckManager() {
        _managingDeckId.value = null
    }

    fun setDeckSearchQuery(query: String) {
        _deckSearchQuery.value = query
    }

    fun setDeckCategoryFilter(category: String) {
        _deckCategoryFilter.value = category
    }

    fun addCustomDeck(title: String, category: String, cards: List<Flashcard> = emptyList()) {
        repository.addCustomDeck(title, category, cards)
    }

    fun editDeck(deckId: String, title: String, category: String) {
        repository.editDeck(deckId, title, category)
    }

    fun deleteDeck(deckId: String) {
        if (_managingDeckId.value == deckId) {
            _managingDeckId.value = null
        }
        repository.deleteDeck(deckId)
    }

    fun addCardToDeck(deckId: String, front: String, back: String, explanation: String = "") {
        repository.addCardToDeck(deckId, front, back, explanation)
    }

    fun editCard(deckId: String, cardId: String, front: String, back: String, explanation: String = "") {
        repository.editCard(deckId, cardId, front, back, explanation)
    }

    fun deleteCard(deckId: String, cardId: String) {
        repository.deleteCard(deckId, cardId)
    }

    fun resetDeckProgress(deckId: String) {
        repository.resetDeckProgress(deckId)
    }

    // Quiz Session
    fun startQuiz(quiz: Quiz) {
        _quizSession.value = QuizSessionState(quiz = quiz)
    }

    fun selectQuizAnswer(optionIndex: Int) {
        val session = _quizSession.value ?: return
        if (session.isSubmitted) return
        val updated = session.selectedAnswers.toMutableMap()
        updated[session.currentQuestionIndex] = optionIndex
        _quizSession.value = session.copy(selectedAnswers = updated)
    }

    fun nextQuizQuestion() {
        val session = _quizSession.value ?: return
        if (session.currentQuestionIndex + 1 < session.quiz.questions.size) {
            _quizSession.value = session.copy(currentQuestionIndex = session.currentQuestionIndex + 1)
        }
    }

    fun prevQuizQuestion() {
        val session = _quizSession.value ?: return
        if (session.currentQuestionIndex > 0) {
            _quizSession.value = session.copy(currentQuestionIndex = session.currentQuestionIndex - 1)
        }
    }

    fun submitQuiz() {
        val session = _quizSession.value ?: return
        var score = 0
        session.quiz.questions.forEachIndexed { index, question ->
            if (session.selectedAnswers[index] == question.correctIndex) {
                score++
            }
        }
        _quizSession.value = session.copy(isSubmitted = true, score = score)
        repository.addFocusMinutes(5)
    }

    fun closeQuiz() {
        _quizSession.value = null
    }

    // Focus Timer
    fun setTimerMode(mode: TimerMode) {
        timerJob?.cancel()
        _isTimerRunning.value = false
        _timerMode.value = mode
        _timerSecondsLeft.value = mode.defaultMinutes * 60
    }

    fun toggleTimer(context: Context? = null) {
        if (_isTimerRunning.value) {
            pauseTimer()
        } else {
            startTimer(context)
        }
    }

    private fun startTimer(context: Context? = null) {
        _isTimerRunning.value = true
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (_timerSecondsLeft.value > 0 && _isTimerRunning.value) {
                delay(1000)
                _timerSecondsLeft.value -= 1
            }
            if (_timerSecondsLeft.value <= 0) {
                _isTimerRunning.value = false
                repository.addFocusMinutes(_timerMode.value.defaultMinutes)
                triggerVibration(context)
                // Reset timer for next cycle
                _timerSecondsLeft.value = _timerMode.value.defaultMinutes * 60
            }
        }
    }

    fun pauseTimer() {
        _isTimerRunning.value = false
        timerJob?.cancel()
    }

    fun resetTimer() {
        pauseTimer()
        _timerSecondsLeft.value = _timerMode.value.defaultMinutes * 60
    }

    private fun triggerVibration(context: Context?) {
        if (context == null) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vibratorManager?.defaultVibrator?.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 300, 200, 300), -1)
                )
            } else {
                @Suppress("DEPRECATION")
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                @Suppress("DEPRECATION")
                vibrator?.vibrate(longArrayOf(0, 300, 200, 300), -1)
            }
        } catch (_: Exception) { }
    }

    // AI Study Assistant
    fun askAiAssistant(query: String) {
        if (query.isBlank()) return
        _isAiLoading.value = true
        viewModelScope.launch {
            delay(600) // realistic slight processing delay
            val response = repository.queryAiAssistant(query)
            _aiHistory.update { listOf(AiMessage(query, response)) + it }
            _isAiLoading.value = false
        }
    }

    // Notes
    fun addNote(title: String, subject: String, content: String, tags: List<String>) {
        repository.addNote(title, subject, content, tags)
    }

    fun deleteNote(noteId: String) {
        repository.deleteNote(noteId)
    }

    fun togglePinNote(noteId: String) {
        repository.togglePinNote(noteId)
    }

    // Profile Photo
    fun loadProfilePhoto(context: Context) {
        if (profilePhotoLoaded) return
        profilePhotoLoaded = true
        val appContext = context.applicationContext
        viewModelScope.launch {
            _profilePhoto.value = ProfilePhotoStorage.load(appContext)
        }
    }

    fun saveProfilePhoto(context: Context, uri: Uri, onResult: (Boolean) -> Unit = {}) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val bitmap = ProfilePhotoStorage.saveFromUri(appContext, uri)
            if (bitmap != null) {
                _profilePhoto.value = bitmap
                onResult(true)
            } else {
                onResult(false)
            }
        }
    }

    fun removeProfilePhoto(context: Context) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            ProfilePhotoStorage.delete(appContext)
            _profilePhoto.value = null
        }
    }
}

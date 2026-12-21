package com.example.data.repository

import com.example.data.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class StudyRepository {

    private val _courses = MutableStateFlow<List<Course>>(getInitialCourses())
    val courses: StateFlow<List<Course>> = _courses.asStateFlow()

    private val _studyRooms = MutableStateFlow<List<StudyRoom>>(getInitialRooms())
    val studyRooms: StateFlow<List<StudyRoom>> = _studyRooms.asStateFlow()

    private val _flashcardDecks = MutableStateFlow<List<FlashcardDeck>>(getInitialFlashcardDecks())
    val flashcardDecks: StateFlow<List<FlashcardDeck>> = _flashcardDecks.asStateFlow()

    private val _quizzes = MutableStateFlow<List<Quiz>>(getInitialQuizzes())
    val quizzes: StateFlow<List<Quiz>> = _quizzes.asStateFlow()

    private val _notes = MutableStateFlow<List<StudyNote>>(getInitialNotes())
    val notes: StateFlow<List<StudyNote>> = _notes.asStateFlow()

    private val _leaderboard = MutableStateFlow<List<LeaderboardUser>>(getInitialLeaderboard())
    val leaderboard: StateFlow<List<LeaderboardUser>> = _leaderboard.asStateFlow()

    private val _todayFocusMinutes = MutableStateFlow(85)
    val todayFocusMinutes: StateFlow<Int> = _todayFocusMinutes.asStateFlow()

    private val _currentStreak = MutableStateFlow(14)
    val currentStreak: StateFlow<Int> = _currentStreak.asStateFlow()

    private val _totalXp = MutableStateFlow(3420)
    val totalXp: StateFlow<Int> = _totalXp.asStateFlow()

    fun addFocusMinutes(minutes: Int) {
        _todayFocusMinutes.update { it + minutes }
        _totalXp.update { it + (minutes * 10) }
    }

    fun completeLesson(courseId: String, lessonId: String) {
        _courses.update { list ->
            list.map { course ->
                if (course.id == courseId) {
                    val updatedModules = course.modules.map { module ->
                        val updatedLessons = module.lessons.map { lesson ->
                            if (lesson.id == lessonId) lesson.copy(isCompleted = true) else lesson
                        }
                        module.copy(lessons = updatedLessons)
                    }
                    val totalLessons = updatedModules.flatMap { it.lessons }.size
                    val completedLessons = updatedModules.flatMap { it.lessons }.count { it.isCompleted }
                    val percent = if (totalLessons > 0) (completedLessons * 100) / totalLessons else 0
                    course.copy(modules = updatedModules, progressPercent = percent)
                } else course
            }
        }
        _totalXp.update { it + 50 }
    }

    fun sendRoomMessage(roomId: String, messageText: String, sender: String = "You") {
        val timeNow = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val newMessage = RoomMessage(
            id = UUID.randomUUID().toString(),
            senderName = sender,
            message = messageText,
            timestamp = timeNow,
            isSystem = false
        )
        _studyRooms.update { rooms ->
            rooms.map { room ->
                if (room.id == roomId) {
                    room.copy(messages = room.messages + newMessage)
                } else room
            }
        }
    }

    fun updateCardMastery(deckId: String, cardId: String, isMastered: Boolean) {
        _flashcardDecks.update { decks ->
            decks.map { deck ->
                if (deck.id == deckId) {
                    val updatedCards = deck.cards.map { card ->
                        if (card.id == cardId) card.copy(isMastered = isMastered) else card
                    }
                    val mastered = updatedCards.count { it.isMastered }
                    deck.copy(cards = updatedCards, masteredCount = mastered)
                } else deck
            }
        }
    }

    fun addCustomDeck(title: String, category: String, initialCards: List<Flashcard>) {
        val newDeck = FlashcardDeck(
            id = UUID.randomUUID().toString(),
            title = title,
            category = category,
            cardCount = initialCards.size,
            masteredCount = 0,
            cards = initialCards
        )
        _flashcardDecks.update { listOf(newDeck) + it }
    }

    fun editDeck(deckId: String, title: String, category: String) {
        _flashcardDecks.update { decks ->
            decks.map { deck ->
                if (deck.id == deckId) {
                    deck.copy(title = title, category = category)
                } else deck
            }
        }
    }

    fun deleteDeck(deckId: String) {
        _flashcardDecks.update { decks ->
            decks.filter { it.id != deckId }
        }
    }

    fun addCardToDeck(deckId: String, front: String, back: String, explanation: String = "") {
        val newCard = Flashcard(
            id = UUID.randomUUID().toString(),
            front = front,
            back = back,
            explanation = explanation,
            isMastered = false
        )
        _flashcardDecks.update { decks ->
            decks.map { deck ->
                if (deck.id == deckId) {
                    val updatedCards = deck.cards + newCard
                    deck.copy(
                        cards = updatedCards,
                        cardCount = updatedCards.size
                    )
                } else deck
            }
        }
    }

    fun editCard(deckId: String, cardId: String, front: String, back: String, explanation: String = "") {
        _flashcardDecks.update { decks ->
            decks.map { deck ->
                if (deck.id == deckId) {
                    val updatedCards = deck.cards.map { card ->
                        if (card.id == cardId) {
                            card.copy(front = front, back = back, explanation = explanation)
                        } else card
                    }
                    deck.copy(cards = updatedCards)
                } else deck
            }
        }
    }

    fun deleteCard(deckId: String, cardId: String) {
        _flashcardDecks.update { decks ->
            decks.map { deck ->
                if (deck.id == deckId) {
                    val updatedCards = deck.cards.filter { it.id != cardId }
                    val mastered = updatedCards.count { it.isMastered }
                    deck.copy(
                        cards = updatedCards,
                        cardCount = updatedCards.size,
                        masteredCount = mastered
                    )
                } else deck
            }
        }
    }

    fun resetDeckProgress(deckId: String) {
        _flashcardDecks.update { decks ->
            decks.map { deck ->
                if (deck.id == deckId) {
                    val updatedCards = deck.cards.map { it.copy(isMastered = false) }
                    deck.copy(
                        cards = updatedCards,
                        masteredCount = 0
                    )
                } else deck
            }
        }
    }


    fun addNote(title: String, subject: String, content: String, tags: List<String>) {
        val dateStr = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date())
        val newNote = StudyNote(
            id = UUID.randomUUID().toString(),
            title = title,
            subject = subject,
            content = content,
            tags = tags,
            updatedAt = dateStr,
            isPinned = false
        )
        _notes.update { listOf(newNote) + it }
    }

    fun deleteNote(noteId: String) {
        _notes.update { notes -> notes.filter { it.id != noteId } }
    }

    fun togglePinNote(noteId: String) {
        _notes.update { notes ->
            notes.map { if (it.id == noteId) it.copy(isPinned = !it.isPinned) else it }
        }
    }

    fun queryAiAssistant(prompt: String): String {
        val lower = prompt.lowercase(Locale.getDefault())
        return when {
            "binary search" in lower -> {
                "💡 **Binary Search Explained Simply:**\n\n" +
                "Imagine opening a dictionary right in the middle to look up 'Koala'. If the middle word is 'Monkey', you know 'Koala' must come before, so you throw away the entire second half.\n\n" +
                "• **Time Complexity:** O(log n)\n" +
                "• **Prerequisite:** Array must be sorted!\n" +
                "• **Key Pointer Rule:** `mid = low + (high - low) / 2` to prevent 32-bit integer overflow."
            }
            "recursion" in lower -> {
                "🌀 **Recursion Demystified:**\n\n" +
                "A function calling itself until it reaches a stopping point.\n" +
                "1. **Base Case:** The condition where recursion terminates.\n" +
                "2. **Recursive Step:** Breaking the problem into smaller identical sub-problems.\n" +
                "⚠️ *Watch out for StackOverflowError when base cases are missing!*"
            }
            "spaced repetition" in lower -> {
                "🧠 **Spaced Repetition & The Forgetting Curve:**\n\n" +
                "Hermann Ebbinghaus discovered memory fades exponentially. By reviewing concepts just before forgetting (1 day, 3 days, 7 days, 16 days, 35 days), retention jumps from 20% to over 90%!"
            }
            "mitochondria" in lower || "atp" in lower -> {
                "⚡ **Cellular Respiration in 3 Steps:**\n\n" +
                "1. **Glycolysis:** Cytoplasm, yields 2 ATP & 2 NADH.\n" +
                "2. **Krebs Cycle:** Mitochondrial matrix, yields 2 ATP, NADH, FADH2.\n" +
                "3. **Electron Transport Chain:** Inner membrane, yields ~30-34 ATP via ATP Synthase."
            }
            "pomodoro" in lower || "timer" in lower -> {
                "⏱️ **Optimal Focus Strategy:**\n\n" +
                "The classic Pomodoro consists of 25 minutes uninterrupted focus followed by a 5-minute cognitive reset. After 4 cycles, take a 20-30 minute restorative walk."
            }
            else -> {
                "✨ **Study Assistant Insights on '${prompt}':**\n\n" +
                "• **Core Principle:** Break this down into foundational axioms first.\n" +
                "• **Feynman Technique:** Explain this aloud as if teaching a 10-year-old child.\n" +
                "• **Active Recall Question:** What is the single most critical dependency or variable in this concept?\n\n" +
                "Tip: You can convert this directly into a flashcard deck or quiz question!"
            }
        }
    }

    private fun getInitialCourses(): List<Course> = listOf(
        Course(
            id = "c1",
            title = "Full-Stack AI & Machine Learning Systems",
            instructor = "Dr. Elena Rostova",
            instructorRole = "Lead AI Researcher & Stanford Fellow",
            category = "Computer Science",
            rating = 4.9f,
            studentCount = 14250,
            totalHours = "16.5 hrs",
            lessonsCount = 12,
            progressPercent = 42,
            description = "Master production deep learning pipelines, transformer architectures, embeddings, vector databases, and real-time inference deployments.",
            tags = listOf("AI", "Python", "Transformers", "RAG", "PyTorch"),
            modules = listOf(
                CourseModule(
                    id = "m1",
                    title = "Module 1: Foundations of Deep Neural Networks",
                    lessons = listOf(
                        Lesson(
                            id = "l1_1",
                            title = "1.1 Backpropagation & Gradient Descent Mathematical Intuition",
                            duration = "18 min",
                            isCompleted = true,
                            summary = "Unpacking chain rule derivations, matrix calculus, and momentum optimizers (AdamW vs SGD).",
                            keyTakeaways = listOf("Chain rule in computational graphs", "Vanishing and exploding gradients", "Learning rate scheduling")
                        ),
                        Lesson(
                            id = "l1_2",
                            title = "1.2 Vector Embeddings & High-Dimensional Vector Spaces",
                            duration = "24 min",
                            isCompleted = true,
                            summary = "How dense vector projections represent semantic distance and cosine similarity metrics.",
                            keyTakeaways = listOf("Euclidean vs Cosine metrics", "Dot-product attention mechanics", "Dimensionality reduction techniques")
                        )
                    )
                ),
                CourseModule(
                    id = "m2",
                    title = "Module 2: Self-Attention & Transformer Architecture",
                    lessons = listOf(
                        Lesson(
                            id = "l2_1",
                            title = "2.1 Scaled Dot-Product Attention from Scratch",
                            duration = "32 min",
                            isCompleted = false,
                            summary = "Deep dive into Query, Key, Value tensor matrix multiplications and softmax normalization.",
                            keyTakeaways = listOf("Q, K, V matrix projections", "Softmax scaling factor sqrt(d_k)", "Multi-head attention parallelism")
                        ),
                        Lesson(
                            id = "l2_2",
                            title = "2.2 Positional Encodings (RoPE & Sinusoidal)",
                            duration = "22 min",
                            isCompleted = false,
                            summary = "Injecting sequence order into permutation-invariant self-attention layers.",
                            keyTakeaways = listOf("Rotary Position Embeddings", "Context window extrapolation limits")
                        )
                    )
                )
            )
        ),
        Course(
            id = "c2",
            title = "Algorithmic Problem Solving & Data Structures",
            instructor = "Marcus Chen",
            instructorRole = "Principal Systems Architect",
            category = "Software Engineering",
            rating = 4.8f,
            studentCount = 28400,
            totalHours = "22.0 hrs",
            lessonsCount = 18,
            progressPercent = 65,
            description = "High-performance coding interview mastery covering graphs, dynamic programming, heaps, tries, and bit manipulation.",
            tags = listOf("Algorithms", "Data Structures", "Big-O", "LeetCode"),
            modules = listOf(
                CourseModule(
                    id = "m2_1",
                    title = "Module 1: Graphs, Trees & Disjoint Sets",
                    lessons = listOf(
                        Lesson(
                            id = "l_algo_1",
                            title = "1.1 Dijkstra & A* Shortest Path Algorithms",
                            duration = "25 min",
                            isCompleted = true,
                            summary = "Priority queue relaxation, heuristic admissible functions, and grid navigation.",
                            keyTakeaways = listOf("Min-Heap relaxation O((V+E) log V)", "Admissible vs consistent heuristics")
                        ),
                        Lesson(
                            id = "l_algo_2",
                            title = "1.2 Union-Find with Path Compression & Rank",
                            duration = "20 min",
                            isCompleted = true,
                            summary = "Near-linear almost constant amortized disjoint-set operations.",
                            keyTakeaways = listOf("Inverse Ackermann function alpha(N)", "Cycle detection in undirected graphs")
                        )
                    )
                )
            )
        ),
        Course(
            id = "c3",
            title = "Quantum Computing & Modern Physics Principles",
            instructor = "Prof. Julian Thorne",
            instructorRole = "Theoretical Physicist, Cambridge",
            category = "Physics",
            rating = 4.9f,
            studentCount = 8900,
            totalHours = "14.0 hrs",
            lessonsCount = 10,
            progressPercent = 15,
            description = "Explore qubits, quantum superposition, entanglement, Bloch sphere rotations, and Shor's algorithm.",
            tags = listOf("Quantum", "Physics", "Qubits", "Linear Algebra"),
            modules = listOf(
                CourseModule(
                    id = "m3_1",
                    title = "Module 1: Wave-Particle Duality & Operators",
                    lessons = listOf(
                        Lesson(
                            id = "l_phy_1",
                            title = "1.1 The Schrödinger Equation & State Vectors",
                            duration = "28 min",
                            isCompleted = true,
                            summary = "Wave functions, probability densities, and Hermitian operators.",
                            keyTakeaways = listOf("Hilbert space representation", "Bra-ket Dirac notation")
                        )
                    )
                )
            )
        ),
        Course(
            id = "c4",
            title = "Medical Biochemistry & Cellular Pathways",
            instructor = "Dr. Maya Patel, MD",
            instructorRole = "Associate Dean of Clinical Biochemistry",
            category = "Medicine & Biology",
            rating = 4.9f,
            studentCount = 19100,
            totalHours = "18.0 hrs",
            lessonsCount = 15,
            progressPercent = 0,
            description = "High-yield clinical biochemistry covering metabolic pathways, enzyme kinetics, glycolysis, and genetic regulation.",
            tags = listOf("Medicine", "USMLE", "Biochemistry", "Metabolism"),
            modules = listOf(
                CourseModule(
                    id = "m4_1",
                    title = "Module 1: Carbohydrate Metabolism",
                    lessons = listOf(
                        Lesson(
                            id = "l_med_1",
                            title = "1.1 Rate-Limiting Enzymes in Glycolysis",
                            duration = "19 min",
                            isCompleted = false,
                            summary = "PFK-1 regulation, hormonal control by Insulin and Glucagon, and clinical disorders.",
                            keyTakeaways = listOf("PFK-1 allosteric activators", "Fructose-2,6-bisphosphate role")
                        )
                    )
                )
            )
        )
    )

    private fun getInitialRooms(): List<StudyRoom> = listOf(
        StudyRoom(
            id = "room1",
            name = "☕ Tokyo Rain Lofi Cafe",
            topic = "Silent Focus • Coding & Math",
            category = "Deep Work",
            onlineCount = 384,
            ambientSound = "Gentle Rainfall & Coffee Shop",
            tags = listOf("Silent", "Coding", "Pomodoro", "Lofi"),
            participants = listOf(
                RoomParticipant("p1", "Kenji T.", "KT", "Deep Coding Python", 92),
                RoomParticipant("p2", "Sara Miller", "SM", "Calculus III Review", 45),
                RoomParticipant("p3", "David Kim", "DK", "Reading AI Papers", 110),
                RoomParticipant("p4", "Amina Zane", "AZ", "Flashcard Drill", 28),
                RoomParticipant("p5", "Lucas Vance", "LV", "Writing Thesis", 73)
            ),
            messages = listOf(
                RoomMessage("m1", "Sara Miller", "Just hit 45 minutes without phone distractions! 🚀", "10:14"),
                RoomMessage("m2", "Kenji T.", "Keep it up! Cracking LeetCode graph problem right now.", "10:16"),
                RoomMessage("m3", "David Kim", "Great room energy today everyone 🙌", "10:18"),
                RoomMessage("m4", "Lucas Vance", "5 more minutes until the 50/10 break", "10:21")
            )
        ),
        StudyRoom(
            id = "room2",
            name = "🏛️ Oxford Late Night Library",
            topic = "Research, Humanities & STEM",
            category = "Academic",
            onlineCount = 215,
            ambientSound = "Old Library & Page Turns",
            tags = listOf("Quiet", "Thesis", "Research"),
            participants = listOf(
                RoomParticipant("p6", "Helena R.", "HR", "Neuroscience Exam Prep", 64),
                RoomParticipant("p7", "Oliver W.", "OW", "Economics Paper", 85),
                RoomParticipant("p8", "Chen Wei", "CW", "Algorithm Analysis", 130)
            ),
            messages = listOf(
                RoomMessage("m5", "Helena R.", "Studying cellular neurobiology if anyone needs quiz questions!", "09:40"),
                RoomMessage("m6", "Oliver W.", "Welcome to the new members joining the library table.", "09:55")
            )
        ),
        StudyRoom(
            id = "room3",
            name = "⚡ Silicon Valley Sprint Hall",
            topic = "25/5 Interval Sprint Challenge",
            category = "High Intensity",
            onlineCount = 512,
            ambientSound = "Binaural Focus Beats 40Hz",
            tags = listOf("Sprint", "Timed", "Competitive"),
            participants = listOf(
                RoomParticipant("p9", "Alex Vance", "AV", "Sprint #3 underway", 22),
                RoomParticipant("p10", "Priya S.", "PS", "System Design Diagram", 48),
                RoomParticipant("p11", "Liam O'Connor", "LO", "React Native Architecture", 67)
            ),
            messages = listOf(
                RoomMessage("m7", "System", "Sprint cycle started! 20 mins remaining in this interval.", "10:05", isSystem = true),
                RoomMessage("m8", "Priya S.", "Locking in for this cycle! 🎯", "10:06")
            )
        )
    )

    private fun getInitialFlashcardDecks(): List<FlashcardDeck> = listOf(
        FlashcardDeck(
            id = "deck1",
            title = "Computer Science: High-Frequency Algorithms",
            category = "CS & Tech",
            cardCount = 6,
            masteredCount = 4,
            cards = listOf(
                Flashcard(
                    id = "c1_1",
                    front = "What is the worst-case time complexity of QuickSort?",
                    back = "O(n²)",
                    explanation = "Occurs when the chosen pivot is repeatedly the smallest or largest element (e.g. sorted array with naive first/last pivot choice). Can be mitigated by randomized pivots or Median-of-Three.",
                    isMastered = true
                ),
                Flashcard(
                    id = "c1_2",
                    front = "What property distinguishes a Trie from a Binary Search Tree?",
                    back = "Prefix node sharing (re-use of common character prefixes across words)",
                    explanation = "Trie lookups depend on key length O(k) rather than number of stored elements N, making them superior for autocomplete and dictionary lookups.",
                    isMastered = true
                ),
                Flashcard(
                    id = "c1_3",
                    front = "What is the space complexity of Depth First Search (DFS) on a tree of height h?",
                    back = "O(h) for the recursion call stack",
                    explanation = "In contrast to BFS which uses O(w) where w is max width of the tree.",
                    isMastered = true
                ),
                Flashcard(
                    id = "c1_4",
                    front = "How does LRU (Least Recently Used) cache achieve O(1) get and put?",
                    back = "By combining a Hash Map with a Doubly Linked List",
                    explanation = "The HashMap provides O(1) key-to-node lookup, while the Doubly Linked List allows O(1) removal and insertion to the head.",
                    isMastered = true
                ),
                Flashcard(
                    id = "c1_5",
                    front = "What is the Halting Problem and why is it undecidable?",
                    back = "Alan Turing proved in 1936 that no general algorithm can determine if an arbitrary program will halt or loop indefinitely.",
                    explanation = "Proven via diagonal proof and proof by contradiction using a self-referential paradox program.",
                    isMastered = false
                ),
                Flashcard(
                    id = "c1_6",
                    front = "What is the difference between TCP and UDP?",
                    back = "TCP is connection-oriented, ordered & guaranteed; UDP is connectionless, unordered & low latency.",
                    explanation = "TCP uses 3-way handshake and ACK sliding windows; UDP sends datagrams without packet acknowledgement overhead.",
                    isMastered = false
                )
            )
        ),
        FlashcardDeck(
            id = "deck2",
            title = "Neurobiology & Cognitive Psychology",
            category = "Science",
            cardCount = 4,
            masteredCount = 2,
            cards = listOf(
                Flashcard(
                    id = "c2_1",
                    front = "Which brain structure is primary for long-term memory consolidation?",
                    back = "Hippocampus",
                    explanation = "Located in the medial temporal lobe; patient H.M. demonstrated its crucial role in declarative memory encoding.",
                    isMastered = true
                ),
                Flashcard(
                    id = "c2_2",
                    front = "What neurotransmitter is primarily linked to reward anticipation and reinforcement learning?",
                    back = "Dopamine",
                    explanation = "Synthesized in the Ventral Tegmental Area (VTA) and Substantia Nigra; drives prediction error signals.",
                    isMastered = true
                ),
                Flashcard(
                    id = "c2_3",
                    front = "What is Long-Term Potentiation (LTP)?",
                    back = "Persistent strengthening of synapses based on recent patterns of activity",
                    explanation = "Considered one of the major cellular mechanisms that underlies learning and memory; driven by NMDA receptor activation.",
                    isMastered = false
                ),
                Flashcard(
                    id = "c2_4",
                    front = "Which lobe of the cerebral cortex houses the primary visual cortex (V1)?",
                    back = "Occipital Lobe",
                    explanation = "Located in the posterior region of the brain, processing retinotopic spatial visual signals.",
                    isMastered = false
                )
            )
        )
    )

    private fun getInitialQuizzes(): List<Quiz> = listOf(
        Quiz(
            id = "q1",
            title = "Mastery Quiz: Computer Architecture & OS",
            subject = "Operating Systems",
            timeLimitMinutes = 10,
            questions = listOf(
                QuizQuestion(
                    id = "q1_1",
                    question = "What causes 'Thrashing' in an operating system virtual memory manager?",
                    options = listOf(
                        "CPU clock speed throttling down due to thermal limits",
                        "The OS spending more time swapping pages between RAM and disk than executing instructions",
                        "Deadlock between two worker threads competing for mutexes",
                        "Cache coherence invalidation between multiple CPU cores"
                    ),
                    correctIndex = 1,
                    explanation = "Thrashing occurs when the working set of active processes exceeds physical memory, causing continuous page faults and disk I/O thrash."
                ),
                QuizQuestion(
                    id = "q1_2",
                    question = "Which scheduling algorithm is provably optimal for minimizing average waiting time?",
                    options = listOf(
                        "First-Come, First-Served (FCFS)",
                        "Round Robin (RR)",
                        "Shortest Job First (SJF / SRTF)",
                        "Priority Scheduling with Aging"
                    ),
                    correctIndex = 2,
                    explanation = "Shortest Job First (SJF) is mathematically provable to minimize average turnaround and waiting time, although burst times must be estimated."
                ),
                QuizQuestion(
                    id = "q1_3",
                    question = "What is the primary function of a Translation Lookaside Buffer (TLB)?",
                    options = listOf(
                        "Cache page table translations (virtual address to physical page frame)",
                        "Store assembly microcode instructions",
                        "Buffer network socket packets",
                        "Manage interrupt vector table entries"
                    ),
                    correctIndex = 0,
                    explanation = "A TLB is a high-speed hardware associative cache that stores recent virtual-to-physical address mappings, avoiding multi-level page table memory lookups."
                )
            )
        ),
        Quiz(
            id = "q2",
            title = "Challenge Quiz: Machine Learning Fundamentals",
            subject = "AI & ML",
            timeLimitMinutes = 8,
            questions = listOf(
                QuizQuestion(
                    id = "q2_1",
                    question = "What is the purpose of Dropout in deep neural network training?",
                    options = listOf(
                        "Speed up backward pass matrix multiplications",
                        "Prevent overfitting by randomly deactivating neurons during training",
                        "Normalize intermediate layer activation distributions",
                        "Eliminate dead neurons in ReLU activations"
                    ),
                    correctIndex = 1,
                    explanation = "Dropout randomly zeroes out activations during forward pass with probability p, forcing the network to learn redundant robust representations."
                ),
                QuizQuestion(
                    id = "q2_2",
                    question = "Why is the Softmax temperature parameter (T) used in language model decoding?",
                    options = listOf(
                        "To control model temperature hardware cooling",
                        "To modulate randomness: higher T flattens probabilities (more creative), lower T sharpens (more deterministic)",
                        "To prevent gradient explosion during optimizer updates",
                        "To enforce strict grammar validation"
                    ),
                    correctIndex = 1,
                    explanation = "Dividing logits by temperature T before softmax changes the entropy: T < 1.0 concentrates mass on top tokens, while T > 1.0 increases diversity."
                )
            )
        )
    )

    private fun getInitialNotes(): List<StudyNote> = listOf(
        StudyNote(
            id = "n1",
            title = "Attention Is All You Need — Core Architecture Summary",
            subject = "AI & Machine Learning",
            content = "Key ideas from the 2017 Vaswani et al. paper:\n- Replaced recurrent LSTM cells with Self-Attention mechanisms.\n- Attention(Q, K, V) = softmax(QK^T / sqrt(d_k)) * V\n- Multi-head attention allows the model to jointly attend to information from different representation subspaces at different positions.\n- Residual connections (Add & Norm) ensure smooth gradient propagation across 96+ layers.",
            tags = listOf("AI", "Transformers", "Research"),
            updatedAt = "Oct 20, 2026",
            isPinned = true
        ),
        StudyNote(
            id = "n2",
            title = "Graph Algorithms Cheat Sheet: Dijkstra vs Bellman-Ford",
            subject = "Computer Science",
            content = "1. Dijkstra: Greedy, requires non-negative edge weights. Time: O((V + E) log V).\n2. Bellman-Ford: Dynamic programming, supports negative edge weights, detects negative cycles. Time: O(V * E).\n3. Floyd-Warshall: All-pairs shortest path in O(V^3).",
            tags = listOf("Algorithms", "Graph", "Complexity"),
            updatedAt = "Oct 19, 2026",
            isPinned = false
        )
    )

    private fun getInitialLeaderboard(): List<LeaderboardUser> = listOf(
        LeaderboardUser(1, "Sophia Lin", "SL", 32.5f, 5420, 42),
        LeaderboardUser(2, "Mateo Rodriguez", "MR", 28.0f, 4980, 29),
        LeaderboardUser(3, "You (StudyPulse)", "ME", 21.4f, 3420, 14, isCurrentUser = true),
        LeaderboardUser(4, "Kenji Tanaka", "KT", 19.8f, 3110, 12),
        LeaderboardUser(5, "Amina Yusuf", "AY", 18.2f, 2890, 8),
        LeaderboardUser(6, "Liam O'Connor", "LO", 16.5f, 2600, 15)
    )
}

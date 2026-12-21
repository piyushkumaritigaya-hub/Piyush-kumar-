package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.TopStudyBar
import com.example.ui.screens.*
import com.example.viewmodel.AppTab
import com.example.viewmodel.StudyViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyPulseApp(
    viewModel: StudyViewModel = viewModel(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentTab by viewModel.currentTab.collectAsState()
    val streakDays by viewModel.currentStreak.collectAsState()
    val totalXp by viewModel.totalXp.collectAsState()
    val profilePhoto by viewModel.profilePhoto.collectAsState()
    val selectedCourse by viewModel.selectedCourse.collectAsState()
    val selectedRoom by viewModel.selectedRoom.collectAsState()
    val flashcardSession by viewModel.flashcardSession.collectAsState()
    val quizSession by viewModel.quizSession.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.loadProfilePhoto(context)
    }

    // Handle back button for sub-destinations
    BackHandler(enabled = currentTab == AppTab.PROFILE) {
        viewModel.navigateToTab(AppTab.EXPLORE)
    }

    Scaffold(
        topBar = {
            // Show TopStudyBar when not in full-screen course or active room session
            if (selectedCourse == null && selectedRoom == null && flashcardSession == null && quizSession == null) {
                TopStudyBar(
                    streakDays = streakDays,
                    totalXp = totalXp,
                    currentTab = currentTab,
                    profilePhoto = profilePhoto,
                    onProfileClick = {
                        if (currentTab == AppTab.PROFILE) {
                            viewModel.navigateToTab(AppTab.EXPLORE)
                        } else {
                            viewModel.navigateToTab(AppTab.PROFILE)
                        }
                    }
                )
            }
        },
        bottomBar = {
            // Hide bottom bar only during full-screen experiences
            if (selectedCourse == null && selectedRoom == null && flashcardSession == null && quizSession == null) {
                NavigationBar(
                    tonalElevation = 6.dp,
                    windowInsets = NavigationBarDefaults.windowInsets,
                    modifier = Modifier.testTag("main_bottom_nav")
                ) {
                    val navItems = listOf(
                        Triple(AppTab.EXPLORE, "Explore", Icons.Default.School),
                        Triple(AppTab.ROOMS, "Rooms", Icons.Default.Groups),
                        Triple(AppTab.FLASHCARDS, "Cards", Icons.Default.Style),
                        Triple(AppTab.QUIZ, "Quiz", Icons.Default.Quiz),
                        Triple(AppTab.TIMER, "Focus", Icons.Default.Timer),
                        Triple(AppTab.NOTES, "Notes", Icons.Default.EditNote)
                    )

                    navItems.forEach { (tab, label, icon) ->
                        val isSelected = currentTab == tab
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = { viewModel.navigateToTab(tab) },
                            icon = {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            label = { Text(label, fontSize = 11.sp) },
                            modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                        )
                    }
                }
            }
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (selectedCourse != null) {
                CourseDetailScreen(
                    course = selectedCourse!!,
                    viewModel = viewModel
                )
            } else {
                when (currentTab) {
                    AppTab.EXPLORE -> HomeScreen(viewModel = viewModel)
                    AppTab.ROOMS -> StudyRoomsScreen(viewModel = viewModel)
                    AppTab.FLASHCARDS -> FlashcardsScreen(viewModel = viewModel)
                    AppTab.QUIZ -> QuizArenaScreen(viewModel = viewModel)
                    AppTab.TIMER -> TimerScreen(viewModel = viewModel)
                    AppTab.NOTES -> NotesAndAiScreen(viewModel = viewModel)
                    AppTab.PROFILE -> ProfileScreen(viewModel = viewModel)
                }
            }
        }
    }
}

package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.StudyRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("StudyPulse", appName)
    }

    @Test
    fun `test repository initial data loaded`() {
        val repo = StudyRepository()
        assertTrue(repo.courses.value.isNotEmpty())
        assertTrue(repo.studyRooms.value.isNotEmpty())
        assertTrue(repo.flashcardDecks.value.isNotEmpty())
        assertTrue(repo.quizzes.value.isNotEmpty())
    }

    @Test
    fun `test focus minutes update`() {
        val repo = StudyRepository()
        val initialMinutes = repo.todayFocusMinutes.value
        repo.addFocusMinutes(25)
        assertEquals(initialMinutes + 25, repo.todayFocusMinutes.value)
    }
}

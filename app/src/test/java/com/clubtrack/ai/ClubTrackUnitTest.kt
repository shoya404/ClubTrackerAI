package com.clubtrack.ai

import com.clubtrack.ai.data.ai.AiPlannerEngine
import com.clubtrack.ai.data.models.Event
import com.clubtrack.ai.data.models.Member
import com.clubtrack.ai.data.models.Task
import com.clubtrack.ai.data.models.User
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClubTrackUnitTest {

    @Test
    fun testAiPlannerEngineGeneration() = runBlocking {
        val planner = AiPlannerEngine()
        val prompt = "Organize a two-day hackathon for 100 students with coding competitions, workshops, mentors, and prize distribution."
        val plan = planner.generatePlan(prompt)

        assertNotNull(plan)
        assertTrue(plan.title.contains("Hackathon"))
        assertTrue(plan.objectives.isNotEmpty())
        assertTrue(plan.timeline.isNotEmpty())
        assertTrue(plan.preparationTasks.isNotEmpty())
        assertTrue(plan.suggestedRoles.isNotEmpty())
        assertTrue(plan.requiredResources.isNotEmpty())
        assertTrue(plan.milestones.isNotEmpty())
        assertTrue(plan.isLocalFallback)
    }

    @Test
    fun testAiPlannerEngineParsesGeminiJsonResponse() = runBlocking {
        val mockJson = """
            ```json
            {
              "title": "Campus AI Summit 2026",
              "overview": "A full-day AI symposium with talks and hands-on labs.",
              "objectives": ["Educate 150 students", "Build Gemini prototypes"],
              "structure": "Morning keynotes followed by afternoon workshops.",
              "timeline": ["Week -2: Open registration", "Event Day: Run sessions"],
              "preparationTasks": ["Book main auditorium", "Confirm speakers", "Test projector"],
              "suggestedRoles": ["Event Lead — Manage schedule"],
              "requiredResources": ["Auditorium", "Wi-Fi"],
              "milestones": ["Milestone 1: Venue booked"]
            }
            ```
        """.trimIndent()

        val planner = AiPlannerEngine(remoteGenerator = { mockJson })
        val result = planner.generatePlanWithDetails("AI Summit for 150 students")

        assertFalse(result.plan.isLocalFallback)
        assertEquals("Campus AI Summit 2026", result.plan.title)
        assertEquals(3, result.plan.preparationTasks.size)
        assertEquals("Book main auditorium", result.plan.preparationTasks.first())
    }

    @Test
    fun testAiPlannerEngineFallsBackOnInvalidRemoteJson() = runBlocking {
        val planner = AiPlannerEngine(remoteGenerator = { "not valid json" })
        val result = planner.generatePlanWithDetails("Tech workshop on Android")

        assertTrue(result.plan.isLocalFallback)
        assertNotNull(result.fallbackReason)
        assertTrue(result.plan.preparationTasks.isNotEmpty())
    }

    @Test
    fun testUserRolePermissionsHelpers() {
        val member = User(id = "u1", email = "a@b.com", fullName = "Alice", role = "Member", isAdmin = false)
        val coordinator = User(id = "u2", email = "c@b.com", fullName = "Bob", role = "Coordinator", isAdmin = false)
        val admin = User(id = "u3", email = "d@b.com", fullName = "Carol", role = "Admin", isAdmin = true)

        assertFalse(member.canManageDirectory())
        assertFalse(member.isCoordinatorOrAdmin())

        assertFalse(coordinator.canManageDirectory())
        assertTrue(coordinator.isCoordinatorOrAdmin())

        assertTrue(admin.canManageDirectory())
        assertTrue(admin.isCoordinatorOrAdmin())
    }

    @Test
    fun testFirestoreModelDefaults() {
        val event = Event()
        val task = Task()
        val member = Member()
        assertEquals("Upcoming", event.status)
        assertEquals("Pending", task.status)
        assertEquals("Active", member.status)
    }
}

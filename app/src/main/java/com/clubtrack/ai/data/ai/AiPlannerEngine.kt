package com.clubtrack.ai.data.ai

import com.clubtrack.ai.data.models.EventPlan
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.generationConfig

data class AiGenerationResult(
    val plan: EventPlan,
    val fallbackReason: String? = null
)

class AiPlannerEngine(
    private val remoteGenerator: (suspend (String) -> String?)? = null
) {

    suspend fun generatePlan(prompt: String): EventPlan {
        return generatePlanWithDetails(prompt).plan
    }

    suspend fun generatePlanWithDetails(prompt: String): AiGenerationResult {
        val trimmedPrompt = prompt.trim()
        if (trimmedPrompt.isBlank()) {
            return AiGenerationResult(
                plan = generateLocalFallbackPlan("College Club Event"),
                fallbackReason = "Prompt was empty."
            )
        }

        return try {
            val rawResponse = if (remoteGenerator != null) {
                remoteGenerator.invoke(buildStructuredPrompt(trimmedPrompt))
            } else {
                callFirebaseGemini(buildStructuredPrompt(trimmedPrompt))
            }

            if (rawResponse.isNullOrBlank()) {
                AiGenerationResult(
                    plan = generateLocalFallbackPlan(trimmedPrompt),
                    fallbackReason = "Gemini returned an empty response; showing offline plan."
                )
            } else {
                val parsed = parsePlanJson(rawResponse, trimmedPrompt)
                if (parsed != null) {
                    AiGenerationResult(plan = parsed.copy(isLocalFallback = false))
                } else {
                    AiGenerationResult(
                        plan = generateLocalFallbackPlan(trimmedPrompt),
                        fallbackReason = "Could not parse AI response; showing offline plan."
                    )
                }
            }
        } catch (t: Throwable) {
            AiGenerationResult(
                plan = generateLocalFallbackPlan(trimmedPrompt),
                fallbackReason = t.localizedMessage ?: "Firebase AI Logic unavailable; showing offline plan."
            )
        }
    }

    private suspend fun callFirebaseGemini(fullPrompt: String): String? {
        val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-2.5-flash",
            generationConfig = generationConfig {
                temperature = 0.7f
                responseMimeType = "application/json"
            }
        )
        val response = model.generateContent(fullPrompt)
        return response.text
    }

    private fun buildStructuredPrompt(userPrompt: String): String = """
        You are an expert college club event planning assistant for TechSphere.
        Generate a practical, well-structured event execution plan for this request:
        "$userPrompt"

        Respond ONLY with a valid JSON object matching this exact schema:
        {
          "title": "Concise event title",
          "overview": "2-3 sentence summary of the event",
          "objectives": ["objective 1", "objective 2", "objective 3"],
          "structure": "Detailed agenda/flow across phases or days",
          "timeline": ["Week -3: ...", "Week -2: ...", "Week -1: ...", "Event Day: ...", "Post-Event: ..."],
          "preparationTasks": ["task 1", "task 2", "task 3", "task 4", "task 5"],
          "suggestedRoles": ["Role Name — Responsibility", "..."],
          "requiredResources": ["resource 1", "resource 2", "..."],
          "milestones": ["Milestone 1: ...", "Milestone 2: ...", "..."]
        }
        Keep every array populated with 3 to 6 concise, actionable items.
    """.trimIndent()

    internal fun parsePlanJson(rawText: String, originalPrompt: String): EventPlan? {
        val cleaned = extractJsonObject(rawText) ?: return null
        val parsed = SimpleJsonParser(cleaned).parseObject() ?: return null

        val title = (parsed["title"] as? String)?.trim().orEmpty()
        val overview = (parsed["overview"] as? String)?.trim().orEmpty()
        val structure = (parsed["structure"] as? String)?.trim().orEmpty()

        val objectives = parsed.stringList("objectives")
        val timeline = parsed.stringList("timeline")
        val preparationTasks = parsed.stringList("preparationTasks")
        val suggestedRoles = parsed.stringList("suggestedRoles")
        val requiredResources = parsed.stringList("requiredResources")
        val milestones = parsed.stringList("milestones")

        if (title.isBlank() || overview.isBlank() || preparationTasks.isEmpty()) {
            return null
        }

        return EventPlan(
            title = title,
            overview = overview,
            objectives = objectives.ifEmpty { listOf("Deliver a high-impact event for club members.") },
            structure = structure.ifBlank { "Registration -> Core Sessions -> Wrap-up & Feedback" },
            timeline = timeline.ifEmpty { listOf("Preparation -> Execution -> Follow-up") },
            preparationTasks = preparationTasks,
            suggestedRoles = suggestedRoles.ifEmpty { listOf("Event Coordinator — Overall execution") },
            requiredResources = requiredResources.ifEmpty { listOf("Venue, AV equipment, registration desk") },
            milestones = milestones.ifEmpty { listOf("Event approved, registrations open, event completed") },
            isLocalFallback = false
        )
    }

    private fun extractJsonObject(raw: String): String? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start == -1 || end <= start) return null
        return raw.substring(start, end + 1)
    }

    private fun Map<String, Any?>.stringList(key: String): List<String> {
        val list = this[key] as? List<*> ?: return emptyList()
        return list.mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotEmpty) }
    }

    private fun generateLocalFallbackPlan(prompt: String): EventPlan {
        val cleanPrompt = prompt.lowercase()

        val isHackathon = cleanPrompt.contains("hackathon") || cleanPrompt.contains("coding") || cleanPrompt.contains("dev")
        val isWorkshop = cleanPrompt.contains("workshop") || cleanPrompt.contains("ai") || cleanPrompt.contains("bootcamp")
        val isFest = cleanPrompt.contains("fest") || cleanPrompt.contains("cultural") || cleanPrompt.contains("techfest")

        val title = when {
            isHackathon -> "24-Hour Innovation Hackathon"
            isWorkshop -> "Hands-on AI & Machine Learning Workshop"
            isFest -> "Annual College TechFest 2026"
            else -> "College Community Event Plan"
        }

        val overview = "Offline-generated comprehensive execution plan for: \"$prompt\". Designed for seamless club orchestration with clear milestone tracking."

        val objectives = if (isHackathon) {
            listOf(
                "Foster technical creativity and teamwork among 100+ student developers.",
                "Solve real-world industry challenges within a 24-hour rapid prototyping sprint.",
                "Connect students with industry mentors and potential internship sponsors."
            )
        } else if (isWorkshop) {
            listOf(
                "Provide practical knowledge on modern AI/ML frameworks and tools.",
                "Guide participants through building and deploying an end-to-end AI application.",
                "Distribute official completion certificates and project badge credentials."
            )
        } else {
            listOf(
                "Promote active participation across all academic departments.",
                "Provide a platform for skill demonstration, networking, and technical growth.",
                "Ensure high student engagement and smooth logistical operations."
            )
        }

        val structure = if (isHackathon) {
            "Day 1: Keynote & Problem Statements (9 AM) -> Hacking Commences (11 AM) -> Mentorship Hours (4 PM). Day 2: Final Submission (11 AM) -> Jury Demos (1 PM) -> Award Ceremony (4 PM)."
        } else {
            "Phase 1: Registration & Welcome -> Phase 2: Technical Sessions & Hands-on Lab -> Phase 3: Q&A, Feedback & Certificate Distribution."
        }

        val timeline = listOf(
            "Week -3: Finalize venue, sponsor pitch decks, and budget approvals.",
            "Week -2: Release registrations, publish rules, and assign team mentors.",
            "Week -1: Confirm catering, audio-visual equipment, and judge availability.",
            "Event Day: On-site check-in, execution, evaluation, and prize distribution.",
            "Post-Event: Collect feedback, publish highlight reel, and clear accounts."
        )

        val preparationTasks = listOf(
            "Draft and submit official permission request to college administration.",
            "Design social media promotional posters and registration banners.",
            "Setup online registration portal and automate confirmation emails.",
            "Procure participant kits, badges, trophies, and prize vouchers.",
            "Arrange high-speed Wi-Fi, power extensions, and projector setups.",
            "Coordinate refreshment catering and volunteer shift schedules."
        )

        val suggestedRoles = listOf(
            "Event Coordinator — Overall timeline and venue execution.",
            "Technical Lead — Wi-Fi, audio/visuals, and mentor coordination.",
            "Design & Outreach Lead — Social media, posters, and registrations.",
            "Logistics & Sponsorship Lead — Food, certificates, and budget."
        )

        val requiredResources = listOf(
            "Main Auditorium or Computer Labs with 150+ seating capacity.",
            "Dual High-speed Routers & Heavy Duty Extension Boards.",
            "Projector System, Wireless Mics, & Sound System.",
            "Refreshments (Coffee, Snacks, Boxed Meals).",
            "Certificates of Excellence & Winner Trophies."
        )

        val milestones = listOf(
            "Milestone 1: Admin Permission Granted & Date Locked",
            "Milestone 2: 100+ Registrations Benchmark Reached",
            "Milestone 3: Logistics & Mentors Confirmed",
            "Milestone 4: Successful Event Execution & Feedback Archiving"
        )

        return EventPlan(
            title = title,
            overview = overview,
            objectives = objectives,
            structure = structure,
            timeline = timeline,
            preparationTasks = preparationTasks,
            suggestedRoles = suggestedRoles,
            requiredResources = requiredResources,
            milestones = milestones,
            isLocalFallback = true
        )
    }
}

/**
 * Lightweight dependency-free JSON parser for structured AI responses so parsing
 * works reliably in both Android runtime and JVM unit tests.
 */
private class SimpleJsonParser(private val input: String) {
    private var pos = 0

    fun parseObject(): Map<String, Any?>? {
        skipWhitespace()
        if (peek() != '{') return null
        pos++
        val map = linkedMapOf<String, Any?>()
        skipWhitespace()
        if (peek() == '}') {
            pos++
            return map
        }
        while (pos < input.length) {
            skipWhitespace()
            val key = parseString() ?: return null
            skipWhitespace()
            if (peek() != ':') return null
            pos++
            skipWhitespace()
            val value = parseValue()
            map[key] = value
            skipWhitespace()
            when (peek()) {
                ',' -> pos++
                '}' -> {
                    pos++
                    return map
                }
                else -> return null
            }
        }
        return null
    }

    private fun parseValue(): Any? {
        skipWhitespace()
        return when (val ch = peek()) {
            '"' -> parseString()
            '{' -> parseObject()
            '[' -> parseArray()
            't', 'f' -> parseBoolean()
            'n' -> parseNull()
            '-', in '0'..'9' -> parseNumber()
            else -> null
        }
    }

    private fun parseArray(): List<Any?>? {
        if (peek() != '[') return null
        pos++
        val list = mutableListOf<Any?>()
        skipWhitespace()
        if (peek() == ']') {
            pos++
            return list
        }
        while (pos < input.length) {
            skipWhitespace()
            list.add(parseValue())
            skipWhitespace()
            when (peek()) {
                ',' -> pos++
                ']' -> {
                    pos++
                    return list
                }
                else -> return null
            }
        }
        return null
    }

    private fun parseString(): String? {
        if (peek() != '"') return null
        pos++
        val sb = StringBuilder()
        while (pos < input.length) {
            val ch = input[pos++]
            when (ch) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (pos >= input.length) return null
                    when (val esc = input[pos++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 > input.length) return null
                            val hex = input.substring(pos, pos + 4)
                            sb.append(hex.toInt(16).toChar())
                            pos += 4
                        }
                        else -> sb.append(esc)
                    }
                }
                else -> sb.append(ch)
            }
        }
        return null
    }

    private fun parseBoolean(): Boolean? {
        return when {
            input.startsWith("true", pos) -> {
                pos += 4
                true
            }
            input.startsWith("false", pos) -> {
                pos += 5
                false
            }
            else -> null
        }
    }

    private fun parseNull(): Any? {
        if (input.startsWith("null", pos)) {
            pos += 4
        }
        return null
    }

    private fun parseNumber(): Number? {
        val start = pos
        while (pos < input.length && input[pos] in "-0123456789.eE+") {
            pos++
        }
        val numStr = input.substring(start, pos)
        return numStr.toLongOrNull() ?: numStr.toDoubleOrNull()
    }

    private fun skipWhitespace() {
        while (pos < input.length && input[pos].isWhitespace()) {
            pos++
        }
    }

    private fun peek(): Char? = if (pos < input.length) input[pos] else null
}

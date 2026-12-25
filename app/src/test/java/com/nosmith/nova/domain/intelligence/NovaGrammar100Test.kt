package com.nosmith.nova.domain.intelligence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * 105 natural-language grammar, pronoun, possessive, Indian-English,
 * STT-error, and follow-up test cases for NOVA's intent pipeline.
 */
class NovaGrammar100Test {

    private val ist = ZoneId.of("Asia/Kolkata")
    private val now = ZonedDateTime.of(2026, 12, 25, 7, 0, 0, 0, ist)

    private data class GrammarCase(
        val raw: String,
        val expectedTask: String?,
        val expectComplete: Boolean
    )

    @Test
    fun `runs 105 natural language grammar and pronoun test cases`() {
        val cases = listOf(
            // 1-15: Pronouns & Possessives (never blindly mutated)
            GrammarCase("Remind me to study at 6 PM", "Study", true),
            GrammarCase("Remind me to update my website at 7 PM", "Update my website", true),
            GrammarCase("Remind me to call you at 8 PM", "Call you", true),
            GrammarCase("Remind me to update your website at 9 PM", "Update your website", true),
            GrammarCase("Hey Nova, remind me to carry my books at 8 AM", "Carry my books", true),
            GrammarCase("Remind me to clean my room at 10 AM", "Clean my room", true),
            GrammarCase("Remind me to charge my laptop at 11 AM", "Charge my laptop", true),
            GrammarCase("Remind me to check my email in 15 minutes", "Check my email", true),
            GrammarCase("Remind me to back up your database at 5 PM", "Back up your database", true),
            GrammarCase("Remind me to send my report at 4 PM", "Send my report", true),
            GrammarCase("Remind me to take my keys at 8:30 AM", "Take my keys", true),
            GrammarCase("Remind me to pay my electricity bill at 6 PM", "Pay my electricity bill", true),
            GrammarCase("Remind me to call my mom at 7:30 PM", "Call my mom", true),
            GrammarCase("Remind me to meet my friend at 5 PM", "Meet my friend", true),
            GrammarCase("Remind me to test my code in 10 minutes", "Test my code", true),

            // 16-35: Command Grammar Variations
            GrammarCase("I want you to remind me to deploy the app at 8 PM", "Deploy the app", true),
            GrammarCase("Can you remind me to submit my assignment at 9 PM", "Submit my assignment", true),
            GrammarCase("Could you remind me to check the server at 10 PM", "Check the server", true),
            GrammarCase("Please remember to remind me to water the plants at 7:30 AM", "Water the plants", true),
            GrammarCase("Remind me that I need to review PRs at 2 PM", "Review PRs", true),
            GrammarCase("Remind me that I have to call Anand sir at 3 PM", "Call Anand sir", true),
            GrammarCase("Set me a reminder for deployment at 8:12 AM", "Deployment", true),
            GrammarCase("Set me a reminder about reviewing deployment at 7:30 AM", "Reviewing deployment", true),
            GrammarCase("Please set a reminder at 6 PM for business meeting", "Business meeting", true),
            GrammarCase("I need to remember to buy milk at 6:30 PM", "Buy milk", true),
            GrammarCase("Don't let me forget to lock the door at 11 PM", "Lock the door", true),
            GrammarCase("Would you remind me to stretch in 30 minutes", "Stretch", true),
            GrammarCase("Will you remind me to take a break in 45 minutes", "Take a break", true),
            GrammarCase("Add a reminder to read chapter 4 at 8 PM", "Read chapter 4", true),
            GrammarCase("Schedule a reminder for team sync at 11:30 AM", "Team sync", true),
            GrammarCase("Create a reminder to push to GitHub at 9 PM", "Push to GitHub", true),
            GrammarCase("Put a reminder for lunch at 1 PM", "Lunch", true),
            GrammarCase("Keep a reminder to drink water in 20 minutes", "Drink water", true),
            GrammarCase("Remind me about my dentist appointment at 4 PM", "My dentist appointment", true),
            GrammarCase("Set a reminder for tomorrow's presentation at 6 PM", "Tomorrow's presentation", true),

            // 36-55: Speech Recognition Mistakes & Wake Variants
            GrammarCase("Innova, set me a reminder to review deployment at 7:30 AM", "Review deployment", true),
            GrammarCase("In Nova, remind me to study at 6 PM", "Study", true),
            GrammarCase("Hey, Innova, remind me to call dad in 15 minutes", "Call dad", true),
            GrammarCase("Hey, Nova, set a reminder for gym at 7 PM", "Gym", true),
            GrammarCase("Ok Nova remind me to check logs at 8:15 AM", "Check logs", true),
            GrammarCase("Hi Nova set remidner at 9 40 PM for deployment", "Deployment", true),
            GrammarCase("Nova set remidnert at 9 34 PM for business meeting", "Business meeting", true),
            GrammarCase("Hey Nova please set reminder to test VAI at 10 AM", "Test VAI", true),
            GrammarCase("Innova remind me to update my website at 5 PM", "Update my website", true),
            GrammarCase("In Nova set me a reminder for code review at 4 PM", "Code review", true),
            GrammarCase("Nova, please remind me to drink coffee at 8 AM", "Drink coffee", true),
            GrammarCase("Hey Nova remind me to pay rent at 9 AM", "Pay rent", true),
            GrammarCase("Hey, Nova, set a reminder to walk the dog at 6 PM", "Walk the dog", true),
            GrammarCase("Okay Nova remind me to check oven in 25 minutes", "Check oven", true),
            GrammarCase("Nova set a reminder at 8 05 AM for standup", "Standup", true),
            GrammarCase("Innova, remind me to submit my project at 8 PM", "Submit my project", true),
            GrammarCase("Hey Nova", null, false),
            GrammarCase("Innova", null, false),
            GrammarCase("In Nova", null, false),
            GrammarCase("Hey, Innova", null, false),

            // 56-75: Indian English Phrasing
            GrammarCase("Kindly remind me to call Anand sir at 5 PM", "Call Anand sir", true),
            GrammarCase("Do one thing remind me to check the build at 6 PM", "Check the build", true),
            GrammarCase("Hey Nova please remind me to carry tiffin box at 8 AM", "Carry tiffin box", true),
            GrammarCase("Set a reminder for evening puja at 7 PM", "Puja", true),
            GrammarCase("Remind me to attend tuition class at 4:30 PM", "Attend tuition class", true),
            GrammarCase("Hey Nova remind me to message Priya mam at 11 AM", "Message Priya mam", true),
            GrammarCase("Set reminder to collect parcel at 2 PM", "Collect parcel", true),
            GrammarCase("Remind me to recharge my phone at 9 PM", "Recharge my phone", true),
            GrammarCase("Kindly set a reminder for hostel gate closing at 10 PM", "Hostel gate closing", true),
            GrammarCase("Remind me to bring lab record tomorrow at 8 AM", "Bring lab record", true),
            GrammarCase("Hey Nova remind me to revise physics at 8 tonight", "Revise physics", true),
            GrammarCase("Set a reminder to pay mess fees at 12 PM", "Pay mess fees", true),
            GrammarCase("Remind me to call Sharma ji at 6:30 PM", "Call Sharma ji", true),
            GrammarCase("Please remind me to submit exam form at 3 PM", "Submit exam form", true),
            GrammarCase("Remind me to iron my shirt at 7:45 AM", "Iron my shirt", true),
            GrammarCase("Hey Nova set a reminder to catch train at 9:15 PM", "Catch train", true),
            GrammarCase("Remind me to book cab at 8:50 AM", "Book cab", true),
            GrammarCase("Set a reminder for college bus at 7:30 AM", "College bus", true),
            GrammarCase("Remind me to take umbrella at 8:10 AM", "Take umbrella", true),
            GrammarCase("Hey Nova kindly remind me to call mom at 8 PM", "Call mom", true),

            // 76-95: Missing Times, Ambiguity & Relative Durations
            GrammarCase("Hey Nova, set a reminder to call Anand sir", "Call Anand sir", false),
            GrammarCase("Set a reminder for my business meeting tomorrow", "My business meeting", false),
            GrammarCase("Remind me to study at 6", "Study", false),
            GrammarCase("Set a reminder at 9 for physics", "Physics", false),
            GrammarCase("Remind me tomorrow morning to carry my documents", "Carry my documents", false),
            GrammarCase("Remind me before leaving home to take my keys", "Take my keys", false),
            GrammarCase("Remind me every Monday to revise physics", "Revise physics", false),
            GrammarCase("Remind me after 2 hours to check the oven", "Check the oven", true),
            GrammarCase("Remind me in 5 minutes to close the window", "Close the window", true),
            GrammarCase("Remind me in 1 hour to join the call", "Join the call", true),
            GrammarCase("Remind me in 90 seconds to check tea", "Check tea", true),
            GrammarCase("Remind me at 6 PM to prepare for tomorrow's meeting", "Prepare for tomorrow's meeting", true),
            GrammarCase("Remind me at 8 tonight to finish homework", "Finish homework", true),
            GrammarCase("Set a reminder for tomorrow at 9 to submit my project", "Submit my project", false),
            GrammarCase("Remind me to call dad in 20 minutes", "Call dad", true),
            GrammarCase("Remind me to check backup at 11:59 PM", "Check backup", true),
            GrammarCase("Remind me to stretch after 15 minutes", "Stretch", true),
            GrammarCase("Remind me to review notes at 12:30 PM", "Review notes", true),
            GrammarCase("Remind me to lock gate at 10:45 PM", "Lock gate", true),
            GrammarCase("Remind me to wake up at 6:00 AM tomorrow", "Wake up", true),

            // 96-105: Long & Short Sentences + Intents
            GrammarCase("Hey Nova, I want you to kindly remind me that I need to update my website and test deployment at 9 PM", "Update my website and test deployment", true),
            GrammarCase("Can you please remember to remind me to send the final project report to my manager at 5:30 PM", "Send the final project report to my manager", true),
            GrammarCase("Remind me to breathe in 10 minutes", "Breathe", true),
            GrammarCase("Set reminder for meds at 9 PM", "Meds", true),
            GrammarCase("Remind me to run at 6:15 AM", "Run", true),
            GrammarCase("Remind me to cook dinner at 7:30 PM", "Cook dinner", true),
            GrammarCase("Remind me to check my stocks at 9:15 AM", "Check my stocks", true),
            GrammarCase("Remind me to clean my desk at 6 PM", "Clean my desk", true),
            GrammarCase("Cancel my reminder about studying", null, false),
            GrammarCase("What reminders do I have today?", null, false)
        )

        assertTrue("Expected >= 100 cases, got ${cases.size}", cases.size >= 100)

        cases.forEachIndexed { i, c ->
            val res = NovaIntelligenceEngine.interpret(c.raw, now).interpretation
            println(
                "NL_CASE_${i + 1}: raw='${res.rawRequest}' | norm='${res.normalizedTranscript}' | " +
                    "task='${res.cleanTaskTitle}' | tts='${res.spokenResponse}'"
            )
            assertEquals("Task mismatch at #${i + 1} (${c.raw})", c.expectedTask, res.cleanTaskTitle)
            assertEquals("Complete mismatch at #${i + 1} (${c.raw})", c.expectComplete, res.isComplete)
        }
    }
}

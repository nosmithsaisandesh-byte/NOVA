package com.nosmith.nova.domain.intelligence

import org.junit.Assert.assertEquals
import org.junit.Test

class NovaPerspectiveTest {

    @Test
    fun `maintains separate user stored task, assistant confirmation, and alarm announcement`() {
        val p = NovaOnnxNluEngine.buildPerspectiveTexts(
            originalTranscript = "Remind me to update my website at 7 PM.",
            storedTask = "Update my website",
            formattedTime = "7 PM"
        )
        assertEquals("Remind me to update my website at 7 PM.", p.originalTranscript)
        assertEquals("Update my website", p.storedTask)
        assertEquals("I'll remind you to update your website at 7 PM.", p.assistantConfirmation)
        assertEquals("Reminder. Update your website.", p.alarmAnnouncement)

        // Second-person task ("Call you") must NOT be blindly mutated
        val p2 = NovaOnnxNluEngine.buildPerspectiveTexts(
            originalTranscript = "Remind me to call you at 8 PM.",
            storedTask = "Call you",
            formattedTime = "8 PM"
        )
        assertEquals("Call you", p2.storedTask)
        assertEquals("I'll remind you to call you at 8 PM.", p2.assistantConfirmation)
        assertEquals("Reminder. Call you.", p2.alarmAnnouncement)
    }
}

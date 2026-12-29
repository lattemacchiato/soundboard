package de.lattemacchiato.soundboardng

import org.junit.Assert.assertEquals
import org.junit.Test

class WhatsNewPolicyTest {
    @Test
    fun `determines the required action for the current version`() {
        val cases =
            listOf(
                TestCase(
                    description = "UT-01: Fresh installation with content",
                    currentVersionCode = 1008000,
                    lastAcknowledgedVersionCode = 0,
                    hasContent = true,
                    expected = WhatsNewAction.SHOW_DIALOG,
                ),
                TestCase(
                    description = "UT-02: Fresh installation without content",
                    currentVersionCode = 1008000,
                    lastAcknowledgedVersionCode = 0,
                    hasContent = false,
                    expected = WhatsNewAction.ACKNOWLEDGE,
                ),
                TestCase(
                    description = "UT-03: Update with content",
                    currentVersionCode = 1008000,
                    lastAcknowledgedVersionCode = 1007001,
                    hasContent = true,
                    expected = WhatsNewAction.SHOW_DIALOG,
                ),
                TestCase(
                    description = "UT-04: Update without content",
                    currentVersionCode = 1008000,
                    lastAcknowledgedVersionCode = 1007001,
                    hasContent = false,
                    expected = WhatsNewAction.ACKNOWLEDGE,
                ),
                TestCase(
                    description = "UT-05: Current version already acknowledged",
                    currentVersionCode = 1008000,
                    lastAcknowledgedVersionCode = 1008000,
                    hasContent = true,
                    expected = WhatsNewAction.NONE,
                ),
                TestCase(
                    description = "UT-06: Downgrade with content",
                    currentVersionCode = 1007001,
                    lastAcknowledgedVersionCode = 1008000,
                    hasContent = true,
                    expected = WhatsNewAction.NONE,
                ),
                TestCase(
                    description = "UT-07: Multiple skipped versions",
                    currentVersionCode = 1009000,
                    lastAcknowledgedVersionCode = 1007000,
                    hasContent = true,
                    expected = WhatsNewAction.SHOW_DIALOG,
                ),
                TestCase(
                    description = "UT-08: No content for the current version",
                    currentVersionCode = 1009000,
                    lastAcknowledgedVersionCode = 1008000,
                    hasContent = false,
                    expected = WhatsNewAction.ACKNOWLEDGE,
                ),
                TestCase(
                    description = "UT-10: Acknowledged version without content",
                    currentVersionCode = 1008000,
                    lastAcknowledgedVersionCode = 1008000,
                    hasContent = false,
                    expected = WhatsNewAction.NONE,
                ),
                TestCase(
                    description = "UT-11: Downgrade without content",
                    currentVersionCode = 1007001,
                    lastAcknowledgedVersionCode = 1008000,
                    hasContent = false,
                    expected = WhatsNewAction.NONE,
                ),
            )

        cases.forEach { case ->
            assertEquals(
                case.description,
                case.expected,
                determineWhatsNewAction(
                    currentVersionCode = case.currentVersionCode,
                    lastAcknowledgedVersionCode = case.lastAcknowledgedVersionCode,
                    hasContent = case.hasContent,
                ),
            )
        }
    }

    @Test
    fun `UT-09 dialog remains required until acknowledged`() {
        val currentVersionCode = 1008000
        val lastAcknowledgedVersionCode = 1007001

        repeat(2) {
            assertEquals(
                WhatsNewAction.SHOW_DIALOG,
                determineWhatsNewAction(
                    currentVersionCode = currentVersionCode,
                    lastAcknowledgedVersionCode = lastAcknowledgedVersionCode,
                    hasContent = true,
                ),
            )
        }

        assertEquals(
            WhatsNewAction.NONE,
            determineWhatsNewAction(
                currentVersionCode = currentVersionCode,
                lastAcknowledgedVersionCode = currentVersionCode,
                hasContent = true,
            ),
        )
    }

    private data class TestCase(
        val description: String,
        val currentVersionCode: Int,
        val lastAcknowledgedVersionCode: Int,
        val hasContent: Boolean,
        val expected: WhatsNewAction,
    )
}

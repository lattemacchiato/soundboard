package de.lattemacchiato.soundboardng

import org.junit.Assert.assertEquals
import org.junit.Test

class WhatsNewContentTest {
    @Test
    fun `returns only content assigned to the exact version`() {
        val messages =
            mapOf(
                1008000 to FIRST_MESSAGE,
                1010000 to SECOND_MESSAGE,
            )

        val cases =
            listOf(
                TestCase(
                    description = "Version before first assigned release",
                    versionCode = 1007001,
                    expected = null,
                ),
                TestCase(
                    description = "Exact match for first release",
                    versionCode = 1008000,
                    expected = FIRST_MESSAGE,
                ),
                TestCase(
                    description = "Patch version without assigned content",
                    versionCode = 1008001,
                    expected = null,
                ),
                TestCase(
                    description = "Version between assigned releases",
                    versionCode = 1009000,
                    expected = null,
                ),
                TestCase(
                    description = "Exact match for second release",
                    versionCode = 1010000,
                    expected = SECOND_MESSAGE,
                ),
                TestCase(
                    description = "Version after last assigned release",
                    versionCode = 1011000,
                    expected = null,
                ),
            )

        cases.forEach { case ->
            assertEquals(
                case.description,
                case.expected,
                WhatsNewContent.messageResId(
                    versionCode = case.versionCode,
                    messages = messages,
                ),
            )
        }
    }

    @Test
    fun `returns no content for an empty mapping`() {
        assertEquals(
            null,
            WhatsNewContent.messageResId(
                versionCode = 1008000,
                messages = emptyMap(),
            ),
        )
    }

    private data class TestCase(
        val description: String,
        val versionCode: Int,
        val expected: Int?,
    )

    private companion object {
        const val FIRST_MESSAGE = 1
        const val SECOND_MESSAGE = 2
    }
}

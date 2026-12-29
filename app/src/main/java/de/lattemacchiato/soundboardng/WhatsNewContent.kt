package de.lattemacchiato.soundboardng

import androidx.annotation.StringRes

/**
 * Maps exact release version codes to localized What's New messages.
 *
 * Content is assigned during release preparation.
 * Versions without an explicit entry have no What's New message.
 * Previous release messages are never used as a fallback.
 */
internal object WhatsNewContent {
    private val releaseMessages: Map<Int, Int> = emptyMap()

    @StringRes
    fun messageResId(
        versionCode: Int,
        messages: Map<Int, Int> = releaseMessages,
    ): Int? = messages[versionCode]
}

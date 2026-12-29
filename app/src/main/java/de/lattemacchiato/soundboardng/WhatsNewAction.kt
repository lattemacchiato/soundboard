package de.lattemacchiato.soundboardng

internal enum class WhatsNewAction {
    NONE,
    ACKNOWLEDGE,
    SHOW_DIALOG,
}

/**
 * Determines whether the current version requires a What's New dialog.
 *
 * A missing acknowledgement is represented by version code 0.
 * Versions without content are acknowledged automatically.
 * Previously acknowledged versions and downgrades require no action.
 */
internal fun determineWhatsNewAction(
    currentVersionCode: Int,
    lastAcknowledgedVersionCode: Int,
    hasContent: Boolean,
): WhatsNewAction =
    when {
        currentVersionCode <= lastAcknowledgedVersionCode -> WhatsNewAction.NONE
        hasContent -> WhatsNewAction.SHOW_DIALOG
        else -> WhatsNewAction.ACKNOWLEDGE
    }

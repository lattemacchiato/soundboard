package de.lattemacchiato.soundboardng.data

import android.content.Context

/**
 * Installation-local acknowledgement of What's New information.
 *
 * Not included in portable backups. Android system backup is disabled.
 * Acknowledgements are persisted synchronously and never downgraded.
 */
internal class UpdateSettings(
    context: Context,
) {
    private val preferences =
        context.getSharedPreferences("update_settings", Context.MODE_PRIVATE)

    var lastAcknowledgedVersionCode: Int =
        preferences.getInt(KEY_LAST_ACKNOWLEDGED_VERSION_CODE, 0)
        private set

    fun acknowledge(versionCode: Int): Boolean {
        if (versionCode <= lastAcknowledgedVersionCode) {
            return true
        }

        val persisted =
            preferences
                .edit()
                .putInt(KEY_LAST_ACKNOWLEDGED_VERSION_CODE, versionCode)
                .commit()

        if (persisted) {
            lastAcknowledgedVersionCode = versionCode
        }

        return persisted
    }

    private companion object {
        const val KEY_LAST_ACKNOWLEDGED_VERSION_CODE = "last_acknowledged_version_code"
    }
}

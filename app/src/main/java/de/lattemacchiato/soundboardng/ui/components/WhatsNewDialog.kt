package de.lattemacchiato.soundboardng.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import de.lattemacchiato.soundboardng.R

/**
 * Displays localized What's New information for the current version.
 *
 * The caller owns the acknowledgement and persistence state.
 * Only explicit confirmation can close the dialog.
 */
@Composable
internal fun WhatsNewDialog(
    versionName: String,
    @StringRes messageResId: Int,
    showSaveError: Boolean,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = {},
        properties =
            DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
            ),
        title = {
            Text(stringResource(R.string.whats_new_title))
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.whats_new_version, versionName),
                    style = MaterialTheme.typography.titleSmall,
                )

                Text(stringResource(messageResId))

                if (showSaveError) {
                    Text(
                        text = stringResource(R.string.whats_new_save_error),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.whats_new_ok_button))
            }
        },
    )
}

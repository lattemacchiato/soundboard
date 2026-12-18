package de.lattemacchiato.soundboardng.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import de.lattemacchiato.soundboardng.R
import de.lattemacchiato.soundboardng.data.Sound
import kotlin.math.roundToLong

/**
 * Configures the playable range of a single audio file.
 *
 * Changes remain local until Save is pressed.
 */
@Composable
fun SoundSegmentDialog(
    sound: Sound,
    onSave: (startMs: Long, endMs: Long?) -> Unit,
    onPreviewStart: () -> Unit,
    onDismiss: () -> Unit,
) {
    var startMs by remember(sound.id) {
        mutableLongStateOf(sound.startPositionMs)
    }
    var endMs by remember(sound.id) {
        mutableStateOf(sound.endPositionMs)
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var durationMs by remember(sound.id) {
        mutableStateOf<Long?>(null)
    }
    var loadError by remember(sound.id) {
        mutableStateOf(false)
    }

    var previewActive by remember(sound.id) {
        mutableStateOf(false)
    }

    val previewPlayer =
        remember(context, sound.id, sound.uri) {
            ExoPlayer.Builder(context).build()
        }

    DisposableEffect(previewPlayer, sound.uri, lifecycleOwner) {
        val listener =
            object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) {
                        previewActive = false
                    }
                    if (playbackState == Player.STATE_READY) {
                        val duration = previewPlayer.duration
                        if (!previewActive) {
                            durationMs =
                                duration.takeIf {
                                    it != C.TIME_UNSET && it > 0L
                                }
                        }
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    loadError = true
                    previewActive = false
                }
            }

        previewPlayer.addListener(listener)
        previewPlayer.setMediaItem(MediaItem.fromUri(sound.uri.toUri()))
        previewPlayer.prepare()

        // Segment previews are editor-local and must not continue
        // when the application moves into the background.
        val lifecycleObserver =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP && previewActive) {
                    previewPlayer.stop()
                    previewActive = false
                }
            }

        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            previewPlayer.removeListener(listener)
            previewPlayer.release()
        }
    }

    var startText by remember(sound.id) {
        mutableStateOf(formatSegmentTime(sound.startPositionMs))
    }
    var endText by remember(sound.id) {
        mutableStateOf(sound.endPositionMs?.let(::formatSegmentTime) ?: "")
    }

    val parsedStart = parseSegmentTime(startText)
    val parsedEnd =
        if (endText.isBlank()) null else parseSegmentTime(endText)

    val validSegment =
        !loadError &&
            durationMs?.let { duration ->
                parsedStart != null &&
                    parsedStart >= 0L &&
                    parsedStart < duration &&
                    (
                        endText.isBlank() ||
                            (
                                parsedEnd != null &&
                                    parsedEnd > parsedStart &&
                                    parsedEnd <= duration
                            )
                    )
            } == true

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sound_playback_segment)) },
        text = {
            Column {
                when {
                    loadError -> Text(stringResource(R.string.segment_load_error))
                    durationMs == null -> Text(stringResource(R.string.segment_loading_duration))
                    else -> {
                        val duration = durationMs!!
                        val effectiveEnd = (endMs ?: duration).coerceIn(0L, duration)
                        val effectiveStart = startMs.coerceIn(0L, duration)

                        Text(stringResource(R.string.segment_duration, formatSegmentTime(duration)))

                        Text(stringResource(R.string.segment_start, formatSegmentTime(startMs)))
                        OutlinedTextField(
                            value = startText,
                            onValueChange = { text ->
                                startText = text
                                val parsed = parseSegmentTime(text)
                                if (parsed != null &&
                                    parsed >= 0L &&
                                    parsed < effectiveEnd
                                ) {
                                    startMs = parsed
                                }
                            },
                            label = { Text(stringResource(R.string.segment_start_input)) },
                            singleLine = true,
                            isError =
                                parseSegmentTime(startText)?.let {
                                    it >= effectiveEnd
                                } ?: true,
                            keyboardOptions =
                                KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Slider(
                            value = effectiveStart.toFloat(),
                            onValueChange = { value ->
                                startMs =
                                    value
                                        .roundToLong()
                                        .coerceIn(0L, (effectiveEnd - 1L).coerceAtLeast(0L))
                                startText = formatSegmentTime(startMs)
                            },
                            valueRange = 0f..duration.toFloat(),
                            enabled = duration > 1L && effectiveEnd > 0L,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Text(
                            stringResource(
                                R.string.segment_end,
                                endMs?.let(::formatSegmentTime) ?: stringResource(R.string.segment_end_of_file),
                            ),
                        )
                        OutlinedTextField(
                            value = endText,
                            onValueChange = { text ->
                                endText = text
                                if (text.isBlank()) {
                                    endMs = null
                                } else {
                                    val parsed = parseSegmentTime(text)
                                    if (parsed != null &&
                                        parsed > effectiveStart &&
                                        parsed <= duration
                                    ) {
                                        endMs = parsed.takeIf { it < duration }
                                    }
                                }
                            },
                            label = { Text(stringResource(R.string.segment_end_input)) },
                            placeholder = { Text(stringResource(R.string.segment_end_of_file)) },
                            singleLine = true,
                            isError =
                                endText.isNotBlank() &&
                                    (
                                        parseSegmentTime(endText)?.let {
                                            it !in (effectiveStart + 1)..duration
                                        } ?: true
                                    ),
                            keyboardOptions =
                                KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Slider(
                            value = effectiveEnd.toFloat(),
                            onValueChange = { value ->
                                val selected =
                                    value
                                        .roundToLong()
                                        .coerceIn(
                                            (effectiveStart + 1L).coerceAtMost(duration),
                                            duration,
                                        )
                                endMs = selected.takeIf { it < duration }
                                endText = endMs?.let(::formatSegmentTime) ?: ""
                            },
                            valueRange = 0f..duration.toFloat(),
                            enabled = duration > 1L && effectiveStart < duration,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        TextButton(
                            onClick = {
                                previewPlayer.stop()
                                previewActive = false
                                startMs = 0L
                                endMs = null
                                startText = formatSegmentTime(0L)
                                endText = ""
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.segment_reset))
                        }

                        Button(
                            onClick = {
                                if (previewActive) {
                                    previewPlayer.stop()
                                    previewActive = false
                                } else if (validSegment) {
                                    val clipping =
                                        MediaItem.ClippingConfiguration
                                            .Builder()
                                            .setStartPositionMs(parsedStart!!)
                                            .setEndPositionMs(
                                                parsedEnd ?: C.TIME_END_OF_SOURCE,
                                            ).build()

                                    val mediaItem =
                                        MediaItem
                                            .Builder()
                                            .setUri(sound.uri.toUri())
                                            .setClippingConfiguration(clipping)
                                            .build()

                                    previewActive = true
                                    previewPlayer.stop()
                                    previewPlayer.setMediaItem(mediaItem)
                                    previewPlayer.prepare()
                                    onPreviewStart()
                                    previewPlayer.play()
                                }
                            },
                            enabled = previewActive || validSegment,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                stringResource(
                                    if (previewActive) R.string.segment_stop_preview else R.string.segment_play_preview,
                                ),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (validSegment) {
                        onSave(
                            parsedStart!!,
                            parsedEnd?.takeIf { it < durationMs!! },
                        )
                        onDismiss()
                    }
                },
                enabled = validSegment,
            ) {
                Text(stringResource(R.string.rename_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

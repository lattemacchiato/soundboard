package de.lattemacchiato.soundboardng.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.lattemacchiato.soundboardng.R
import de.lattemacchiato.soundboardng.audio.PlaybackService
import de.lattemacchiato.soundboardng.data.PlaybackOrder
import de.lattemacchiato.soundboardng.data.Sound
import de.lattemacchiato.soundboardng.data.SoundType
import de.lattemacchiato.soundboardng.data.TapBehavior
import de.lattemacchiato.soundboardng.ui.components.DrawerScaffold
import de.lattemacchiato.soundboardng.ui.components.RenameDialog
import de.lattemacchiato.soundboardng.ui.components.ReorderableSoundList
import de.lattemacchiato.soundboardng.ui.components.SoundRow
import de.lattemacchiato.soundboardng.ui.components.SoundSegmentDialog
import de.lattemacchiato.soundboardng.ui.components.VolumeDialDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundboardScreen(
    onOpenDrawer: () -> Unit,
    onChooseBoard: () -> Unit,
    viewModel: SoundboardViewModel = viewModel(factory = SoundboardViewModel.Factory),
) {
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    val anyPlaying by viewModel.anyPlaying.collectAsStateWithLifecycle()
    val locked by viewModel.locked.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // added for soundboard title
    val app = context.applicationContext as de.lattemacchiato.soundboardng.SoundboardApp
    val boards by app.repository.boards.collectAsStateWithLifecycle(initialValue = emptyList())
    val activeBoardId by app.repository.activeBoardId.collectAsStateWithLifecycle(initialValue = "default")

    val defaultRowHeightLevel by app.repository.defaultRowHeightLevel
        .collectAsStateWithLifecycle(initialValue = 1)

    val boardRowHeightLevel = boards.firstOrNull { it.id == activeBoardId }?.rowHeightLevel
    val effectiveRowHeightLevel = (boardRowHeightLevel ?: defaultRowHeightLevel).coerceIn(1, 5)

    val rowHeight =
        when (effectiveRowHeightLevel) {
            1 -> 64.dp
            2 -> 80.dp
            3 -> 96.dp
            4 -> 120.dp
            else -> 144.dp
        }

    val activeBoardName = boards.firstOrNull { it.id == activeBoardId }?.name

    // Which sound each transient piece of UI is about, or null when closed.
    var volumeTarget by remember { mutableStateOf<Sound?>(null) }
    var optionsTarget by remember { mutableStateOf<Sound?>(null) }
    var segmentTarget by remember { mutableStateOf<Sound?>(null) }
    var deleteTarget by remember { mutableStateOf<Sound?>(null) }
    var renameTarget by remember { mutableStateOf<Sound?>(null) }

    // Rearrange mode swaps the whole list for a drag-reorderable one; see
    // `ReorderableSoundList` for why it's a separate row rather than teaching
    // long-press to mean two different things.
    var rearranging by remember { mutableStateOf(false) }

    LaunchedEffect(locked) {
        if (locked) {
            rearranging = false
            volumeTarget = null
            optionsTarget = null
            deleteTarget = null
            renameTarget = null
        }
    }

    // ACTION_OPEN_DOCUMENT, not GET_CONTENT: only the former yields a URI whose
    // read permission can be persisted across reboots. The "multiple" variant
    // sets EXTRA_ALLOW_MULTIPLE so a whole folder of ambience can be added at
    // once; it returns an empty list when the user backs out.
    val pickSounds =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            viewModel.add(uris)
        }

    // Selects a folder and persists its SAF tree URI through the repository.
    val pickFolder =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) {
                viewModel.addFolder(uri)
            }
        }

    DrawerScaffold(
        titleRes = if (rearranging) R.string.rearrange_title else R.string.app_name,
        title = if (rearranging) null else activeBoardName,
        onOpenDrawer = onOpenDrawer,
        onTitleClick = if (!locked && !rearranging) onChooseBoard else null,
        menuEnabled = !locked,
        actions = {
            if (rows.isNotEmpty() && !locked) {
                IconButton(onClick = { rearranging = !rearranging }) {
                    Icon(
                        imageVector = if (rearranging) Icons.Filled.Done else Icons.AutoMirrored.Filled.Sort,
                        contentDescription =
                            stringResource(if (rearranging) R.string.rearrange_done else R.string.rearrange_start),
                    )
                }
            }
            IconButton(onClick = { viewModel.setLocked(!locked) }) {
                Icon(
                    imageVector = if (locked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                    contentDescription =
                        stringResource(
                            if (locked) R.string.sound_unlock_editing else R.string.sound_lock_editing,
                        ),
                )
            }
            if (anyPlaying) {
                IconButton(onClick = viewModel::stopAll) {
                    Icon(Icons.Filled.StopCircle, contentDescription = stringResource(R.string.stop_all))
                }
            }
        },
        floatingActionButton = {
            if (!rearranging && !locked) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SmallFloatingActionButton(
                        onClick = { pickFolder.launch(null) },
                    ) {
                        Icon(
                            Icons.Filled.CreateNewFolder,
                            contentDescription = stringResource(R.string.sound_add_folder),
                        )
                    }

                    FloatingActionButton(
                        onClick = { pickSounds.launch(arrayOf(AUDIO_MIME_TYPE)) },
                    ) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = stringResource(R.string.add_sound),
                        )
                    }
                }
            }
        },
    ) { padding ->
        if (rows.isEmpty()) {
            EmptyState(modifier = Modifier.fillMaxSize().padding(padding))
        } else if (rearranging) {
            ReorderableSoundList(
                rows = rows,
                onReordered = viewModel::commitOrder,
                onEdit = { renameTarget = it },
                onDelete = { deleteTarget = it },
                modifier = Modifier.fillMaxSize().padding(padding),
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize().padding(padding),
            ) {
                items(rows, key = { it.sound.id }) { row ->
                    SoundRow(
                        row = row,
                        onToggle = {
                            val wasPlaying = row.isPlaying
                            viewModel.toggle(row.sound)
                            // Promote to a foreground service so the mix keeps
                            // running once the app is backgrounded.
                            if (!wasPlaying) PlaybackService.start(context)
                        },
                        onRestart = {
                            viewModel.restart(row.sound)
                            PlaybackService.start(context)
                        },
                        onVolumeClick = { if (!locked) volumeTarget = row.sound },
                        onLongPress = { if (!locked) optionsTarget = row.sound },
                        locked = locked,
                        minHeight = rowHeight,
                    )
                }
            }
        }
    }

    if (!locked) {
        volumeTarget?.let { sound ->
            VolumeDialDialog(
                sound = sound,
                onPreview = { viewModel.previewVolume(sound.id, it) },
                onCommit = { viewModel.commitVolume(sound.id, it) },
                onDismiss = { volumeTarget = null },
            )
        }
    }

    if (!locked) {
        optionsTarget?.let { sound ->
            ModalBottomSheet(onDismissRequest = { optionsTarget = null }) {
                val currentSound = rows.firstOrNull { it.sound.id == sound.id }?.sound ?: sound
                ListItem(
                    headlineContent = { Text(sound.name) },
                    trailingContent = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = {
                                    optionsTarget = null
                                    renameTarget = sound
                                },
                            ) {
                                Icon(
                                    Icons.Filled.Edit,
                                    contentDescription = stringResource(R.string.sound_edit),
                                )
                            }

                            IconButton(
                                onClick = {
                                    optionsTarget = null
                                    deleteTarget = sound
                                },
                            ) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = stringResource(R.string.sound_delete),
                                )
                            }
                        }
                    },
                )
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.sound_tap_behavior),
                        style = MaterialTheme.typography.titleMedium,
                    )

                    SingleChoiceSegmentedButtonRow(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                    ) {
                        val behaviors =
                            listOf(
                                TapBehavior.PAUSE_RESUME to stringResource(R.string.settings_tap_pause_resume),
                                TapBehavior.STOP_RESTART to stringResource(R.string.settings_tap_stop_restart),
                            )

                        behaviors.forEachIndexed { index, (behavior, label) ->
                            SegmentedButton(
                                shape =
                                    SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = behaviors.size,
                                    ),
                                selected = currentSound.tapBehavior == behavior,
                                onClick = {
                                    viewModel.setTapBehavior(sound.id, behavior)
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                }
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.sound_loop),
                        style = MaterialTheme.typography.titleMedium,
                    )

                    SingleChoiceSegmentedButtonRow(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                    ) {
                        val loopModes =
                            listOf(
                                false to stringResource(R.string.sound_play_once),
                                true to stringResource(R.string.sound_repeat_continuously),
                            )

                        loopModes.forEachIndexed { index, (loop, label) ->
                            SegmentedButton(
                                shape =
                                    SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = loopModes.size,
                                    ),
                                selected = currentSound.loop == loop,
                                onClick = {
                                    viewModel.setLoop(sound.id, loop)
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                }
                if (currentSound.type == SoundType.FILE) {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.sound_playback_segment)) },
                        supportingContent = {
                            Text(
                                if (currentSound.startPositionMs == 0L &&
                                    currentSound.endPositionMs == null
                                ) {
                                    stringResource(R.string.sound_play_complete_file)
                                } else {
                                    stringResource(R.string.sound_custom_playback_range)
                                },
                            )
                        },
                        modifier =
                            Modifier.clickable {
                                optionsTarget = null
                                segmentTarget = currentSound
                            },
                    )
                }

                if (currentSound.type == SoundType.FOLDER) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.sound_playback_order),
                            style = MaterialTheme.typography.titleMedium,
                        )

                        SingleChoiceSegmentedButtonRow(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                        ) {
                            val orders =
                                listOf(
                                    PlaybackOrder.ALPHABETICAL to stringResource(R.string.sound_order_alphabetical),
                                    PlaybackOrder.SHUFFLE to stringResource(R.string.sound_order_shuffle),
                                )

                            orders.forEachIndexed { index, (order, label) ->
                                SegmentedButton(
                                    shape =
                                        SegmentedButtonDefaults.itemShape(
                                            index = index,
                                            count = orders.size,
                                        ),
                                    selected = currentSound.playbackOrder == order,
                                    onClick = {
                                        viewModel.setPlaybackOrder(sound.id, order)
                                    },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }
                }

                FadeSlider(
                    stringResource(R.string.settings_fade_in),
                    currentSound.fadeInMs,
                ) { viewModel.setFade(sound.id, true, it) }
                FadeSlider(stringResource(R.string.settings_fade_out), currentSound.fadeOutMs) {
                    viewModel.setFade(sound.id, false, it)
                }
            }
        }
    }

    if (!locked) {
        segmentTarget?.let { sound ->
            SoundSegmentDialog(
                sound = sound,
                onSave = { startMs, endMs ->
                    viewModel.setSegment(sound.id, startMs, endMs)
                },
                onPreviewStart = viewModel::prepareSegmentPreview,
                onDismiss = { segmentTarget = null },
            )
        }
    }

    if (!locked) {
        renameTarget?.let { sound ->
            RenameDialog(
                sound = sound,
                onRename = { viewModel.rename(sound.id, it) },
                onDismiss = { renameTarget = null },
            )
        }
    }

    if (!locked) {
        deleteTarget?.let { sound ->
            AlertDialog(
                onDismissRequest = { deleteTarget = null },
                title = {
                    Text(
                        stringResource(
                            if (sound.type == SoundType.FOLDER) {
                                R.string.delete_folder_title
                            } else {
                                R.string.delete_title
                            },
                            sound.name,
                        ),
                    )
                },
                text = {
                    Text(
                        stringResource(
                            if (sound.type == SoundType.FOLDER) {
                                R.string.delete_folder_message
                            } else {
                                R.string.delete_sound_message
                            },
                        ),
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.remove(sound.id)
                        deleteTarget = null
                    }) { Text(stringResource(R.string.remove)) }
                },
                dismissButton = {
                    TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.cancel)) }
                },
            )
        }
    }
}

@Composable
private fun EmptyState(modifier: Modifier = Modifier) {
    Column(
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(32.dp),
    ) {
        Text(
            text = stringResource(R.string.empty_title),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = stringResource(R.string.empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

private const val AUDIO_MIME_TYPE = "audio/*"

@Composable
private fun FadeSlider(
    label: String,
    durationMs: Int,
    onCommit: (Int) -> Unit,
) {
    val configuration = LocalConfiguration.current
    var value by remember(durationMs) { mutableFloatStateOf(durationMs.toFloat()) }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        val fadeDurationText =
            if (value < 250f) {
                stringResource(R.string.settings_fade_off)
            } else {
                val seconds =
                    String.format(
                        configuration.locales[0],
                        "%.1f",
                        value / 1000f,
                    )
                stringResource(R.string.settings_fade_seconds, seconds)
            }

        Text(
            stringResource(
                R.string.settings_fade_value,
                label,
                fadeDurationText,
            ),
        )
        Slider(
            value = value,
            onValueChange = { value = (it / 500f).toInt().coerceIn(0, 10) * 500f },
            onValueChangeFinished = { onCommit(value.toInt()) },
            valueRange = 0f..5000f,
            steps = 9,
        )
    }
}

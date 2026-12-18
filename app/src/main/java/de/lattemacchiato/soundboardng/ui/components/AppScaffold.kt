package de.lattemacchiato.soundboardng.ui.components

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import de.lattemacchiato.soundboardng.R
import de.lattemacchiato.soundboardng.SoundboardApp
import de.lattemacchiato.soundboardng.audio.PlaybackStatus
import de.lattemacchiato.soundboardng.ui.navigation.AppNavHost
import de.lattemacchiato.soundboardng.ui.navigation.Destination
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Hosts the navigation drawer and the nav graph.
 *
 * The drawer is the way back to the soundboard from anywhere; system back also
 * works, because every destination is a real nav entry rather than a swapped
 * piece of local state.
 */
@Composable
fun AppScaffold() {
    val navController = rememberNavController()
    val context = LocalContext.current
    val activity = context as? Activity
    val app = context.applicationContext as SoundboardApp
    val locked by app.lockSettings.locked.collectAsState()
    val boards by app.repository.boards.collectAsState(initial = emptyList())
    val activeBoardId by app.repository.activeBoardId.collectAsState(initial = "default")
    val allowSimultaneousPlayback by app.repository.allowSimultaneousPlayback.collectAsState(initial = false)

    LaunchedEffect(allowSimultaneousPlayback) {
        app.engine.setAllowSimultaneousPlayback(allowSimultaneousPlayback)
    }
    var editor by remember { mutableStateOf<BoardEditor?>(null) }
    var deleteBoardId by remember { mutableStateOf<String?>(null) }
    var confirmExit by remember { mutableStateOf(false) }
    var boardSelectorOpenedFromTitle by remember { mutableStateOf(false) }

    fun exitAndStop() {
        app.engine.stopAllImmediately()
        activity?.finishAndRemoveTask()
    }

    fun requestExit() {
        val hasPendingPlayback =
            app.engine.playbackActivity.value.requiresPlaybackService ||
                app.engine.statuses.value.values
                    .any { it == PlaybackStatus.PAUSED }

        if (hasPendingPlayback) {
            confirmExit = true
        } else {
            exitAndStop()
        }
    }

    // Stop and release only the old board's players. releaseAll() would make
    // the shared engine unusable for the next board.
    suspend fun switchToBoard(id: String) {
        if (locked || id == activeBoardId) return
        val oldSounds = app.repository.sounds.first()
        app.engine.pauseAll()
        oldSounds.forEach { app.engine.release(it.id) }
        app.repository.selectBoard(id)
    }

    val drawerState = androidx.compose.material3.rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    LaunchedEffect(locked) {
        if (locked) {
            drawerState.close()
            editor = null
            deleteBoardId = null
            if (navController.currentDestination?.route in
                listOf(
                    Destination.BoardSelector.route,
                    Destination.BoardManagement.route,
                    Destination.Settings.route,
                    Destination.BackupRestore.route,
                )
            ) {
                navController.navigate(Destination.Soundboard.route) {
                    popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                    launchSingleTop = true
                }
            }
        }
    }

    fun openDestination(destination: Destination) {
        if (locked && destination !in listOf(Destination.About, Destination.Licenses)) return

        if (destination == Destination.BoardSelector) {
            boardSelectorOpenedFromTitle = false
        }

        scope.launch { drawerState.close() }
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !locked,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            scope.launch { drawerState.close() }
                        },
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.nav_back),
                        )
                    }
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
                NavigationDrawerItem(
                    label = {
                        Column {
                            Text(stringResource(R.string.nav_choose_board))
                            Text(
                                text =
                                    boards.firstOrNull { it.id == activeBoardId }?.name
                                        ?: stringResource(R.string.nav_no_board_selected),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    icon = { Icon(Icons.Filled.Dashboard, contentDescription = null) },
                    badge = { Icon(Icons.Filled.ChevronRight, contentDescription = null) },
                    selected = false,
                    onClick = { openDestination(Destination.BoardSelector) },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.nav_manage_board)) },
                    icon = { Icon(Icons.Filled.FolderOpen, contentDescription = null) },
                    selected = false,
                    onClick = { openDestination(Destination.BoardManagement) },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.settings_title)) },
                    icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                    selected = false,
                    onClick = { openDestination(Destination.Settings) },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.nav_backup_restore)) },
                    icon = { Icon(Icons.Filled.Save, contentDescription = null) },
                    selected = false,
                    onClick = { openDestination(Destination.BackupRestore) },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
                listOf(Destination.About, Destination.Licenses).forEach { destination ->
                    NavigationDrawerItem(
                        icon = { Icon(destination.icon, contentDescription = null) },
                        label = { Text(stringResource(destination.labelRes)) },
                        selected = currentRoute == destination.route,
                        onClick = {
                            openDestination(destination)
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
                if (!locked) {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
                    NavigationDrawerItem(
                        icon = { Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_exit)) },
                        selected = false,
                        onClick = {
                            scope.launch {
                                drawerState.close()
                                if (!locked) requestExit()
                            }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }
        },
    ) {
        AppNavHost(
            navController = navController,
            onOpenDrawer = { if (!locked) scope.launch { drawerState.open() } },
            onChooseBoard = {
                if (!locked) {
                    boardSelectorOpenedFromTitle = true
                    navController.navigate(Destination.BoardSelector.route) {
                        launchSingleTop = true
                    }
                }
            },
            onSelectBoard = { id ->
                scope.launch {
                    switchToBoard(id)
                    navController.popBackStack()
                }
            },
            onCreateBoard = { if (!locked) editor = BoardEditor.Create },
            onRenameBoard = {
                if (!locked) {
                    editor =
                        BoardEditor.Rename(activeBoardId, boards.firstOrNull { it.id == activeBoardId }?.name.orEmpty())
                }
            },
            onDeleteBoard = { if (!locked && boards.size > 1) deleteBoardId = activeBoardId },
            onExitRequested = { requestExit() },
            onReturnToDrawer = {
                val fromTitle =
                    currentRoute == Destination.BoardSelector.route &&
                        boardSelectorOpenedFromTitle

                if (navController.popBackStack() && !fromTitle) {
                    scope.launch { drawerState.open() }
                }

                boardSelectorOpenedFromTitle = false
            },
        )
    }

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text(stringResource(R.string.exit_title)) },
            text = { Text(stringResource(R.string.exit_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmExit = false
                    exitAndStop()
                }) { Text(stringResource(R.string.exit_stop_all)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmExit = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    if (!locked) {
        editor?.let { current ->
            var name by remember(current) {
                mutableStateOf(if (current is BoardEditor.Rename) current.name else "")
            }
            AlertDialog(
                onDismissRequest = { editor = null },
                title = {
                    Text(
                        stringResource(
                            if (current is BoardEditor.Create) R.string.board_new else R.string.board_rename,
                        ),
                    )
                },
                text = {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.board_name)) },
                        singleLine = true,
                    )
                },
                confirmButton = {
                    TextButton(
                        enabled = name.isNotBlank(),
                        onClick = {
                            editor = null
                            scope.launch {
                                if (!app.lockSettings.locked.value) {
                                    when (current) {
                                        is BoardEditor.Create -> {
                                            val id = app.repository.createBoard(name)
                                            if (id != null) {
                                                switchToBoard(id)
                                                if (navController.currentDestination?.route ==
                                                    Destination.BoardSelector.route
                                                ) {
                                                    navController.popBackStack()
                                                }
                                            }
                                        }
                                        is BoardEditor.Rename -> app.repository.renameBoard(current.id, name)
                                    }
                                    drawerState.close()
                                }
                            }
                        },
                    ) { Text(stringResource(R.string.rename_save)) }
                },
                dismissButton = { TextButton(onClick = { editor = null }) { Text(stringResource(R.string.cancel)) } },
            )
        }
    }
    if (!locked) {
        deleteBoardId?.let { id ->
            AlertDialog(
                onDismissRequest = { deleteBoardId = null },
                title = { Text(stringResource(R.string.board_delete_title)) },
                text = { Text(stringResource(R.string.board_delete_message)) },
                confirmButton = {
                    TextButton(onClick = {
                        deleteBoardId = null
                        scope.launch {
                            if (!app.lockSettings.locked.value && boards.size > 1) {
                                val oldSounds = app.repository.sounds.first()
                                app.engine.pauseAll()
                                oldSounds.forEach { app.engine.release(it.id) }
                                app.repository.deleteBoard(id)

                                navController.navigate(Destination.Soundboard.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        inclusive = false
                                    }
                                    launchSingleTop = true
                                }

                                drawerState.open()
                            }
                        }
                    }) { Text(stringResource(R.string.delete)) }
                },
                dismissButton = {
                    TextButton(
                        onClick = { deleteBoardId = null },
                    ) { Text(stringResource(R.string.cancel)) }
                },
            )
        }
    }
}

private sealed interface BoardEditor {
    data object Create : BoardEditor

    data class Rename(
        val id: String,
        val name: String,
    ) : BoardEditor
}

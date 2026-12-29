package de.lattemacchiato.soundboardng.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.lattemacchiato.soundboardng.audio.FadeStateTracker
import de.lattemacchiato.soundboardng.audio.PlaybackStatus
import de.lattemacchiato.soundboardng.audio.SoundboardEngine
import de.lattemacchiato.soundboardng.data.LockSettings
import de.lattemacchiato.soundboardng.data.PlaybackOrder
import de.lattemacchiato.soundboardng.data.Sound
import de.lattemacchiato.soundboardng.data.SoundRepository
import de.lattemacchiato.soundboardng.data.TapBehavior
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/** One row on the board: the persisted sound plus its live playback status. */
data class SoundRowState(
    val sound: Sound,
    val status: PlaybackStatus,
    val fadeState: FadeStateTracker.State? = null,
) {
    val isPlaying: Boolean get() = status == PlaybackStatus.PLAYING
    val isUnavailable: Boolean get() = status == PlaybackStatus.UNAVAILABLE
}

class SoundboardViewModel(
    private val repository: SoundRepository,
    private val engine: SoundboardEngine,
    private val lockSettings: LockSettings,
) : ViewModel() {
    val locked: StateFlow<Boolean> = lockSettings.locked

    private val pendingSegmentUpdates = mutableSetOf<String>()

    private val currentSounds: StateFlow<List<Sound>> =
        repository.sounds.stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            emptyList(),
        )

    private fun currentSound(sound: Sound): Sound = currentSounds.value.firstOrNull { it.id == sound.id } ?: sound

    fun setLocked(value: Boolean) = lockSettings.setLocked(value)

    val rows: StateFlow<List<SoundRowState>> =
        combine(repository.sounds, engine.statuses, engine.fadeStates) { sounds, statuses, fadeStates ->
            sounds.map { sound ->
                SoundRowState(
                    sound = sound,
                    status = statuses[sound.id] ?: PlaybackStatus.IDLE,
                    fadeState = fadeStates[sound.id],
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /** True when active, pending or paused playback can be stopped. */
    val canStopAll: StateFlow<Boolean> =
        combine(engine.playbackActivity, engine.statuses) { activity, statuses ->
            activity.requiresPlaybackService ||
                statuses.any { it.value == PlaybackStatus.PAUSED }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    fun toggle(sound: Sound) {
        if (sound.id in pendingSegmentUpdates) return

        val current = currentSound(sound)

        when (current.tapBehavior) {
            TapBehavior.STOP_RESTART -> {
                if (
                    engine.statuses.value[current.id] == PlaybackStatus.PLAYING &&
                    !engine.isFadingOut(current.id)
                ) {
                    engine.stop(current)
                } else if (engine.isFadingOut(current.id)) {
                    engine.restart(current)
                } else {
                    engine.toggle(current)
                }
            }

            else -> {
                engine.toggle(current)
            }
        }
    }

    fun setTapBehavior(
        id: String,
        behavior: TapBehavior,
    ) {
        if (locked.value) return
        viewModelScope.launch { if (!locked.value) repository.setTapBehavior(id, behavior) }
    }

    fun setFade(
        id: String,
        fadeIn: Boolean,
        durationMs: Int,
    ) {
        if (locked.value) return
        viewModelScope.launch { if (!locked.value) repository.setFade(id, fadeIn, durationMs) }
    }

    fun restart(sound: Sound) {
        if (sound.id in pendingSegmentUpdates) return
        engine.restart(currentSound(sound))
    }

    fun setSegment(
        id: String,
        startMs: Long,
        endMs: Long?,
    ) {
        if (locked.value || id in pendingSegmentUpdates) return

        pendingSegmentUpdates.add(id)

        viewModelScope.launch {
            try {
                if (!locked.value) {
                    repository.setSegment(id, startMs, endMs)
                    engine.release(id)

                    withTimeoutOrNull(5.seconds) {
                        currentSounds.first { sounds ->
                            sounds.none { it.id == id } ||
                                sounds.any { sound ->
                                    sound.id == id &&
                                        sound.startPositionMs == startMs &&
                                        sound.endPositionMs == endMs
                                }
                        }
                    }
                }
            } finally {
                pendingSegmentUpdates.remove(id)
            }
        }
    }

    fun setLoop(
        id: String,
        loop: Boolean,
    ) {
        if (locked.value) return
        engine.setLoop(id, loop)
        viewModelScope.launch { if (!locked.value) repository.setLoop(id, loop) }
    }

    fun setPlaybackOrder(
        id: String,
        playbackOrder: PlaybackOrder,
    ) {
        if (locked.value) return
        viewModelScope.launch {
            if (!locked.value) {
                repository.setPlaybackOrder(id, playbackOrder)
            }
        }
    }

    /** Apply the engine's playback policy before starting a segment preview. */
    fun prepareSegmentPreview() {
        engine.prepareSegmentPreview()
    }

    /** Immediately stops all playback, including pending loads and automatic resumption. */
    fun stopAll() {
        engine.stopAllImmediately()
    }

    fun add(uris: List<Uri>) {
        if (uris.isEmpty() || locked.value) return
        viewModelScope.launch { if (!locked.value) repository.add(uris) }
    }

    fun addFolder(uri: Uri) {
        if (locked.value) return
        viewModelScope.launch {
            if (!locked.value) repository.addFolder(uri)
        }
    }

    /**
     * Applies a volume change to the running mix without persisting it.
     *
     * Called continuously while the dial is being dragged, so it must stay off
     * disk — [commitVolume] does the write once the gesture ends.
     */
    fun previewVolume(
        id: String,
        percent: Int,
    ) {
        if (locked.value) return
        engine.setGain(id, percent.coerceIn(Sound.MIN_VOLUME_PERCENT, Sound.MAX_VOLUME_PERCENT) / 100f)
    }

    fun commitVolume(
        id: String,
        percent: Int,
    ) {
        if (locked.value) return
        previewVolume(id, percent)
        viewModelScope.launch { if (!locked.value) repository.setVolume(id, percent) }
    }

    /** Removes a sound from the board. The underlying file is never deleted. */
    fun remove(id: String) {
        if (locked.value) return
        viewModelScope.launch {
            if (!locked.value) {
                repository.remove(id)
                engine.release(id)
            }
        }
    }

    fun rename(
        id: String,
        name: String,
    ) {
        if (locked.value) return
        viewModelScope.launch { if (!locked.value) repository.rename(id, name) }
    }

    /**
     * Persists the new sound order.
     *
     * Called after a drag operation or a sort action in rearrange mode.
     * Each call writes the complete list of sound IDs in their new order.
     *
     * The order is not maintained automatically.
     * Subsequent drag operations can freely rearrange the sounds again.
     */
    fun commitOrder(order: List<String>) {
        if (locked.value) return
        viewModelScope.launch { if (!locked.value) repository.reorder(order) }
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        val Factory =
            viewModelFactory {
                initializer {
                    val app = app()
                    SoundboardViewModel(app.repository, app.engine, app.lockSettings)
                }
            }
    }
}

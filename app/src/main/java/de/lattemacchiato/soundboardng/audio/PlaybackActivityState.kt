package de.lattemacchiato.soundboardng.audio

/**
 * Snapshot of active and automatically resumable playback activities.
 *
 * Manually paused and idle players do not require a foreground service.
 */
data class PlaybackActivityState(
    val playingCount: Int = 0,
    val loadingCount: Int = 0,
    val pendingResumeCount: Int = 0,
) {
    val requiresPlaybackService: Boolean
        get() =
            playingCount > 0 ||
                loadingCount > 0 ||
                pendingResumeCount > 0
}

package de.lattemacchiato.soundboardng.audio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackActivityStateTest {
    @Test
    fun defaultStateDoesNotRequireService() {
        assertFalse(PlaybackActivityState().requiresPlaybackService)
    }

    @Test
    fun playingRequiresService() {
        assertTrue(
            PlaybackActivityState(playingCount = 1).requiresPlaybackService,
        )
    }

    @Test
    fun loadingRequiresService() {
        assertTrue(
            PlaybackActivityState(loadingCount = 1).requiresPlaybackService,
        )
    }

    @Test
    fun pendingResumeRequiresService() {
        assertTrue(
            PlaybackActivityState(pendingResumeCount = 1).requiresPlaybackService,
        )
    }

    @Test
    fun playingAndLoadingRequireService() {
        assertTrue(
            PlaybackActivityState(playingCount = 1, loadingCount = 1).requiresPlaybackService,
        )
    }

    @Test
    fun playingAndPendingResumeRequireService() {
        assertTrue(
            PlaybackActivityState(playingCount = 1, pendingResumeCount = 1).requiresPlaybackService,
        )
    }

    @Test
    fun loadingAndPendingResumeRequireService() {
        assertTrue(
            PlaybackActivityState(loadingCount = 1, pendingResumeCount = 1).requiresPlaybackService,
        )
    }

    @Test
    fun allActivitiesRequireService() {
        assertTrue(
            PlaybackActivityState(
                playingCount = 1,
                loadingCount = 1,
                pendingResumeCount = 1,
            ).requiresPlaybackService,
        )
    }

    @Test
    fun multipleActivitiesRequireService() {
        assertTrue(
            PlaybackActivityState(
                playingCount = 3,
                loadingCount = 2,
                pendingResumeCount = 4,
            ).requiresPlaybackService,
        )
    }
}

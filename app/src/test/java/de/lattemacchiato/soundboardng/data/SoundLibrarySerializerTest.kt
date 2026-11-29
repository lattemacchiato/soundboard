package de.lattemacchiato.soundboardng.data

import androidx.datastore.core.CorruptionException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class SoundLibrarySerializerTest {
    @Test
    fun `round-trips a library`() =
        runTest {
            val original =
                SoundLibrary()
                    .withSound("a", "content://rain", "Rain")
                    .withSound("b", "content://fan", "Fan")
                    .withVolume("b", 35)

            val bytes = ByteArrayOutputStream().also { SoundLibrarySerializer.writeTo(original, it) }.toByteArray()
            val restored = SoundLibrarySerializer.readFrom(ByteArrayInputStream(bytes))

            assertEquals(original, restored)
        }

    @Test
    fun `malformed json degrades to an empty board rather than failing to launch`() =
        runTest {
            try {
                SoundLibrarySerializer.readFrom(ByteArrayInputStream("{ not json".toByteArray()))
                fail("Expected CorruptionException")
            } catch (_: CorruptionException) {
            }
        }

    @Test
    fun `unknown keys from a newer build are ignored`() =
        runTest {
            val json = """{"sounds":[{"id":"a","uri":"content://rain","name":"Rain","fadeMs":250}]}"""

            val restored = SoundLibrarySerializer.readFrom(ByteArrayInputStream(json.toByteArray()))

            assertEquals(listOf("Rain"), restored.sounds.map { it.name })
        }

    @Test
    fun `an empty file yields the initial library`() =
        runTest {
            assertEquals(
                SoundLibrarySerializer.defaultValue,
                SoundLibrarySerializer.readFrom(ByteArrayInputStream(ByteArray(0))),
            )
        }

    @Test
    fun `legacy json without row height settings uses defaults`() =
        runTest {
            val json =
                """
                {
                    "boards": [
                        {
                            "id": "default",
                            "name": "Default",
                            "sounds": []
                        }
                    ],
                    "activeBoardId": "default"
                }
                """.trimIndent()

            val restored =
                SoundLibrarySerializer.readFrom(
                    ByteArrayInputStream(json.toByteArray()),
                )

            assertEquals(1, restored.defaultRowHeightLevel)
            assertEquals(null, restored.boards.first().rowHeightLevel)
            assertEquals(1, restored.effectiveRowHeightLevel("default"))
        }

    @Test
    fun `row height settings survive serialization round trip`() =
        runTest {
            val original =
                SoundLibrary()
                    .withDefaultRowHeightLevel(3)
                    .withBoard("board2", "Second board")
                    .withBoardRowHeightLevel("board2", 5)

            val bytes =
                ByteArrayOutputStream()
                    .also {
                        SoundLibrarySerializer.writeTo(original, it)
                    }.toByteArray()

            val restored =
                SoundLibrarySerializer.readFrom(
                    ByteArrayInputStream(bytes),
                )

            assertEquals(original, restored)
            assertEquals(3, restored.defaultRowHeightLevel)
            assertEquals(3, restored.effectiveRowHeightLevel("default"))
            assertEquals(5, restored.effectiveRowHeightLevel("board2"))
            assertEquals(null, restored.boards.first().rowHeightLevel)
        }

    @Test
    fun `legacy json without default loop uses enabled default`() =
        runTest {
            val json = """{"sounds":[]}"""

            val restored =
                SoundLibrarySerializer.readFrom(
                    ByteArrayInputStream(json.toByteArray()),
                )

            assertEquals(true, restored.defaultLoop)
        }

    @Test
    fun `default loop survives serialization round trip`() =
        runTest {
            val original =
                SoundLibrary()
                    .withDefaultLoop(false)
                    .withSound("a", "content://a", "Sound A")

            val bytes =
                ByteArrayOutputStream()
                    .also {
                        SoundLibrarySerializer.writeTo(original, it)
                    }.toByteArray()

            val restored =
                SoundLibrarySerializer.readFrom(
                    ByteArrayInputStream(bytes),
                )

            assertEquals(original, restored)
            assertEquals(false, restored.defaultLoop)
            assertEquals(false, restored.sounds.first().loop)
        }

    @Test
    fun `existing sound without folder fields uses file defaults`() =
        runTest {
            val json =
                """
                {
                    "boards": [
                        {
                            "id": "default",
                            "name": "Default",
                            "sounds": [
                                {
                                    "id": "rain",
                                    "uri": "content://rain",
                                    "name": "Rain",
                                    "volumePercent": 37,
                                    "loop": true
                                }
                            ]
                        }
                    ],
                    "activeBoardId": "default"
                }
                """.trimIndent()

            val restored =
                SoundLibrarySerializer.readFrom(
                    ByteArrayInputStream(json.toByteArray()),
                )

            val sound = restored.sounds.single()
            assertEquals(SoundType.FILE, sound.type)
            assertEquals(PlaybackOrder.ALPHABETICAL, sound.playbackOrder)
            assertEquals(37, sound.volumePercent)
            assertEquals(true, sound.loop)
        }

    @Test
    fun `legacy sound without segment fields uses full file defaults`() =
        runTest {
            val json =
                """{"sounds":[{"id":"a","uri":"content://rain","name":"Rain"}]}"""

            val restored =
                SoundLibrarySerializer.readFrom(
                    ByteArrayInputStream(json.toByteArray()),
                )

            val sound = restored.sounds.single()
            assertEquals(0L, sound.startPositionMs)
            assertEquals(null, sound.endPositionMs)
        }

    @Test
    fun `segment boundaries survive serialization round trip`() =
        runTest {
            val original =
                SoundLibrary()
                    .withSound("a", "content://rain", "Rain")
                    .withSound("b", "content://fan", "Fan")
                    .withSegment("a", 10_000L, 25_000L)
                    .withSegment("b", 5_000L, null)

            val bytes =
                ByteArrayOutputStream()
                    .also { SoundLibrarySerializer.writeTo(original, it) }
                    .toByteArray()

            val restored =
                SoundLibrarySerializer.readFrom(
                    ByteArrayInputStream(bytes),
                )

            assertEquals(original, restored)
            assertEquals(10_000L, restored.find("a")?.startPositionMs)
            assertEquals(25_000L, restored.find("a")?.endPositionMs)
            assertEquals(5_000L, restored.find("b")?.startPositionMs)
            assertEquals(null, restored.find("b")?.endPositionMs)
        }

    @Test
    fun `fresh installations disable loop and simultaneous playback`() {
        val library = SoundLibrarySerializer.defaultValue

        assertEquals(false, library.defaultLoop)
        assertEquals(false, library.allowSimultaneousPlayback)
    }

    @Test
    fun `new sounds in a fresh installation use one-shot playback`() {
        val library =
            SoundLibrarySerializer.defaultValue
                .withSound("a", "content://a", "Sound A")

        assertEquals(false, library.sounds.single().loop)
    }

    @Test
    fun `initial playback settings survive serialization round trip`() =
        runTest {
            val original =
                SoundLibrarySerializer.defaultValue
                    .withSound("a", "content://a", "Sound A")

            val bytes =
                ByteArrayOutputStream()
                    .also {
                        SoundLibrarySerializer.writeTo(original, it)
                    }.toByteArray()

            val restored =
                SoundLibrarySerializer.readFrom(
                    ByteArrayInputStream(bytes),
                )

            assertEquals(original, restored)
            assertEquals(false, restored.defaultLoop)
            assertEquals(false, restored.allowSimultaneousPlayback)
            assertEquals(false, restored.sounds.single().loop)
        }

    @Test
    fun `existing library without playback settings preserves previous defaults`() =
        runTest {
            val json =
                """
                {
                    "boards": [
                        {
                            "id": "default",
                            "name": "Default",
                            "sounds": [
                                {
                                    "id": "a",
                                    "uri": "content://a",
                                    "name": "Sound A"
                                }
                            ]
                        }
                    ],
                    "activeBoardId": "default"
                }
                """.trimIndent()

            val restored =
                SoundLibrarySerializer.readFrom(
                    ByteArrayInputStream(json.toByteArray()),
                )

            assertEquals(true, restored.defaultLoop)
            assertEquals(true, restored.allowSimultaneousPlayback)
            assertEquals(true, restored.sounds.single().loop)
        }
}

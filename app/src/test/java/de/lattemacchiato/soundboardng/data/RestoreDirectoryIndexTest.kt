package de.lattemacchiato.soundboardng.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RestoreDirectoryIndexTest {
    private fun entry(
        id: String,
        name: String,
        mimeType: String = "audio/mpeg",
    ) = RestoreDirectoryIndex.Entry(id, name, mimeType)

    @Test
    fun emptyIndexHasNoMatches() {
        val index = RestoreDirectoryIndex()

        assertEquals(0, index.size)
        assertNull(index.findByName("Sound.mp3"))
        assertFalse(index.containsDocumentId("id"))
    }

    @Test
    fun newlyRegisteredDocumentIsImmediatelyVisible() {
        val index = RestoreDirectoryIndex()
        val document = entry("id", "Sound.mp3")

        assertNull(index.findByName("Sound.mp3"))
        index.add(document)

        assertEquals(1, index.size)
        assertSame(document, index.findByName("Sound.mp3"))
        assertSame(document, index.findByName("sound.MP3"))
        assertTrue(index.containsDocumentId("id"))
    }

    @Test
    fun directoryAndNonAudioEntriesParticipateInCollisionDetection() {
        val index = RestoreDirectoryIndex()
        val folder = entry("folder", "Sounds", "vnd.android.document/directory")
        val textFile = entry("text", "README.txt", "text/plain")
        val audio = entry("audio", "Sound.mp3")

        listOf(folder, textFile, audio).forEach(index::add)

        assertEquals(3, index.size)
        assertSame(folder, index.findByName("sounds"))
        assertSame(textFile, index.findByName("readme.TXT"))
        assertSame(audio, index.findByName("SOUND.MP3"))
    }

    @Test
    fun caseInsensitiveDuplicateNamesPreserveFirstMatchAndAllIds() {
        val index = RestoreDirectoryIndex()
        val first = entry("id1", "Ton.mp3")
        val second = entry("id2", "ton.mp3")
        val third = entry("id3", "Ton.mp3")

        listOf(first, second, third).forEach(index::add)

        assertEquals(3, index.size)
        assertSame(first, index.findByName("TON.MP3"))
        assertTrue(index.containsDocumentId("id1"))
        assertTrue(index.containsDocumentId("id2"))
        assertTrue(index.containsDocumentId("id3"))
    }

    @Test
    fun documentIdsRemainCaseSensitive() {
        val index = RestoreDirectoryIndex()

        index.add(entry("Id", "First.mp3"))
        assertFalse(index.containsDocumentId("ID"))

        index.add(entry("ID", "Second.mp3"))

        assertEquals(2, index.size)
        assertTrue(index.containsDocumentId("Id"))
        assertTrue(index.containsDocumentId("ID"))
    }

    @Test
    fun duplicateDocumentIdIsRejectedWithoutChangingIndex() {
        val index = RestoreDirectoryIndex()
        val original = entry("id", "Original.mp3")
        index.add(original)

        assertThrows(IllegalStateException::class.java) {
            index.add(entry("id", "Other.mp3"))
        }

        assertEquals(1, index.size)
        assertSame(original, index.findByName("Original.mp3"))
        assertNull(index.findByName("Other.mp3"))
    }

    @Test
    fun invalidMetadataIsRejectedWithoutChangingIndex() {
        val index = RestoreDirectoryIndex()
        val original = entry("id", "Original.mp3")
        index.add(original)

        val invalidEntries =
            listOf(
                entry("", "MissingId.mp3"),
                entry("missing-name", ""),
                entry("missing-type", "MissingType.mp3", ""),
                entry("blank-type", "BlankType.mp3", " "),
            )

        invalidEntries.forEach { invalid ->
            assertThrows(IllegalStateException::class.java) {
                index.add(invalid)
            }

            assertEquals(1, index.size)
            assertSame(original, index.findByName("Original.mp3"))
            assertNull(index.findByName(invalid.name))
            assertFalse(index.containsDocumentId(invalid.documentId))
        }
    }

    @Test
    fun unicodeLookupMatchesPreviousCaseInsensitiveSearch() {
        val names =
            listOf(
                "I.mp3",
                "i.mp3",
                "\u0130.mp3",
                "\u0131.mp3",
                "K.mp3",
                "\u212A.mp3",
                "\u03A3.mp3",
                "\u03C2.mp3",
                "\u03C3.mp3",
                "Stra\u00DFe.mp3",
                "STRASSE.mp3",
                "\u00E9.mp3",
                "e\u0301.mp3",
                "\uD801\uDC00.mp3",
                "\uD801\uDC28.mp3",
            )
        val entries = names.mapIndexed { position, name -> entry("id-$position", name) }
        val index = RestoreDirectoryIndex()
        entries.forEach(index::add)

        for (name in names + listOf("k.MP3", "strasse.MP3", "missing.mp3")) {
            val expected = entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
            assertEquals("Lookup for $name", expected, index.findByName(name))
        }
    }

    @Test
    fun largeIndexContainsAllRegisteredDocuments() {
        val index = RestoreDirectoryIndex()

        repeat(1000) { number ->
            index.add(entry("id-$number", "$number.mp3"))
        }

        assertEquals(1000, index.size)
        repeat(1000) { number ->
            assertEquals("id-$number", index.findByName("$number.MP3")?.documentId)
            assertTrue(index.containsDocumentId("id-$number"))
        }
        assertNull(index.findByName("1000.mp3"))
    }

    @Test
    fun separateDirectoriesHaveIndependentIndexes() {
        val first = RestoreDirectoryIndex()
        val second = RestoreDirectoryIndex()
        val firstDocument = entry("first-id", "Sound.mp3")
        val secondDocument = entry("second-id", "Sound.mp3")

        first.add(firstDocument)
        assertNull(second.findByName("Sound.mp3"))

        second.add(secondDocument)
        assertSame(firstDocument, first.findByName("Sound.mp3"))
        assertSame(secondDocument, second.findByName("Sound.mp3"))
        assertFalse(second.containsDocumentId("first-id"))
    }
}

package de.lattemacchiato.soundboardng.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import java.util.TreeMap

/**
 * Restore-local snapshot of the documents directly inside a SAF directory.
 *
 * Includes directories and non-audio files for collision detection.
 * The snapshot is not a guarantee of exclusive access to external storage.
 */
internal class RestoreDirectoryIndex {
    data class Entry(
        val documentId: String,
        val name: String,
        val mimeType: String,
    )

    private val byId = mutableMapOf<String, Entry>()
    private val byName = TreeMap<String, Entry>(String.CASE_INSENSITIVE_ORDER)

    val size: Int
        get() = byId.size

    fun findByName(name: String): Entry? = byName[name]

    fun containsDocumentId(documentId: String): Boolean = documentId in byId

    /**
     * Registers an existing document or a successfully created document.
     * Preserve the first match when names differ only in case.
     */
    fun add(entry: Entry) {
        check(entry.documentId.isNotEmpty()) {
            "Missing document ID"
        }
        check(entry.name.isNotEmpty()) {
            "Missing document name"
        }
        check(entry.mimeType.isNotBlank()) {
            "Missing document MIME type"
        }
        check(!containsDocumentId(entry.documentId)) {
            "Duplicate document ID: ${entry.documentId}"
        }

        byId[entry.documentId] = entry
        byName.putIfAbsent(entry.name, entry)
    }
}

/**
 * Reads document IDs, display names and MIME types in one provider query.
 *
 * The directory URI must be a document URI within the selected SAF tree.
 * An unsuccessful or detectably incomplete query must not be interpreted
 * as an empty directory.
 */
internal fun readRestoreDirectoryIndex(
    resolver: ContentResolver,
    directoryUri: Uri,
): RestoreDirectoryIndex {
    val childrenUri =
        DocumentsContract.buildChildDocumentsUriUsingTree(
            directoryUri,
            DocumentsContract.getDocumentId(directoryUri),
        )

    val index = RestoreDirectoryIndex()

    val cursor =
        resolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            ),
            null,
            null,
            null,
        ) ?: error("Cannot read external restore directory: $directoryUri")

    cursor.use {
        check(!cursor.extras.getBoolean(DocumentsContract.EXTRA_LOADING)) {
            "External restore directory is still loading: $directoryUri"
        }
        check(cursor.extras.getString(DocumentsContract.EXTRA_ERROR).isNullOrEmpty()) {
            "Cannot read external restore directory: $directoryUri"
        }

        val idColumn =
            cursor.getColumnIndexOrThrow(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            )
        val nameColumn =
            cursor.getColumnIndexOrThrow(
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            )
        val mimeColumn =
            cursor.getColumnIndexOrThrow(
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            )

        while (cursor.moveToNext()) {
            index.add(
                RestoreDirectoryIndex.Entry(
                    documentId =
                        checkNotNull(cursor.getString(idColumn)) {
                            "Missing document ID in $directoryUri"
                        },
                    name =
                        checkNotNull(cursor.getString(nameColumn)) {
                            "Missing document name in $directoryUri"
                        },
                    mimeType =
                        checkNotNull(cursor.getString(mimeColumn)) {
                            "Missing document MIME type in $directoryUri"
                        },
                ),
            )
        }

        check(index.size == cursor.count) {
            "Incomplete external restore directory: $directoryUri"
        }
    }

    return index
}

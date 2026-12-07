package com.folio.notes.library

import com.folio.notes.model.Folder

internal fun notebookFolderTarget(
    notebookFolderId: String?,
    currentFolderId: String?,
    folders: List<Folder>,
    selecting: Boolean,
    pickingNotebook: Boolean,
): String? {
    if (selecting || pickingNotebook || notebookFolderId == currentFolderId) return null
    return notebookFolderId?.takeIf { id -> folders.any { it.id == id } }
}

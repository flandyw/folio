package com.folio.notes.editor

internal data class EditorCommand(val title: String, val keys: String = "", val enabled: Boolean = true,
    val reason: String = "", val run: () -> Unit)

/** Every word may match the action, its shortcut or the explanation of why it is unavailable. */
internal fun matchingEditorCommands(commands: List<EditorCommand>, query: String): List<EditorCommand> {
    val plus = Regex("[\\s\\p{Z}]*\\+[\\s\\p{Z}]*")
    val normalized = query.replace(plus, "+").trim()
    val words = normalized.split(Regex("[\\s\\p{Z}]+")).filter { it.isNotBlank() }
    return commands.filter { command ->
        val text = "${command.title} ${command.keys} ${command.reason}".replace(plus, "+")
        words.all { text.contains(it, ignoreCase = true) }
    }.sortedByDescending { command ->
        normalized.isNotEmpty() && (command.title.equals(normalized, ignoreCase = true) ||
            command.keys.replace(plus, "+").equals(normalized, ignoreCase = true))
    }
}

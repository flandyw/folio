package com.folio.notes.editor

internal data class EditorCommand(val title: String, val keys: String = "", val enabled: Boolean = true,
    val reason: String = "", val run: () -> Unit)

/** Every word may match the action, its shortcut or, while it is unavailable, the explanation why. */
internal fun matchingEditorCommands(commands: List<EditorCommand>, query: String): List<EditorCommand> {
    val plus = Regex("[\\s\\p{Z}]*\\+[\\s\\p{Z}]*")
    val space = Regex("[\\s\\p{Z}]+")
    fun normalize(text: String) = text.replace(plus, "+").replace(space, " ").trim()
    val normalized = normalize(query)
    val words = normalized.split(' ').filter { it.isNotBlank() }
    return commands.filter { command ->
        val text = normalize("${command.title} ${command.keys} ${if (command.enabled) "" else command.reason}")
        words.all { text.contains(it, ignoreCase = true) }
    }.sortedByDescending { command ->
        normalized.isNotEmpty() && (normalize(command.title).equals(normalized, ignoreCase = true) ||
            normalize(command.keys).equals(normalized, ignoreCase = true))
    }
}

/** The highlighted row after [step] (±1), from the same clamped row the list shows, so a shrunk list never skips. */
internal fun cycledCommandIndex(highlighted: Int, available: Int, step: Int): Int {
    if (available <= 0) return 0
    return (highlighted.coerceIn(0, available - 1) + step).mod(available)
}

package com.folio.notes.planner

internal fun calendarAgendaText(plan: Calendar.Plan, classes: List<Calendar.Period>): String? {
    val open = plan.items.filterNot { it.done || it.skipped }
    if (classes.isEmpty() && open.isEmpty()) return null

    return buildString {
        append("Agenda for ${plan.date}")
        for (period in classes) {
            val time = listOf(period.start, period.end).filter { it.isNotBlank() }.joinToString("–")
            append('\n').append(agendaLine("Class", time, period.subject.ifEmpty { period.name }))
        }
        for (item in open) {
            val type = if (item.kind == Calendar.Kind.EVENT) item.detail.substringBefore(" · ").ifEmpty { item.kind.label }
                else item.kind.label
            append('\n').append(agendaLine(type, item.time, item.title))
        }
    }
}

private fun agendaLine(type: String, time: String, title: String): String =
    listOfNotNull(type, time.takeIf { it.isNotBlank() }, title).joinToString(" · ")

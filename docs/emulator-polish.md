# Emulator polish pass

Refinements found by walking the app on an Android 15 emulator, as a 2560×1600 tablet (light and dark) and as a 1080×2400 phone. Earlier passes (`app-polish.md`, `ui-path-polish.md`) were made without a device.

## Shell and shared components

1. `ui/FolioChips.kt`: New shared `FilterChip` with a visible outline when unselected and an accent outline when selected, so choice chips no longer vanish into dialog and card surfaces. Every screen's filter chips use it.
2. `app/FolioApp.kt`: Give the Focal section tabs the same top gap as every other destination's heading.
3. `progress/ExamDialogs.kt`: `ChoiceField` is a labelled row with its value and a chevron instead of an outlined button that read as a disabled text field (Planner Score and Grades, exam dialogs).
4. `progress/ProgressComponents.kt`: Cap empty-state body copy at a readable measure.
5. `settings/SettingsComponents.kt`, `settings/SettingsPages.kt`: Rows that act at once (back up now, copy version info, check for updates) no longer show a navigation chevron.

## Library and notebooks

6. `app/NotebookDialogs.kt`: Paper styles wrap instead of scrolling off the dialog edge; "Fine 20 px grid" is "Fine squares".
7. `library/LibraryScreen.kt`, `music/`: "Search favourites" and "Unfavourite" match the app's spelling everywhere else.
8. `music/MusicScreen.kt`: The empty shelf copy wraps naturally instead of at a hard line break that orphaned a word on phones.
9. `vcaa/VcaaLibraryPanel.kt`: Subject and paper search placeholders stay on one line.

## Editor

10. `editor/toolbar/ToolPopovers.kt`: Every brush is visible in the pen popover: brushes share even rows rather than a clipped horizontal scroller.
11. `editor/toolbar/ToolPopovers.kt`, `ToolOptions.kt`: Ink, stroke and graph previews sit on page white in every theme. In dark mode they previously drew dark ink on a near-black tile.
12. `editor/toolbar/LayersPopover.kt`: The active layer uses the selected treatment of the page browser (sage fill, accent outline) instead of a heavy terracotta block with low-contrast icons.
13. `editor/page/EditorPageBrowser.kt`: "Select pages" shares the hint row instead of floating on its own line.
14. `editor/EditorSearchPanels.kt`: Find in document has a search icon, even insets and a one-line placeholder.

## Study

15. `study/StudyTimerScreen.kt`, `study/FocalStudyPanel.kt`: On phones the streak and average tiles scroll with the page; pinned, they took a fifth of the screen and the timer slid under them.
16. `study/StudyTimeline.kt`: Zoom controls and quick-log chips scroll sideways when the card is narrow; "Now" and "1h 30m" no longer break into a column of letters.
17. `study/FocalStudyPanel.kt`: History date filters carry calendar icons and the search field a search icon.

## Mistakes and Progress

18. `mistakes/MistakesScreen.kt`: Signed out, the screen explains what Mistakes is for and offers one clear Connect Focal action.
19. `progress/ProgressComponents.kt`: The hero's decoration is drawn behind the card and no longer inflates its height.
20. `progress/ProgressScreen.kt`: Weekly activity spans the row when there are no upcoming exams, instead of leaving half the screen empty.

## Planner

21. `planner/CalendarTab.kt`: The month title never truncates on a tablet; Go to date is an icon beside Today.
22. `planner/CalendarTab.kt`: Phones get the month on its own line and one action row (Today, go to date, timetable, Task, Event) instead of buttons wrapping where they fell.
23. `planner/CalendarTab.kt`: An empty day says "Nothing planned" once; the timetable prompt is a short one-line action with an icon.
24. `planner/CalendarTab.kt`: Weekend cells are a faint tint of the surface, not near-black blocks in dark mode.
25. `planner/GradesTab.kt`: Subject and Exam sit side by side on wide screens; the score field is no wider than a score.
26. `planner/PlannerScreen.kt`: Stoplight's import action lives inside its empty state; Scaling year is sized to its content.

## Not covered on the emulator

Focal sign-in and synced data, PDF/VCAA/Music imports, backup and restore, stylus pressure and palm rejection, split view, TalkBack.

package com.folio.notes.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Folio's 24 dp glyphs share a 2 dp round stroke. Paired states keep the same silhouette. */
internal object FolioIcons {
    private val ink = SolidColor(Color.Black)
    private fun icon(line: String, solid: String = "", mirror: Boolean = false): Lazy<ImageVector> = lazy {
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f, autoMirror = mirror).apply {
            if (solid.isNotEmpty()) addPath(addPathNodes(solid), fill = ink)
            addPath(addPathNodes(line), stroke = ink, strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        }.build()
    }

    val Library by icon("M3 5v15M7 4v16M11 4h4v16h-4zM18 5l3 14") // Folio custom

    // Tools
    val Pen by icon("M4 20l1-5L16 4q2-2 4 0t0 4L9 19zM13 7l4 4M5 15l4 4M12 21h8") // Folio custom
    val Pencil by icon("M3 21l2-7L16 3q1-1 2 0l3 3q1 1 0 2L10 19zM5 14l5 5M14 5l5 5M8 16l8-8") // Folio custom
    val Fountain by icon("M3 21l4-12 8-3 3 3-3 8zM12 5l2-2 7 7-2 2M3 21l7-7M10 13a1 1 0 1 1 2 0a1 1 0 1 1-2 0") // Folio custom
    val Marker by icon("M8 3h8v11l-2 3h-4l-2-3zM8 12h8M10 17v4l4-1v-3M11 6h2") // Folio custom
    val Brush by icon("M9 14L18 3q1-1 2 0t0 2L12 16M10 13l3 2M3 21q2-1 2-4c0-5 8-4 6 1q-1 4-8 3z") // Folio custom
    val Highlighter by icon("M10 16l-3-3 9-10 5 5-9 10zM8 14l-4 4h6l1-1M3 21h15M13 7l5 5") // Folio custom
    val Eraser by icon("M8 20l-5-5q-1-1 0-2L13 3q1-1 2 0l6 6q1 1 0 2l-9 9zM7 9l8 8M12 20h9") // Folio custom
    val Lasso by icon("M6 16C-3 7 13-1 20 7c6 8-8 14-13 10M7 17q-2 4 3 5t6-2M4 17a2 2 0 1 0 4 0a2 2 0 1 0-4 0") // Folio custom
    val Text by icon("M4 8V4h16v4M12 4v16M8 20h8") // Folio custom
    val Hand by icon("M7 13V6a1.75 1.75 0 0 1 3.5 0v5M10.5 6V4a1.75 1.75 0 0 1 3.5 0v7M14 6a1.75 1.75 0 0 1 3.5 0v6M17.5 9a1.75 1.75 0 0 1 3.5 0v5a8 8 0 0 1-14 5l-4-5q-1-3 2-2l2 1") // Folio custom
    val Sticky by icon("M6 3h12q3 0 3 3v8l-7 7H6q-3 0-3-3V6q0-3 3-3zM14 21v-5q0-2 2-2h5M7 8h9M7 12h4") // Folio custom
    val Laser by icon("M3 18l7-7 3 3-7 7H3zM15 9h.2M15 3v2M19 9h2M18 6l2-2M10 4l1 1M19 13l1 1") // Folio custom
    val Ruler by icon("M2 15L15 2l7 7L9 22zM6 11l3 3M9 8l2 2M12 5l3 3") // Folio custom
    val MarkArea by icon("M3 8V5q0-2 2-2h3M16 3h3q2 0 2 2v3M21 16v3q0 2-2 2h-3M8 21H5q-2 0-2-2v-3 M7 12h10M12 7v10") // Folio custom

    // Shapes: outlines, because that is what the tools draw
    val Line by icon("M4 20L20 4M3 18v3h3M18 3h3v3") // Folio custom
    val Rectangle by icon("M6 4h12q3 0 3 3v10q0 3-3 3H6q-3 0-3-3V7q0-3 3-3z") // Folio custom
    val Ellipse by icon("M2 12a10 8 0 1 0 20 0a10 8 0 1 0-20 0z") // Folio custom
    val Triangle by icon("M12 3l10 17H2z") // Folio custom
    val Diamond by icon("M12 2l10 10-10 10L2 12z") // Folio custom
    val Pentagon by icon("M12 2l10 8-4 11H6L2 10z") // Folio custom
    val Hexagon by icon("M12 2l9 5v10l-9 5-9-5V7z") // Folio custom
    val Star by icon("M12 2l3 6 7 1-5 5 1 7-6-3-6 3 1-7-5-5 7-1z") // Folio custom
    val StarFilled by icon("M12 2l3 6 7 1-5 5 1 7-6-3-6 3 1-7-5-5 7-1z", "M12 2l3 6 7 1-5 5 1 7-6-3-6 3 1-7-5-5 7-1z") // Folio custom
    val Graph by icon("M4 3v17h17M7 15q4-12 7-6t7-5") // Folio custom
    val Move by icon("M12 2v20M2 12h20M9 5l3-3 3 3M9 19l3 3 3-3M5 9l-3 3 3 3M19 9l3 3-3 3") // Folio custom

    // Bar
    val Undo by icon("M9 4L3 10l6 6M4 10h9q8 0 8 9", mirror = true) // Folio custom
    val Redo by icon("M15 4l6 6-6 6M20 10h-9q-8 0-8 9", mirror = true) // Folio custom
    val More by icon("M4 12h1M11.5 12h1M19 12h1") // Folio custom
    val MoreVertical by icon("M12 4v1M12 11.5v1M12 19v1") // Folio custom
    val ChevronDown by icon("M5 9l7 7 7-7") // Folio custom
    val ChevronUp by icon("M5 15l7-7 7 7") // Folio custom
    val ChevronRight by icon("M9 5l7 7-7 7", mirror = true) // Folio custom
    val Tune by icon("M3 7h4m5 0h9M3 17h9m5 0h4M7 7a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0-5 0M12 17a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0-5 0") // Folio custom
    val Pages by icon("M3 4h7v7H3zM14 4h7v7h-7zM3 15h7v5H3zM14 15h7v5h-7z") // Folio custom
    val Grid by icon("M7 3h10q4 0 4 4v10q0 4-4 4H7q-4 0-4-4V7q0-4 4-4z M9 3v18M15 3v18M3 9h18M3 15h18") // Folio custom
    val Search by icon("M3 10a7 7 0 1 0 14 0a7 7 0 1 0-14 0M15 15l6 6") // Folio custom
    val Layers by icon("M2 8l10-5 10 5-10 5zM3 12l9 5 9-5M3 16l9 5 9-5") // Folio custom
    val AddPage by icon("M10 21H6q-2 0-2-2V5q0-2 2-2h8l6 6v1M14 3v6h6 M13 17h9M17.5 12.5v9") // Folio custom
    val Bookmark by icon("M5 21V6q0-3 3-3h8q3 0 3 3v15l-7-5z") // Folio custom
    val BookmarkFilled by icon("M5 21V6q0-3 3-3h8q3 0 3 3v15l-7-5z", "M5 21V6q0-3 3-3h8q3 0 3 3v15l-7-5z") // Folio custom
    val Image by icon("M7 3h10q4 0 4 4v10q0 4-4 4H7q-4 0-4-4V7q0-4 4-4z M4 18l5-5 3 3 4-5 5 5M8 8h.3") // Folio custom
    val Fit by icon("M3 8V5q0-2 2-2h3M16 3h3q2 0 2 2v3M21 16v3q0 2-2 2h-3M8 21H5q-2 0-2-2v-3") // Folio custom
    val FitAll by icon("M3 8V5q0-2 2-2h3M16 3h3q2 0 2 2v3M21 16v3q0 2-2 2h-3M8 21H5q-2 0-2-2v-3 M7 12q5-8 10 0-5 8-10 0M12 12h.1") // Folio custom
    val Sparkle by icon("M10 3Q10 12 2 13q8 1 8 9 1-8 9-9-8-1-9-10zM19 2v6M16 5h6") // Folio custom
    val Split by icon("M7 3h10q4 0 4 4v10q0 4-4 4H7q-4 0-4-4V7q0-4 4-4z M12 3v18M6 12h2M16 12h2") // Folio custom
    val Share by icon("M12 15V3M7 8l5-5 5 5M4 12v6q0 3 3 3h10q3 0 3-3v-6") // Folio custom
    val Back by icon("M21 12H3l7-7M3 12l7 7", mirror = true) // Folio custom
    val Alert by icon("M2.5 12a9.5 9.5 0 1 0 19 0a9.5 9.5 0 1 0-19 0z M12 7v6m0 4h.1") // Folio custom
    val Keyboard by icon("M5 5h14q3 0 3 3v8q0 3-3 3H5q-3 0-3-3V8q0-3 3-3z M6 10h.2M10 10h.2M14 10h.2M18 10h.2M8 15h8") // Folio custom
    val Lock by icon("M6 10h12q2 0 2 2v7q0 2-2 2H6q-2 0-2-2v-7q0-2 2-2zM12 14v3 M7 10V8a5 5 0 0 1 10 0v2") // Folio custom
    val Unlock by icon("M6 10h12q2 0 2 2v7q0 2-2 2H6q-2 0-2-2v-7q0-2 2-2zM12 14v3 M7 10V8a5 5 0 0 1 9.5-2") // Folio custom
    val Visible by icon("M2 12Q12-3 22 12 12 27 2 12zM9 12a3 3 0 1 0 6 0a3 3 0 1 0-6 0") // Folio custom
    val Hidden by icon("M3 3l18 18M9 6q8-3 13 6l-3 4M5 8l-3 4q5 9 14 6") // Folio custom
    val Pause by icon("M7 5h3v14H7zM14 5h3v14h-3z") // Folio custom
    val Book by icon("M12 6Q8 3 2 5v14q6-2 10 1 4-3 10-1V5q-6-2-10 1v14") // Folio custom

    // Actions
    val Copy by icon("M7 7V5q0-2 2-2h10q2 0 2 2v10q0 2-2 2h-2M5 7h10q2 0 2 2v10q0 2-2 2H5q-2 0-2-2V9q0-2 2-2z") // Folio custom
    val Duplicate by icon("M7 7V3h14v14h-4M3 7h14v14H3zM7 14h6M10 11v6") // Folio custom
    val Cut by icon("M8 8l13 12M8 16L21 4M3 6a3 3 0 1 0 6 0a3 3 0 1 0-6 0M3 18a3 3 0 1 0 6 0a3 3 0 1 0-6 0") // Folio custom
    val Paste by icon("M8 5H5v16h14V5h-3M8 3h8v4H8z M8 12h8M8 16h5") // Folio custom
    val Style by icon("M12 2Q4 11 4 14a8 8 0 0 0 16 0q0-3-8-12zM8 14q0 3 3 4") // Folio custom
    val Delete by icon("M3 6h18M9 3h6M5 6l1 15h12l1-15 M10 10v7M14 10v7") // Folio custom
    val MoveToPage by icon("M10 21H6q-2 0-2-2V5q0-2 2-2h8l6 6v1M14 3v6h6 M11 16h11l-4-4m4 4-4 4", mirror = true) // Folio custom
    val Tidy by icon("M3 18L15 6l3 3L6 21zM11 10l3 3M6 3v5M3.5 5.5h5M19 14v6M16 17h6") // Folio custom
    val Handwriting by icon("M2 17C6 13 13 0 8 3S2 23 10 14s-1 8 6 0q1 5 6 1M4 21h16") // Folio custom
    val ToText by icon("M3 8V5q0-2 2-2h3M16 3h3q2 0 2 2v3M21 16v3q0 2-2 2h-3M8 21H5q-2 0-2-2v-3 M8 10V8h8v2M12 8v8M10 16h4") // Folio custom
    val Align by icon("M4 3v18M8 6h13v4H8zM8 14h8v4H8z") // Folio custom
    val Snippet by icon("M4 20h16M3 16v-2q0-3 6-3l-1-5a4 4 0 0 1 8 0l-1 5q6 0 6 3v2z") // Folio custom
    val SelectAll by icon("M3 8V5q0-2 2-2h3M16 3h3q2 0 2 2v3M21 16v3q0 2-2 2h-3M8 21H5q-2 0-2-2v-3 M3 11v2M21 11v2M11 3h2M11 21h2") // Folio custom
    val Close by icon("M5 5l14 14M19 5L5 19") // Folio custom
    val Check by icon("M3 12l6 6L21 5") // Folio custom
    val RotateLeft by icon("M4 4v6h6M4 10a9 9 0 1 1 2 8") // Folio custom
    val RotateRight by icon("M20 4v6h-6M20 10a9 9 0 1 0-2 8") // Folio custom
    val Crop by icon("M6 2v16h16M2 6h16v16") // Folio custom
    val Expand by icon("M3 10V3h7M3 3l7 7M21 14v7h-7M21 21l-7-7") // Folio custom
    val ToFront by icon("M3 3h12v12H3zM9 18v3h12V9h-3") // Folio custom
    val ToBack by icon("M9 9h12v12H9zM6 15H3V3h12v3") // Folio custom
    val Rename by icon("M10 3h5M10 21h5M12 3v18M8 7H3v10h5M16 7h5v10h-5") // Folio custom
    val Reorder by icon("M8 5h1M15 5h1M8 12h1M15 12h1M8 19h1M15 19h1") // Folio custom
    val Up by icon("M12 21V3L5 10M12 3l7 7") // Folio custom
    val Down by icon("M12 3v18l-7-7M12 21l7-7") // Folio custom
    val Plus by icon("M4 12h16M12 4v16") // Folio custom
    val Minus by icon("M4 12h16") // Folio custom
    val Flag by icon("M5 21V4q4-2 8 0t7 0v10q-3 2-7 0t-8 0", "M5 21V4q4-2 8 0t7 0v10q-3 2-7 0t-8 0") // Folio custom
    val FlagOutline by icon("M5 21V4q4-2 8 0t7 0v10q-3 2-7 0t-8 0") // Folio custom
    val TextSize by icon("M2 8V5h12v3M8 5v14M5 19h6M14 12h8M18 12v7") // Folio custom
    val ClearInk by icon("M3 13L14 2l8 8-9 9H9zM7 9l8 8M2 22h20") // Folio custom
    val Paper by icon("M7 3h7l6 6v10q0 2-2 2H7q-3 0-3-3V6q0-3 3-3zM14 3v6h6") // Folio custom
    val ClearPage by icon("M10 21H6q-2 0-2-2V5q0-2 2-2h8l6 6v1M14 3v6h6 M14 14l7 7M21 14l-7 7") // Folio custom
    val Lines by icon("M4 5h16M4 10h16M4 15h16M4 20h10") // Folio custom
    val Resize by icon("M3 16V3h13M7 17l14-14M13 3h8v8M3 21h18v-6") // Folio custom
    val Timer by icon("M4 14a8 8 0 1 0 16 0a8 8 0 1 0-16 0M9 2h6M12 2v4M12 14l4-4M18 8l2-2") // Folio custom
    val Home by icon("M2 11L12 3l10 8M5 10v11h5v-7h4v7h5V10") // Folio custom

    // Navigation and playback
    val Forward by icon("M3 12h18l-7-7M21 12l-7 7", mirror = true) // Folio custom
    val ChevronLeft by icon("M15 5l-7 7 7 7", mirror = true) // Folio custom
    val DropDown by icon("M6 9l6 6 6-6z") // Folio custom
    val Return by icon("M21 5v9H3l5-5M3 14l5 5", mirror = true) // Folio custom
    val Tab by icon("M3 12h13l-5-5M16 12l-5 5M21 4v16", mirror = true) // Folio custom
    val Menu by icon("M3 6h18M3 12h14M3 18h18") // Folio custom
    val MenuOpen by icon("M7 3h10q4 0 4 4v10q0 4-4 4H7q-4 0-4-4V7q0-4 4-4z M9 3v18M16 9l-3 3 3 3", mirror = true) // Folio custom
    val OpenInNew by icon("M10 4H4v16h16v-6M12 12l9-9M14 3h7v7", mirror = true) // Folio custom
    val Login by icon("M13 4h7v16h-7M2 12h13l-5-5M15 12l-5 5", mirror = true) // Folio custom
    val Logout by icon("M11 4H4v16h7M9 12h13l-5-5M22 12l-5 5", mirror = true) // Folio custom
    val Fullscreen by icon("M3 10V3h7M14 3h7v7M21 14v7h-7M10 21H3v-7") // Folio custom
    val FullscreenExit by icon("M3 9h6V3M15 3v6h6M21 15h-6v6M9 21v-6H3") // Folio custom
    val ZoomIn by icon("M3 10a7 7 0 1 0 14 0a7 7 0 1 0-14 0M15 15l6 6 M7 10h6M10 7v6") // Folio custom
    val SearchOff by icon("M3 10a7 7 0 1 0 14 0a7 7 0 1 0-14 0M15 15l6 6 M8 8l4 4M12 8l-4 4") // Folio custom
    val AlignTop by icon("M3 3h18M5 7h5v14H5zM14 7h5v9h-5z") // Folio custom
    val AlignBottom by icon("M3 21h18M5 3h5v14H5zM14 8h5v9h-5z") // Folio custom
    val SwapVertical by icon("M7 20V4L3 8M7 4l4 4M17 4v16l-4-4M17 20l4-4") // Folio custom
    val SwapHorizontal by icon("M4 7h16l-4-4M20 7l-4 4M20 17H4l4-4M4 17l4 4") // Folio custom
    val Merge by icon("M5 21v-3q0-4 7-6t7-6V3M12 12V3l-4 4M12 3l4 4") // Folio custom
    val Play by icon("M6 4l14 8-14 8z") // Folio custom
    val Stop by icon("M5 5h14v14H5z") // Folio custom
    val SkipNext by icon("M4 5l11 7-11 7zM20 5v14") // Folio custom
    val Shuffle by icon("M3 6c9 0 9 12 18 12l-3-3M21 18l-3 3M3 18q4 0 6-4M15 8q2-2 6-2l-3-3M21 6l-3 3") // Folio custom
    val Repeat by icon("M3 11q0-6 6-6h11l-3-3M20 5l-3 3M21 13q0 6-6 6H4l3-3M4 19l3 3") // Folio custom
    val Sync by icon("M4 4v6h6M20 20v-6h-6M4 10Q9-3 20 7M20 14Q15 27 4 17") // Folio custom
    val History by icon("M3 4v6h6M3 10a9 9 0 1 1 1 7M12 8v5l3 2") // Folio custom
    val Volume by icon("M3 9h4l5-5v16l-5-5H3z M16 8q4 4 0 8M19 5q6 7 0 14", mirror = true) // Folio custom
    val VolumeOff by icon("M3 9h4l5-5v16l-5-5H3z M16 9l6 6M22 9l-6 6", mirror = true) // Folio custom

    // Status
    val CheckCircle by icon("M2.5 12a9.5 9.5 0 1 0 19 0a9.5 9.5 0 1 0-19 0z M7 12l4 4 6-7") // Folio custom
    val CheckCircleOutline by icon("M21 11a9 9 0 1 1-7-8M8 11l4 4 9-10") // Folio custom
    val MinusCircle by icon("M2.5 12a9.5 9.5 0 1 0 19 0a9.5 9.5 0 1 0-19 0z M8 12h8") // Folio custom
    val PauseCircle by icon("M2.5 12a9.5 9.5 0 1 0 19 0a9.5 9.5 0 1 0-19 0z M10 9v6M14 9v6") // Folio custom
    val Pending by icon("M2.5 12a9.5 9.5 0 1 0 19 0a9.5 9.5 0 1 0-19 0z M7 12h.2M12 12h.2M17 12h.2") // Folio custom
    val Info by icon("M2.5 12a9.5 9.5 0 1 0 19 0a9.5 9.5 0 1 0-19 0z M12 7h.1M10 11h2v6M10 17h4") // Folio custom
    val Help by icon("M2.5 12a9.5 9.5 0 1 0 19 0a9.5 9.5 0 1 0-19 0z M9 9a3 3 0 1 1 5 2l-2 2v1M12 17h.1") // Folio custom
    val Warning by icon("M10 5q2-4 4 0l8 14q1 2-2 2H4q-3 0-2-2zM12 10v4m0 3h.1") // Folio custom
    val Priority by icon("M5 3h14v18l-7-4-7 4zM12 6v4m0 3h.1") // Folio custom
    val CheckAll by icon("M2 12l5 5L18 6M12 16l2 2 8-9") // Folio custom
    val AddTask by icon("M8 5H5v16h14V5h-3M8 3h8v4H8z M8 14h8M12 10v8") // Folio custom
    val Checklist by icon("M2 6l2 2 4-5M11 6h10M2 16l2 2 4-5M11 16h10", mirror = true) // Folio custom
    val Clock by icon("M2.5 12a9.5 9.5 0 1 0 19 0a9.5 9.5 0 1 0-19 0z M12 6v7l4 2") // Folio custom
    val ClockAdd by icon("M11 21a9 9 0 1 1 10-10M12 7v5l2 1 M13 17h9M17.5 12.5v9") // Folio custom
    val Hourglass by icon("M5 3h14M5 21h14M7 3v4q0 2 5 5t5 5v4M17 3v4q0 2-5 5t-5 5v4M10 18h4") // Folio custom
    val Speed by icon("M3 18a10 10 0 1 1 18 0H3zM12 15l5-6M6 12h1M12 7v1") // Folio custom
    val Flame by icon("M12 2q6 5 3 10 4-1 4-4 6 13-7 14Q1 21 5 10q2 3 4 2-2-5 3-10z") // Folio custom
    val Trophy by icon("M6 3h12v5a6 6 0 0 1-12 0zM6 5H2q0 7 5 7M18 5h4q0 7-5 7M12 14v6M7 21h10") // Folio custom
    val Stoplight by icon("M9 2h6q3 0 3 3v14q0 3-3 3H9q-3 0-3-3V5q0-3 3-3zM11 7h2M11 12h2M11 17h2") // Folio custom
    val Idea by icon("M9 17Q9 15 7 13a7 7 0 1 1 10 0q-2 2-2 4zM10 21h4M12 17v-6") // Folio custom
    val Sun by icon("M7 12a5 5 0 1 0 10 0a5 5 0 1 0-10 0M12 2v2M12 20v2M2 12h2M20 12h2M5 5l1 1M18 18l1 1M5 19l1-1M18 6l1-1") // Folio custom
    val Moon by icon("M21 15A10 10 0 0 1 9 3a9.5 9.5 0 1 0 12 12z") // Folio custom

    // Files, folders and cloud
    val File by icon("M7 3h7l6 6v10q0 2-2 2H7q-3 0-3-3V6q0-3 3-3zM14 3v6h6 M8 12h8M8 16h6") // Folio custom
    val Pdf by icon("M5 9V3h10l4 4v2M5 20h14M3 17v-5h2a1.5 1.5 0 0 1 0 3H3M10 12v5h1a2.5 2.5 0 0 0 0-5zM17 17v-5h4M17 15h3") // Folio custom
    val FindInPage by icon("M10 21H6q-2 0-2-2V5q0-2 2-2h8l6 6v1M14 3v6h6 M11 15a4 4 0 1 0 8 0a4 4 0 1 0-8 0M18 18l4 4") // Folio custom
    val Folder by icon("M3 6q0-2 2-2h5l3 3h6q2 0 2 2v9q0 2-2 2H5q-2 0-2-2z M3 10h18") // Folio custom
    val FolderOpen by icon("M3 18V5h7l3 3h7M3 20l3-9h16l-3 9z") // Folio custom
    val FolderAdd by icon("M3 6q0-2 2-2h5l3 3h6q2 0 2 2v9q0 2-2 2H5q-2 0-2-2z M9 14h6M12 11v6") // Folio custom
    val FolderOff by icon("M3 3l18 18M8 4h2l3 3h6q2 0 2 2v7M3 8v10q0 2 2 2h11") // Folio custom
    val Archive by icon("M3 4h18v5H3zM5 9v11h14V9M10 13h4") // Folio custom
    val Save by icon("M4 3h12l5 5v13H3V3zM8 3v6h7V3M8 21v-7h8v7") // Folio custom
    val Storage by icon("M3 8a9 4 0 1 0 18 0a9 4 0 1 0-18 0M3 8v8a9 4 0 0 0 18 0V8M3 12a9 4 0 0 0 18 0") // Folio custom
    val Download by icon("M12 3v12l-5-5M12 15l5-5M3 16v4h18v-4") // Folio custom
    val CloudOff by icon("M3 3l18 18M8 6q8-5 10 4 6 1 3 7M5 10q-7 7 2 9h9") // Folio custom
    val CloudUpload by icon("M6 18a4.5 4.5 0 0 1 0-9 6 6 0 0 1 12 0 4.5 4.5 0 0 1 1 9 M12 21V11l-4 4M12 11l4 4") // Folio custom
    val CloudDone by icon("M6 18a4.5 4.5 0 0 1 0-9 6 6 0 0 1 12 0 4.5 4.5 0 0 1 1 9 M8 15l3 3 6-7") // Folio custom
    val CloudSync by icon("M6 18a4.5 4.5 0 0 1 0-9 6 6 0 0 1 12 0 4.5 4.5 0 0 1 1 9 M9 16a4 4 0 1 1 1 3M9 13v3h3") // Folio custom
    val DeleteForever by icon("M3 6h18M9 3h6M5 6l1 15h12l1-15 M10 11l4 5M14 11l-4 5") // Folio custom
    val DeleteSweep by icon("M2 6h12M6 3h4M4 6l1 14h6l1-14M16 10h6M16 14h4M16 18h2") // Folio custom
    val Restore by icon("M3 4h18v4H3zM5 8v13h14V8M12 18v-7l-3 3M12 11l3 3") // Folio custom
    val Link by icon("M10 8l4-4a4.3 4.3 0 0 1 6 6l-4 4M8 10l-4 4a4.3 4.3 0 0 0 6 6l4-4M8 16l8-8") // Folio custom
    val LinkOff by icon("M3 3l18 18M11 7l3-3a4.3 4.3 0 0 1 6 6l-2 2M6 12l-2 2a4.3 4.3 0 0 0 6 6l3-3") // Folio custom

    // Content
    val Calendar by icon("M5 5h14q2 0 2 2v12q0 2-2 2H5q-2 0-2-2V7q0-2 2-2zM3 10h18M8 3v4M16 3v4") // Folio custom
    val Today by icon("M5 5h14q2 0 2 2v12q0 2-2 2H5q-2 0-2-2V7q0-2 2-2zM3 10h18M8 3v4M16 3v4 M8 13h3v3H8z") // Folio custom
    val CalendarCheck by icon("M5 5h14q2 0 2 2v12q0 2-2 2H5q-2 0-2-2V7q0-2 2-2zM3 10h18M8 3v4M16 3v4 M8 15l3 3 5-6") // Folio custom
    val CalendarOff by icon("M5 5h14q2 0 2 2v12q0 2-2 2H5q-2 0-2-2V7q0-2 2-2zM3 10h18M8 3v4M16 3v4 M10 13l4 4M14 13l-4 4") // Folio custom
    val BrokenImage by icon("M3 3l18 18M8 3h13v13M3 8v13h13M3 17l5-5 3 3") // Folio custom
    val ImageAdd by icon("M10 21H3V3h18v7M3 17l6-6 3 3M8 7h.2 M13 17h9M17.5 12.5v9") // Folio custom
    val List by icon("M4 5h16M4 12h16M4 19h16", mirror = true) // Folio custom
    val ListAdd by icon("M3 5h18M3 12h9M3 19h6 M13 17h9M17.5 12.5v9", mirror = true) // Folio custom
    val Bullets by icon("M3 5h1M3 12h1M3 19h1M9 5h12M9 12h12M9 19h12", mirror = true) // Folio custom
    val Numbered by icon("M3 4l2-1v6M3 15a2 2 0 1 1 3 2l-3 3h4M11 6h10M11 17h10", mirror = true) // Folio custom
    val Sort by icon("M3 5h17M3 11h10M3 17h6M18 10v11l-3-3M18 21l3-3", mirror = true) // Folio custom
    val Filter by icon("M3 5h18l-7 8v6l-4 2v-8z") // Folio custom
    val FilterOff by icon("M3 3l18 18M8 5h13l-6 7M4 8l6 6v7l4-2v-2") // Folio custom
    val AlignLeft by icon("M3 5h18M3 10h12M3 15h18M3 20h9") // Folio custom
    val AlignCenter by icon("M3 5h18M6 10h12M3 15h18M8 20h8") // Folio custom
    val AlignRight by icon("M3 5h18M9 10h12M3 15h18M12 20h9") // Folio custom
    val Wrap by icon("M3 5h18M3 11h14a4 4 0 0 1 0 8h-4l3-3M13 19l3 3M3 18h5", mirror = true) // Folio custom
    val Bold by icon("M6 4h7a4 4 0 0 1 0 8H6zM6 12h9a4 4 0 0 1 0 8H6z") // Folio custom
    val Italic by icon("M10 4h10M4 20h10M15 4L9 20") // Folio custom
    val Underline by icon("M6 3v8a6 6 0 0 0 12 0V3M4 21h16") // Folio custom
    val Sigma by icon("M19 7V4H5l8 8-8 8h14v-3") // Folio custom
    val Hash by icon("M10 3L7 21M17 3l-3 18M4 9h17M3 15h17") // Folio custom
    val At by icon("M16 12a4 4 0 1 1-8 0a4 4 0 1 1 8 0M16 8v6q0 4 4 2a9 9 0 1 0-5 5") // Folio custom
    val Braces by icon("M9 3q-3 0-3 3v3q0 3-3 3 3 0 3 3v3q0 3 3 3M15 3q3 0 3 3v3q0 3 3 3-3 0-3 3v3q0 3-3 3") // Folio custom
    val EditNote by icon("M12 4H5q-2 0-2 2v13q0 2 2 2h13q2 0 2-2v-6M9 15l1-4 9-9 3 3-9 9z", mirror = true) // Folio custom
    val Grading by icon("M8 5H5v16h14V5h-3M8 3h8v4H8z M8 14l3 3 5-6", mirror = true) // Folio custom
    val FactCheck by icon("M8 5H5v16h14V5h-3M8 3h8v4H8z M8 11h1M8 16h1M12 11h4M12 16h4") // Folio custom
    val BookmarkAdd by icon("M5 21V6q0-3 3-3h8q3 0 3 3v15l-7-5z M9 10h6M12 7v6") // Folio custom
    val Bookmarks by icon("M4 5v16l6-4 6 4V5zM8 2h12v15") // Folio custom
    val Tag by icon("M3 4h9l10 10-8 8L3 11zM8 8h.2") // Folio custom
    val Pin by icon("M14 3l7 7-3 1-4 4v4l-9-9h4l4-4zM9 15l-6 6") // Folio custom
    val Palette by icon("M13 21a9 9 0 1 1 8-10q0 4-5 3t-3 4q2 3 0 3zM7 12h.2M10 8h.2M15 8h.2") // Folio custom
    val Music by icon("M9 17V6l12-3v12M9 10l12-3M3 18a3 2.5 0 1 0 6 0a3 2.5 0 1 0-6 0M15 16a3 2.5 0 1 0 6 0a3 2.5 0 1 0-6 0") // Folio custom
    val QueueMusic by icon("M3 5h11M3 11h9M3 17h5M17 18V7l4 2M11 18a3 3 0 1 0 6 0a3 3 0 1 0-6 0") // Folio custom
    val MusicLibrary by icon("M3 6v15h14M6 3h15v15H6zM15 12V7l3 1M11 13a2 2 0 1 0 4 0a2 2 0 1 0-4 0") // Folio custom
    val MailRead by icon("M3 9l9-6 9 6v11H3zM3 9l9 6 9-6") // Folio custom

    // Charts and layout
    val Chart by icon("M3 3v18h18M7 14l5-6 4 4 5-7") // Folio custom
    val Insights by icon("M4 20v-4M10 20v-7M16 20v-4M3 11l7-6 5 5 6-6M17 4h4v4") // Folio custom
    val TrendUp by icon("M3 17l7-7 4 4 7-8M15 6h6v6") // Folio custom
    val TrendDown by icon("M3 7l7 7 4-4 7 8M15 18h6v-6") // Folio custom
    val BarChart by icon("M3 21V11h4v10zM10 21V3h4v18zM17 21V7h4v14z") // Folio custom
    val Route by icon("M4 5h12a3.5 3.5 0 1 1 0 7H8a3.5 3.5 0 1 0 0 7h12l-3-3M20 19l-3 3") // Folio custom
    val Infinity by icon("M12 12C5-1-3 17 6 17c5 0 7-10 12-10 9 0 1 18-6 5z") // Folio custom
    val Carousel by icon("M7 4h10v16H7zM3 7v10M21 7v10") // Folio custom
    val Agenda by icon("M7 3h10q4 0 4 4v10q0 4-4 4H7q-4 0-4-4V7q0-4 4-4z M3 9h18M8 9v12M12 13h5M12 17h3") // Folio custom
    val Dashboard by icon("M3 3h7v11H3zM14 3h7v6h-7zM3 18h7v3H3zM14 13h7v8h-7z") // Folio custom

    // People, devices and settings
    val School by icon("M2 9l10-5 10 5-10 5zM6 12v5q6 5 12 0v-5M22 9v7") // Folio custom
    val Account by icon("M2.5 12a9.5 9.5 0 1 0 19 0a9.5 9.5 0 1 0-19 0z M8 10a4 4 0 1 0 8 0a4 4 0 1 0-8 0M5 18q7-7 14 0") // Folio custom
    val Person by icon("M7 8a5 5 0 1 0 10 0a5 5 0 1 0-10 0M4 21q0-5 8-5t8 5") // Folio custom
    val People by icon("M5 8a4 4 0 1 0 8 0a4 4 0 1 0-8 0M2 20q0-5 7-5t7 5M16 4q7 4 0 8M18 15q4 1 4 5") // Folio custom
    val Tablet by icon("M6 3h12q2 0 2 2v14q0 2-2 2H6q-2 0-2-2V5q0-2 2-2zM11 17h2") // Folio custom
    val Phone by icon("M8 2h8q2 0 2 2v16q0 2-2 2H8q-2 0-2-2V4q0-2 2-2zM11 18h2M10 3h4") // Folio custom
    val KeyboardHide by icon("M5 5h14q3 0 3 3v8q0 3-3 3H5q-3 0-3-3V8q0-3 3-3z M6 9h.2M10 9h.2M14 9h.2M18 9h.2M9 13l3 3 3-3") // Folio custom
    val Settings by icon("M10 2h4l1 3 3 1 3-1 1 4-2 3 2 3-1 4-3-1-3 1-1 3h-4l-1-3-3-1-3 1-1-4 2-3-2-3 1-4 3 1 3-1zM8 12a4 4 0 1 0 8 0a4 4 0 1 0-8 0") // Folio custom

    val Clipboard get() = Paste
}

# Interface icons

`ui/FolioIcons.kt` contains the Folio vector catalogue. All glyphs use a 24 × 24 viewport, 2-unit strokes and round caps and joins. The app builds each vector on first use. There are no runtime asset downloads.

## Authoring rules

- Use path data with explicit arc flags for Compose. Keep the viewport fixed so related icons line up.
- Preserve mirroring for directional icons. Use the same contour for filled and outlined states of stars, bookmarks and flags.
- Set size, tint and accessibility labels at the call site. Use aliases when two actions share a symbol.
- Keep the launcher and splash artwork in sync with [the brand master](../brand/README.md).

## Verification

Run `node tools/icons-smoke.cjs` to check references, stroke style, duplicate glyphs, state contours and RTL rules. The JVM test `FolioIconsTest` builds each vector with the Compose parser. Inspect new glyphs at toolbar size on light and dark backgrounds on a device.

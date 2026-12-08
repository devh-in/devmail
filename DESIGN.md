# Devmail Design

## World
Risograph two-spot print. Warm paper, one blue ink, one fluorescent orange ink; where the inks overlap they print dark. Operate mode: the world supplies type, palette, density and one signature move. Navigation and controls stay standard Material 3.

## Color
- Light: paper #F3EEE4, ink navy #14163A, blue #2B3FD0 (primary), orange #FF6B35 (highlight/tertiary).
- Dark: deep navy surfaces, orange and lifted blue as inks.
- Roles live in `Theme.kt` (`MaterialTheme.colorScheme` plus `DevmailExtendedColors`: onSurfaceMuted, ink, onInk, highlight, onHighlight, overprint). Never hardcode colors in screens except the onboarding art.

## Type
Bundled Google Sans Flex. Display and headlines run heavy (W700-800, ROND 0) with slight negative tracking; body is regular. Scale lives in `Type.kt`.

## Shape and density
Radii 8/12/18/26/36. Flush list rows with hairline separation, no card-in-card, no side stripes. Touch targets at least 48dp.

## Signature
- `OverprintText`: an offset orange plate printed behind a blue title (screen titles).
- `OverprintDot`: unread marker, blue circle overprinted by orange with Multiply blending.

## Navigation and components
Standard Material: NavigationBar (Mail / Meet / Settings, orange indicator), one extended FAB for Compose, system Back, folder filter chips in `FolderRibbon`. Avatars are spot-ink squircles. Settings is a single list of rows under a blue identity panel.

## Rules
No eyebrow labels, no numbering, no identical icon-card grids, no system display face.

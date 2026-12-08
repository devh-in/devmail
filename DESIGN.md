# Devmail Design: Material 3 Expressive

Platform: Android, Jetpack Compose, material3 1.5 (Expressive APIs). One system for every screen.

## Color
Dynamic colour (wallpaper) on Android 12+, on by default and switchable in Settings. Fallback scheme: a violet-seeded tonal palette with a magenta tertiary, defined separately for light and dark in `Theme.kt`. `DevmailExtendedColors` is derived from whichever scheme is active, so nothing is hardcoded. Calls and the photo/video viewers always use the dark scheme.

## Type
Google Sans Flex. Rounded axis (ROND 100) at weight 600 for display, headline, title and label (the emphasised voice); regular, square axis for body.

## Shape
M3 Expressive scale (4, 8, 12, 16, 20, 28, 32, 48). Shape morphing: avatars morph from circle to cookie when selected; unread dot and onboarding art use `MaterialShapes`; buttons use `ButtonDefaults.shapes()`.

## Motion
`MotionScheme.expressive()` through `MaterialExpressiveTheme`; springs for the avatar morph and component state.

## Components
ShortNavigationBar (Mail, Meet, Settings); FloatingActionButtonMenu for compose and new meeting; HorizontalFloatingToolbar for bulk actions; LargeFlexibleTopAppBar on every settings screen; LoadingIndicator for refresh; flat list rows on the surface colour.

## Rules
No hardcoded colours in screens; use `MaterialTheme.colorScheme` roles. Login takes a full email address, no domain chips or example addresses; server addresses are fixed in `ImapAccountConfig`.

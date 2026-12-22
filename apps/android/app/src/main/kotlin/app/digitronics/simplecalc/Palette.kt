package app.digitronics.simplecalc

import androidx.compose.ui.graphics.Color

/** Background and text of one kind of key. */
class KeyColors(val background: Color, val text: Color)

/** The colours of the web app (src/styles.css). */
class Palette(
    val window: Color,
    val text: Color,
    val mutedText: Color,
    val error: Color,
    val focus: Color,
    val number: KeyColors,
    val function: KeyColors,
    val clear: KeyColors,
    val operator: KeyColors,
    val equals: KeyColors,
)

val LightPalette = Palette(
    window = Color(0xFFFFFFFF),
    text = Color(0xFF111827),
    mutedText = Color(0xFF4B5563),
    error = Color(0xFFB91C1C),
    focus = Color(0xFF7C3AED),
    number = KeyColors(Color(0xFFF1F3F6), Color(0xFF111827)),
    function = KeyColors(Color(0xFFE5E8EE), Color(0xFF111827)),
    clear = KeyColors(Color(0xFFE5E8EE), Color(0xFFB91C1C)),
    operator = KeyColors(Color(0xFFDCE7FD), Color(0xFF1D4ED8)),
    equals = KeyColors(Color(0xFF1D4ED8), Color(0xFFFFFFFF)),
)

val DarkPalette = Palette(
    window = Color(0xFF161A22),
    text = Color(0xFFF3F4F6),
    mutedText = Color(0xFFA7AFBD),
    error = Color(0xFFFF9B94),
    focus = Color(0xFFC4B5FD),
    number = KeyColors(Color(0xFF242A35), Color(0xFFF3F4F6)),
    function = KeyColors(Color(0xFF313846), Color(0xFFF3F4F6)),
    clear = KeyColors(Color(0xFF313846), Color(0xFFFF9B94)),
    operator = KeyColors(Color(0xFF1E3257), Color(0xFFA9C5FF)),
    equals = KeyColors(Color(0xFF7AA7FF), Color(0xFF0B1020)),
)

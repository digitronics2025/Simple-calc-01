package app.digitronics.simplecalc

import android.view.HapticFeedbackConstants
import androidx.annotation.StringRes
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.digitronics.simplecalc.calc.BACKSPACE
import app.digitronics.simplecalc.calc.CLEAR
import app.digitronics.simplecalc.calc.Calculation
import app.digitronics.simplecalc.calc.Display
import app.digitronics.simplecalc.calc.NEGATE
import kotlinx.coroutines.delay

private class KeySpec(
    val key: Char,
    val label: String,
    val colors: (Palette) -> KeyColors,
    /** Spoken name, for keys whose label is a symbol. */
    @param:StringRes val name: Int? = null,
    val columns: Int = 1,
)

private fun number(key: Char, columns: Int = 1) = KeySpec(key, key.toString(), Palette::number, columns = columns)

private val KEYPAD = listOf(
    listOf(
        KeySpec(CLEAR, "C", Palette::clear, R.string.key_clear),
        KeySpec(NEGATE, "±", Palette::function, R.string.key_negate),
        KeySpec(BACKSPACE, "⌫", Palette::function, R.string.key_backspace),
        KeySpec('/', "÷", Palette::operator, R.string.key_divide),
    ),
    listOf(number('7'), number('8'), number('9'), KeySpec('*', "×", Palette::operator, R.string.key_multiply)),
    listOf(number('4'), number('5'), number('6'), KeySpec('-', "−", Palette::operator, R.string.key_minus)),
    listOf(number('1'), number('2'), number('3'), KeySpec('+', "+", Palette::operator, R.string.key_plus)),
    listOf(
        number('0', columns = 2),
        KeySpec('.', ".", Palette::number, R.string.key_point),
        KeySpec('=', "=", Palette::equals, R.string.key_equals),
    ),
)

private val GAP = 10.dp
private const val MESSAGE_MS = 2000L

/** What the tools above the display do. */
class Tools(
    val toggleHistory: () -> Unit,
    val copy: () -> Unit,
    val paste: () -> Unit,
    val copyResult: (Calculation) -> Unit,
    val useResult: (Calculation) -> Unit,
    val clearHistory: () -> Unit,
)

@Composable
fun CalculatorScreen(model: CalculatorModel, tools: Tools) {
    val palette = if (isSystemInDarkTheme()) DarkPalette else LightPalette
    // Numbers and keypads keep their order in right-to-left languages too.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(palette.window)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(16.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            val display = model.calculator.display
            Announcer(model, Modifier.align(Alignment.TopStart))
            if (maxWidth > maxHeight && maxHeight < 480.dp) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        ToolRow(model, palette, tools)
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                            DisplayLines(display, palette, Modifier.fillMaxWidth())
                        }
                    }
                    Panel(model, palette, tools, Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                Column(Modifier.widthIn(max = 480.dp).fillMaxHeight()) {
                    ToolRow(model, palette, tools)
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                        DisplayLines(display, palette, Modifier.fillMaxWidth().padding(bottom = 12.dp))
                    }
                    Panel(model, palette, tools, Modifier.weight(2.7f).fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun Panel(model: CalculatorModel, palette: Palette, tools: Tools, modifier: Modifier) {
    if (model.isHistoryOpen) HistoryList(model.history, palette, tools, modifier) else Keypad(palette, model::press, modifier)
}

@Composable
private fun ToolRow(model: CalculatorModel, palette: Palette, tools: Tools) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val panel = if (model.isHistoryOpen) R.string.keypad else R.string.history
        Tool(stringResource(panel), palette, onClick = tools.toggleHistory)
        BasicText(
            model.message?.let { stringResource(it.text) } ?: "",
            // The announcer already says it.
            Modifier.weight(1f).clearAndSetSemantics {},
            TextStyle(palette.mutedText, 14.sp, textAlign = TextAlign.Center),
        )
        Tool(stringResource(R.string.copy), palette, onClick = tools.copy)
        Tool(stringResource(R.string.paste), palette, onClick = tools.paste)
    }
}

/** A text button. */
@Composable
private fun Tool(
    label: String,
    palette: Palette,
    color: Color = palette.operator.text,
    name: String = label,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .focusableClick(palette, 12, onClick)
            .defaultMinSize(48.dp, 48.dp)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            label,
            Modifier.clearAndSetSemantics { contentDescription = name },
            TextStyle(color, 16.sp, FontWeight.SemiBold),
            maxLines = 1,
        )
    }
}

/** Finished calculations, newest first. Tapping one uses its result. */
@Composable
private fun HistoryList(history: List<Calculation>, palette: Palette, tools: Tools, modifier: Modifier) {
    if (history.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.Center) {
            BasicText(stringResource(R.string.history_empty), style = TextStyle(palette.mutedText, 16.sp))
        }
        return
    }
    // A second press confirms, because clearing cannot be undone.
    var isConfirming by remember { mutableStateOf(false) }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            items(history) { HistoryRow(it, palette, tools) }
        }
        val label = if (isConfirming) R.string.history_clear_confirm else R.string.history_clear
        Tool(stringResource(label), palette, palette.clear.text) {
            if (isConfirming) tools.clearHistory() else isConfirming = true
        }
    }
}

@Composable
private fun HistoryRow(calculation: Calculation, palette: Palette, tools: Tools) {
    val useLabel = stringResource(R.string.use_result, calculation.result, calculation.expression)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .focusableClick(palette, 12) { tools.useResult(calculation) }
                .padding(8.dp),
            horizontalAlignment = Alignment.End,
        ) {
            val end = TextStyle(textAlign = TextAlign.End)
            BasicText(
                "${calculation.expression} =",
                Modifier.clearAndSetSemantics { contentDescription = useLabel },
                end.copy(palette.mutedText, 14.sp),
            )
            BasicText(
                calculation.result,
                Modifier.clearAndSetSemantics {},
                end.copy(palette.text, 22.sp, FontWeight.SemiBold),
            )
        }
        Tool(
            stringResource(R.string.copy),
            palette,
            name = stringResource(R.string.copy_result, calculation.result),
        ) { tools.copyResult(calculation) }
    }
}

/** A button that shows a ring while a connected keyboard has it focused. */
@Composable
private fun Modifier.focusableClick(palette: Palette, corner: Int, onClick: () -> Unit): Modifier {
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    return this
        .border(3.dp, if (focused) palette.focus else Color.Transparent, RoundedCornerShape(corner.dp))
        .clickable(interactions, LocalIndication.current, role = Role.Button, onClick = onClick)
}

@Composable
private fun DisplayLines(display: Display, palette: Palette, modifier: Modifier) {
    val result = if (display.isError) stringResource(R.string.divide_by_zero) else display.result
    val size = when {
        display.isError -> 26.sp
        result.length <= 9 -> 56.sp
        result.length <= 14 -> 40.sp
        else -> 28.sp
    }
    Column(modifier, horizontalAlignment = Alignment.End) {
        Line(display.expression, TextStyle(palette.mutedText, 20.sp))
        Line(result, TextStyle(if (display.isError) palette.error else palette.text, size, FontWeight.SemiBold))
    }
}

/** One selectable line that scrolls sideways and keeps its end in view. */
@Composable
private fun Line(text: String, style: TextStyle) {
    val scroll = rememberScrollState()
    LaunchedEffect(text, scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }
    SelectionContainer {
        BasicText(text, Modifier.horizontalScroll(scroll), style.copy(fontFeatureSettings = "tnum"), maxLines = 1)
    }
}

/** Tells screen readers about outcomes, not about every digit. */
@Composable
private fun Announcer(model: CalculatorModel, modifier: Modifier) {
    val display = model.calculator.display
    val message = model.message
    val text = when {
        message != null -> stringResource(message.text)
        display.isError -> stringResource(R.string.divide_by_zero)
        else -> when (model.outcome) {
            Outcome.EQUALS -> stringResource(R.string.announce_equals, display.result)
            Outcome.CLEARED -> stringResource(R.string.announce_cleared)
            Outcome.RESTARTED -> display.result
            Outcome.NONE -> ""
        }
    }
    LaunchedEffect(message) {
        delay(MESSAGE_MS)
        model.dismiss(message)
    }
    Box(
        modifier.size(1.dp).semantics {
            liveRegion = LiveRegionMode.Polite
            contentDescription = text
        },
    )
}

@Composable
private fun Keypad(palette: Palette, onKey: (Char) -> Unit, modifier: Modifier) {
    // Each key carries its share of the gap, so wide keys line up with the columns.
    Column(modifier) {
        for (row in KEYPAD) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                for (spec in row) {
                    Key(spec, palette, onKey, Modifier.weight(spec.columns.toFloat()).fillMaxHeight().padding(GAP / 2))
                }
            }
        }
    }
}

@Composable
private fun Key(spec: KeySpec, palette: Palette, onKey: (Char) -> Unit, modifier: Modifier) {
    val view = LocalView.current
    val shape = RoundedCornerShape(16.dp)
    val colors = spec.colors(palette)
    val name = spec.name?.let { stringResource(it) } ?: spec.label
    Box(
        modifier
            .clip(shape)
            .background(colors.background)
            .focusableClick(palette, 16) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onKey(spec.key)
            },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            spec.label,
            Modifier.clearAndSetSemantics { contentDescription = name },
            TextStyle(colors.text, 26.sp, FontWeight.Medium),
            maxLines = 1,
        )
    }
}

package app.digitronics.simplecalc

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import app.digitronics.simplecalc.calc.BACKSPACE
import app.digitronics.simplecalc.calc.CLEAR

class MainActivity : ComponentActivity() {
    private val model: CalculatorModel by viewModels()
    private val clipboard by lazy { getSystemService(ClipboardManager::class.java) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val tools = Tools(
            toggleHistory = { model.isHistoryOpen = !model.isHistoryOpen },
            copy = ::copyShownResult,
            paste = ::pasteFromClipboard,
            copyResult = { copy(it.result) },
            useResult = model::recall,
            clearHistory = model::clearHistory,
        )
        setContent {
            BackHandler(model.isHistoryOpen) { model.isHistoryOpen = false }
            CalculatorScreen(model, tools)
        }
    }

    private fun copyShownResult() {
        val display = model.calculator.display
        if (display.isError || display.result.isEmpty()) model.say(R.string.nothing_to_copy) else copy(display.result)
    }

    /** Copies a plain minus, so the number can be pasted into a spreadsheet. */
    private fun copy(number: String) {
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.app_name), number.replace('−', '-')))
        model.say(R.string.copied)
    }

    private fun pasteFromClipboard() {
        val item = clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)
        model.paste(item?.text?.toString())
    }

    /**
     * A connected keyboard works at once, without tapping the app first. Read
     * here so that Enter does not also click a focused button.
     */
    @SuppressLint("RestrictedApi") // Activity's own method; AndroidX only hides its override.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val action = actionFor(event) ?: return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN) action()
        return true
    }

    private fun actionFor(event: KeyEvent): (() -> Unit)? {
        if (event.isCtrlPressed) {
            return when (event.keyCode) {
                KeyEvent.KEYCODE_C -> ::copyShownResult
                KeyEvent.KEYCODE_V -> ::pasteFromClipboard
                else -> null
            }
        }
        if (event.isAltPressed || event.isMetaPressed) return null
        return when (event.keyCode) {
            // Enter chooses from the open history, and Escape only closes it.
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER ->
                if (model.isHistoryOpen) null else press('=')
            KeyEvent.KEYCODE_ESCAPE ->
                if (model.isHistoryOpen) ({ model.isHistoryOpen = false }) else press(CLEAR)
            KeyEvent.KEYCODE_DEL -> press(BACKSPACE)
            // Some layouts send a comma from the numpad decimal key.
            else -> when (val typed = event.unicodeChar.toChar()) {
                ',' -> press('.')
                in "0123456789.+-*/=" -> press(typed)
                else -> null
            }
        }
    }

    private fun press(key: Char): () -> Unit = { model.press(key) }
}

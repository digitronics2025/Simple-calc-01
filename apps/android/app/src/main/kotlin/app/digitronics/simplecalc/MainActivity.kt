package app.digitronics.simplecalc

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import app.digitronics.simplecalc.calc.BACKSPACE
import app.digitronics.simplecalc.calc.CLEAR

class MainActivity : ComponentActivity() {
    private val model: CalculatorModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { CalculatorScreen(model.calculator, model.outcome, model::press) }
    }

    /**
     * A connected keyboard works at once, without tapping the app first. Read
     * here so that Enter does not also click a focused button.
     */
    @SuppressLint("RestrictedApi") // Activity's own method; AndroidX only hides its override.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val key = keyFrom(event) ?: return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN) model.press(key)
        return true
    }

    private fun keyFrom(event: KeyEvent): Char? {
        if (event.isCtrlPressed || event.isAltPressed || event.isMetaPressed) return null
        return when (event.keyCode) {
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> '='
            KeyEvent.KEYCODE_DEL -> BACKSPACE
            KeyEvent.KEYCODE_ESCAPE -> CLEAR
            // Some layouts send a comma from the numpad decimal key.
            else -> when (val typed = event.unicodeChar.toChar()) {
                ',' -> '.'
                in "0123456789.+-*/=" -> typed
                else -> null
            }
        }
    }
}

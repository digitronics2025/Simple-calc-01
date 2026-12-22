package app.digitronics.simplecalc

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import app.digitronics.simplecalc.calc.CLEAR
import app.digitronics.simplecalc.calc.Calculator

/** What a key press led to, for screen readers. Ordinary typing is [NONE]. */
enum class Outcome { NONE, EQUALS, CLEARED, RESTARTED }

/**
 * Holds the calculation across rotation, and across Android closing the app in
 * the background: the keys of the current calculation are saved and replayed.
 */
class CalculatorModel(private val saved: SavedStateHandle) : ViewModel() {
    private var keys: String = saved[KEYS] ?: ""

    var calculator by mutableStateOf(keys.fold(Calculator.START, Calculator::press))
        private set

    var outcome by mutableStateOf(Outcome.NONE)
        private set

    fun press(key: Char) {
        val next = calculator.press(key)
        if (next === calculator) return
        val startsOver = key == CLEAR || (calculator.isFinished && (key.isDigit() || key == '.'))
        keys = if (startsOver) key.toString() else keys + key
        saved[KEYS] = keys
        outcome = when {
            key == '=' -> Outcome.EQUALS
            key == CLEAR -> Outcome.CLEARED
            calculator.display.isError -> Outcome.RESTARTED
            else -> Outcome.NONE
        }
        calculator = next
    }

    private companion object {
        const val KEYS = "keys"
    }
}

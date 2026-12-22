package app.digitronics.simplecalc

import android.app.Application
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import app.digitronics.simplecalc.calc.CLEAR
import app.digitronics.simplecalc.calc.Calculation
import app.digitronics.simplecalc.calc.Calculator
import app.digitronics.simplecalc.calc.Rational

/** What a key press led to, for screen readers. Ordinary typing is [NONE]. */
enum class Outcome { NONE, EQUALS, CLEARED, RESTARTED }

/** A short confirmation. Each one is a new object, so repeats are shown again. */
class Message(@param:StringRes val text: Int)

/**
 * Holds the calculation across rotation, and across Android closing the app in
 * the background: the steps of the current calculation are saved and replayed.
 */
class CalculatorModel(app: Application, private val saved: SavedStateHandle) : AndroidViewModel(app) {
    private val storage = History(app)
    private var steps: ArrayList<String> = saved[STEPS] ?: arrayListOf()

    var calculator by mutableStateOf(steps.fold(Calculator.START, ::replay))
        private set
    var history by mutableStateOf(storage.load())
        private set
    var isHistoryOpen by mutableStateOf(false)
    var outcome by mutableStateOf(Outcome.NONE)
        private set
    var message by mutableStateOf<Message?>(null)
        private set

    fun press(key: Char) {
        isHistoryOpen = false
        val wasError = calculator.display.isError
        if (!apply(key.toString(), startsOver = key == CLEAR || (calculator.isFinished && (key in '0'..'9' || key == '.')))) return
        message = null
        outcome = when {
            key == '=' -> Outcome.EQUALS
            key == CLEAR -> Outcome.CLEARED
            wasError -> Outcome.RESTARTED
            else -> Outcome.NONE
        }
        if (key == '=') calculator.finished?.let { keep(history.withNewest(it)) }
    }

    /** Uses a copied number. The clipboard may be empty or hold something else. */
    fun paste(text: String?) {
        if (text != null && apply("$PASTE$text", calculator.isFinished)) {
            isHistoryOpen = false
            say(R.string.pasted)
        } else {
            say(R.string.no_number)
        }
    }

    fun recall(calculation: Calculation) {
        apply("$RECALL${calculation.value.serialize()}", calculator.isFinished)
        isHistoryOpen = false
        outcome = Outcome.RESTARTED
    }

    fun clearHistory() {
        keep(emptyList())
        say(R.string.history_cleared)
    }

    fun say(@StringRes text: Int) {
        outcome = Outcome.NONE
        message = Message(text)
    }

    /** Hides a message, unless a newer one has replaced it. */
    fun dismiss(shown: Message?) {
        if (message === shown) message = null
    }

    private fun keep(entries: List<Calculation>) {
        history = entries
        storage.save(entries)
    }

    /** Returns false when the step changes nothing. */
    private fun apply(step: String, startsOver: Boolean): Boolean {
        val next = replay(calculator, step)
        if (next === calculator) return false
        steps = if (startsOver) arrayListOf(step) else ArrayList(steps + step)
        saved[STEPS] = steps
        calculator = next
        return true
    }

    private fun replay(state: Calculator, step: String): Calculator = when {
        step.length == 1 -> state.press(step[0])
        step.startsWith(PASTE) -> state.paste(step.removePrefix(PASTE))
        else -> state.recall(Rational.deserialize(step.removePrefix(RECALL)))
    }

    private companion object {
        const val STEPS = "steps"
        const val PASTE = "paste "
        const val RECALL = "recall "
    }
}

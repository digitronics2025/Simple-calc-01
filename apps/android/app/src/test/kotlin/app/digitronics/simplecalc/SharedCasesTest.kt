package app.digitronics.simplecalc

import app.digitronics.simplecalc.calc.BACKSPACE
import app.digitronics.simplecalc.calc.CLEAR
import app.digitronics.simplecalc.calc.Calculator
import app.digitronics.simplecalc.calc.NEGATE
import app.digitronics.simplecalc.calc.Rational
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedCasesTest {
    /** Replays the key presses recorded from the web engine. */
    @Test
    fun showsTheSameAsTheWebApp() {
        val lines = File(System.getProperty("simplecalc.cases")!!).readLines()
        assertTrue(lines.size > 1000)
        var calculator = Calculator.START
        val results = mutableListOf<Rational>()
        lines.forEachIndexed { index, line ->
            if (line.isEmpty()) {
                calculator = Calculator.START
                results.clear()
                return@forEachIndexed
            }
            val key = line.substringBefore('\t')
            calculator = when {
                key.startsWith("paste ") -> calculator.paste(key.removePrefix("paste "))
                key.startsWith("recall ") -> calculator.recall(results[results.size - key.removePrefix("recall ").toInt()])
                else -> calculator.press(keyFrom(key))
            }
            if (key == "=") calculator.finished?.let { results += Rational.deserialize(it.value.serialize()) }
            val (expression, result, isError) = calculator.display
            val shown = if (isError) "Cannot divide by zero" else result
            assertEquals("Line ${index + 1}", line, "$key\t$expression\t$shown\t${if (isError) "error" else ""}")
        }
    }

    private fun keyFrom(name: String): Char = when (name) {
        "clear" -> CLEAR
        "backspace" -> BACKSPACE
        "negate" -> NEGATE
        else -> name.single()
    }
}

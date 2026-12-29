package app.digitronics.simplecalc

import android.content.Context
import androidx.core.content.edit
import app.digitronics.simplecalc.calc.Calculation
import app.digitronics.simplecalc.calc.Rational

private const val KEY = "history"
private const val MAX_ENTRIES = 100

/** Finished calculations, newest first, kept on this phone only. */
class History(context: Context) {
    private val storage = context.getSharedPreferences("history", Context.MODE_PRIVATE)

    fun load(): List<Calculation> =
        storage.getString(KEY, null).orEmpty().lines().mapNotNull { line ->
            // A damaged line is skipped rather than losing the rest.
            runCatching {
                Calculation(line.substringBefore('\t'), Rational.deserialize(line.substringAfter('\t')))
            }.getOrNull()
        }

    fun save(entries: List<Calculation>) = storage.edit {
        putString(KEY, entries.joinToString("\n") { "${it.expression}\t${it.value.serialize()}" })
    }
}

/** A lone number followed by "=" is not worth keeping. */
fun List<Calculation>.withNewest(calculation: Calculation): List<Calculation> =
    if (' ' in calculation.expression) (listOf(calculation) + this).take(MAX_ENTRIES) else this

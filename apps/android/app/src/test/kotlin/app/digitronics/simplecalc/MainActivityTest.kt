package app.digitronics.simplecalc

import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Bitmap
import android.view.KeyEvent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class MainActivityTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun tap(vararg names: String) = names.forEach { compose.onNodeWithContentDescription(it).performClick() }

    private fun type(vararg codes: Int) = codes.forEach { code ->
        compose.runOnUiThread {
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        }
    }

    private fun assertShown(text: String) {
        compose.onNodeWithText(text).assertExists()
    }

    /** Saved under app/build/screenshots for a person to look at. */
    private fun screenshot(name: String) {
        val file = File("build/screenshots/$name.png").apply { parentFile!!.mkdirs() }
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun calculatesByTouch() {
        tap("0", "Decimal point", "1", "Plus", "0", "Decimal point", "2", "Equals")
        assertShown("0.1 + 0.2 =")
        assertShown("0.3")
        compose.onNodeWithContentDescription("equals 0.3").assertExists()
        screenshot("phone")
    }

    @Test
    fun calculatesByKeyboard() {
        tap("7")
        compose.onNodeWithContentDescription("7").performClick()
        type(KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_PLUS, KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_ENTER)
        assertShown("7 + 2 =")
        assertShown("9")
        type(KeyEvent.KEYCODE_ESCAPE)
        compose.onNodeWithContentDescription("cleared").assertExists()
    }

    @Test
    fun explainsDivisionByZeroAndRecovers() {
        tap("5", "Divide", "0", "Equals")
        assertShown("Cannot divide by zero")
        tap("8")
        compose.onAllNodesWithText("8")[0].assertExists()
        compose.onNodeWithText("Cannot divide by zero").assertDoesNotExist()
    }

    @Test
    fun keepsTheCalculationWhenRecreated() {
        tap("6", "Multiply", "7")
        compose.activityRule.scenario.recreate()
        assertShown("6 × 7")
        assertShown("42")
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp-night-xhdpi")
    fun fitsASmallPhone() {
        tap(*"123456789012345".map(Char::toString).toTypedArray())
        tap("Divide", "7")
        checkKeySizes()
        screenshot("small-dark")
    }

    @Test
    @Config(qualifiers = "w740dp-h360dp-land-xhdpi")
    fun fitsLandscape() {
        tap("2", "Plus", "3", "Multiply", "4")
        assertShown("14")
        checkKeySizes()
        screenshot("landscape")
    }

    @Test
    fun copiesAndPastes() {
        val clipboard = compose.activity.getSystemService(ClipboardManager::class.java)
        tap("2", "Minus", "5", "Equals", "Copy")
        assertEquals("-3", clipboard.primaryClip!!.getItemAt(0).text)
        compose.onNodeWithContentDescription("Copied").assertExists()
        clipboard.setPrimaryClip(ClipData.newPlainText("", "2 490,50 DH"))
        tap("Paste", "Multiply", "2")
        assertShown("2490.50 × 2")
        assertShown("4981")
        clipboard.setPrimaryClip(ClipData.newPlainText("", "hello"))
        tap("Paste")
        compose.onNodeWithContentDescription("No number to paste").assertExists()
        assertShown("4981")
    }

    @Test
    fun usesAndClearsTheHistory() {
        tap("1", "Divide", "3", "Equals", "2", "Plus", "2", "Equals", "3", "Multiply", "History")
        screenshot("history")
        tap("Use 0.333333333333, from 1 ÷ 3")
        compose.activityRule.scenario.recreate()
        assertShown("3 × 0.333333333333")
        tap("Equals", "History")
        compose.onNodeWithContentDescription("Use 1, from 3 × 0.333333333333").assertExists()
        assertEquals(3, History(compose.activity).load().size)
        tap("Clear history", "Press again to clear")
        assertShown("Finished calculations appear here.")
        assertEquals(0, History(compose.activity).load().size)
    }

    private fun checkKeySizes() {
        val keys = compose.onAllNodes(hasClickAction())
        repeat(22) { keys[it].assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp) }
    }
}

package uk.woozy.hq

import android.content.Intent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.printToString
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The card rearranging flow on every tab: long-press to start, then drag a card's handle down, up and across.
 * Moving a card once crashed the app; this keeps it from coming back.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class RearrangeTest {
    private fun hasCustomAction(label: String) = androidx.compose.ui.test.SemanticsMatcher("has action $label") { n ->
        n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsActions.CustomActions) { null }?.any { a -> a.label == label } == true
    }
    private fun androidx.compose.ui.test.SemanticsNodeInteraction.performCustomAction(label: String) {
        val node = fetchSemanticsNode()
        val act = node.config[androidx.compose.ui.semantics.SemanticsActions.CustomActions].first { it.label == label }
        rule.runOnUiThread { act.action() }
        rule.waitForIdle()
    }

    @get:Rule val rule = createEmptyComposeRule()

    @Before fun work() {
        WorkManagerTestInitHelper.initializeTestWorkManager(ApplicationProvider.getApplicationContext())
        // No first-run battery prompt over the page.
        ApplicationProvider.getApplicationContext<android.content.Context>()
            .getSharedPreferences("battery", android.content.Context.MODE_PRIVATE).edit().putBoolean("asked", true).commit()
    }

    private fun drag(dy: Float, dx: Float = 0f) {
        val handles = rule.onAllNodes(hasContentDescription("Drag to move"), useUnmergedTree = true).fetchSemanticsNodes()
        println("REARRANGE handles=${handles.size} drag dy=$dy dx=$dx")
        if (handles.isEmpty()) return
        rule.onAllNodes(hasContentDescription("Drag to move"), useUnmergedTree = true)[0].performTouchInput {
            down(center)
            repeat(12) { moveBy(Offset(dx / 12f, dy / 12f)); advanceEventTime(16) }
            up()
        }
        rule.mainClock.advanceTimeBy(800)
        rule.waitForIdle()
    }

    @Test fun movingCardsOnEveryTabDoesNotCrash() {
        val intent = Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
        ActivityScenario.launch<MainActivity>(intent).use { sc ->
            rule.mainClock.advanceTimeBy(1500)
            rule.waitForIdle()
            // With no Notion token HQ opens on Settings; go back to the tabs.
            sc.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            rule.mainClock.advanceTimeBy(1000)
            rule.waitForIdle()
            for (tab in listOf("Home", "Life", "Health", "Career", "Create")) {
                rule.onAllNodes(hasContentDescription(tab, substring = true) or hasText(tab)).fetchSemanticsNodes().firstOrNull()?.let {
                    rule.onAllNodes(hasContentDescription(tab, substring = true) or hasText(tab))[0].performClick()
                }
                rule.mainClock.advanceTimeBy(600)
                rule.waitForIdle()
                println("REARRANGE tab=$tab")
                if (tab == "Home") println("REARRANGE tree\n" + rule.onRoot(useUnmergedTree = true).printToString(maxDepth = 30).lines().filter { "Text =" in it || "ContentDescription" in it || "Actions" in it }.take(120).joinToString("\n"))
                // Start rearranging through the card's own action (what a long press does).
                val cards = rule.onAllNodes(hasCustomAction("Rearrange cards"), useUnmergedTree = true)
                println("REARRANGE cards=${cards.fetchSemanticsNodes().size}")
                if (cards.fetchSemanticsNodes().isNotEmpty()) cards[0].performCustomAction("Rearrange cards")
                rule.mainClock.advanceTimeBy(600)
                rule.waitForIdle()
                drag(600f)
                drag(-400f)
                drag(900f, 300f)
                drag(-1200f)
                // And the TalkBack moves.
                rule.onAllNodes(hasCustomAction("Move down"), useUnmergedTree = true).fetchSemanticsNodes().takeIf { it.isNotEmpty() }?.let {
                    rule.onAllNodes(hasCustomAction("Move down"), useUnmergedTree = true)[0].performCustomAction("Move down")
                    rule.onAllNodes(hasCustomAction("Move up"), useUnmergedTree = true)[0].performCustomAction("Move up")
                    rule.waitForIdle()
                }
                rule.onAllNodes(hasText("Done")).fetchSemanticsNodes().firstOrNull()?.let { rule.onAllNodes(hasText("Done"))[0].performClick() }
                rule.mainClock.advanceTimeBy(600)
                rule.waitForIdle()
            }
        }
    }
}

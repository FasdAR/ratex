package ru.fasdev.ratex.main.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.AnnotatedString
import androidx.test.espresso.Espresso.pressBack
import org.junit.Rule
import org.junit.Test
import ru.fasdev.ratex.currency.ui.listCurrencyRate.TAG_BASE_CURRENCY
import ru.fasdev.ratex.currency.ui.listCurrencyRate.TAG_LIST_CURRENCY_RATE
import ru.fasdev.ratex.currency.ui.selectCurrency.TAG_SELECT_CURRENCY_SHEET

class MainActivityTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun testLaunchRootScreen() {
        composeRule.onNodeWithTag(TAG_LIST_CURRENCY_RATE).assertIsDisplayed()
    }

    @Test
    fun testOpenSelectCurrencySheet() {
        composeRule.onNodeWithTag(TAG_BASE_CURRENCY).performClick()

        composeRule.onNodeWithTag(TAG_SELECT_CURRENCY_SHEET).assertIsDisplayed()
    }

    @Test
    fun searchSurvivesRecreationUntilDismissed() {
        val sheet = composeRule.onNodeWithTag(TAG_SELECT_CURRENCY_SHEET)
        val search = composeRule.onNode(hasSetTextAction())
        composeRule.onNodeWithTag(TAG_BASE_CURRENCY).performClick()
        search.performTextReplacement("EUR")
        search.assertTextEquals("EUR")

        composeRule.activityRule.scenario.recreate()
        sheet.assertIsDisplayed()
        search.assertTextEquals("EUR")
        pressBack()
        sheet.assertDoesNotExist()
        composeRule.activityRule.scenario.recreate()
        sheet.assertDoesNotExist()
        composeRule.onNodeWithTag(TAG_BASE_CURRENCY).performClick()
        search.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
    }
}

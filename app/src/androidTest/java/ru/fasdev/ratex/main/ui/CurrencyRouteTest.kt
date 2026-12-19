package ru.fasdev.ratex.main.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.lifecycle.SavedStateHandle
import androidx.test.espresso.Espresso.pressBack
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import ru.fasdev.ratex.core.data.sharedPrefences.SPrefences
import ru.fasdev.ratex.core.data.sharedPrefences.SharedPrefencesRepoImpl
import ru.fasdev.ratex.currency.data.repo.CurrencyBaseRepoImpl
import ru.fasdev.ratex.currency.domain.boundaries.interactor.CurrencyRateInteractor
import ru.fasdev.ratex.currency.domain.boundaries.repo.CurrencyImageRepo
import ru.fasdev.ratex.currency.domain.boundaries.repo.CurrencyRateRepo
import ru.fasdev.ratex.currency.domain.entity.CurrencyDomain
import ru.fasdev.ratex.currency.domain.entity.RateCurrencyDomain
import ru.fasdev.ratex.currency.domain.entity.RateSnapshotDomain
import ru.fasdev.ratex.currency.domain.interactor.CurrencyBaseInteractorImpl
import ru.fasdev.ratex.currency.ui.listCurrencyRate.ListCurrencyRateRoute
import ru.fasdev.ratex.currency.ui.listCurrencyRate.ListCurrencyRateViewModel
import ru.fasdev.ratex.currency.ui.listCurrencyRate.TAG_BASE_CURRENCY
import ru.fasdev.ratex.currency.ui.listCurrencyRate.TAG_LIST_CURRENCY_RATE
import ru.fasdev.ratex.currency.ui.selectCurrency.SelectCurrencyViewModel
import ru.fasdev.ratex.currency.ui.selectCurrency.TAG_SELECT_CURRENCY_SHEET

class CurrencyRouteTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val errors = mutableListOf<String>()
    private var refreshes = 0
    private var failDirectory = false
    private var offline = false
    private lateinit var rates: ListCurrencyRateViewModel
    private lateinit var selection: SelectCurrencyViewModel
    private val preferences get() = SPrefences(rule.activity.getSharedPreferences("route_test", Context.MODE_PRIVATE))
    private val search get() = rule.onNode(hasSetTextAction())
    private val sheet get() = rule.onNodeWithTag(TAG_SELECT_CURRENCY_SHEET)
    private val header get() = rule.onNodeWithTag(TAG_BASE_CURRENCY)

    @Before
    fun start() {
        preferences.baseCurrencyCode = "USD"
        launch()
    }

    private fun launch() {
        val repo = CurrencyBaseRepoImpl(
            SharedPrefencesRepoImpl(preferences),
            object : CurrencyImageRepo {
                override fun getImageUrl(currencyCode: String): String? = null
            },
            object : CurrencyRateRepo {
                override suspend fun getSnapshot(): RateSnapshotDomain {
                    if (failDirectory) error("offline")
                    return RateSnapshotDomain("USD", "2026-01-01", mapOf("EUR" to 0.9))
                }
            },
            Dispatchers.Main.immediate
        )
        val base = CurrencyBaseInteractorImpl(repo)
        selection = SelectCurrencyViewModel(base, SavedStateHandle())
        rates = ListCurrencyRateViewModel(
            base,
            object : CurrencyRateInteractor {
                override suspend fun getExchangeRates(): List<RateCurrencyDomain> {
                    refreshes++
                    if (offline) error("offline")
                    return listOf(RateCurrencyDomain(CurrencyDomain.getInstance("EUR"), refreshes.toDouble()))
                }
            }
        )
        attach()
    }

    private fun attach() {
        rule.activityRule.scenario.onActivity { activity ->
            activity.setContent { RatexTheme { ListCurrencyRateRoute(rates, selection) { _, message -> errors.add(message) } } }
        }
        rule.waitForIdle()
    }

    @Test
    fun searchSelectRecreateDismissAndRestart() {
        header.performClick()
        val name = CurrencyDomain.getInstance("EUR").displayName
        search.performTextReplacement(name.uppercase())
        rule.onNode(hasText(name) and hasAnyAncestor(hasTestTag(TAG_SELECT_CURRENCY_SHEET))).assertIsDisplayed()
        search.performTextReplacement("eur")
        rule.onNode(isSelectable()).performClick().assertIsSelected()
        assertEquals("EUR", preferences.baseCurrencyCode)
        rule.activityRule.scenario.recreate()
        attach()
        search.assertTextContains("eur")
        rule.onNode(isSelectable()).assertIsSelected()
        pressBack()
        sheet.assertDoesNotExist()
        header.assertTextContains("EUR")
        assertEquals(2, refreshes)
        rule.activityRule.scenario.recreate()
        launch()
        header.assertTextContains("EUR")
        header.performClick()
        search.assertTextContains("")
        sheet.performTouchInput { swipeDown() }
        sheet.assertDoesNotExist()
        assertEquals(3, refreshes)
    }

    @Test
    fun reopenAfterFailedLoadResetsSearchAndRetries() {
        failDirectory = true
        header.performClick()
        search.performTextReplacement("eur")
        rule.onNode(isSelectable()).assertDoesNotExist()
        sheet.performTouchInput { swipeDown() }
        sheet.assertDoesNotExist()
        failDirectory = false
        header.performClick()
        search.assertTextContains("")
        search.performTextReplacement("USD")
        rule.onNode(isSelectable()).assertIsSelected()
        assertEquals(1, refreshes)
    }

    @Test
    fun unchangedSelectionDoesNotRefresh() {
        header.performClick()
        pressBack()
        sheet.assertDoesNotExist()
        header.performClick()
        for (code in listOf("USD", "EUR", "USD")) {
            search.performTextReplacement(code)
            rule.onNode(isSelectable()).performClick().assertIsSelected()
        }
        sheet.performTouchInput { swipeDown() }
        sheet.assertDoesNotExist()
        assertEquals(1, refreshes)
    }

    @Test
    fun pullRefreshUpdatesRateAndConsumesErrorBeforeRecreation() {
        rule.onNodeWithText("1").assertIsDisplayed()
        val screen = rule.onNodeWithTag(TAG_LIST_CURRENCY_RATE)
        screen.performTouchInput { swipeDown(startY = centerY) }
        rule.onNodeWithText("2").assertIsDisplayed()
        offline = true
        screen.performTouchInput { swipeDown(startY = centerY) }
        rule.waitForIdle()
        assertEquals(3, refreshes)
        assertEquals(listOf("offline"), errors)
        assertNull(rates.state.value.errorMessage)
        rule.activityRule.scenario.recreate()
        attach()
        assertEquals(listOf("offline"), errors)
        assertNull(rates.state.value.errorMessage)
        assertEquals(3, refreshes)
    }
}

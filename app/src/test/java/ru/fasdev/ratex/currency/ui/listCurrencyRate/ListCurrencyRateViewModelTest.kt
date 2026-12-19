package ru.fasdev.ratex.currency.ui.listCurrencyRate

import java.util.Locale
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.Mock
import org.mockito.Mockito
import org.mockito.junit.MockitoJUnit
import ru.fasdev.ratex.core.rule.MainDispatcherRule
import ru.fasdev.ratex.currency.domain.boundaries.interactor.CurrencyBaseInteractor
import ru.fasdev.ratex.currency.domain.boundaries.interactor.CurrencyRateInteractor
import ru.fasdev.ratex.currency.domain.entity.CurrencyDomain
import ru.fasdev.ratex.currency.domain.entity.RateCurrencyDomain

class ListCurrencyRateViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    @get:Rule val mockJunit = MockitoJUnit.rule()

    // #region Mock
    @Mock lateinit var currencyBaseInteractor: CurrencyBaseInteractor

    @Mock lateinit var currencyRateInteractor: CurrencyRateInteractor
    // #endregion

    // #region Test Data
    val testCurrency = CurrencyDomain.getInstance("USD")
    val testList = listOf(
        RateCurrencyDomain(CurrencyDomain.getInstance("RUB"), 77.0),
        RateCurrencyDomain(CurrencyDomain.getInstance("EUR"), 99.0)
    )
    // #endregion

    @Before
    fun setUp() = runTest {
        Mockito.`when`(currencyBaseInteractor.getBaseCurrency()).thenReturn(testCurrency)
    }

    private suspend fun createViewModel(): ListCurrencyRateViewModel {
        Mockito.`when`(currencyRateInteractor.getExchangeRates()).thenReturn(testList)
        return ListCurrencyRateViewModel(currencyBaseInteractor, currencyRateInteractor).apply {
            onLocaleChanged(Locale.US)
        }
    }

    @Test
    fun testInitLoadsBaseCurrencyAndRates() = runTest {
        val viewModel = createViewModel()

        assertThat(viewModel.state.value.baseCurrency).isEqualTo(testCurrency.currencyCode)
        assertThat(viewModel.state.value.rates).containsExactly(
            CurrencyRateUi(testList[0].currency, "77"),
            CurrencyRateUi(testList[1].currency, "99")
        )
        assertThat(viewModel.state.value.isRefreshing).isFalse()
        assertThat(viewModel.state.value.errorMessage).isNull()
    }

    @Test
    fun testBaseCurrencyChangedReloads() = runTest {
        val viewModel = createViewModel()
        val newCurrency = CurrencyDomain.getInstance("EUR")
        val newList = listOf(RateCurrencyDomain(testCurrency, 1.5))
        Mockito.`when`(currencyBaseInteractor.getBaseCurrency()).thenReturn(newCurrency)
        Mockito.`when`(currencyRateInteractor.getExchangeRates()).thenReturn(newList)

        viewModel.onBaseCurrencyChanged()

        assertThat(viewModel.state.value.baseCurrency).isEqualTo(newCurrency.currencyCode)
        assertThat(viewModel.state.value.rates).containsExactly(CurrencyRateUi(testCurrency, "1.5"))
    }

    @Test
    fun cancelledRefreshCannotOverwriteNewerRates() = runTest {
        lateinit var pending: Continuation<List<RateCurrencyDomain>>
        val interactor = object : CurrencyRateInteractor {
            var first = true

            override suspend fun getExchangeRates(): List<RateCurrencyDomain> {
                if (!first) return testList
                first = false
                // Источник игнорирует отмену и возвращает старый ответ позже нового.
                return suspendCoroutine { pending = it }
            }
        }
        val model = ListCurrencyRateViewModel(currencyBaseInteractor, interactor)
        model.onRefresh()
        val latest = model.state.value
        assertThat(latest.rates).hasSize(2)

        pending.resume(emptyList())

        assertThat(model.state.value).isEqualTo(latest)
    }

    @Test
    fun testRefreshException() = runTest {
        val testMessage = "sdasd"
        val viewModel = createViewModel()
        Mockito.`when`(currencyRateInteractor.getExchangeRates())
            .thenAnswer { throw Exception(testMessage) }

        viewModel.onRefresh()

        assertThat(viewModel.state.value.errorMessage).isEqualTo(testMessage)
        assertThat(viewModel.state.value.isRefreshing).isFalse()
        assertThat(viewModel.state.value.rates).containsExactly(
            CurrencyRateUi(testList[0].currency, "77"),
            CurrencyRateUi(testList[1].currency, "99")
        )
    }

    @Test
    fun testErrorShownClearsError() = runTest {
        val viewModel = createViewModel()
        Mockito.`when`(currencyRateInteractor.getExchangeRates())
            .thenAnswer { throw Exception("error") }
        viewModel.onRefresh()

        viewModel.onErrorShown()

        assertThat(viewModel.state.value.errorMessage).isNull()
    }
}

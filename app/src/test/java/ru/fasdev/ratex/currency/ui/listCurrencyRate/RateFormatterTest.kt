package ru.fasdev.ratex.currency.ui.listCurrencyRate

import java.util.Locale
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.mockito.Mockito
import ru.fasdev.ratex.core.rule.MainDispatcherRule
import ru.fasdev.ratex.currency.domain.boundaries.interactor.CurrencyBaseInteractor
import ru.fasdev.ratex.currency.domain.boundaries.interactor.CurrencyRateInteractor
import ru.fasdev.ratex.currency.domain.entity.CurrencyDomain
import ru.fasdev.ratex.currency.domain.entity.RateCurrencyDomain

class RateFormatterTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun localeChangeReformatsCachedRatesAndRefreshUsesCurrentLocale() = runTest {
        val base = Mockito.mock(CurrencyBaseInteractor::class.java)
        val rates = Mockito.mock(CurrencyRateInteractor::class.java)
        val currencies = listOf("EUR", "GBP", "JPY", "RUB").map { CurrencyDomain.getInstance(it) }
        val values = currencies.zip(listOf(0.0, 1.0, 1.234, 1.236), ::RateCurrencyDomain)
        Mockito.`when`(base.getBaseCurrency()).thenReturn(CurrencyDomain.getInstance("USD"))
        Mockito.`when`(rates.getExchangeRates()).thenReturn(values, listOf(values.first().copy(rate = 2.45)))
        val model = ListCurrencyRateViewModel(base, rates)

        model.onLocaleChanged(Locale.US)
        assertThat(model.state.value.rates.map { it.formattedRate }).containsExactly("0", "1", "1.23", "1.24")
        model.onLocaleChanged(Locale.forLanguageTag("ru-RU"))
        assertThat(model.state.value.rates.map { it.formattedRate }).containsExactly("0", "1", "1,23", "1,24")
        Mockito.verify(rates).getExchangeRates()

        model.onRefresh()
        assertThat(model.state.value.rates).containsExactly(CurrencyRateUi(currencies.first(), "2,45"))
    }
}

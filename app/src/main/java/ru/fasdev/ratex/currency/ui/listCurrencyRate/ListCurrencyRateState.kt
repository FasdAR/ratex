package ru.fasdev.ratex.currency.ui.listCurrencyRate

import ru.fasdev.ratex.currency.domain.entity.CurrencyDomain

data class ListCurrencyRateState(
    val baseCurrency: String? = null,
    val rates: List<CurrencyRateUi> = emptyList(),
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null
)

data class CurrencyRateUi(val currency: CurrencyDomain, val formattedRate: String)

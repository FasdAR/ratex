package ru.fasdev.ratex.currency.ui.selectCurrency

import ru.fasdev.ratex.currency.domain.entity.CurrencyDomain

data class SelectCurrencyState(
    val isOpen: Boolean = false,
    val searchText: String = "",
    val currencies: List<CurrencyDomain> = emptyList(),
    val selectedCode: String? = null
)

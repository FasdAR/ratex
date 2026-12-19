package ru.fasdev.ratex.currency.ui.selectCurrency

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.fasdev.ratex.currency.domain.boundaries.interactor.CurrencyBaseInteractor
import ru.fasdev.ratex.currency.domain.entity.CurrencyDomain

class SelectCurrencyViewModel(private val currencyBaseInteractor: CurrencyBaseInteractor, private val savedState: SavedStateHandle) :
    ViewModel() {
    private val _state = MutableStateFlow(SelectCurrencyState())
    val state: StateFlow<SelectCurrencyState> = _state.asStateFlow()

    private var loadJob: Job? = null

    private var allCurrencies = emptyList<CurrencyDomain>()
    private var initialCode: String? = null

    init {
        // Отсутствие ключа означает закрытую панель, пустая строка — открытый поиск без фильтра.
        savedState.get<String>(QUERY)?.let { load(it) }
    }

    fun onOpened() {
        if (_state.value.isOpen) return
        savedState[QUERY] = ""
        load("")
    }

    private fun load(query: String) {
        _state.value = SelectCurrencyState(isOpen = true, searchText = query)
        loadJob = viewModelScope.launch {
            try {
                val currencies = currencyBaseInteractor.getAvailableCurrencies()
                ensureActive()
                val code = currencyBaseInteractor.getBaseCurrency().currencyCode
                ensureActive()
                initialCode = code
                allCurrencies = currencies
                _state.update { it.copy(currencies = filter(it.searchText), selectedCode = code) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d("ERROR", e.toString())
            }
        }
    }

    fun onSearchChanged(text: String) {
        if (!_state.value.isOpen) return
        savedState[QUERY] = text
        _state.update { it.copy(searchText = text, currencies = filter(text)) }
    }

    private fun filter(text: String) = if (initialCode == null) {
        emptyList()
    } else {
        currencyBaseInteractor.filterSearchAvailbaleCurrenciesNameCode(allCurrencies, text)
    }

    fun onCurrencySelected(currency: CurrencyDomain) {
        if (initialCode == null || currency.currencyCode == _state.value.selectedCode) return
        currencyBaseInteractor.setBaseCurrency(currency)
        _state.update { it.copy(selectedCode = currency.currencyCode) }
    }

    fun onDismissed(): Boolean {
        val changed = initialCode != null && initialCode != _state.value.selectedCode
        loadJob?.cancel()
        savedState.remove<String>(QUERY)
        loadJob = null
        initialCode = null
        allCurrencies = emptyList()
        _state.value = SelectCurrencyState()
        return changed
    }

    private companion object {
        const val QUERY = "selectCurrencyQuery"
    }
}

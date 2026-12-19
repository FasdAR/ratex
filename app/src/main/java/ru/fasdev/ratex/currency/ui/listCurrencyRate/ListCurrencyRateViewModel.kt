package ru.fasdev.ratex.currency.ui.listCurrencyRate

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.fasdev.ratex.currency.domain.boundaries.interactor.CurrencyBaseInteractor
import ru.fasdev.ratex.currency.domain.boundaries.interactor.CurrencyRateInteractor
import ru.fasdev.ratex.currency.domain.entity.RateCurrencyDomain

class ListCurrencyRateViewModel @Inject constructor(
    private val currencyBaseInteractor: CurrencyBaseInteractor,
    private val currencyRateInteractor: CurrencyRateInteractor
) : ViewModel() {
    private val _state = MutableStateFlow(ListCurrencyRateState())
    val state: StateFlow<ListCurrencyRateState> = _state.asStateFlow()

    private var rates = emptyList<RateCurrencyDomain>()
    private var locale = Locale.getDefault(Locale.Category.FORMAT)
    private var formatter = createFormatter(locale)

    private var refreshJob: Job? = null
    private var baseJob: Job? = null

    init {
        onBaseCurrencyChanged()
    }

    fun onLocaleChanged(locale: Locale) {
        if (this.locale == locale) return
        this.locale = locale
        formatter = createFormatter(locale)
        val rows = formatRates(rates)
        _state.update { it.copy(rates = rows) }
    }

    private fun createFormatter(locale: Locale) = DecimalFormat("###.##", DecimalFormatSymbols.getInstance(locale))

    private fun formatRates(rates: List<RateCurrencyDomain>) = rates.map {
        CurrencyRateUi(it.currency, formatter.format(it.rate))
    }

    fun onBaseCurrencyChanged() {
        loadBaseCurrency()
        onRefresh()
    }

    fun onRefresh() {
        // Предыдущий запрос отменяем, чтобы устаревший ответ не затёр курсы и не сбросил индикатор раньше времени
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _state.update { it.copy(isRefreshing = true) }

            try {
                val latest = currencyRateInteractor.getExchangeRates()
                ensureActive()
                val rows = formatRates(latest)
                rates = latest
                _state.update { it.copy(rates = rows, isRefreshing = false) }

                // Если начальная загрузка базы упала (нет сети), успешное обновление должно её восстановить
                if (_state.value.baseCurrency == null) {
                    baseJob?.join()
                    if (_state.value.baseCurrency == null) loadBaseCurrency()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // TODO: CHANGE TO NORMAL MESSAGE IN CODE ... 400, 404 ....
                ensureActive()
                _state.update { it.copy(errorMessage = e.message.toString(), isRefreshing = false) }
            }
        }
    }

    fun onErrorShown() {
        _state.update { it.copy(errorMessage = null) }
    }

    private fun loadBaseCurrency() {
        baseJob?.cancel()
        baseJob = viewModelScope.launch {
            try {
                val baseCurrency = currencyBaseInteractor.getBaseCurrency().currencyCode
                ensureActive()
                _state.update { it.copy(baseCurrency = baseCurrency) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // TODO: SET NORMAL ERROR TO STATE
                Log.e("ERROR", e.toString())
            }
        }
    }
}

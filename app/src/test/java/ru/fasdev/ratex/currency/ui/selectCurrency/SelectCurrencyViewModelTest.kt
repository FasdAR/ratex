package ru.fasdev.ratex.currency.ui.selectCurrency

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import ru.fasdev.ratex.core.rule.MainDispatcherRule
import ru.fasdev.ratex.currency.domain.boundaries.repo.CurrencyBaseRepo
import ru.fasdev.ratex.currency.domain.entity.CurrencyDomain
import ru.fasdev.ratex.currency.domain.interactor.CurrencyBaseInteractorImpl

class SelectCurrencyViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val usd = CurrencyDomain("USD", "$", "Dollar", null)
    private val eur = CurrencyDomain("EUR", "€", "Euro", null)
    private var base = usd
    private var currencies = listOf(eur, usd)
    private var loads = 0
    private var reads = 0
    private var writes = 0
    private val ready = CompletableDeferred<Unit>()
    private val repo = object : CurrencyBaseRepo {
        override suspend fun getAvailableCurrencies(): List<CurrencyDomain> {
            loads++
            ready.await()
            return currencies
        }

        override suspend fun getBaseCurrency(): CurrencyDomain {
            reads++
            return base
        }

        override fun setBaseCurrency(baseCurrency: CurrencyDomain) {
            writes++
            base = baseCurrency
        }
    }
    private val savedState = SavedStateHandle()
    private val model = newModel()

    private fun newModel() = SelectCurrencyViewModel(CurrencyBaseInteractorImpl(repo), savedState)

    @Test
    fun searchAndSelectionUseOneSnapshotPerOpening() = runTest {
        ready.complete(Unit)
        model.onOpened()
        for (text in listOf("e", "eu")) {
            model.onSearchChanged(text)
            assertThat(model.state.value.currencies).isEmpty()
        }
        model.onSearchChanged("eur")
        assertThat(model.state.value.currencies).containsExactly(eur)
        model.onCurrencySelected(eur)
        model.onCurrencySelected(eur)
        model.onOpened() // Activity recreated
        assertThat(model.state.value.searchText).isEqualTo("eur")
        assertThat(model.state.value.selectedCode).isEqualTo("EUR")
        model.onSearchChanged("")
        assertThat(model.state.value.currencies).containsExactly(usd, eur)
        assertThat(listOf(loads, reads, writes)).containsExactly(1, 1, 1)
        assertThat(model.onDismissed()).isTrue()

        currencies = listOf(eur)
        model.onOpened()
        assertThat(model.state.value.currencies).containsExactly(eur)
        assertThat(model.state.value.selectedCode).isEqualTo("EUR")
        assertThat(listOf(loads, reads)).containsExactly(2, 2)
    }

    @Test
    fun loadingUsesLatestQueryAndUnknownBaseDoesNotTriggerRefresh() = runTest {
        model.onOpened()
        assertThat(model.onDismissed()).isFalse()
        model.onOpened()
        model.onSearchChanged("eur")
        model.onSearchChanged("OLL")
        ready.complete(Unit)
        assertThat(model.state.value.currencies).containsExactly(usd)
        assertThat(reads).isEqualTo(1)
    }

    @Test
    fun dismissOnlyReportsNetChange() = runTest {
        ready.complete(Unit)
        model.onOpened()
        assertThat(model.onDismissed()).isFalse()
        model.onOpened()
        model.onCurrencySelected(usd)
        assertThat(writes).isZero()
        assertThat(model.onDismissed()).isFalse()
        model.onOpened()
        model.onCurrencySelected(eur)
        model.onCurrencySelected(usd)
        assertThat(model.onDismissed()).isFalse()
        assertThat(writes).isEqualTo(2)
    }

    @Test
    fun closedPanelDoesNotLoadAndReopeningStartsEmpty() = runTest {
        assertThat(model.state.value).isEqualTo(SelectCurrencyState())
        assertThat(loads).isZero()
        model.onOpened()
        model.onSearchChanged("EUR")
        model.onDismissed()
        val restored = newModel()
        assertThat(restored.state.value.isOpen).isFalse()
        assertThat(loads).isOne()
        restored.onOpened()
        assertThat(restored.state.value.searchText).isEmpty()
        restored.onDismissed()
    }

    @Test
    fun restoredPanelFiltersLatestInputDuringLoad() = runTest {
        model.onOpened()
        model.onSearchChanged("EU")
        val restored = newModel()
        assertThat(restored.state.value).isEqualTo(SelectCurrencyState(isOpen = true, searchText = "EU"))
        restored.onSearchChanged("EUR")
        assertThat(restored.state.value.currencies).isEmpty()
        ready.complete(Unit)
        assertThat(restored.state.value.searchText).isEqualTo("EUR")
        assertThat(restored.state.value.currencies).containsExactly(eur)
        assertThat(loads).isEqualTo(2)
    }

    @Test
    fun restoreUsesCurrentBaseWithoutReplayingSelection() = runTest {
        ready.complete(Unit)
        model.onOpened()
        model.onSearchChanged("EUR")
        model.onCurrencySelected(eur)
        val restored = newModel()
        assertThat(restored.state.value.selectedCode).isEqualTo("EUR")
        assertThat(restored.state.value.currencies).containsExactly(eur)
        assertThat(restored.onDismissed()).isFalse()
        assertThat(listOf(loads, reads, writes)).containsExactly(2, 2, 1)
    }
}

package dev.bimbok.start.ui.khata.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.bimbok.start.data.local.entities.KhataDirection
import dev.bimbok.start.data.local.entities.KhataEntry
import dev.bimbok.start.data.local.models.CategoryTotal
import dev.bimbok.start.data.local.models.KhataLedger
import dev.bimbok.start.data.local.models.KhataPeriodFilter
import dev.bimbok.start.data.local.models.KhataSummary
import dev.bimbok.start.data.local.models.PersonAmountInput
import dev.bimbok.start.data.local.models.PersonSummary
import dev.bimbok.start.data.preferences.SettingsManager
import dev.bimbok.start.data.repository.TodoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.util.Locale
import javax.inject.Inject

enum class KhataViewTab(val label: String) {
    ENTRIES("Entries"),
    PEOPLE("People"),
    SUMMARY("Summary")
}

sealed interface KhataUiState {
    data object Loading : KhataUiState
    data class Success(
        val allEntries: List<KhataEntry>,
        val filteredEntries: List<KhataEntry>,
        val people: List<PersonSummary>,
        val unsettledPeople: List<PersonSummary>,
        val summary: KhataSummary,
        val outCategories: List<CategoryTotal>,
        val inCategories: List<CategoryTotal>,
        val knownPeople: List<String>,
        val knownCategories: List<String>,
        val currency: String,
        val activeTab: KhataViewTab,
        val periodFilter: KhataPeriodFilter,
        val selectedMonth: YearMonth,
        val directionFilter: KhataDirection?,
        val searchQuery: String
    ) : KhataUiState
}

@HiltViewModel
class KhataViewModel @Inject constructor(
    private val repository: TodoRepository,
    settingsManager: SettingsManager
) : ViewModel() {

    private val activeTab = MutableStateFlow(KhataViewTab.ENTRIES)
    private val periodFilter = MutableStateFlow(KhataPeriodFilter.ALL)
    private val selectedMonth = MutableStateFlow(YearMonth.now())
    private val directionFilter = MutableStateFlow<KhataDirection?>(null)
    private val searchQuery = MutableStateFlow("")

    private data class FilterParams(
        val tab: KhataViewTab,
        val period: KhataPeriodFilter,
        val month: YearMonth,
        val direction: KhataDirection?,
        val query: String
    )

    private val filterParams = combine(
        activeTab,
        periodFilter,
        selectedMonth,
        directionFilter,
        searchQuery
    ) { tab, period, month, dir, query ->
        FilterParams(tab, period, month, dir, query)
    }

    val uiState: StateFlow<KhataUiState> = combine(
        repository.allKhataEntries,
        settingsManager.currencySymbol,
        filterParams
    ) { allEntries, currency, params ->
        val periodEntries = KhataLedger.filterEntries(
            entries = allEntries,
            query = "",
            directionFilter = null,
            periodFilter = params.period,
            selectedMonth = params.month
        )
        val filteredEntries = KhataLedger.filterEntries(
            entries = allEntries,
            query = params.query,
            directionFilter = params.direction,
            periodFilter = params.period,
            selectedMonth = params.month
        )
        val allPeople = KhataLedger.groupByPerson(allEntries)
        val trimmedQuery = params.query.trim()
        val filteredPeople = if (trimmedQuery.isEmpty()) {
            allPeople
        } else {
            allPeople.filter { it.displayName.contains(trimmedQuery, ignoreCase = true) }
        }
        val knownPeople = allPeople.map { it.displayName }
        val knownCategories = (KhataLedger.PRESET_CATEGORIES + allEntries.map { it.category.trim() })
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.getDefault()) }

        KhataUiState.Success(
            allEntries = allEntries,
            filteredEntries = filteredEntries,
            people = filteredPeople,
            unsettledPeople = allPeople.filter { it.netPaise != 0L },
            summary = KhataLedger.summarize(
                cashbookEntries = periodEntries,
                peopleEntries = allEntries
            ),
            outCategories = KhataLedger.categoryBreakdown(periodEntries, KhataDirection.OUT),
            inCategories = KhataLedger.categoryBreakdown(periodEntries, KhataDirection.IN),
            knownPeople = knownPeople,
            knownCategories = knownCategories,
            currency = currency,
            activeTab = params.tab,
            periodFilter = params.period,
            selectedMonth = params.month,
            directionFilter = params.direction,
            searchQuery = params.query
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = KhataUiState.Loading
    )

    fun setTab(tab: KhataViewTab) {
        activeTab.value = tab
    }

    fun setPeriodFilter(filter: KhataPeriodFilter) {
        periodFilter.value = filter
    }

    fun shiftMonth(delta: Long) {
        selectedMonth.value = selectedMonth.value.plusMonths(delta)
        periodFilter.value = KhataPeriodFilter.MONTH
    }

    fun setDirectionFilter(direction: KhataDirection?) {
        directionFilter.value = direction
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun addEntry(
        direction: KhataDirection,
        amountPaise: Long,
        title: String,
        personName: String,
        category: String,
        timestamp: Long,
        affectsCashbook: Boolean = true
    ) {
        viewModelScope.launch {
            repository.insertKhataEntry(
                KhataEntry(
                    direction = direction,
                    amountPaise = amountPaise,
                    title = title.trim(),
                    personName = personName.trim(),
                    category = category.trim(),
                    timestamp = timestamp,
                    affectsCashbook = affectsCashbook
                )
            )
        }
    }

    fun updateEntry(entry: KhataEntry) {
        viewModelScope.launch {
            repository.updateKhataEntry(
                entry.copy(
                    title = entry.title.trim(),
                    personName = entry.personName.trim(),
                    category = entry.category.trim()
                )
            )
        }
    }

    fun deleteEntry(entry: KhataEntry) {
        viewModelScope.launch {
            repository.deleteKhataEntry(entry)
        }
    }

    fun restoreEntry(entry: KhataEntry) {
        viewModelScope.launch {
            repository.insertKhataEntry(entry)
        }
    }

    fun settlePerson(person: PersonSummary, onCreated: (KhataEntry) -> Unit = {}) {
        val entry = KhataLedger.buildSettlementEntry(person) ?: return
        viewModelScope.launch {
            val insertedId = repository.insertKhataEntry(entry)
            onCreated(entry.copy(id = insertedId))
        }
    }

    fun createSplitExpense(
        totalPaise: Long,
        title: String,
        category: String,
        paidByMe: Boolean,
        paidByOtherName: String,
        includeMe: Boolean,
        friends: List<String>,
        timestamp: Long
    ) {
        val entries = KhataLedger.buildSplitEntries(
            totalPaise = totalPaise,
            title = title,
            category = category,
            paidByMe = paidByMe,
            paidByOtherName = paidByOtherName,
            includeMe = includeMe,
            friends = friends,
            timestamp = timestamp
        )
        if (entries.isEmpty()) return
        viewModelScope.launch {
            repository.insertKhataEntries(entries)
        }
    }

    fun createMultiPersonEntries(
        direction: KhataDirection,
        title: String,
        category: String,
        items: List<PersonAmountInput>,
        mySharePaise: Long = 0L,
        affectsCashbook: Boolean = true,
        timestamp: Long = System.currentTimeMillis()
    ) {
        val entries = KhataLedger.buildMultiPersonEntries(
            direction = direction,
            title = title,
            category = category,
            items = items,
            mySharePaise = mySharePaise,
            affectsCashbook = affectsCashbook,
            timestamp = timestamp
        )
        if (entries.isEmpty()) return
        viewModelScope.launch {
            repository.insertKhataEntries(entries)
        }
    }
}

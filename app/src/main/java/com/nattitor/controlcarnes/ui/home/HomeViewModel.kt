package com.nattitor.controlcarnes.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nattitor.controlcarnes.ControlCarnesApp
import com.nattitor.controlcarnes.data.local.MeatRecordWithDetails
import com.nattitor.controlcarnes.data.storage.StorageStatus
import com.nattitor.controlcarnes.domain.RecordStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class RecordFilter(val label: String) {
    TODOS("Todos"),
    EN_PROCESO("En proceso"),
    COMPLETADO("Completados")
}

data class HomeUiState(
    val records: List<MeatRecordWithDetails> = emptyList(),
    val searchQuery: String = "",
    val filter: RecordFilter = RecordFilter.TODOS,
    val storageStatus: StorageStatus? = null
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ControlCarnesApp
    private val repository = app.repository
    private val storageMonitor = app.storageMonitor

    private val searchQuery = MutableStateFlow("")
    private val filter = MutableStateFlow(RecordFilter.TODOS)
    private val storageStatus = MutableStateFlow(storageMonitor.checkStorageStatus())

    val uiState: StateFlow<HomeUiState> = combine(
        repository.allRecords,
        searchQuery,
        filter,
        storageStatus
    ) { records, query, currentFilter, storage ->
        val trimmedQuery = query.trim().lowercase()
        val filtered = records.filter { details ->
            val r = details.record
            val matchesFilter = when (currentFilter) {
                RecordFilter.TODOS -> true
                RecordFilter.EN_PROCESO -> r.status == RecordStatus.EN_PROCESO
                RecordFilter.COMPLETADO -> r.status == RecordStatus.COMPLETADO
            }
            val matchesSearch = if (trimmedQuery.isEmpty()) {
                true
            } else {
                r.initialProductName.lowercase().contains(trimmedQuery) ||
                    r.butcherName.lowercase().contains(trimmedQuery) ||
                    r.recordCode.lowercase().contains(trimmedQuery) ||
                    details.finalCuts.any { it.cutName.lowercase().contains(trimmedQuery) }
            }
            matchesFilter && matchesSearch
        }
        HomeUiState(
            records = filtered,
            searchQuery = query,
            filter = currentFilter,
            storageStatus = storage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(storageStatus = storageMonitor.checkStorageStatus())
    )

    fun refreshStorage() {
        storageStatus.value = storageMonitor.checkStorageStatus()
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onFilterChange(newFilter: RecordFilter) {
        filter.value = newFilter
    }

    fun createNewRecord(onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val id = repository.createNewRecord()
            onCreated(id)
        }
    }

    fun deleteRecord(recordId: Long) {
        viewModelScope.launch {
            repository.deleteRecord(recordId)
            refreshStorage()
        }
    }
}

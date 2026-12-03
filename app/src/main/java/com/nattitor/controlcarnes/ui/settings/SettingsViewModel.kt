package com.nattitor.controlcarnes.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nattitor.controlcarnes.ControlCarnesApp
import com.nattitor.controlcarnes.data.local.BasketTypeEntity
import com.nattitor.controlcarnes.data.local.ButcherEntity
import com.nattitor.controlcarnes.data.storage.StorageStatus
import com.nattitor.controlcarnes.domain.WeightCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val butchers: List<ButcherEntity> = emptyList(),
    val basketTypes: List<BasketTypeEntity> = emptyList(),
    val protectedPhotoCount: Int = 0,
    val storageStatus: StorageStatus? = null,
    val isBusy: Boolean = false,
    val message: String? = null
)

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ControlCarnesApp
    private val repository = app.repository
    private val storageMonitor = app.storageMonitor

    private val storageStatus = MutableStateFlow(storageMonitor.checkStorageStatus())
    private val isBusy = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        repository.allButchers,
        repository.allBasketTypes,
        repository.totalProtectedPhotoCount,
        storageStatus,
        combine(isBusy, message) { b, m -> b to m }
    ) { butchers, baskets, photoCount, storage, (busy, msg) ->
        SettingsUiState(
            butchers = butchers,
            basketTypes = baskets,
            protectedPhotoCount = photoCount,
            storageStatus = storage,
            isBusy = busy,
            message = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(storageStatus = storageMonitor.checkStorageStatus())
    )

    fun refreshStorage() {
        storageStatus.value = storageMonitor.checkStorageStatus()
    }

    fun consumeMessage() {
        message.value = null
    }

    fun addButcher(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            message.value = "Escribe el nombre del carnicero."
            return
        }
        viewModelScope.launch {
            repository.addButcher(trimmed)
            message.value = "Carnicero \"$trimmed\" añadido."
        }
    }

    fun updateButcher(butcher: ButcherEntity) {
        if (butcher.name.isBlank()) return
        viewModelScope.launch {
            repository.updateButcher(butcher)
        }
    }

    fun addBasketType(nameInput: String, weightInput: String) {
        val weight = WeightCalculator.parseDecimalInput(weightInput)
        if (weight == null || weight <= 0.0) {
            message.value = "Ingresa un peso válido mayor a 0 para la cesta."
            return
        }
        val finalName = nameInput.trim().ifEmpty { "Cesta ${WeightCalculator.formatKg(weight, 2)} kg" }
        viewModelScope.launch {
            repository.addBasketType(finalName, weight)
            message.value = "Tipo de cesta \"$finalName\" añadido."
        }
    }

    fun updateBasketType(basket: BasketTypeEntity) {
        viewModelScope.launch {
            repository.updateBasketType(basket)
        }
    }

    fun verifyAndRepairFolders() {
        viewModelScope.launch {
            isBusy.value = true
            try {
                val report = repository.verifyAndRepairAllRecords()
                message.value =
                    "Verificados ${report.totalRecordsChecked} registros. Fotos restauradas en Galería: ${report.photosRestored}."
                refreshStorage()
            } catch (t: Throwable) {
                message.value = "Error al verificar carpetas: ${t.message}"
            } finally {
                isBusy.value = false
            }
        }
    }

    fun exportAllHistoryCsv() {
        viewModelScope.launch {
            isBusy.value = true
            try {
                val uri = repository.exportAllHistoryCsv()
                message.value = if (uri != null) {
                    "Historial exportado en Documents/ControlCarnes/"
                } else {
                    "No se pudo guardar el CSV en Documents (verifica permisos de almacenamiento)."
                }
            } catch (t: Throwable) {
                message.value = "Error exportando CSV: ${t.message}"
            } finally {
                isBusy.value = false
            }
        }
    }
}

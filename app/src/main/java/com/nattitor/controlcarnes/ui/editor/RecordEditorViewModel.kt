package com.nattitor.controlcarnes.ui.editor

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nattitor.controlcarnes.ControlCarnesApp
import com.nattitor.controlcarnes.data.local.BasketTypeEntity
import com.nattitor.controlcarnes.data.local.ButcherEntity
import com.nattitor.controlcarnes.data.local.FinalCutEntity
import com.nattitor.controlcarnes.data.local.MeatRecordEntity
import com.nattitor.controlcarnes.data.local.PhotoEntity
import com.nattitor.controlcarnes.data.storage.InsufficientStorageException
import com.nattitor.controlcarnes.data.storage.StorageStatus
import com.nattitor.controlcarnes.domain.FinalCutWeightInput
import com.nattitor.controlcarnes.domain.PhotoKind
import com.nattitor.controlcarnes.domain.PhotoStage
import com.nattitor.controlcarnes.domain.ProcessType
import com.nattitor.controlcarnes.domain.RecordBalance
import com.nattitor.controlcarnes.domain.RecordStatus
import com.nattitor.controlcarnes.domain.WeightCalculator
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class RecordEditorUiState(
    val isLoading: Boolean = true,
    val record: MeatRecordEntity? = null,
    val finalCuts: List<FinalCutEntity> = emptyList(),
    val photos: List<PhotoEntity> = emptyList(),
    val balance: RecordBalance? = null,
    val activeButchers: List<ButcherEntity> = emptyList(),
    val activeBasketTypes: List<BasketTypeEntity> = emptyList(),
    val recentProductNames: List<String> = emptyList(),
    val storageStatus: StorageStatus? = null,
    val blockedStorageAlert: StorageStatus? = null,
    val isSyncing: Boolean = false,
    val isImportingPhotos: Boolean = false,
    val message: String? = null
)

class RecordEditorViewModel(
    application: Application,
    private val recordId: Long
) : AndroidViewModel(application) {

    private val app = application as ControlCarnesApp
    private val repository = app.repository
    private val storageMonitor = app.storageMonitor
    private val saveMutex = Mutex()

    private val draftRecord = MutableStateFlow<MeatRecordEntity?>(null)
    private val draftCuts = MutableStateFlow<List<FinalCutEntity>>(emptyList())
    private val livePhotos = MutableStateFlow<List<PhotoEntity>>(emptyList())
    private val storageStatus = MutableStateFlow(storageMonitor.checkStorageStatus())
    private val blockedStorageAlert = MutableStateFlow<StorageStatus?>(null)
    private val isSyncing = MutableStateFlow(false)
    private val isImportingPhotos = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)

    private var initializedFromDb = false
    private var autoSaveJob: Job? = null

    val uiState: StateFlow<RecordEditorUiState> = combine(
        combine(draftRecord, draftCuts, livePhotos) { rec, cuts, photos -> Triple(rec, cuts, photos) },
        combine(
            repository.activeButchers,
            repository.activeBasketTypes,
            repository.recentProductNames
        ) { butchers, baskets, recents -> Triple(butchers, baskets, recents) },
        combine(storageStatus, blockedStorageAlert, isSyncing, isImportingPhotos, message) {
            storage, blocked, syncing, importing, msg ->
            EditorTransientState(storage, blocked, syncing, importing, msg)
        }
    ) { (rec, cuts, photos), (butchers, baskets, recents), transient ->
        val sortedCuts = cuts.sortedWith(compareBy({ it.sortOrder }, { it.id }))
        val visibleCutsForBalance = if (rec?.processType == ProcessType.PRODUCCION) {
            sortedCuts.take(1)
        } else {
            sortedCuts
        }
        val balance = rec?.let {
            WeightCalculator.calculateRecordBalance(
                initialGrossInput = it.initialGrossWeightInput,
                initialBasketWeightKg = it.initialBasketWeightKg,
                initialBasketCount = it.initialBasketCount,
                finalCuts = visibleCutsForBalance.map { cut ->
                    FinalCutWeightInput(
                        id = cut.id,
                        cutName = cut.cutName,
                        grossWeightInput = cut.grossWeightInput,
                        basketWeightKg = cut.basketWeightKg,
                        basketCount = cut.basketCount
                    )
                },
                mermaGrossInput = it.mermaGrossWeightInput,
                mermaBasketWeightKg = it.mermaBasketWeightKg,
                mermaBasketCount = it.mermaBasketCount
            )
        }
        RecordEditorUiState(
            isLoading = rec == null,
            record = rec,
            finalCuts = sortedCuts,
            photos = photos,
            balance = balance,
            activeButchers = butchers,
            activeBasketTypes = baskets,
            recentProductNames = recents.filter { it.isNotBlank() && it != rec?.initialProductName },
            storageStatus = transient.storageStatus,
            blockedStorageAlert = transient.blockedStorageAlert,
            isSyncing = transient.isSyncing,
            isImportingPhotos = transient.isImportingPhotos,
            message = transient.message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RecordEditorUiState(storageStatus = storageMonitor.checkStorageStatus())
    )

    init {
        viewModelScope.launch {
            repository.ensureAtLeastOneFinalCut(recordId)
            repository.observeRecord(recordId).collect { details ->
                if (details != null) {
                    if (!initializedFromDb) {
                        draftRecord.value = details.record
                        draftCuts.value = details.finalCuts.sortedWith(compareBy({ it.sortOrder }, { it.id }))
                        initializedFromDb = true
                    } else {
                        // Sync non-editable folder metadata without touching live text inputs
                        draftRecord.value = draftRecord.value?.copy(
                            publicFolderRelativePath = details.record.publicFolderRelativePath,
                            summaryImageMediaUri = details.record.summaryImageMediaUri,
                            summaryCsvMediaUri = details.record.summaryCsvMediaUri,
                            summaryTxtMediaUri = details.record.summaryTxtMediaUri
                        )
                    }
                    livePhotos.value = details.photos
                }
            }
        }
    }

    fun refreshStorage() {
        storageStatus.value = storageMonitor.checkStorageStatus()
    }

    fun dismissBlockedAlert() {
        blockedStorageAlert.value = null
    }

    fun consumeMessage() {
        message.value = null
    }

    fun checkCanCaptureOrUpload(): Boolean {
        val current = storageMonitor.checkStorageStatus()
        storageStatus.value = current
        if (current.isBlocked) {
            blockedStorageAlert.value = current
            return false
        }
        return true
    }

    fun updateProductName(name: String) {
        updateRecordDraft(debounced = true) { it.copy(initialProductName = name) }
    }

    fun selectButcher(butcher: ButcherEntity) {
        updateRecordDraft(debounced = false) {
            it.copy(butcherId = butcher.id, butcherName = butcher.name)
        }
    }

    fun addAndSelectButcher(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val created = repository.addButcher(trimmed)
            updateRecordDraft(debounced = false) {
                it.copy(butcherId = created.id, butcherName = created.name)
            }
            message.value = "Carnicero \"${created.name}\" añadido y seleccionado."
        }
    }

    fun setProcessType(type: ProcessType) {
        updateRecordDraft(debounced = false) { it.copy(processType = type) }
    }

    fun updateInitialGrossWeight(input: String) {
        updateRecordDraft(debounced = true) { it.copy(initialGrossWeightInput = input) }
    }

    fun selectInitialNoBasket() {
        updateRecordDraft(debounced = false) {
            it.copy(
                initialBasketName = "Sin cesta",
                initialBasketWeightKg = 0.0,
                initialBasketCount = 0
            )
        }
    }

    fun selectInitialBasket(basket: BasketTypeEntity) {
        updateRecordDraft(debounced = false) {
            it.copy(
                initialBasketName = basket.name,
                initialBasketWeightKg = basket.weightKg,
                initialBasketCount = if (it.initialBasketCount == 0) 1 else it.initialBasketCount
            )
        }
    }

    fun updateInitialBasketCount(count: Int) {
        updateRecordDraft(debounced = false) {
            it.copy(initialBasketCount = count.coerceAtLeast(0))
        }
    }

    fun updateCutName(cutId: Long, name: String) {
        updateCutDraft(cutId, debounced = true) { it.copy(cutName = name) }
    }

    fun updateCutGrossWeight(cutId: Long, input: String) {
        updateCutDraft(cutId, debounced = true) { it.copy(grossWeightInput = input) }
    }

    fun selectCutNoBasket(cutId: Long) {
        updateCutDraft(cutId, debounced = false) {
            it.copy(basketName = "Sin cesta", basketWeightKg = 0.0, basketCount = 0)
        }
    }

    fun selectCutBasket(cutId: Long, basket: BasketTypeEntity) {
        updateCutDraft(cutId, debounced = false) {
            it.copy(
                basketName = basket.name,
                basketWeightKg = basket.weightKg,
                basketCount = if (it.basketCount == 0) 1 else it.basketCount
            )
        }
    }

    fun updateCutBasketCount(cutId: Long, count: Int) {
        updateCutDraft(cutId, debounced = false) {
            it.copy(basketCount = count.coerceAtLeast(0))
        }
    }

    fun addFinalCut() {
        viewModelScope.launch {
            persistDraftNow()
            val newId = repository.addFinalCut(recordId)
            val nextOrder = (draftCuts.value.maxOfOrNull { it.sortOrder } ?: -1) + 1
            draftCuts.value = draftCuts.value + FinalCutEntity(
                id = newId,
                recordId = recordId,
                sortOrder = nextOrder,
                basketName = "Sin cesta",
                basketWeightKg = 0.0,
                basketCount = 0
            )
        }
    }

    fun deleteFinalCut(cutId: Long) {
        if (draftCuts.value.size <= 1) return
        viewModelScope.launch {
            persistDraftNow()
            repository.deleteFinalCut(recordId, cutId)
            draftCuts.value = draftCuts.value.filterNot { it.id == cutId }
        }
    }

    fun updateMermaGrossWeight(input: String) {
        updateRecordDraft(debounced = true) { it.copy(mermaGrossWeightInput = input) }
    }

    fun selectMermaNoBasket() {
        updateRecordDraft(debounced = false) {
            it.copy(
                mermaBasketName = "Sin cesta",
                mermaBasketWeightKg = 0.0,
                mermaBasketCount = 0
            )
        }
    }

    fun selectMermaBasket(basket: BasketTypeEntity) {
        updateRecordDraft(debounced = false) {
            it.copy(
                mermaBasketName = basket.name,
                mermaBasketWeightKg = basket.weightKg,
                mermaBasketCount = if (it.mermaBasketCount == 0) 1 else it.mermaBasketCount
            )
        }
    }

    fun updateMermaBasketCount(count: Int) {
        updateRecordDraft(debounced = false) {
            it.copy(mermaBasketCount = count.coerceAtLeast(0))
        }
    }

    fun updateNotes(notes: String) {
        updateRecordDraft(debounced = true) { it.copy(notes = notes) }
    }

    fun addCustomBasketType(nameInput: String, weightInput: String, onCreated: (BasketTypeEntity) -> Unit) {
        val weight = WeightCalculator.parseDecimalInput(weightInput)
        if (weight == null || weight <= 0.0) {
            message.value = "Ingresa un peso válido mayor a 0 para la cesta."
            return
        }
        val finalName = nameInput.trim().ifEmpty { "Cesta ${WeightCalculator.formatKg(weight, 2)} kg" }
        viewModelScope.launch {
            val created = repository.addBasketType(finalName, weight)
            onCreated(created)
            message.value = "Cesta \"$finalName\" agregada."
        }
    }

    fun importGalleryPhotos(
        stage: PhotoStage,
        kind: PhotoKind,
        finalCutId: Long?,
        uris: List<Uri>
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            isImportingPhotos.value = true
            try {
                persistDraftNow()
                val count = repository.importGalleryPhotos(recordId, stage, kind, finalCutId, uris)
                storageStatus.value = storageMonitor.checkStorageStatus()
                message.value = "$count foto(s) guardada(s) en bóveda y carpeta del producto."
            } catch (e: InsufficientStorageException) {
                blockedStorageAlert.value = e.status
                storageStatus.value = e.status
            } catch (t: Throwable) {
                message.value = "Error subiendo fotos: ${t.message}"
            } finally {
                isImportingPhotos.value = false
            }
        }
    }

    fun deletePhoto(photo: PhotoEntity) {
        viewModelScope.launch {
            repository.deletePhoto(photo)
            storageStatus.value = storageMonitor.checkStorageStatus()
            message.value = "Foto eliminada."
        }
    }

    fun flushDraftBeforeCamera(onReady: () -> Unit) {
        viewModelScope.launch {
            persistDraftNow()
            onReady()
        }
    }

    fun saveAndSyncRecord(newStatus: RecordStatus? = null) {
        val current = draftRecord.value ?: return
        if (newStatus == RecordStatus.COMPLETADO) {
            if (current.initialProductName.isBlank()) {
                message.value = "Escribe el nombre del producto inicial antes de completar."
                return
            }
            if (current.butcherName.isBlank()) {
                message.value = "Selecciona un carnicero antes de completar."
                return
            }
            if (current.processType == ProcessType.TRANSFORMACION &&
                draftCuts.value.any { it.cutName.isBlank() }
            ) {
                message.value = "En Transformación debes escribir el nombre de cada corte final."
                return
            }
        }

        if (newStatus != null) {
            draftRecord.value = current.copy(status = newStatus)
        }

        viewModelScope.launch {
            isSyncing.value = true
            try {
                persistDraftNow()
                val restored = repository.syncRecordPublicFolder(recordId)
                val folderPath = draftRecord.value?.publicFolderRelativePath?.ifBlank {
                    app.photoStorageManager.buildPublicRootRelativePath(
                        current.initialProductName,
                        current.recordCode
                    )
                } ?: ""
                message.value = buildString {
                    append(
                        if (newStatus == RecordStatus.COMPLETADO) {
                            "Registro completado y guardado"
                        } else {
                            "Registro guardado"
                        }
                    )
                    if (folderPath.isNotBlank()) {
                        append(" en $folderPath")
                    }
                    if (restored > 0) {
                        append(" ($restored fotos restauradas)")
                    }
                }
            } catch (t: Throwable) {
                message.value = "Guardado localmente, pero falló sincronización pública: ${t.message}"
            } finally {
                isSyncing.value = false
            }
        }
    }

    fun flushAndSyncOnExit() {
        autoSaveJob?.cancel()
        val recSnapshot = draftRecord.value
        val cutsSnapshot = draftCuts.value
        app.applicationScope.launch {
            saveMutex.withLock {
                if (recSnapshot != null) {
                    repository.updateRecord(recSnapshot)
                    cutsSnapshot.forEach { repository.updateFinalCut(it) }
                    runCatching { repository.syncRecordPublicFolder(recordId) }
                }
            }
        }
    }

    private fun updateRecordDraft(
        debounced: Boolean,
        transform: (MeatRecordEntity) -> MeatRecordEntity
    ) {
        val current = draftRecord.value ?: return
        draftRecord.value = transform(current)
        scheduleAutoSave(debounced)
    }

    private fun updateCutDraft(
        cutId: Long,
        debounced: Boolean,
        transform: (FinalCutEntity) -> FinalCutEntity
    ) {
        draftCuts.value = draftCuts.value.map { cut ->
            if (cut.id == cutId) transform(cut) else cut
        }
        scheduleAutoSave(debounced)
    }

    private fun scheduleAutoSave(debounced: Boolean) {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            if (debounced) delay(250L)
            persistDraftNow()
        }
    }

    private suspend fun persistDraftNow() {
        autoSaveJob?.cancel()
        saveMutex.withLock {
            val rec = draftRecord.value ?: return
            val cuts = draftCuts.value
            repository.updateRecord(rec)
            cuts.forEach { repository.updateFinalCut(it) }
        }
    }

    private data class EditorTransientState(
        val storageStatus: StorageStatus,
        val blockedStorageAlert: StorageStatus?,
        val isSyncing: Boolean,
        val isImportingPhotos: Boolean,
        val message: String?
    )
}

package com.nattitor.controlcarnes.data

import android.net.Uri
import com.nattitor.controlcarnes.data.local.AppDatabase
import com.nattitor.controlcarnes.data.local.BasketTypeEntity
import com.nattitor.controlcarnes.data.local.ButcherEntity
import com.nattitor.controlcarnes.data.local.FinalCutEntity
import com.nattitor.controlcarnes.data.local.MeatRecordEntity
import com.nattitor.controlcarnes.data.local.MeatRecordWithDetails
import com.nattitor.controlcarnes.data.local.PhotoEntity
import com.nattitor.controlcarnes.data.storage.PhotoStorageManager
import com.nattitor.controlcarnes.data.storage.StorageMonitor
import com.nattitor.controlcarnes.domain.PhotoKind
import com.nattitor.controlcarnes.domain.PhotoStage
import com.nattitor.controlcarnes.domain.ProcessType
import com.nattitor.controlcarnes.domain.RecordStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RepairReport(
    val totalRecordsChecked: Int,
    val photosRestored: Int
)

class MeatRepository(
    private val database: AppDatabase,
    val storageMonitor: StorageMonitor,
    val photoStorageManager: PhotoStorageManager
) {
    private val configDao = database.configDao()
    private val recordDao = database.meatRecordDao()
    private val seedMutex = Mutex()
    private val codeFormat = SimpleDateFormat("yyyy-MM-dd_HHmmss_SSS", Locale.US)

    val allRecords: Flow<List<MeatRecordWithDetails>> = recordDao.observeAllRecordsWithDetails()
    val recentProductNames: Flow<List<String>> = recordDao.observeRecentProductNames()
    val totalProtectedPhotoCount: Flow<Int> = recordDao.observePhotoCount()

    val allButchers: Flow<List<ButcherEntity>> = configDao.observeAllButchers()
    val activeButchers: Flow<List<ButcherEntity>> = configDao.observeActiveButchers()

    val allBasketTypes: Flow<List<BasketTypeEntity>> = configDao.observeAllBasketTypes()
    val activeBasketTypes: Flow<List<BasketTypeEntity>> = configDao.observeActiveBasketTypes()

    fun observeRecord(recordId: Long): Flow<MeatRecordWithDetails?> =
        recordDao.observeRecordWithDetails(recordId)

    suspend fun ensureDefaultsSeeded() {
        seedMutex.withLock {
            if (configDao.getBasketTypeCount() == 0) {
                configDao.insertBasketType(
                    BasketTypeEntity(
                        name = "Cesta 1.8 kg",
                        weightKg = 1.8,
                        isActive = true,
                        sortOrder = 1
                    )
                )
                configDao.insertBasketType(
                    BasketTypeEntity(
                        name = "Cesta 2.5 kg",
                        weightKg = 2.5,
                        isActive = true,
                        sortOrder = 2
                    )
                )
            }
        }
    }

    suspend fun createNewRecord(): Long {
        ensureDefaultsSeeded()
        val now = System.currentTimeMillis()
        val code = codeFormat.format(Date(now))
        val record = MeatRecordEntity(
            recordCode = code,
            createdAt = now,
            updatedAt = now,
            status = RecordStatus.EN_PROCESO,
            processType = ProcessType.PRODUCCION,
            initialBasketName = "Sin cesta",
            initialBasketWeightKg = 0.0,
            initialBasketCount = 0,
            mermaBasketName = "Sin cesta",
            mermaBasketWeightKg = 0.0,
            mermaBasketCount = 0
        )
        val recordId = recordDao.insertRecord(record)
        recordDao.insertFinalCut(
            FinalCutEntity(
                recordId = recordId,
                sortOrder = 0,
                cutName = "",
                grossWeightInput = "",
                basketName = "Sin cesta",
                basketWeightKg = 0.0,
                basketCount = 0
            )
        )
        return recordId
    }

    suspend fun updateRecord(record: MeatRecordEntity) {
        recordDao.updateRecord(record.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun ensureAtLeastOneFinalCut(recordId: Long) {
        val cuts = recordDao.getFinalCutsForRecord(recordId)
        if (cuts.isEmpty()) {
            recordDao.insertFinalCut(
                FinalCutEntity(
                    recordId = recordId,
                    sortOrder = 0,
                    basketName = "Sin cesta",
                    basketWeightKg = 0.0,
                    basketCount = 0
                )
            )
        }
    }

    suspend fun addFinalCut(recordId: Long): Long {
        val existing = recordDao.getFinalCutsForRecord(recordId)
        val nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        return recordDao.insertFinalCut(
            FinalCutEntity(
                recordId = recordId,
                sortOrder = nextOrder,
                cutName = "",
                grossWeightInput = "",
                basketName = "Sin cesta",
                basketWeightKg = 0.0,
                basketCount = 0
            )
        )
    }

    suspend fun updateFinalCut(cut: FinalCutEntity) {
        recordDao.updateFinalCut(cut)
        touchRecordTimestamp(cut.recordId)
    }

    suspend fun deleteFinalCut(recordId: Long, cutId: Long) {
        val cuts = recordDao.getFinalCutsForRecord(recordId)
        if (cuts.size <= 1) return
        val photosToDelete = recordDao.getPhotosForRecord(recordId).filter { it.finalCutId == cutId }
        photosToDelete.forEach { photo ->
            photoStorageManager.deletePhotoFiles(photo)
            recordDao.deletePhotoById(photo.id)
        }
        recordDao.deleteFinalCutById(cutId)
        touchRecordTimestamp(recordId)
    }

    suspend fun addCapturedPhoto(
        recordId: Long,
        stage: PhotoStage,
        kind: PhotoKind,
        finalCutId: Long?,
        tempFile: File
    ): PhotoEntity {
        val details = recordDao.getRecordWithDetails(recordId)
            ?: throw IllegalStateException("No se encontró el registro #$recordId")
        val sortedCuts = details.finalCuts.sortedWith(compareBy({ it.sortOrder }, { it.id }))
        val cutIdx = if (finalCutId != null) sortedCuts.indexOfFirst { it.id == finalCutId }.coerceAtLeast(0) else 0
        val cutName = sortedCuts.firstOrNull { it.id == finalCutId }?.cutName ?: ""

        val saved = photoStorageManager.saveCameraFile(
            sourceFile = tempFile,
            recordCode = details.record.recordCode,
            productName = details.record.initialProductName,
            processType = details.record.processType,
            stage = stage,
            kind = kind,
            finalCutName = cutName,
            finalCutIndex = cutIdx
        )

        val entity = PhotoEntity(
            recordId = recordId,
            finalCutId = if (stage == PhotoStage.FINAL) finalCutId else null,
            stage = stage,
            kind = kind,
            vaultFilePath = saved.vaultFilePath,
            mediaStoreUri = saved.mediaStoreUri,
            publicRelativePath = saved.publicRelativePath,
            displayFileName = saved.displayFileName,
            fileSizeBytes = saved.fileSizeBytes
        )
        val photoId = recordDao.insertPhoto(entity)
        touchRecordTimestamp(recordId)
        return entity.copy(id = photoId)
    }

    suspend fun importGalleryPhotos(
        recordId: Long,
        stage: PhotoStage,
        kind: PhotoKind,
        finalCutId: Long?,
        uris: List<Uri>
    ): Int {
        if (uris.isEmpty()) return 0
        val details = recordDao.getRecordWithDetails(recordId)
            ?: throw IllegalStateException("No se encontró el registro #$recordId")
        val sortedCuts = details.finalCuts.sortedWith(compareBy({ it.sortOrder }, { it.id }))
        val cutIdx = if (finalCutId != null) sortedCuts.indexOfFirst { it.id == finalCutId }.coerceAtLeast(0) else 0
        val cutName = sortedCuts.firstOrNull { it.id == finalCutId }?.cutName ?: ""

        var imported = 0
        for (uri in uris) {
            val saved = photoStorageManager.importGalleryPhoto(
                sourceUri = uri,
                recordCode = details.record.recordCode,
                productName = details.record.initialProductName,
                processType = details.record.processType,
                stage = stage,
                kind = kind,
                finalCutName = cutName,
                finalCutIndex = cutIdx
            )
            val entity = PhotoEntity(
                recordId = recordId,
                finalCutId = if (stage == PhotoStage.FINAL) finalCutId else null,
                stage = stage,
                kind = kind,
                vaultFilePath = saved.vaultFilePath,
                mediaStoreUri = saved.mediaStoreUri,
                publicRelativePath = saved.publicRelativePath,
                displayFileName = saved.displayFileName,
                fileSizeBytes = saved.fileSizeBytes
            )
            recordDao.insertPhoto(entity)
            imported++
        }
        touchRecordTimestamp(recordId)
        return imported
    }

    suspend fun deletePhoto(photo: PhotoEntity) {
        photoStorageManager.deletePhotoFiles(photo)
        recordDao.deletePhotoById(photo.id)
        touchRecordTimestamp(photo.recordId)
    }

    suspend fun deleteRecord(recordId: Long) {
        val details = recordDao.getRecordWithDetails(recordId) ?: return
        photoStorageManager.deleteRecordFiles(details)
        recordDao.deleteRecordById(recordId)
    }

    suspend fun syncRecordPublicFolder(recordId: Long): Int {
        val details = recordDao.getRecordWithDetails(recordId) ?: return 0
        val syncResult = photoStorageManager.syncPublicFolderAndSummary(details)
        for (photo in syncResult.updatedPhotos) {
            recordDao.updatePhoto(photo)
        }
        recordDao.updateRecordPublicArtifacts(
            recordId = recordId,
            publicPath = syncResult.publicFolderRelativePath,
            imageUri = syncResult.summaryImageUri,
            csvUri = syncResult.summaryCsvUri,
            txtUri = syncResult.summaryTxtUri
        )
        return syncResult.restoredCount
    }

    suspend fun verifyAndRepairAllRecords(): RepairReport {
        val records = recordDao.getAllRecordsWithDetails()
        var restored = 0
        for (details in records) {
            val syncResult = photoStorageManager.syncPublicFolderAndSummary(details)
            for (photo in syncResult.updatedPhotos) {
                recordDao.updatePhoto(photo)
            }
            recordDao.updateRecordPublicArtifacts(
                recordId = details.record.id,
                publicPath = syncResult.publicFolderRelativePath,
                imageUri = syncResult.summaryImageUri,
                csvUri = syncResult.summaryCsvUri,
                txtUri = syncResult.summaryTxtUri
            )
            restored += syncResult.restoredCount
        }
        return RepairReport(totalRecordsChecked = records.size, photosRestored = restored)
    }

    suspend fun exportAllHistoryCsv(): String? {
        val records = recordDao.getAllRecordsWithDetails()
        return photoStorageManager.exportAllHistoryCsv(records)
    }

    suspend fun addButcher(name: String): ButcherEntity {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "El nombre del carnicero no puede estar vacío." }
        val entity = ButcherEntity(name = trimmed, isActive = true)
        val id = configDao.insertButcher(entity)
        return entity.copy(id = id)
    }

    suspend fun updateButcher(butcher: ButcherEntity) {
        configDao.updateButcher(butcher.copy(name = butcher.name.trim()))
    }

    suspend fun addBasketType(name: String, weightKg: Double): BasketTypeEntity {
        val trimmed = name.trim().ifEmpty { "Cesta ${weightKg} kg" }
        require(weightKg > 0.0) { "El peso de la cesta debe ser mayor a 0." }
        val entity = BasketTypeEntity(
            name = trimmed,
            weightKg = weightKg,
            isActive = true,
            sortOrder = 100
        )
        val id = configDao.insertBasketType(entity)
        return entity.copy(id = id)
    }

    suspend fun updateBasketType(basketType: BasketTypeEntity) {
        configDao.updateBasketType(basketType)
    }

    private suspend fun touchRecordTimestamp(recordId: Long) {
        val existing = recordDao.getRecordWithDetails(recordId)?.record ?: return
        recordDao.updateRecord(existing.copy(updatedAt = System.currentTimeMillis()))
    }
}

package com.nattitor.controlcarnes.data.storage

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.nattitor.controlcarnes.data.local.MeatRecordWithDetails
import com.nattitor.controlcarnes.data.local.PhotoEntity
import com.nattitor.controlcarnes.domain.PhotoKind
import com.nattitor.controlcarnes.domain.PhotoStage
import com.nattitor.controlcarnes.domain.ProcessType
import com.nattitor.controlcarnes.domain.WeightCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale

data class StoredPhotoResult(
    val vaultFilePath: String,
    val mediaStoreUri: String?,
    val publicRelativePath: String?,
    val displayFileName: String,
    val fileSizeBytes: Long
)

data class PublicSyncResult(
    val publicFolderRelativePath: String,
    val summaryImageUri: String?,
    val summaryCsvUri: String?,
    val summaryTxtUri: String?,
    val updatedPhotos: List<PhotoEntity>,
    val restoredCount: Int
)

class PhotoStorageManager(
    private val context: Context,
    private val storageMonitor: StorageMonitor
) {
    private val syncMutex = Mutex()

    fun getTempCameraFile(): File {
        val dir = File(context.cacheDir, "camera_cache").apply { mkdirs() }
        return File(dir, "capture_${System.currentTimeMillis()}.jpg")
    }

    fun buildPublicRootRelativePath(productName: String, recordCode: String): String {
        val sanitizedProduct = WeightCalculator.sanitizeFolderSegment(productName, "Producto_Sin_Nombre")
        return "Pictures/ControlCarnes/$sanitizedProduct/$recordCode"
    }

    fun buildDocumentsRelativePath(productName: String, recordCode: String): String {
        val sanitizedProduct = WeightCalculator.sanitizeFolderSegment(productName, "Producto_Sin_Nombre")
        return "Documents/ControlCarnes/$sanitizedProduct/$recordCode"
    }

    suspend fun saveCameraFile(
        sourceFile: File,
        recordCode: String,
        productName: String,
        processType: ProcessType,
        stage: PhotoStage,
        kind: PhotoKind,
        finalCutName: String,
        finalCutIndex: Int
    ): StoredPhotoResult = withContext(Dispatchers.IO) {
        storageMonitor.ensureSpaceForCapture()
        if (!sourceFile.exists() || sourceFile.length() <= 0L) {
            throw IllegalStateException("El archivo capturado por la cámara está vacío o no existe.")
        }

        val vaultDir = getVaultStageDir(recordCode, stage)
        val fileName = buildUniqueFileName(
            vaultDir = vaultDir,
            processType = processType,
            stage = stage,
            kind = kind,
            finalCutName = finalCutName,
            finalCutIndex = finalCutIndex
        )
        val finalVaultFile = atomicWriteFile(vaultDir, fileName) { out ->
            FileInputStream(sourceFile).use { input ->
                input.copyTo(out, bufferSize = 64 * 1024)
            }
        }

        // Only delete temporary camera file after the vault file is synced & verified.
        if (finalVaultFile.exists() && finalVaultFile.length() > 0L) {
            runCatching { sourceFile.delete() }
        }

        val publicStageDir = "${buildPublicRootRelativePath(productName, recordCode)}/${stage.folderName}"
        val publicUri = runCatching {
            publishJpegToPublicPictures(finalVaultFile, publicStageDir, fileName)
        }.getOrNull()

        StoredPhotoResult(
            vaultFilePath = finalVaultFile.absolutePath,
            mediaStoreUri = publicUri,
            publicRelativePath = if (publicUri != null) publicStageDir else null,
            displayFileName = fileName,
            fileSizeBytes = finalVaultFile.length()
        )
    }

    suspend fun importGalleryPhoto(
        sourceUri: Uri,
        recordCode: String,
        productName: String,
        processType: ProcessType,
        stage: PhotoStage,
        kind: PhotoKind,
        finalCutName: String,
        finalCutIndex: Int
    ): StoredPhotoResult = withContext(Dispatchers.IO) {
        storageMonitor.ensureSpaceForCapture()
        val vaultDir = getVaultStageDir(recordCode, stage)
        val fileName = buildUniqueFileName(
            vaultDir = vaultDir,
            processType = processType,
            stage = stage,
            kind = kind,
            finalCutName = finalCutName,
            finalCutIndex = finalCutIndex
        )

        val mime = context.contentResolver.getType(sourceUri)?.lowercase(Locale.US)
        val finalVaultFile = atomicWriteFile(vaultDir, fileName) { out ->
            if (mime == "image/jpeg" || mime == "image/jpg") {
                val input = context.contentResolver.openInputStream(sourceUri)
                    ?: throw IllegalStateException("No se pudo abrir la imagen seleccionada.")
                input.use { it.copyTo(out, bufferSize = 64 * 1024) }
            } else {
                val decoded = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    BitmapFactory.decodeStream(input)
                }
                if (decoded != null) {
                    try {
                        decoded.compress(Bitmap.CompressFormat.JPEG, 92, out)
                    } finally {
                        decoded.recycle()
                    }
                } else {
                    val rawInput = context.contentResolver.openInputStream(sourceUri)
                        ?: throw IllegalStateException("No se pudo leer el archivo seleccionado.")
                    rawInput.use { it.copyTo(out, bufferSize = 64 * 1024) }
                }
            }
        }

        val publicStageDir = "${buildPublicRootRelativePath(productName, recordCode)}/${stage.folderName}"
        val publicUri = runCatching {
            publishJpegToPublicPictures(finalVaultFile, publicStageDir, fileName)
        }.getOrNull()

        StoredPhotoResult(
            vaultFilePath = finalVaultFile.absolutePath,
            mediaStoreUri = publicUri,
            publicRelativePath = if (publicUri != null) publicStageDir else null,
            displayFileName = fileName,
            fileSizeBytes = finalVaultFile.length()
        )
    }

    suspend fun deletePhotoFiles(photo: PhotoEntity) = withContext(Dispatchers.IO) {
        photo.mediaStoreUri?.let { deletePublicUri(it) }
        runCatching {
            val file = File(photo.vaultFilePath)
            if (file.exists()) file.delete()
        }
    }

    suspend fun deleteRecordFiles(details: MeatRecordWithDetails) = withContext(Dispatchers.IO) {
        details.photos.forEach { photo ->
            photo.mediaStoreUri?.let { deletePublicUri(it) }
        }
        details.record.summaryImageMediaUri?.let { deletePublicUri(it) }
        details.record.summaryCsvMediaUri?.let { deletePublicUri(it) }
        details.record.summaryTxtMediaUri?.let { deletePublicUri(it) }
        runCatching {
            val vaultRecordDir = File(context.filesDir, "photo_vault/${details.record.recordCode}")
            if (vaultRecordDir.exists()) vaultRecordDir.deleteRecursively()
        }
    }

    suspend fun syncPublicFolderAndSummary(details: MeatRecordWithDetails): PublicSyncResult =
        syncMutex.withLock {
            withContext(Dispatchers.IO) {
                val record = details.record
                val publicRoot = buildPublicRootRelativePath(record.initialProductName, record.recordCode)
                val docsRoot = buildDocumentsRelativePath(record.initialProductName, record.recordCode)
                val updatedPhotos = mutableListOf<PhotoEntity>()
                var restoredCount = 0

                for (photo in details.photos) {
                    val vaultFile = File(photo.vaultFilePath)
                    if (!vaultFile.exists() || vaultFile.length() <= 0L) {
                        continue
                    }
                    val desiredStagePath = "$publicRoot/${photo.stage.folderName}"
                    val currentUriExists = photo.mediaStoreUri?.let { doesPublicUriExist(it) } == true
                    val pathMatches = photo.publicRelativePath == desiredStagePath

                    if (!currentUriExists || !pathMatches) {
                        if (currentUriExists && !pathMatches) {
                            photo.mediaStoreUri?.let { deletePublicUri(it) }
                        }
                        val republishedUri = runCatching {
                            publishJpegToPublicPictures(vaultFile, desiredStagePath, photo.displayFileName)
                        }.getOrNull()

                        if (republishedUri != null) {
                            if (!currentUriExists) restoredCount++
                            updatedPhotos += photo.copy(
                                mediaStoreUri = republishedUri,
                                publicRelativePath = desiredStagePath
                            )
                        }
                    }
                }

                // Render & publish 00_RESUMEN_DATOS.jpg inside Pictures/ControlCarnes/<Producto>/<Fecha_ID>/
                val summaryBitmap = SummaryRenderer.renderSummaryBitmap(details)
                val summaryImageUri = try {
                    record.summaryImageMediaUri?.let { deletePublicUri(it) }
                    publishBitmapToPublicPictures(summaryBitmap, publicRoot, "00_RESUMEN_DATOS.jpg")
                } catch (_: Throwable) {
                    record.summaryImageMediaUri
                } finally {
                    summaryBitmap.recycle()
                }

                // Publish CSV & TXT summary in Documents/ControlCarnes/<Producto>/<Fecha_ID>/
                val txtContent = SummaryRenderer.buildTxtSummary(details)
                val csvContent = SummaryRenderer.buildCsvSummary(listOf(details))

                val summaryTxtUri = runCatching {
                    record.summaryTxtMediaUri?.let { deletePublicUri(it) }
                    publishTextToPublicDocuments(txtContent, docsRoot, "resumen_corte.txt", "text/plain")
                }.getOrElse { record.summaryTxtMediaUri }

                val summaryCsvUri = runCatching {
                    record.summaryCsvMediaUri?.let { deletePublicUri(it) }
                    publishTextToPublicDocuments(csvContent, docsRoot, "resumen_corte.csv", "text/csv")
                }.getOrElse { record.summaryCsvMediaUri }

                PublicSyncResult(
                    publicFolderRelativePath = publicRoot,
                    summaryImageUri = summaryImageUri,
                    summaryCsvUri = summaryCsvUri,
                    summaryTxtUri = summaryTxtUri,
                    updatedPhotos = updatedPhotos,
                    restoredCount = restoredCount
                )
            }
        }

    suspend fun exportAllHistoryCsv(records: List<MeatRecordWithDetails>): String? =
        withContext(Dispatchers.IO) {
            val csv = SummaryRenderer.buildCsvSummary(records)
            val fileName = "historial_control_carnes_${System.currentTimeMillis() / 1000}.csv"
            publishTextToPublicDocuments(csv, "Documents/ControlCarnes", fileName, "text/csv")
        }

    private fun getVaultStageDir(recordCode: String, stage: PhotoStage): File {
        return File(context.filesDir, "photo_vault/$recordCode/${stage.folderName}").apply {
            if (!exists()) mkdirs()
        }
    }

    private fun buildUniqueFileName(
        vaultDir: File,
        processType: ProcessType,
        stage: PhotoStage,
        kind: PhotoKind,
        finalCutName: String,
        finalCutIndex: Int
    ): String {
        val prefix = when (stage) {
            PhotoStage.INICIAL -> "inicial_${kind.fileSlug}"
            PhotoStage.MERMA -> "merma_${kind.fileSlug}"
            PhotoStage.FINAL -> {
                if (processType == ProcessType.TRANSFORMACION && finalCutName.isNotBlank()) {
                    val idxStr = String.format(Locale.US, "%02d", finalCutIndex + 1)
                    val cutSlug = WeightCalculator.sanitizeFolderSegment(finalCutName, "Corte")
                    "${idxStr}_${cutSlug}_${kind.fileSlug}"
                } else {
                    "final_${kind.fileSlug}"
                }
            }
        }
        var seq = 1
        while (true) {
            val candidate = "${prefix}_${String.format(Locale.US, "%02d", seq)}.jpg"
            if (!File(vaultDir, candidate).exists() && !File(vaultDir, "$candidate.tmp").exists()) {
                return candidate
            }
            seq++
        }
    }

    private fun atomicWriteFile(
        dir: File,
        fileName: String,
        writer: (FileOutputStream) -> Unit
    ): File {
        if (!dir.exists()) dir.mkdirs()
        val tmpFile = File(dir, "$fileName.tmp")
        val finalFile = File(dir, fileName)
        if (tmpFile.exists()) tmpFile.delete()

        FileOutputStream(tmpFile).use { out ->
            writer(out)
            out.flush()
            out.fd.sync()
        }

        if (!tmpFile.exists() || tmpFile.length() <= 0L) {
            tmpFile.delete()
            throw IllegalStateException("No se pudo guardar la imagen de forma íntegra.")
        }

        if (finalFile.exists()) finalFile.delete()
        val moved = tmpFile.renameTo(finalFile)
        if (!moved) {
            tmpFile.copyTo(finalFile, overwrite = true)
            tmpFile.delete()
        }
        if (!finalFile.exists() || finalFile.length() <= 0L) {
            throw IllegalStateException("Fallo de verificación al guardar la foto en almacenamiento seguro.")
        }
        return finalFile
    }

    private fun publishJpegToPublicPictures(
        vaultFile: File,
        relativeDir: String,
        fileName: String
    ): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, relativeDir)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(vaultFile).use { input ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                    out.flush()
                } ?: throw IllegalStateException("No se pudo abrir stream público en MediaStore.")
                val doneValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
                return uri.toString()
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
        } else {
            if (!hasLegacyWritePermission()) return null
            @Suppress("DEPRECATION")
            val basePictures = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            val subPath = relativeDir.removePrefix("Pictures/").trimStart('/')
            val targetDir = File(basePictures, subPath).apply { mkdirs() }
            val targetFile = atomicWriteFile(targetDir, fileName) { out ->
                FileInputStream(vaultFile).use { it.copyTo(out, bufferSize = 64 * 1024) }
            }
            MediaScannerConnection.scanFile(context, arrayOf(targetFile.absolutePath), arrayOf("image/jpeg"), null)
            return Uri.fromFile(targetFile).toString()
        }
    }

    private fun publishBitmapToPublicPictures(
        bitmap: Bitmap,
        relativeDir: String,
        fileName: String
    ): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, relativeDir)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                    out.flush()
                } ?: throw IllegalStateException("No se pudo escribir resumen en MediaStore.")
                resolver.update(
                    uri,
                    ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) },
                    null,
                    null
                )
                return uri.toString()
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
        } else {
            if (!hasLegacyWritePermission()) return null
            @Suppress("DEPRECATION")
            val basePictures = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            val subPath = relativeDir.removePrefix("Pictures/").trimStart('/')
            val targetDir = File(basePictures, subPath).apply { mkdirs() }
            val targetFile = atomicWriteFile(targetDir, fileName) { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            MediaScannerConnection.scanFile(context, arrayOf(targetFile.absolutePath), arrayOf("image/jpeg"), null)
            return Uri.fromFile(targetFile).toString()
        }
    }

    private fun publishTextToPublicDocuments(
        content: String,
        relativeDir: String,
        fileName: String,
        mimeType: String
    ): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(collection, values) ?: return null
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                    out.flush()
                } ?: throw IllegalStateException("No se pudo escribir archivo de resumen.")
                resolver.update(
                    uri,
                    ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                    null,
                    null
                )
                return uri.toString()
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                return null
            }
        } else {
            if (!hasLegacyWritePermission()) return null
            @Suppress("DEPRECATION")
            val baseDocs = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
            val subPath = relativeDir.removePrefix("Documents/").trimStart('/')
            val targetDir = File(baseDocs, subPath).apply { mkdirs() }
            val targetFile = atomicWriteFile(targetDir, fileName) { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
            }
            MediaScannerConnection.scanFile(context, arrayOf(targetFile.absolutePath), arrayOf(mimeType), null)
            return Uri.fromFile(targetFile).toString()
        }
    }

    private fun doesPublicUriExist(uriString: String): Boolean {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return false
        return if (uri.scheme == "file") {
            val path = uri.path ?: return false
            val file = File(path)
            file.exists() && file.length() > 0L
        } else {
            runCatching {
                context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns._ID), null, null, null)?.use { cursor ->
                    cursor.moveToFirst()
                } ?: false
            }.getOrDefault(false)
        }
    }

    private fun deletePublicUri(uriString: String) {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return
        runCatching {
            if (uri.scheme == "file") {
                uri.path?.let { File(it).delete() }
            } else {
                context.contentResolver.delete(uri, null, null)
            }
        }
    }

    private fun hasLegacyWritePermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
    }
}

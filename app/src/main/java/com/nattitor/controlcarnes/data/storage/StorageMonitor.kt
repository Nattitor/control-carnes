package com.nattitor.controlcarnes.data.storage

import android.content.Context
import android.os.Environment
import android.os.StatFs
import java.io.File
import java.util.Locale

enum class StorageAlertLevel {
    OK,
    WARNING_LOW,
    CRITICAL,
    BLOCKED
}

data class StorageStatus(
    val freeBytes: Long,
    val totalBytes: Long,
    val level: StorageAlertLevel
) {
    val freeMegabytes: Long get() = freeBytes / (1024L * 1024L)
    val isLowOrWorse: Boolean get() = level != StorageAlertLevel.OK
    val isCriticalOrBlocked: Boolean
        get() = level == StorageAlertLevel.CRITICAL || level == StorageAlertLevel.BLOCKED
    val isBlocked: Boolean get() = level == StorageAlertLevel.BLOCKED
}

class InsufficientStorageException(
    val status: StorageStatus,
    message: String = "Espacio insuficiente en el teléfono (${StorageMonitor.formatBytes(status.freeBytes)} libres). Libera espacio antes de tomar o subir más fotos."
) : Exception(message)

class StorageMonitor(private val context: Context) {

    fun checkStorageStatus(): StorageStatus {
        val internalStat = safeStatFs(context.filesDir)
        val externalDir = runCatching {
            @Suppress("DEPRECATION")
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        }.getOrNull() ?: runCatching {
            @Suppress("DEPRECATION")
            Environment.getExternalStorageDirectory()
        }.getOrNull()

        val externalStat = externalDir?.let { safeStatFs(it) }

        val internalFree = internalStat?.availableBytes ?: Long.MAX_VALUE
        val externalFree = externalStat?.availableBytes ?: Long.MAX_VALUE
        val effectiveFree = minOf(internalFree, externalFree).let {
            if (it == Long.MAX_VALUE) 0L else it
        }
        val total = internalStat?.totalBytes ?: externalStat?.totalBytes ?: 0L

        return StorageStatus(
            freeBytes = effectiveFree,
            totalBytes = total,
            level = classifyStorageLevel(effectiveFree)
        )
    }

    fun ensureSpaceForCapture(requiredBytes: Long = BLOCKED_THRESHOLD_BYTES): StorageStatus {
        val status = checkStorageStatus()
        if (status.freeBytes < requiredBytes || status.isBlocked) {
            throw InsufficientStorageException(status)
        }
        return status
    }

    private fun safeStatFs(path: File): StatFs? {
        return runCatching {
            val target = if (path.exists()) path else (path.parentFile ?: context.filesDir)
            StatFs(target.absolutePath)
        }.getOrNull()
    }

    companion object {
        const val WARNING_THRESHOLD_BYTES: Long = 500L * 1024L * 1024L
        const val CRITICAL_THRESHOLD_BYTES: Long = 150L * 1024L * 1024L
        const val BLOCKED_THRESHOLD_BYTES: Long = 50L * 1024L * 1024L

        fun classifyStorageLevel(freeBytes: Long): StorageAlertLevel {
            return when {
                freeBytes < BLOCKED_THRESHOLD_BYTES -> StorageAlertLevel.BLOCKED
                freeBytes < CRITICAL_THRESHOLD_BYTES -> StorageAlertLevel.CRITICAL
                freeBytes < WARNING_THRESHOLD_BYTES -> StorageAlertLevel.WARNING_LOW
                else -> StorageAlertLevel.OK
            }
        }

        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 MB"
            val gb = bytes / (1024.0 * 1024.0 * 1024.0)
            return if (gb >= 1.0) {
                String.format(Locale.US, "%.2f GB", gb)
            } else {
                val mb = bytes / (1024.0 * 1024.0)
                String.format(Locale.US, "%.0f MB", mb)
            }
        }
    }
}

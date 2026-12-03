package com.nattitor.controlcarnes

import android.app.Application
import com.nattitor.controlcarnes.data.MeatRepository
import com.nattitor.controlcarnes.data.local.AppDatabase
import com.nattitor.controlcarnes.data.storage.PhotoStorageManager
import com.nattitor.controlcarnes.data.storage.StorageMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ControlCarnesApp : Application() {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val storageMonitor: StorageMonitor by lazy { StorageMonitor(this) }
    val photoStorageManager: PhotoStorageManager by lazy {
        PhotoStorageManager(this, storageMonitor)
    }
    val repository: MeatRepository by lazy {
        MeatRepository(database, storageMonitor, photoStorageManager)
    }

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch {
            repository.ensureDefaultsSeeded()
        }
    }
}

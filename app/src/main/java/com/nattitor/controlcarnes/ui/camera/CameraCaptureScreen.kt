package com.nattitor.controlcarnes.ui.camera

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nattitor.controlcarnes.ControlCarnesApp
import com.nattitor.controlcarnes.data.storage.InsufficientStorageException
import com.nattitor.controlcarnes.data.storage.StorageMonitor
import com.nattitor.controlcarnes.data.storage.StorageStatus
import com.nattitor.controlcarnes.domain.PhotoKind
import com.nattitor.controlcarnes.domain.PhotoStage
import com.nattitor.controlcarnes.ui.components.StorageWarningDialog
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun CameraCaptureScreen(
    recordId: Long,
    stage: PhotoStage,
    kind: PhotoKind,
    finalCutId: Long?,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as ControlCarnesApp
    val repository = app.repository
    val storageMonitor = app.storageMonitor
    val photoStorageManager = app.photoStorageManager
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var storageStatus by remember { mutableStateOf(storageMonitor.checkStorageStatus()) }
    var storageAlertStatus by remember { mutableStateOf<StorageStatus?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var flashEnabled by remember { mutableStateOf(false) }
    var multiShotMode by remember { mutableStateOf(false) }
    var capturedCount by remember { mutableIntStateOf(0) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    var pendingSystemPhotoPath by rememberSaveable { mutableStateOf<String?>(null) }
    val systemCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingSystemPhotoPath?.let { File(it) }
        pendingSystemPhotoPath = null
        if (success && file != null && file.exists() && file.length() > 0L) {
            scope.launch {
                isSaving = true
                try {
                    repository.addCapturedPhoto(recordId, stage, kind, finalCutId, file)
                    capturedCount++
                    if (!multiShotMode) {
                        onNavigateBack()
                    }
                } catch (e: InsufficientStorageException) {
                    storageAlertStatus = e.status
                } catch (t: Throwable) {
                    errorMessage = "Error guardando foto: ${t.message}"
                } finally {
                    isSaving = false
                }
            }
        }
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasCameraPermission = grants[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
    }

    LaunchedEffect(Unit) {
        storageStatus = storageMonitor.checkStorageStatus()
        if (storageStatus.isBlocked) {
            storageAlertStatus = storageStatus
        }
        val toRequest = buildList {
            if (!hasCameraPermission) add(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                if (ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                }
            }
        }
        if (toRequest.isNotEmpty()) {
            permissionsLauncher.launch(toRequest.toTypedArray())
        }
    }

    var cameraInstance by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    val previewView = remember { PreviewView(context) }

    if (hasCameraPermission && cameraError == null) {
        DisposableEffect(lifecycleOwner) {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            val mainExecutor = ContextCompat.getMainExecutor(context)
            var providerRef: ProcessCameraProvider? = null

            cameraProviderFuture.addListener({
                try {
                    val cameraProvider = cameraProviderFuture.get()
                    providerRef = cameraProvider
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()

                    cameraProvider.unbindAll()
                    val cam = cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        capture
                    )
                    cameraInstance = cam
                    imageCapture = capture
                } catch (t: Throwable) {
                    cameraError = "Cámara integrada no disponible: ${t.message}"
                }
            }, mainExecutor)

            onDispose {
                runCatching { providerRef?.unbindAll() }
            }
        }
    }

    LaunchedEffect(flashEnabled, cameraInstance, imageCapture) {
        imageCapture?.flashMode = if (flashEnabled) {
            ImageCapture.FLASH_MODE_ON
        } else {
            ImageCapture.FLASH_MODE_OFF
        }
    }

    fun launchSystemCameraFallback() {
        val currentStorage = storageMonitor.checkStorageStatus()
        storageStatus = currentStorage
        if (currentStorage.isBlocked) {
            storageAlertStatus = currentStorage
            return
        }
        val tempFile = photoStorageManager.getTempCameraFile()
        pendingSystemPhotoPath = tempFile.absolutePath
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
        systemCameraLauncher.launch(uri)
    }

    fun takeIntegratedPhoto() {
        if (isSaving) return
        val currentStorage = storageMonitor.checkStorageStatus()
        storageStatus = currentStorage
        if (currentStorage.isBlocked) {
            storageAlertStatus = currentStorage
            return
        }
        val capture = imageCapture ?: run {
            launchSystemCameraFallback()
            return
        }

        val tempFile = photoStorageManager.getTempCameraFile()
        val outputOptions = ImageCapture.OutputFileOptions.Builder(tempFile).build()
        isSaving = true
        errorMessage = null

        capture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    scope.launch {
                        try {
                            repository.addCapturedPhoto(recordId, stage, kind, finalCutId, tempFile)
                            capturedCount++
                            storageStatus = storageMonitor.checkStorageStatus()
                            if (!multiShotMode) {
                                onNavigateBack()
                            }
                        } catch (e: InsufficientStorageException) {
                            storageAlertStatus = e.status
                        } catch (t: Throwable) {
                            errorMessage = "No se pudo guardar la foto: ${t.message}"
                        } finally {
                            isSaving = false
                        }
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    isSaving = false
                    errorMessage = "Error de captura: ${exception.message}"
                }
            }
        )
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.Black
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (!hasCameraPermission) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Se requiere permiso de Cámara para tomar fotos.",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Button(
                        onClick = { permissionsLauncher.launch(arrayOf(Manifest.permission.CAMERA)) }
                    ) {
                        Text("Conceder permiso")
                    }
                    OutlinedButton(onClick = onNavigateBack) {
                        Text("Volver", color = Color.White)
                    }
                }
            } else if (cameraError != null) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = cameraError ?: "Cámara no disponible",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Button(onClick = { launchSystemCameraFallback() }) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Usar cámara del teléfono")
                    }
                    OutlinedButton(onClick = onNavigateBack) {
                        Text("Volver", color = Color.White)
                    }
                }
            } else {
                AndroidView(
                    factory = {
                        previewView.apply {
                            setOnTouchListener { v, event ->
                                if (event.action == MotionEvent.ACTION_UP) {
                                    val factory = meteringPointFactory
                                    val point = factory.createPoint(event.x, event.y)
                                    val action = FocusMeteringAction.Builder(point).build()
                                    cameraInstance?.cameraControl?.startFocusAndMetering(action)
                                    v.performClick()
                                }
                                true
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Top overlay bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0x99000000))
                    .padding(horizontal = 12.dp, vertical = 14.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = Color.White
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "${stage.label} — ${kind.label}",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Libre: ${StorageMonitor.formatBytes(storageStatus.freeBytes)}",
                        color = if (storageStatus.isLowOrWorse) Color(0xFFFCD34D) else Color.LightGray,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                IconButton(onClick = { flashEnabled = !flashEnabled }) {
                    Icon(
                        imageVector = if (flashEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                        contentDescription = "Flash",
                        tint = if (flashEnabled) Color(0xFFFDE047) else Color.White
                    )
                }
            }

            // Bottom controls
            if (hasCameraPermission && cameraError == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(Color(0xAA000000))
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    errorMessage?.let { msg ->
                        Text(
                            text = msg,
                            color = Color(0xFFFCA5A5),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = multiShotMode,
                            onClick = { multiShotMode = !multiShotMode },
                            label = {
                                Text(
                                    text = if (multiShotMode) "Varias fotos: SÍ" else "1 foto y volver",
                                    color = Color.White
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFF065F46),
                                containerColor = Color(0x55FFFFFF)
                            )
                        )
                        if (capturedCount > 0) {
                            Surface(
                                color = Color(0xFF065F46),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = "Guardadas: $capturedCount",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { launchSystemCameraFallback() },
                            enabled = !isSaving
                        ) {
                            Text("Cámara sist.", color = Color.White)
                        }

                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .border(4.dp, Color.White, CircleShape)
                                .padding(6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                onClick = { takeIntegratedPhoto() },
                                enabled = !isSaving,
                                shape = CircleShape,
                                color = if (isSaving) Color.Gray else Color.White,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (isSaving) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(28.dp),
                                            color = Color.Black,
                                            strokeWidth = 3.dp
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = onNavigateBack,
                            enabled = !isSaving
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Listo")
                        }
                    }
                }
            }
        }
    }

    storageAlertStatus?.let { alert ->
        StorageWarningDialog(
            status = alert,
            onDismiss = { storageAlertStatus = null }
        )
    }
}

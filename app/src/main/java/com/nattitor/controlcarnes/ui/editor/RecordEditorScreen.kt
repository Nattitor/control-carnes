package com.nattitor.controlcarnes.ui.editor

import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nattitor.controlcarnes.data.local.BasketTypeEntity
import com.nattitor.controlcarnes.data.local.FinalCutEntity
import com.nattitor.controlcarnes.data.local.PhotoEntity
import com.nattitor.controlcarnes.domain.PhotoKind
import com.nattitor.controlcarnes.domain.PhotoStage
import com.nattitor.controlcarnes.domain.ProcessType
import com.nattitor.controlcarnes.domain.RecordStatus
import com.nattitor.controlcarnes.domain.WeightCalculator
import com.nattitor.controlcarnes.ui.components.PhotoViewerDialog
import com.nattitor.controlcarnes.ui.components.StorageStatusBanner
import com.nattitor.controlcarnes.ui.components.StorageWarningDialog
import com.nattitor.controlcarnes.ui.components.WeighingStageCard
import com.nattitor.controlcarnes.ui.theme.CardWhite
import com.nattitor.controlcarnes.ui.theme.DangerRed
import com.nattitor.controlcarnes.ui.theme.DangerRedSoft
import com.nattitor.controlcarnes.ui.theme.MeatRed
import com.nattitor.controlcarnes.ui.theme.NetGreen
import com.nattitor.controlcarnes.ui.theme.SteelBlue
import com.nattitor.controlcarnes.ui.theme.TextSecondary
import com.nattitor.controlcarnes.ui.theme.WarningAmber

private sealed class BasketDialogTarget {
    data object Initial : BasketDialogTarget()
    data class FinalCut(val cutId: Long) : BasketDialogTarget()
    data object Merma : BasketDialogTarget()
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecordEditorScreen(
    recordId: Long,
    onNavigateBack: () -> Unit,
    onOpenCamera: (recordId: Long, stage: PhotoStage, kind: PhotoKind, finalCutId: Long?) -> Unit,
    onOpenSettings: () -> Unit
) {
    val application = LocalContext.current.applicationContext as Application
    val viewModel: RecordEditorViewModel = viewModel(
        key = "record_editor_$recordId",
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return RecordEditorViewModel(application, recordId) as T
            }
        }
    )

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    var butcherDropdownExpanded by remember { mutableStateOf(false) }
    var showAddButcherDialog by remember { mutableStateOf(false) }
    var newButcherInput by remember { mutableStateOf("") }

    var basketDialogTarget by remember { mutableStateOf<BasketDialogTarget?>(null) }
    var customBasketWeightInput by remember { mutableStateOf("") }
    var customBasketNameInput by remember { mutableStateOf("") }

    var pendingGalleryStage by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingGalleryKind by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingGalleryCutId by rememberSaveable { mutableStateOf<Long?>(null) }
    var viewingPhoto by remember { mutableStateOf<PhotoEntity?>(null) }
    var cutPendingDelete by remember { mutableStateOf<FinalCutEntity?>(null) }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        val stage = pendingGalleryStage?.let { runCatching { PhotoStage.valueOf(it) }.getOrNull() }
        val kind = pendingGalleryKind?.let { runCatching { PhotoKind.valueOf(it) }.getOrNull() }
        val cutId = pendingGalleryCutId
        pendingGalleryStage = null
        pendingGalleryKind = null
        pendingGalleryCutId = null
        if (stage != null && kind != null && uris.isNotEmpty()) {
            viewModel.importGalleryPhotos(stage, kind, cutId, uris)
        }
    }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.refreshStorage()
        }
    }

    LaunchedEffect(state.message) {
        val msg = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeMessage()
    }

    fun handleNavigateBack() {
        viewModel.flushAndSyncOnExit()
        onNavigateBack()
    }

    BackHandler(onBack = ::handleNavigateBack)

    fun launchCamera(stage: PhotoStage, kind: PhotoKind, finalCutId: Long?) {
        if (!viewModel.checkCanCaptureOrUpload()) return
        viewModel.flushDraftBeforeCamera {
            onOpenCamera(recordId, stage, kind, finalCutId)
        }
    }

    fun launchGallery(stage: PhotoStage, kind: PhotoKind, finalCutId: Long?) {
        if (!viewModel.checkCanCaptureOrUpload()) return
        pendingGalleryStage = stage.name
        pendingGalleryKind = kind.name
        pendingGalleryCutId = finalCutId
        galleryPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = state.record?.initialProductName?.ifBlank { "Nuevo Corte" }
                                ?: "Cargando...",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        state.record?.let {
                            Text(
                                text = "${it.recordCode} • ${it.status.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = ::handleNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Configuración"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MeatRed,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        val record = state.record
        if (state.isLoading || record == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            state.storageStatus?.let { StorageStatusBanner(status = it) }

            if (state.isSyncing || state.isImportingPhotos) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            // Header Card: Producto inicial + Select Carnicero + Tipo de Proceso
            ElevatedCard(
                colors = CardDefaults.elevatedCardColors(containerColor = CardWhite),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Datos del Registro",
                        style = MaterialTheme.typography.titleMedium,
                        color = MeatRed
                    )

                    OutlinedTextField(
                        value = record.initialProductName,
                        onValueChange = viewModel::updateProductName,
                        label = { Text("Nombre del producto inicial *") },
                        placeholder = { Text("Ej: Solomo entero, Pulpa negra...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (state.recentProductNames.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Productos recientes:",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                state.recentProductNames.take(6).forEach { recent ->
                                    AssistChip(
                                        onClick = { viewModel.updateProductName(recent) },
                                        label = { Text(recent) }
                                    )
                                }
                            }
                        }
                    }

                    // Select de Carniceros (desde Configuración) + botón rápido "+"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExposedDropdownMenuBox(
                            expanded = butcherDropdownExpanded,
                            onExpandedChange = { butcherDropdownExpanded = !butcherDropdownExpanded },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = record.butcherName,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Carnicero *") },
                                placeholder = {
                                    Text(
                                        if (state.activeButchers.isEmpty()) {
                                            "Agrega carniceros en + o Config."
                                        } else {
                                            "Seleccionar carnicero"
                                        }
                                    )
                                },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(
                                        expanded = butcherDropdownExpanded
                                    )
                                },
                                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )

                            ExposedDropdownMenu(
                                expanded = butcherDropdownExpanded,
                                onDismissRequest = { butcherDropdownExpanded = false }
                            ) {
                                if (state.activeButchers.isEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("No hay carniceros configurados — Añadir uno") },
                                        onClick = {
                                            butcherDropdownExpanded = false
                                            newButcherInput = ""
                                            showAddButcherDialog = true
                                        }
                                    )
                                } else {
                                    state.activeButchers.forEach { butcher ->
                                        DropdownMenuItem(
                                            text = { Text(butcher.name) },
                                            onClick = {
                                                viewModel.selectButcher(butcher)
                                                butcherDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                newButcherInput = ""
                                showAddButcherDialog = true
                            },
                            modifier = Modifier.height(56.dp)
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = "Nuevo carnicero")
                        }
                    }

                    // Check Producción vs Transformación
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Tipo de proceso",
                            style = MaterialTheme.typography.labelLarge
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            ProcessType.entries.forEachIndexed { index, type ->
                                SegmentedButton(
                                    selected = record.processType == type,
                                    onClick = { viewModel.setProcessType(type) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = ProcessType.entries.size
                                    )
                                ) {
                                    Text(type.label)
                                }
                            }
                        }
                        Text(
                            text = if (record.processType == ProcessType.PRODUCCION) {
                                "Producción: el corte solo mejora su presentación (mismo producto, sin nombre final)."
                            } else {
                                "Transformación: se habilita el nombre final y puedes agregar varios cortes distintos."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            // 1. PRODUCTO INICIAL
            val initialProductPhotos = state.photos.filter {
                it.stage == PhotoStage.INICIAL && it.kind == PhotoKind.PRODUCTO
            }
            val initialWeightPhotos = state.photos.filter {
                it.stage == PhotoStage.INICIAL && it.kind == PhotoKind.PESO
            }
            WeighingStageCard(
                title = "1. Producto Inicial",
                subtitle = "Fotos del producto entero, su peso en balanza y cestas usadas",
                accentColor = MeatRed,
                grossWeightInput = record.initialGrossWeightInput,
                onGrossWeightChange = viewModel::updateInitialGrossWeight,
                selectedBasketName = record.initialBasketName,
                selectedBasketWeightKg = record.initialBasketWeightKg,
                basketCount = record.initialBasketCount,
                basketTypes = state.activeBasketTypes,
                onSelectNoBasket = viewModel::selectInitialNoBasket,
                onSelectBasketType = viewModel::selectInitialBasket,
                onAddCustomBasketClick = {
                    customBasketNameInput = ""
                    customBasketWeightInput = ""
                    basketDialogTarget = BasketDialogTarget.Initial
                },
                onBasketCountChange = viewModel::updateInitialBasketCount,
                productPhotos = initialProductPhotos,
                weightPhotos = initialWeightPhotos,
                onTakeProductPhoto = { launchCamera(PhotoStage.INICIAL, PhotoKind.PRODUCTO, null) },
                onPickProductPhotos = { launchGallery(PhotoStage.INICIAL, PhotoKind.PRODUCTO, null) },
                onTakeWeightPhoto = { launchCamera(PhotoStage.INICIAL, PhotoKind.PESO, null) },
                onPickWeightPhotos = { launchGallery(PhotoStage.INICIAL, PhotoKind.PESO, null) },
                onPhotoClick = { viewingPhoto = it }
            )

            // 2. PRODUCTO(S) FINAL(ES)
            val isTransformacion = record.processType == ProcessType.TRANSFORMACION
            val displayedCuts = if (isTransformacion) state.finalCuts else state.finalCuts.take(1)

            displayedCuts.forEachIndexed { index, cut ->
                val cutProductPhotos = state.photos.filter {
                    it.stage == PhotoStage.FINAL && it.finalCutId == cut.id && it.kind == PhotoKind.PRODUCTO
                }
                val cutWeightPhotos = state.photos.filter {
                    it.stage == PhotoStage.FINAL && it.finalCutId == cut.id && it.kind == PhotoKind.PESO
                }
                WeighingStageCard(
                    title = if (isTransformacion) {
                        "2.${index + 1} Corte Final #${index + 1}"
                    } else {
                        "2. Producto Final (Presentación)"
                    },
                    subtitle = if (isTransformacion) {
                        "Indica el nombre del corte final obtenido, sus fotos y peso"
                    } else {
                        "Producto final ya cortado para presentación"
                    },
                    accentColor = SteelBlue,
                    cutNameValue = cut.cutName,
                    onCutNameChange = if (isTransformacion) {
                        { newName -> viewModel.updateCutName(cut.id, newName) }
                    } else {
                        null
                    },
                    onDeleteCut = if (isTransformacion && displayedCuts.size > 1) {
                        { cutPendingDelete = cut }
                    } else {
                        null
                    },
                    grossWeightInput = cut.grossWeightInput,
                    onGrossWeightChange = { viewModel.updateCutGrossWeight(cut.id, it) },
                    selectedBasketName = cut.basketName,
                    selectedBasketWeightKg = cut.basketWeightKg,
                    basketCount = cut.basketCount,
                    basketTypes = state.activeBasketTypes,
                    onSelectNoBasket = { viewModel.selectCutNoBasket(cut.id) },
                    onSelectBasketType = { viewModel.selectCutBasket(cut.id, it) },
                    onAddCustomBasketClick = {
                        customBasketNameInput = ""
                        customBasketWeightInput = ""
                        basketDialogTarget = BasketDialogTarget.FinalCut(cut.id)
                    },
                    onBasketCountChange = { viewModel.updateCutBasketCount(cut.id, it) },
                    productPhotos = cutProductPhotos,
                    weightPhotos = cutWeightPhotos,
                    onTakeProductPhoto = { launchCamera(PhotoStage.FINAL, PhotoKind.PRODUCTO, cut.id) },
                    onPickProductPhotos = { launchGallery(PhotoStage.FINAL, PhotoKind.PRODUCTO, cut.id) },
                    onTakeWeightPhoto = { launchCamera(PhotoStage.FINAL, PhotoKind.PESO, cut.id) },
                    onPickWeightPhotos = { launchGallery(PhotoStage.FINAL, PhotoKind.PESO, cut.id) },
                    onPhotoClick = { viewingPhoto = it }
                )
            }

            if (isTransformacion) {
                OutlinedButton(
                    onClick = viewModel::addFinalCut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Añadir otro corte final", fontWeight = FontWeight.Bold)
                }
            }

            // 3. MERMA
            val mermaProductPhotos = state.photos.filter {
                it.stage == PhotoStage.MERMA && it.kind == PhotoKind.PRODUCTO
            }
            val mermaWeightPhotos = state.photos.filter {
                it.stage == PhotoStage.MERMA && it.kind == PhotoKind.PESO
            }
            WeighingStageCard(
                title = "3. Merma",
                subtitle = "Por defecto sin cesta; selecciona cesta si pesaste merma en cesta",
                accentColor = WarningAmber,
                grossWeightInput = record.mermaGrossWeightInput,
                onGrossWeightChange = viewModel::updateMermaGrossWeight,
                selectedBasketName = record.mermaBasketName,
                selectedBasketWeightKg = record.mermaBasketWeightKg,
                basketCount = record.mermaBasketCount,
                basketTypes = state.activeBasketTypes,
                onSelectNoBasket = viewModel::selectMermaNoBasket,
                onSelectBasketType = viewModel::selectMermaBasket,
                onAddCustomBasketClick = {
                    customBasketNameInput = ""
                    customBasketWeightInput = ""
                    basketDialogTarget = BasketDialogTarget.Merma
                },
                onBasketCountChange = viewModel::updateMermaBasketCount,
                productPhotos = mermaProductPhotos,
                weightPhotos = mermaWeightPhotos,
                onTakeProductPhoto = { launchCamera(PhotoStage.MERMA, PhotoKind.PRODUCTO, null) },
                onPickProductPhotos = { launchGallery(PhotoStage.MERMA, PhotoKind.PRODUCTO, null) },
                onTakeWeightPhoto = { launchCamera(PhotoStage.MERMA, PhotoKind.PESO, null) },
                onPickWeightPhotos = { launchGallery(PhotoStage.MERMA, PhotoKind.PESO, null) },
                onPhotoClick = { viewingPhoto = it }
            )

            // 4. BALANCE GENERAL Y CARPETA
            ElevatedCard(
                colors = CardDefaults.elevatedCardColors(containerColor = CardWhite),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Resumen del Proceso",
                        style = MaterialTheme.typography.titleMedium,
                        color = MeatRed
                    )
                    state.balance?.let { bal ->
                        BalanceRow("Peso Neto Inicial", "${WeightCalculator.formatKg(bal.initialNetKg)} kg")
                        BalanceRow(
                            "Total Neto Final",
                            "${WeightCalculator.formatKg(bal.finalTotalNetKg)} kg (${WeightCalculator.formatPercent(bal.yieldPercent)})"
                        )
                        BalanceRow(
                            "Merma Neta",
                            "${WeightCalculator.formatKg(bal.mermaNetKg)} kg (${WeightCalculator.formatPercent(bal.mermaPercent)})"
                        )
                        HorizontalDivider()
                        BalanceRow(
                            "Diferencia (Inicial - Final - Merma)",
                            "${WeightCalculator.formatKg(bal.unaccountedDiffKg)} kg",
                            bold = true
                        )
                        if (bal.hasNegativeNetWarning) {
                            Surface(
                                color = DangerRedSoft,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, DangerRed)
                            ) {
                                Text(
                                    text = "Hay un peso neto negativo. Revisa el peso bruto o la cantidad de cestas.",
                                    color = DangerRed,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = record.notes,
                        onValueChange = viewModel::updateNotes,
                        label = { Text("Notas / Observaciones (opcional)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    val expectedFolder = remember(record.initialProductName, record.recordCode) {
                        val prod = WeightCalculator.sanitizeFolderSegment(
                            record.initialProductName,
                            "Producto_Sin_Nombre"
                        )
                        "Pictures/ControlCarnes/$prod/${record.recordCode}/"
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, tint = TextSecondary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Carpeta del producto (Galería y USB):",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                                Text(
                                    text = expectedFolder,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.saveAndSyncRecord(RecordStatus.EN_PROCESO) },
                            enabled = !state.isSyncing,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("En proceso")
                        }
                        Button(
                            onClick = { viewModel.saveAndSyncRecord(RecordStatus.COMPLETADO) },
                            enabled = !state.isSyncing,
                            colors = ButtonDefaults.buttonColors(containerColor = NetGreen),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(50.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Completar", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // Dialog: Añadir carnicero rápido
    if (showAddButcherDialog) {
        AlertDialog(
            onDismissRequest = { showAddButcherDialog = false },
            title = { Text("Nuevo carnicero") },
            text = {
                OutlinedTextField(
                    value = newButcherInput,
                    onValueChange = { newButcherInput = it },
                    label = { Text("Nombre del carnicero") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newButcherInput.isNotBlank()) {
                            viewModel.addAndSelectButcher(newButcherInput)
                            showAddButcherDialog = false
                        }
                    }
                ) {
                    Text("Añadir")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddButcherDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Dialog: Añadir otro tipo de cesta rápido
    basketDialogTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { basketDialogTarget = null },
            title = { Text("Otro peso de cesta") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customBasketWeightInput,
                        onValueChange = { raw ->
                            customBasketWeightInput = raw.filter { it.isDigit() || it == '.' || it == ',' }
                        },
                        label = { Text("Peso de la cesta (kg) *") },
                        placeholder = { Text("Ej: 3.2") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customBasketNameInput,
                        onValueChange = { customBasketNameInput = it },
                        label = { Text("Nombre (opcional)") },
                        placeholder = { Text("Ej: Cesta grande") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addCustomBasketType(
                            nameInput = customBasketNameInput,
                            weightInput = customBasketWeightInput
                        ) { created: BasketTypeEntity ->
                            when (target) {
                                BasketDialogTarget.Initial -> viewModel.selectInitialBasket(created)
                                is BasketDialogTarget.FinalCut -> viewModel.selectCutBasket(target.cutId, created)
                                BasketDialogTarget.Merma -> viewModel.selectMermaBasket(created)
                            }
                            basketDialogTarget = null
                        }
                    }
                ) {
                    Text("Guardar y usar")
                }
            },
            dismissButton = {
                TextButton(onClick = { basketDialogTarget = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Dialog: Confirmar eliminar corte final secundario
    cutPendingDelete?.let { cut ->
        AlertDialog(
            onDismissRequest = { cutPendingDelete = null },
            title = { Text("¿Eliminar corte final?") },
            text = {
                Text(
                    "Se eliminará el corte \"${cut.cutName.ifBlank { "Sin nombre" }}\" junto con sus fotos."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteFinalCut(cut.id)
                        cutPendingDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = DangerRed)
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { cutPendingDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Fullscreen photo viewer
    viewingPhoto?.let { photo ->
        PhotoViewerDialog(
            photo = photo,
            onDismiss = { viewingPhoto = null },
            onDeletePhoto = { viewModel.deletePhoto(it) }
        )
    }

    // Blocked storage alert
    state.blockedStorageAlert?.let { alert ->
        StorageWarningDialog(
            status = alert,
            onDismiss = viewModel::dismissBlockedAlert
        )
    }
}

@Composable
private fun BalanceRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

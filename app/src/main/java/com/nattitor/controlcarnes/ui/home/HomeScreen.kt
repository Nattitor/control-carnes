package com.nattitor.controlcarnes.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nattitor.controlcarnes.data.local.MeatRecordWithDetails
import com.nattitor.controlcarnes.data.storage.StorageMonitor
import com.nattitor.controlcarnes.domain.FinalCutWeightInput
import com.nattitor.controlcarnes.domain.RecordStatus
import com.nattitor.controlcarnes.domain.WeightCalculator
import com.nattitor.controlcarnes.ui.components.StorageStatusBanner
import com.nattitor.controlcarnes.ui.components.StorageWarningDialog
import com.nattitor.controlcarnes.ui.theme.CardWhite
import com.nattitor.controlcarnes.ui.theme.DangerRed
import com.nattitor.controlcarnes.ui.theme.MeatRed
import com.nattitor.controlcarnes.ui.theme.MeatRedSoft
import com.nattitor.controlcarnes.ui.theme.NetGreen
import com.nattitor.controlcarnes.ui.theme.NetGreenSoft
import com.nattitor.controlcarnes.ui.theme.TextSecondary
import com.nattitor.controlcarnes.ui.theme.WarningAmber
import com.nattitor.controlcarnes.ui.theme.WarningAmberSoft
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenRecord: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: HomeViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    var recordToDelete by remember { mutableStateOf<MeatRecordWithDetails?>(null) }
    var dismissedCriticalWarning by remember { mutableStateOf(false) }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.refreshStorage()
        }
    }

    val storage = state.storageStatus
    if (storage != null && storage.isCriticalOrBlocked && !dismissedCriticalWarning) {
        StorageWarningDialog(
            status = storage,
            onDismiss = { dismissedCriticalWarning = true }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Control Carnes", fontWeight = FontWeight.Bold)
                        if (storage != null) {
                            Text(
                                text = "Espacio libre: ${StorageMonitor.formatBytes(storage.freeBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MeatRed,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                ),
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Configuración"
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { viewModel.createNewRecord(onOpenRecord) },
                containerColor = MeatRed,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Nuevo Corte", fontWeight = FontWeight.Bold) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Spacer(modifier = Modifier.height(2.dp))

            if (storage != null) {
                StorageStatusBanner(status = storage)
            }

            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::onSearchQueryChange,
                placeholder = { Text("Buscar producto, carnicero o corte...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Limpiar búsqueda")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RecordFilter.entries.forEach { f ->
                    FilterChip(
                        selected = state.filter == f,
                        onClick = { viewModel.onFilterChange(f) },
                        label = { Text(f.label) }
                    )
                }
            }

            if (state.records.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 72.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "No hay registros todavía",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Pulsa \"+ Nuevo Corte\" para empezar y configurar tus carniceros en Configuración.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.records, key = { it.record.id }) { item ->
                        RecordSummaryCard(
                            details = item,
                            onClick = { onOpenRecord(item.record.id) },
                            onDeleteClick = { recordToDelete = item }
                        )
                    }
                }
            }
        }
    }

    recordToDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { recordToDelete = null },
            title = { Text("¿Eliminar registro?") },
            text = {
                Text(
                    "Se eliminarán los datos y las ${item.photos.size} fotos de " +
                        "\"${item.record.initialProductName.ifBlank { item.record.recordCode }}\"."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteRecord(item.record.id)
                        recordToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = DangerRed)
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { recordToDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun RecordSummaryCard(
    details: MeatRecordWithDetails,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val record = details.record
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }
    val balance = remember(details) {
        WeightCalculator.calculateRecordBalance(
            initialGrossInput = record.initialGrossWeightInput,
            initialBasketWeightKg = record.initialBasketWeightKg,
            initialBasketCount = record.initialBasketCount,
            finalCuts = details.finalCuts.map {
                FinalCutWeightInput(it.id, it.cutName, it.grossWeightInput, it.basketWeightKg, it.basketCount)
            },
            mermaGrossInput = record.mermaGrossWeightInput,
            mermaBasketWeightKg = record.mermaBasketWeightKg,
            mermaBasketCount = record.mermaBasketCount
        )
    }

    val isDone = record.status == RecordStatus.COMPLETADO
    val statusBg = if (isDone) NetGreenSoft else WarningAmberSoft
    val statusFg = if (isDone) NetGreen else WarningAmber

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.elevatedCardColors(containerColor = CardWhite),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.initialProductName.ifBlank { "Producto sin nombre" },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${dateFormat.format(Date(record.updatedAt))} • ${record.processType.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = statusBg,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, statusFg.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = record.status.label,
                            color = statusFg,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(onClick = onDeleteClick) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Eliminar corte",
                            tint = TextSecondary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Carnicero: ${record.butcherName.ifBlank { "Sin asignar" }}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Surface(
                    color = MeatRedSoft,
                    shape = MaterialTheme.shapes.small
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoCamera,
                            contentDescription = null,
                            tint = MeatRed,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${details.photos.size} fotos",
                            style = MaterialTheme.typography.labelSmall,
                            color = MeatRed,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricPill("Inicial", "${WeightCalculator.formatKg(balance.initialNetKg)} kg")
                MetricPill("Final", "${WeightCalculator.formatKg(balance.finalTotalNetKg)} kg")
                MetricPill("Merma", "${WeightCalculator.formatKg(balance.mermaNetKg)} kg")
            }
        }
    }
}

@Composable
private fun MetricPill(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

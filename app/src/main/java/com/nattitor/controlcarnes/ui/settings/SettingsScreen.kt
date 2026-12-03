package com.nattitor.controlcarnes.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nattitor.controlcarnes.data.local.ButcherEntity
import com.nattitor.controlcarnes.data.storage.StorageMonitor
import com.nattitor.controlcarnes.domain.WeightCalculator
import com.nattitor.controlcarnes.ui.components.StorageStatusBanner
import com.nattitor.controlcarnes.ui.theme.CardWhite
import com.nattitor.controlcarnes.ui.theme.MeatRed
import com.nattitor.controlcarnes.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var newButcherName by remember { mutableStateOf("") }
    var editingButcher by remember { mutableStateOf<ButcherEntity?>(null) }
    var editingButcherName by remember { mutableStateOf("") }

    var newBasketName by remember { mutableStateOf("") }
    var newBasketWeight by remember { mutableStateOf("") }

    LaunchedEffect(state.message) {
        val msg = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeMessage()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Configuración", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MeatRed,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            state.storageStatus?.let { StorageStatusBanner(status = it) }

            if (state.isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            // Section 1: Carniceros
            ElevatedCard(
                colors = CardDefaults.elevatedCardColors(containerColor = CardWhite),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Carniceros (lista desplegable)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MeatRed
                    )
                    Text(
                        text = "Los carniceros activos aparecen en el selector al crear o editar un corte.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newButcherName,
                            onValueChange = { newButcherName = it },
                            label = { Text("Nombre del carnicero") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                viewModel.addButcher(newButcherName)
                                if (newButcherName.isNotBlank()) newButcherName = ""
                            },
                            modifier = Modifier.height(54.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Añadir")
                        }
                    }

                    if (state.butchers.isEmpty()) {
                        Text(
                            text = "Aún no hay carniceros registrados.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    } else {
                        state.butchers.forEach { butcher ->
                            HorizontalDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = butcher.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = if (butcher.isActive) "Activo en selector" else "Oculto del selector",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            editingButcher = butcher
                                            editingButcherName = butcher.name
                                        }
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Editar")
                                    }
                                    Switch(
                                        checked = butcher.isActive,
                                        onCheckedChange = { active ->
                                            viewModel.updateButcher(butcher.copy(isActive = active))
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section 2: Tipos de Cesta
            ElevatedCard(
                colors = CardDefaults.elevatedCardColors(containerColor = CardWhite),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Tipos de Cesta (Tara)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MeatRed
                    )
                    Text(
                        text = "Por defecto incluye 1.8 kg y 2.5 kg. Agrega aquí cualquier otro peso de cesta.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newBasketWeight,
                            onValueChange = { raw ->
                                newBasketWeight = raw.filter { it.isDigit() || it == '.' || it == ',' }
                            },
                            label = { Text("Peso (kg) *") },
                            placeholder = { Text("3.0") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = newBasketName,
                            onValueChange = { newBasketName = it },
                            label = { Text("Nombre (opcional)") },
                            placeholder = { Text("Ej: Cesta azul") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                    }

                    Button(
                        onClick = {
                            viewModel.addBasketType(newBasketName, newBasketWeight)
                            if (WeightCalculator.parseDecimalInput(newBasketWeight) != null) {
                                newBasketName = ""
                                newBasketWeight = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Agregar tipo de cesta")
                    }

                    state.basketTypes.forEach { basket ->
                        HorizontalDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = basket.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Peso tara: ${WeightCalculator.formatKg(basket.weightKg, 2)} kg",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Switch(
                                checked = basket.isActive,
                                onCheckedChange = { active ->
                                    viewModel.updateBasketType(basket.copy(isActive = active))
                                }
                            )
                        }
                    }
                }
            }

            // Section 3: Integridad, Carpetas y Respaldo
            ElevatedCard(
                colors = CardDefaults.elevatedCardColors(containerColor = CardWhite),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Integridad de Fotos y Almacenamiento",
                        style = MaterialTheme.typography.titleMedium,
                        color = MeatRed
                    )
                    state.storageStatus?.let { storage ->
                        Text(
                            text = "Espacio libre: ${StorageMonitor.formatBytes(storage.freeBytes)} de ${StorageMonitor.formatBytes(storage.totalBytes)}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Text(
                        text = "Fotos protegidas en bóveda interna: ${state.protectedPhotoCount}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Carpetas públicas: Pictures/ControlCarnes/<Producto>/<Fecha_ID>/Inicial|Final|Merma",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    Button(
                        onClick = viewModel::verifyAndRepairFolders,
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Verificar y Restaurar Fotos en Galería")
                    }

                    OutlinedButton(
                        onClick = viewModel::exportAllHistoryCsv,
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.FolderCopy, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Exportar Historial Global (CSV)")
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    editingButcher?.let { target ->
        AlertDialog(
            onDismissRequest = { editingButcher = null },
            title = { Text("Editar carnicero") },
            text = {
                OutlinedTextField(
                    value = editingButcherName,
                    onValueChange = { editingButcherName = it },
                    label = { Text("Nombre") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (editingButcherName.isNotBlank()) {
                            viewModel.updateButcher(target.copy(name = editingButcherName.trim()))
                        }
                        editingButcher = null
                    }
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingButcher = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

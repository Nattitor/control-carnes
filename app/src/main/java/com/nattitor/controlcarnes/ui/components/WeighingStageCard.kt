package com.nattitor.controlcarnes.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.nattitor.controlcarnes.data.local.BasketTypeEntity
import com.nattitor.controlcarnes.data.local.PhotoEntity
import com.nattitor.controlcarnes.domain.WeightCalculator
import com.nattitor.controlcarnes.ui.theme.BorderGray
import com.nattitor.controlcarnes.ui.theme.CardWhite
import com.nattitor.controlcarnes.ui.theme.DangerRed
import com.nattitor.controlcarnes.ui.theme.DangerRedSoft
import com.nattitor.controlcarnes.ui.theme.NetGreen
import com.nattitor.controlcarnes.ui.theme.NetGreenSoft
import com.nattitor.controlcarnes.ui.theme.TextSecondary
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeighingStageCard(
    title: String,
    subtitle: String? = null,
    accentColor: Color,
    cutNameValue: String = "",
    onCutNameChange: ((String) -> Unit)? = null,
    onDeleteCut: (() -> Unit)? = null,
    grossWeightInput: String,
    onGrossWeightChange: (String) -> Unit,
    selectedBasketName: String,
    selectedBasketWeightKg: Double,
    basketCount: Int,
    basketTypes: List<BasketTypeEntity>,
    onSelectNoBasket: () -> Unit,
    onSelectBasketType: (BasketTypeEntity) -> Unit,
    onAddCustomBasketClick: () -> Unit,
    onBasketCountChange: (Int) -> Unit,
    productPhotos: List<PhotoEntity>,
    weightPhotos: List<PhotoEntity>,
    onTakeProductPhoto: () -> Unit,
    onPickProductPhotos: () -> Unit,
    onTakeWeightPhoto: () -> Unit,
    onPickWeightPhotos: () -> Unit,
    onPhotoClick: (PhotoEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val grossKg = WeightCalculator.parseDecimalInput(grossWeightInput)
    val tareKg = WeightCalculator.calculateTareKg(basketCount, selectedBasketWeightKg)
    val netKg = WeightCalculator.calculateNetWeightKg(grossKg, basketCount, selectedBasketWeightKg)
    val isNegative = netKg != null && netKg < 0.0

    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(containerColor = CardWhite),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = accentColor
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
                if (onDeleteCut != null) {
                    IconButton(onClick = onDeleteCut) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Quitar corte",
                            tint = DangerRed
                        )
                    }
                }
            }

            if (onCutNameChange != null) {
                OutlinedTextField(
                    value = cutNameValue,
                    onValueChange = onCutNameChange,
                    label = { Text("Nombre del corte final *") },
                    placeholder = { Text("Ej: Punta trasera, Lomito, Recorte...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Photo Slot 1: Product photos
            PhotoSlotSection(
                label = "Fotos del producto",
                photos = productPhotos,
                onTakePhoto = onTakeProductPhoto,
                onPickPhotos = onPickProductPhotos,
                onPhotoClick = onPhotoClick
            )

            // Photo Slot 2: Scale weight photos
            PhotoSlotSection(
                label = "Fotos del peso (balanza)",
                photos = weightPhotos,
                onTakePhoto = onTakeWeightPhoto,
                onPickPhotos = onPickWeightPhotos,
                onPhotoClick = onPhotoClick
            )

            HorizontalDivider(color = BorderGray.copy(alpha = 0.6f))

            // Weight input
            OutlinedTextField(
                value = grossWeightInput,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() || it == '.' || it == ',' }
                    onGrossWeightChange(filtered)
                },
                label = { Text("Peso en balanza (kg)") },
                placeholder = { Text("Ej: 45.50") },
                suffix = { Text("kg") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                trailingIcon = {
                    if (grossWeightInput.isNotEmpty()) {
                        IconButton(onClick = { onGrossWeightChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Limpiar peso")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            // Basket selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Tipo de cesta (tara a restar)",
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val noBasketSelected = selectedBasketWeightKg <= 0.0
                    FilterChip(
                        selected = noBasketSelected,
                        onClick = onSelectNoBasket,
                        label = { Text("Sin cesta (0 kg)") }
                    )
                    basketTypes.forEach { basket ->
                        val isSelected = selectedBasketWeightKg > 0.0 &&
                            kotlin.math.abs(selectedBasketWeightKg - basket.weightKg) < 0.001 &&
                            selectedBasketName == basket.name
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectBasketType(basket) },
                            label = { Text("${WeightCalculator.formatKg(basket.weightKg, 1)} kg") }
                        )
                    }
                    AssistChip(
                        onClick = onAddCustomBasketClick,
                        label = { Text("+ Otra cesta") }
                    )
                }
            }

            // Basket count stepper
            if (selectedBasketWeightKg > 0.0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cantidad de cestas ($selectedBasketName)",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = "Tara total: -${WeightCalculator.formatKg(tareKg)} kg",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onBasketCountChange((basketCount - 1).coerceAtLeast(0)) },
                            modifier = Modifier.height(44.dp)
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Restar cesta")
                        }
                        Text(
                            text = basketCount.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        Button(
                            onClick = { onBasketCountChange(basketCount + 1) },
                            modifier = Modifier.height(44.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Sumar cesta")
                        }
                    }
                }
            }

            // Net weight highlight box
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = if (isNegative) DangerRedSoft else NetGreenSoft,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isNegative) DangerRed else NetGreen.copy(alpha = 0.45f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Peso Neto Calculado",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isNegative) DangerRed else NetGreen
                        )
                        Text(
                            text = if (grossKg != null) {
                                "${WeightCalculator.formatKg(grossKg)} kg - ${WeightCalculator.formatKg(tareKg)} kg cestas"
                            } else {
                                "Ingresa el peso de la balanza"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isNegative) DangerRed else NetGreen
                        )
                    }
                    Text(
                        text = if (netKg != null) "${WeightCalculator.formatKg(netKg)} kg" else "-- kg",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (isNegative) DangerRed else NetGreen
                    )
                }
            }

            if (isNegative) {
                Text(
                    text = "Advertencia: la tara de las cestas supera el peso ingresado.",
                    style = MaterialTheme.typography.bodySmall,
                    color = DangerRed,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun PhotoSlotSection(
    label: String,
    photos: List<PhotoEntity>,
    onTakePhoto: () -> Unit,
    onPickPhotos: () -> Unit,
    onPhotoClick: (PhotoEntity) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$label (${photos.size})",
                style = MaterialTheme.typography.labelLarge
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onTakePhoto,
                    modifier = Modifier.height(40.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tomar")
                }
                OutlinedButton(
                    onClick = onPickPhotos,
                    modifier = Modifier.height(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Subir")
                }
            }
        }

        if (photos.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(photos, key = { it.id }) { photo ->
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFE5E7EB))
                            .clickable { onPhotoClick(photo) }
                    ) {
                        AsyncImage(
                            model = File(photo.vaultFilePath),
                            contentDescription = photo.displayFileName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

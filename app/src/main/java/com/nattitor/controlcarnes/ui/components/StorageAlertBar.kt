package com.nattitor.controlcarnes.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nattitor.controlcarnes.data.storage.StorageAlertLevel
import com.nattitor.controlcarnes.data.storage.StorageMonitor
import com.nattitor.controlcarnes.data.storage.StorageStatus
import com.nattitor.controlcarnes.ui.theme.DangerRed
import com.nattitor.controlcarnes.ui.theme.DangerRedSoft
import com.nattitor.controlcarnes.ui.theme.WarningAmber
import com.nattitor.controlcarnes.ui.theme.WarningAmberSoft

@Composable
fun StorageStatusBanner(
    status: StorageStatus,
    modifier: Modifier = Modifier
) {
    if (!status.isLowOrWorse) return

    val isCritical = status.isCriticalOrBlocked
    val containerColor = if (isCritical) DangerRedSoft else WarningAmberSoft
    val contentColor = if (isCritical) DangerRed else WarningAmber
    val headline = when (status.level) {
        StorageAlertLevel.BLOCKED -> "ALMACENAMIENTO LLENO — CAPTURA BLOQUEADA"
        StorageAlertLevel.CRITICAL -> "ESPACIO CRÍTICO EN EL TELÉFONO"
        StorageAlertLevel.WARNING_LOW -> "ESPACIO BAJO EN EL TELÉFONO"
        StorageAlertLevel.OK -> ""
    }
    val detail = when (status.level) {
        StorageAlertLevel.BLOCKED ->
            "Quedan solo ${StorageMonitor.formatBytes(status.freeBytes)} libres. Libera espacio inmediatamente para evitar pérdida de fotos."
        StorageAlertLevel.CRITICAL ->
            "Quedan ${StorageMonitor.formatBytes(status.freeBytes)} libres. Libera espacio pronto para garantizar la integridad de nuevas fotos."
        StorageAlertLevel.WARNING_LOW ->
            "Quedan ${StorageMonitor.formatBytes(status.freeBytes)} disponibles. Considera respaldar y liberar espacio pronto."
        StorageAlertLevel.OK -> ""
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = containerColor,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = contentColor
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = headline,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor
                )
            }
        }
    }
}

@Composable
fun StorageWarningDialog(
    status: StorageStatus,
    customMessage: String? = null,
    onDismiss: () -> Unit
) {
    val isBlocked = status.isBlocked
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Storage,
                contentDescription = null,
                tint = DangerRed
            )
        },
        title = {
            Text(
                text = if (isBlocked) "Sin espacio suficiente" else "Alerta de espacio bajo",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = customMessage ?: if (isBlocked) {
                    "El teléfono solo tiene ${StorageMonitor.formatBytes(status.freeBytes)} libres " +
                        "(mínimo requerido: 50 MB). Para evitar que se corrompan o pierdan las fotos, " +
                        "libera espacio en el teléfono antes de tomar o subir nuevas imágenes."
                } else {
                    "El teléfono tiene solo ${StorageMonitor.formatBytes(status.freeBytes)} libres. " +
                        "Se recomienda liberar espacio para trabajar sin riesgos."
                }
            )
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
            ) {
                Text("Entendido")
            }
        }
    )
}

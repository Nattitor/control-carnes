package com.nattitor.controlcarnes.data.storage

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.nattitor.controlcarnes.data.local.MeatRecordWithDetails
import com.nattitor.controlcarnes.domain.FinalCutWeightInput
import com.nattitor.controlcarnes.domain.PhotoKind
import com.nattitor.controlcarnes.domain.PhotoStage
import com.nattitor.controlcarnes.domain.ProcessType
import com.nattitor.controlcarnes.domain.WeightCalculator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object SummaryRenderer {

    private val dateTimeFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())

    fun renderSummaryBitmap(details: MeatRecordWithDetails): Bitmap {
        val record = details.record
        val sortedCuts = details.finalCuts.sortedWith(compareBy({ it.sortOrder }, { it.id }))
        val balance = WeightCalculator.calculateRecordBalance(
            initialGrossInput = record.initialGrossWeightInput,
            initialBasketWeightKg = record.initialBasketWeightKg,
            initialBasketCount = record.initialBasketCount,
            finalCuts = sortedCuts.map {
                FinalCutWeightInput(
                    id = it.id,
                    cutName = it.cutName,
                    grossWeightInput = it.grossWeightInput,
                    basketWeightKg = it.basketWeightKg,
                    basketCount = it.basketCount
                )
            },
            mermaGrossInput = record.mermaGrossWeightInput,
            mermaBasketWeightKg = record.mermaBasketWeightKg,
            mermaBasketCount = record.mermaBasketCount
        )

        val lines = buildReportRows(details, sortedCuts, balance)
        val width = 1200
        val headerHeight = 190
        val lineHeight = 52
        val footerHeight = 90
        val height = (headerHeight + lines.size * lineHeight + footerHeight).coerceAtLeast(700)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7F1D1D")
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, width.toFloat(), headerHeight.toFloat(), headerPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FDE68A")
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FEE2E2")
            textSize = 24f
        }

        val productDisplay = record.initialProductName.ifBlank { "Producto sin nombre" }
        canvas.drawText("CONTROL DE CARNES — RESUMEN", 48f, 68f, titlePaint)
        canvas.drawText(productDisplay, 48f, 118f, subtitlePaint)
        canvas.drawText(
            "Código: ${record.recordCode}   |   Estado: ${record.status.label}   |   ${dateTimeFormat.format(Date(record.updatedAt))}",
            48f,
            162f,
            metaPaint
        )

        val sectionBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FEF2F2")
            style = Paint.Style.FILL
        }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E5E7EB")
            strokeWidth = 2f
        }
        val sectionTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7F1D1D")
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#374151")
            textSize = 26f
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }

        var y = headerHeight + 36f
        lines.forEach { row ->
            when (row) {
                is ReportRow.Section -> {
                    val rect = RectF(36f, y - 34f, (width - 36).toFloat(), y + 14f)
                    canvas.drawRoundRect(rect, 10f, 10f, sectionBgPaint)
                    canvas.drawText(row.title, 54f, y, sectionTextPaint)
                }
                is ReportRow.KeyValue -> {
                    canvas.drawText(row.label, 54f, y, labelPaint)
                    valuePaint.color = if (row.highlight) Color.parseColor("#065F46") else Color.parseColor("#111827")
                    canvas.drawText(row.value, (width - 54).toFloat(), y, valuePaint)
                    canvas.drawLine(54f, y + 14f, (width - 54).toFloat(), y + 14f, dividerPaint)
                }
            }
            y += lineHeight
        }

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            textSize = 22f
        }
        canvas.drawText(
            "Generado localmente por Control Carnes  |  Total fotos guardadas: ${details.photos.size}",
            48f,
            (height - 34).toFloat(),
            footerPaint
        )

        return bitmap
    }

    fun buildTxtSummary(details: MeatRecordWithDetails): String {
        val record = details.record
        val sortedCuts = details.finalCuts.sortedWith(compareBy({ it.sortOrder }, { it.id }))
        val balance = WeightCalculator.calculateRecordBalance(
            initialGrossInput = record.initialGrossWeightInput,
            initialBasketWeightKg = record.initialBasketWeightKg,
            initialBasketCount = record.initialBasketCount,
            finalCuts = sortedCuts.map {
                FinalCutWeightInput(it.id, it.cutName, it.grossWeightInput, it.basketWeightKg, it.basketCount)
            },
            mermaGrossInput = record.mermaGrossWeightInput,
            mermaBasketWeightKg = record.mermaBasketWeightKg,
            mermaBasketCount = record.mermaBasketCount
        )

        val sb = StringBuilder()
        sb.appendLine("========================================")
        sb.appendLine("CONTROL DE PROCESO DE CARNES")
        sb.appendLine("========================================")
        sb.appendLine("Codigo: ${record.recordCode}")
        sb.appendLine("Fecha: ${dateTimeFormat.format(Date(record.updatedAt))}")
        sb.appendLine("Estado: ${record.status.label}")
        sb.appendLine("Producto Inicial: ${record.initialProductName.ifBlank { "Sin especificar" }}")
        sb.appendLine("Carnicero: ${record.butcherName.ifBlank { "Sin asignar" }}")
        sb.appendLine("Tipo de Proceso: ${record.processType.label}")
        sb.appendLine()
        sb.appendLine("--- PRODUCTO INICIAL ---")
        sb.appendLine("Peso balanza (bruto): ${WeightCalculator.formatKg(balance.initialGrossKg)} kg")
        sb.appendLine("Cestas: ${record.initialBasketCount} x ${record.initialBasketName} (tara ${WeightCalculator.formatKg(balance.initialTareKg)} kg)")
        sb.appendLine("Peso Neto Inicial: ${WeightCalculator.formatKg(balance.initialNetKg)} kg")
        val initProdPhotos = details.photos.count { it.stage == PhotoStage.INICIAL && it.kind == PhotoKind.PRODUCTO }
        val initWeightPhotos = details.photos.count { it.stage == PhotoStage.INICIAL && it.kind == PhotoKind.PESO }
        sb.appendLine("Fotos Inicial -> Producto: $initProdPhotos | Peso: $initWeightPhotos")
        sb.appendLine()
        sb.appendLine("--- PRODUCTO(S) FINAL(ES) ---")
        sortedCuts.forEachIndexed { idx, cut ->
            val res = balance.finalCutResults.getOrNull(idx)
            val label = if (record.processType == ProcessType.TRANSFORMACION) {
                "Corte ${idx + 1}: ${cut.cutName.ifBlank { "Sin nombre" }}"
            } else {
                "Producto Final (Presentacion)"
            }
            sb.appendLine(label)
            sb.appendLine("  Peso balanza: ${WeightCalculator.formatKg(res?.grossKg)} kg")
            sb.appendLine("  Cestas: ${cut.basketCount} x ${cut.basketName} (tara ${WeightCalculator.formatKg(res?.tareKg)} kg)")
            sb.appendLine("  Peso Neto: ${WeightCalculator.formatKg(res?.netKg)} kg")
            val cutProdPhotos = details.photos.count { it.stage == PhotoStage.FINAL && it.finalCutId == cut.id && it.kind == PhotoKind.PRODUCTO }
            val cutWeightPhotos = details.photos.count { it.stage == PhotoStage.FINAL && it.finalCutId == cut.id && it.kind == PhotoKind.PESO }
            sb.appendLine("  Fotos -> Producto: $cutProdPhotos | Peso: $cutWeightPhotos")
        }
        sb.appendLine("Total Neto Final: ${WeightCalculator.formatKg(balance.finalTotalNetKg)} kg (${WeightCalculator.formatPercent(balance.yieldPercent)})")
        sb.appendLine()
        sb.appendLine("--- MERMA ---")
        sb.appendLine("Peso balanza: ${WeightCalculator.formatKg(balance.mermaGrossKg)} kg")
        sb.appendLine("Cestas: ${record.mermaBasketCount} x ${record.mermaBasketName} (tara ${WeightCalculator.formatKg(balance.mermaTareKg)} kg)")
        sb.appendLine("Peso Neto Merma: ${WeightCalculator.formatKg(balance.mermaNetKg)} kg (${WeightCalculator.formatPercent(balance.mermaPercent)})")
        val mermaProdPhotos = details.photos.count { it.stage == PhotoStage.MERMA && it.kind == PhotoKind.PRODUCTO }
        val mermaWeightPhotos = details.photos.count { it.stage == PhotoStage.MERMA && it.kind == PhotoKind.PESO }
        sb.appendLine("Fotos Merma -> Producto: $mermaProdPhotos | Peso: $mermaWeightPhotos")
        sb.appendLine()
        sb.appendLine("--- BALANCE ---")
        sb.appendLine("Diferencia (Inicial - Final - Merma): ${WeightCalculator.formatKg(balance.unaccountedDiffKg)} kg")
        if (record.notes.isNotBlank()) {
            sb.appendLine("Notas: ${record.notes}")
        }
        return sb.toString()
    }

    fun buildCsvSummary(records: List<MeatRecordWithDetails>): String {
        val sb = StringBuilder("\uFEFF")
        sb.appendLine(
            "Codigo,Fecha,Estado,Producto_Inicial,Carnicero,Tipo_Proceso," +
                "Inicial_Bruto_kg,Inicial_Cestas,Inicial_Tara_kg,Inicial_Neto_kg," +
                "Cortes_Finales_Detalle,Final_Total_Neto_kg,Rendimiento_Pct," +
                "Merma_Bruto_kg,Merma_Cestas,Merma_Neto_kg,Merma_Pct,Diferencia_kg,Total_Fotos,Notas"
        )
        for (details in records) {
            val r = details.record
            val sortedCuts = details.finalCuts.sortedWith(compareBy({ it.sortOrder }, { it.id }))
            val b = WeightCalculator.calculateRecordBalance(
                r.initialGrossWeightInput,
                r.initialBasketWeightKg,
                r.initialBasketCount,
                sortedCuts.map { FinalCutWeightInput(it.id, it.cutName, it.grossWeightInput, it.basketWeightKg, it.basketCount) },
                r.mermaGrossWeightInput,
                r.mermaBasketWeightKg,
                r.mermaBasketCount
            )
            val cutsDetail = sortedCuts.mapIndexed { idx, cut ->
                val res = b.finalCutResults.getOrNull(idx)
                val name = if (r.processType == ProcessType.TRANSFORMACION) cut.cutName.ifBlank { "Corte_${idx + 1}" } else "Presentacion"
                "$name:${WeightCalculator.formatKg(res?.netKg)}kg"
            }.joinToString(" | ")

            sb.appendLine(
                listOf(
                    r.recordCode,
                    dateTimeFormat.format(Date(r.updatedAt)),
                    r.status.label,
                    r.initialProductName,
                    r.butcherName,
                    r.processType.label,
                    WeightCalculator.formatKg(b.initialGrossKg),
                    "${r.initialBasketCount} x ${r.initialBasketName}",
                    WeightCalculator.formatKg(b.initialTareKg),
                    WeightCalculator.formatKg(b.initialNetKg),
                    cutsDetail,
                    WeightCalculator.formatKg(b.finalTotalNetKg),
                    WeightCalculator.formatPercent(b.yieldPercent),
                    WeightCalculator.formatKg(b.mermaGrossKg),
                    "${r.mermaBasketCount} x ${r.mermaBasketName}",
                    WeightCalculator.formatKg(b.mermaNetKg),
                    WeightCalculator.formatPercent(b.mermaPercent),
                    WeightCalculator.formatKg(b.unaccountedDiffKg),
                    details.photos.size.toString(),
                    r.notes
                ).joinToString(",") { escapeCsv(it) }
            )
        }
        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        val sanitized = value.replace("\r", " ").replace("\n", " ")
        return if (sanitized.contains(",") || sanitized.contains("\"")) {
            "\"${sanitized.replace("\"", "\"\"")}\""
        } else {
            sanitized
        }
    }

    private sealed class ReportRow {
        data class Section(val title: String) : ReportRow()
        data class KeyValue(val label: String, val value: String, val highlight: Boolean = false) : ReportRow()
    }

    private fun buildReportRows(
        details: MeatRecordWithDetails,
        sortedCuts: List<com.nattitor.controlcarnes.data.local.FinalCutEntity>,
        balance: com.nattitor.controlcarnes.domain.RecordBalance
    ): List<ReportRow> {
        val r = details.record
        val rows = mutableListOf<ReportRow>()

        rows += ReportRow.Section("DATOS GENERALES")
        rows += ReportRow.KeyValue("Carnicero", r.butcherName.ifBlank { "Sin asignar" })
        rows += ReportRow.KeyValue("Tipo de proceso", r.processType.label)

        rows += ReportRow.Section("1. PRODUCTO INICIAL")
        rows += ReportRow.KeyValue("Peso en balanza (bruto)", "${WeightCalculator.formatKg(balance.initialGrossKg)} kg")
        rows += ReportRow.KeyValue(
            "Cestas (${r.initialBasketCount} x ${r.initialBasketName})",
            "- ${WeightCalculator.formatKg(balance.initialTareKg)} kg"
        )
        rows += ReportRow.KeyValue("PESO NETO INICIAL", "${WeightCalculator.formatKg(balance.initialNetKg)} kg", highlight = true)

        rows += ReportRow.Section("2. PRODUCTO(S) FINAL(ES)")
        sortedCuts.forEachIndexed { idx, cut ->
            val res = balance.finalCutResults.getOrNull(idx)
            val cutTitle = if (r.processType == ProcessType.TRANSFORMACION) {
                "Corte ${idx + 1}: ${cut.cutName.ifBlank { "Sin nombre" }}"
            } else {
                "Corte final (Presentación)"
            }
            rows += ReportRow.KeyValue(
                "$cutTitle (Bruto ${WeightCalculator.formatKg(res?.grossKg)} - Tara ${WeightCalculator.formatKg(res?.tareKg)})",
                "${WeightCalculator.formatKg(res?.netKg)} kg",
                highlight = true
            )
        }
        rows += ReportRow.KeyValue(
            "TOTAL FINAL (${WeightCalculator.formatPercent(balance.yieldPercent)} rendimiento)",
            "${WeightCalculator.formatKg(balance.finalTotalNetKg)} kg",
            highlight = true
        )

        rows += ReportRow.Section("3. MERMA Y BALANCE")
        rows += ReportRow.KeyValue("Merma balanza (bruto)", "${WeightCalculator.formatKg(balance.mermaGrossKg)} kg")
        rows += ReportRow.KeyValue(
            "Cestas merma (${r.mermaBasketCount} x ${r.mermaBasketName})",
            "- ${WeightCalculator.formatKg(balance.mermaTareKg)} kg"
        )
        rows += ReportRow.KeyValue(
            "MERMA NETA (${WeightCalculator.formatPercent(balance.mermaPercent)})",
            "${WeightCalculator.formatKg(balance.mermaNetKg)} kg"
        )
        rows += ReportRow.KeyValue(
            "Diferencia por justificar (Inicial - Final - Merma)",
            "${WeightCalculator.formatKg(balance.unaccountedDiffKg)} kg"
        )
        return rows
    }
}

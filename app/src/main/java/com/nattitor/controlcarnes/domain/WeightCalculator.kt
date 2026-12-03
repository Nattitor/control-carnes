package com.nattitor.controlcarnes.domain

import java.text.Normalizer
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToLong

enum class ProcessType(val label: String) {
    PRODUCCION("Producción"),
    TRANSFORMACION("Transformación")
}

enum class RecordStatus(val label: String) {
    EN_PROCESO("En proceso"),
    COMPLETADO("Completado")
}

enum class PhotoStage(val folderName: String, val label: String) {
    INICIAL("Inicial", "Producto Inicial"),
    FINAL("Final", "Producto Final"),
    MERMA("Merma", "Merma")
}

enum class PhotoKind(val fileSlug: String, val label: String) {
    PRODUCTO("producto", "Foto del Producto"),
    PESO("peso", "Foto del Peso")
}

data class FinalCutWeightInput(
    val id: Long,
    val cutName: String,
    val grossWeightInput: String,
    val basketWeightKg: Double,
    val basketCount: Int
)

data class CutNetResult(
    val id: Long,
    val cutName: String,
    val grossKg: Double?,
    val tareKg: Double,
    val netKg: Double?
)

data class RecordBalance(
    val initialGrossKg: Double?,
    val initialTareKg: Double,
    val initialNetKg: Double?,
    val finalCutResults: List<CutNetResult>,
    val finalTotalNetKg: Double?,
    val mermaGrossKg: Double?,
    val mermaTareKg: Double,
    val mermaNetKg: Double?,
    val yieldPercent: Double?,
    val mermaPercent: Double?,
    val unaccountedDiffKg: Double?,
    val hasNegativeNetWarning: Boolean
)

object WeightCalculator {

    private const val EPSILON = 1e-6

    fun parseDecimalInput(input: String): Double? {
        val normalized = input.trim().replace(',', '.')
        if (normalized.isEmpty()) return null
        val parsed = normalized.toDoubleOrNull() ?: return null
        if (!parsed.isFinite() || parsed < 0.0) return null
        return parsed
    }

    fun calculateTareKg(basketCount: Int, basketUnitWeightKg: Double): Double {
        val safeCount = max(0, basketCount)
        val safeUnit = max(0.0, basketUnitWeightKg)
        return roundToThreeDecimals(safeCount * safeUnit)
    }

    fun calculateNetWeightKg(
        grossKg: Double?,
        basketCount: Int,
        basketUnitWeightKg: Double
    ): Double? {
        if (grossKg == null) return null
        val tare = calculateTareKg(basketCount, basketUnitWeightKg)
        return roundToThreeDecimals(grossKg - tare)
    }

    fun calculateRecordBalance(
        initialGrossInput: String,
        initialBasketWeightKg: Double,
        initialBasketCount: Int,
        finalCuts: List<FinalCutWeightInput>,
        mermaGrossInput: String,
        mermaBasketWeightKg: Double,
        mermaBasketCount: Int
    ): RecordBalance {
        val initialGrossKg = parseDecimalInput(initialGrossInput)
        val initialTareKg = calculateTareKg(initialBasketCount, initialBasketWeightKg)
        val initialNetKg = calculateNetWeightKg(initialGrossKg, initialBasketCount, initialBasketWeightKg)

        val finalResults = finalCuts.map { cut ->
            val gross = parseDecimalInput(cut.grossWeightInput)
            val tare = calculateTareKg(cut.basketCount, cut.basketWeightKg)
            val net = calculateNetWeightKg(gross, cut.basketCount, cut.basketWeightKg)
            CutNetResult(
                id = cut.id,
                cutName = cut.cutName,
                grossKg = gross,
                tareKg = tare,
                netKg = net
            )
        }

        val validFinalNets = finalResults.mapNotNull { it.netKg }
        val finalTotalNetKg = if (validFinalNets.isNotEmpty()) {
            roundToThreeDecimals(validFinalNets.sum())
        } else {
            null
        }

        val mermaGrossKg = parseDecimalInput(mermaGrossInput)
        val mermaTareKg = calculateTareKg(mermaBasketCount, mermaBasketWeightKg)
        val mermaNetKg = calculateNetWeightKg(mermaGrossKg, mermaBasketCount, mermaBasketWeightKg)

        val yieldPercent = if (initialNetKg != null && initialNetKg > EPSILON && finalTotalNetKg != null) {
            roundToTwoDecimals((finalTotalNetKg / initialNetKg) * 100.0)
        } else {
            null
        }

        val mermaPercent = if (initialNetKg != null && initialNetKg > EPSILON && mermaNetKg != null) {
            roundToTwoDecimals((mermaNetKg / initialNetKg) * 100.0)
        } else {
            null
        }

        val unaccountedDiffKg = if (initialNetKg != null && (finalTotalNetKg != null || mermaNetKg != null)) {
            roundToThreeDecimals(initialNetKg - (finalTotalNetKg ?: 0.0) - (mermaNetKg ?: 0.0))
        } else {
            null
        }

        val hasNegativeNet = (initialNetKg != null && initialNetKg < -EPSILON) ||
            (mermaNetKg != null && mermaNetKg < -EPSILON) ||
            finalResults.any { it.netKg != null && it.netKg < -EPSILON }

        return RecordBalance(
            initialGrossKg = initialGrossKg,
            initialTareKg = initialTareKg,
            initialNetKg = initialNetKg,
            finalCutResults = finalResults,
            finalTotalNetKg = finalTotalNetKg,
            mermaGrossKg = mermaGrossKg,
            mermaTareKg = mermaTareKg,
            mermaNetKg = mermaNetKg,
            yieldPercent = yieldPercent,
            mermaPercent = mermaPercent,
            unaccountedDiffKg = unaccountedDiffKg,
            hasNegativeNetWarning = hasNegativeNet
        )
    }

    fun formatKg(value: Double?, decimals: Int = 2): String {
        if (value == null) return "--"
        val clean = if (kotlin.math.abs(value) < 0.0005) 0.0 else value
        return String.format(Locale.US, "%.${decimals}f", clean)
    }

    fun formatPercent(value: Double?): String {
        if (value == null) return "--"
        return String.format(Locale.US, "%.1f%%", value)
    }

    fun sanitizeFolderSegment(raw: String, fallback: String = "Sin_Nombre"): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return fallback
        val decomposed = Normalizer.normalize(trimmed, Normalizer.Form.NFD)
        val ascii = decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        val replaced = ascii
            .replace(Regex("[^A-Za-z0-9_-]+"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
        if (replaced.isEmpty()) return fallback
        return if (replaced.length > 48) replaced.take(48).trimEnd('_').ifEmpty { fallback } else replaced
    }

    private fun roundToThreeDecimals(value: Double): Double =
        (value * 1000.0).roundToLong() / 1000.0

    private fun roundToTwoDecimals(value: Double): Double =
        (value * 100.0).roundToLong() / 100.0
}

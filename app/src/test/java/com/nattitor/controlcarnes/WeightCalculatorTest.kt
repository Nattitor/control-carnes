package com.nattitor.controlcarnes

import com.nattitor.controlcarnes.data.storage.StorageAlertLevel
import com.nattitor.controlcarnes.data.storage.StorageMonitor
import com.nattitor.controlcarnes.domain.FinalCutWeightInput
import com.nattitor.controlcarnes.domain.WeightCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeightCalculatorTest {

    @Test
    fun parseDecimalInput_supportsDotsCommasAndRejectsInvalid() {
        assertEquals(45.8, WeightCalculator.parseDecimalInput("45.80")!!, 0.0001)
        assertEquals(45.8, WeightCalculator.parseDecimalInput(" 45,8 ")!!, 0.0001)
        assertEquals(0.0, WeightCalculator.parseDecimalInput("0")!!, 0.0001)
        assertNull(WeightCalculator.parseDecimalInput(""))
        assertNull(WeightCalculator.parseDecimalInput("   "))
        assertNull(WeightCalculator.parseDecimalInput("-5.0"))
        assertNull(WeightCalculator.parseDecimalInput("abc"))
    }

    @Test
    fun calculateNetWeight_subtractsBasketsProperly() {
        // 4 cestas de 2.5 kg = 10.0 kg -> 85.4 - 10.0 = 75.4 kg
        val net25 = WeightCalculator.calculateNetWeightKg(85.4, basketCount = 4, basketUnitWeightKg = 2.5)
        assertEquals(75.4, net25!!, 0.001)

        // 3 cestas de 1.8 kg = 5.4 kg -> 30.0 - 5.4 = 24.6 kg
        val net18 = WeightCalculator.calculateNetWeightKg(30.0, basketCount = 3, basketUnitWeightKg = 1.8)
        assertEquals(24.6, net18!!, 0.001)

        // Sin cesta (0 kg)
        val noBasket = WeightCalculator.calculateNetWeightKg(12.35, basketCount = 0, basketUnitWeightKg = 0.0)
        assertEquals(12.35, noBasket!!, 0.001)

        // Cesta personalizada de 3.2 kg
        val custom = WeightCalculator.calculateNetWeightKg(20.0, basketCount = 2, basketUnitWeightKg = 3.2)
        assertEquals(13.6, custom!!, 0.001)
    }

    @Test
    fun calculateRecordBalance_productionMode_computesYieldAndMerma() {
        // Inicial: 105.0 bruto, 2 cestas de 2.5 kg (5.0 tara) => 100.0 neto
        // Final: 84.6 bruto, 2 cestas de 1.8 kg (3.6 tara) => 81.0 neto
        // Merma: 15.0 bruto, sin cesta (0.0 tara) => 15.0 neto
        // Diferencia: 100 - 81 - 15 = 4.0 kg
        val balance = WeightCalculator.calculateRecordBalance(
            initialGrossInput = "105,0",
            initialBasketWeightKg = 2.5,
            initialBasketCount = 2,
            finalCuts = listOf(
                FinalCutWeightInput(
                    id = 1L,
                    cutName = "",
                    grossWeightInput = "84.6",
                    basketWeightKg = 1.8,
                    basketCount = 2
                )
            ),
            mermaGrossInput = "15.0",
            mermaBasketWeightKg = 0.0,
            mermaBasketCount = 0
        )

        assertEquals(100.0, balance.initialNetKg!!, 0.001)
        assertEquals(81.0, balance.finalTotalNetKg!!, 0.001)
        assertEquals(15.0, balance.mermaNetKg!!, 0.001)
        assertEquals(81.0, balance.yieldPercent!!, 0.01)
        assertEquals(15.0, balance.mermaPercent!!, 0.01)
        assertEquals(4.0, balance.unaccountedDiffKg!!, 0.001)
        assertFalse(balance.hasNegativeNetWarning)
    }

    @Test
    fun calculateRecordBalance_transformationMultipleCuts_sumsAllFinalCuts() {
        val balance = WeightCalculator.calculateRecordBalance(
            initialGrossInput = "55.0",
            initialBasketWeightKg = 2.5,
            initialBasketCount = 2, // 50.0 kg neto
            finalCuts = listOf(
                FinalCutWeightInput(1L, "Punta", "22.5", 2.5, 1),   // 20.0 kg
                FinalCutWeightInput(2L, "Lomito", "16.8", 1.8, 1),  // 15.0 kg
                FinalCutWeightInput(3L, "Recorte", "10.0", 0.0, 0)  // 10.0 kg
            ),
            mermaGrossInput = "4.5",
            mermaBasketWeightKg = 0.0,
            mermaBasketCount = 0
        )

        assertEquals(50.0, balance.initialNetKg!!, 0.001)
        assertEquals(3, balance.finalCutResults.size)
        assertEquals(20.0, balance.finalCutResults[0].netKg!!, 0.001)
        assertEquals(15.0, balance.finalCutResults[1].netKg!!, 0.001)
        assertEquals(10.0, balance.finalCutResults[2].netKg!!, 0.001)
        assertEquals(45.0, balance.finalTotalNetKg!!, 0.001)
        assertEquals(90.0, balance.yieldPercent!!, 0.01)
        assertEquals(9.0, balance.mermaPercent!!, 0.01)
        assertEquals(0.5, balance.unaccountedDiffKg!!, 0.001)
        assertFalse(balance.hasNegativeNetWarning)
    }

    @Test
    fun calculateRecordBalance_detectsNegativeNetWeightWhenTareExceedsGross() {
        val balance = WeightCalculator.calculateRecordBalance(
            initialGrossInput = "2.0",
            initialBasketWeightKg = 2.5,
            initialBasketCount = 2, // tare = 5.0 -> net = -3.0
            finalCuts = emptyList(),
            mermaGrossInput = "",
            mermaBasketWeightKg = 0.0,
            mermaBasketCount = 0
        )

        assertEquals(-3.0, balance.initialNetKg!!, 0.001)
        assertTrue(balance.hasNegativeNetWarning)
    }

    @Test
    fun sanitizeFolderSegment_handlesAccentsSpacesAndIllegalChars() {
        assertEquals(
            "Solomo_entero_Especial",
            WeightCalculator.sanitizeFolderSegment("Solomo entero / Especial*")
        )
        assertEquals(
            "Cana_de_Lomito_Nandu",
            WeightCalculator.sanitizeFolderSegment("Caña de Lomito: Ñandú")
        )
        assertEquals(
            "Producto_Sin_Nombre",
            WeightCalculator.sanitizeFolderSegment("   ///   ", "Producto_Sin_Nombre")
        )
    }

    @Test
    fun storageMonitor_classifiesSpaceThresholdsCorrectly() {
        val mb = 1024L * 1024L
        assertEquals(StorageAlertLevel.OK, StorageMonitor.classifyStorageLevel(600L * mb))
        assertEquals(StorageAlertLevel.WARNING_LOW, StorageMonitor.classifyStorageLevel(300L * mb))
        assertEquals(StorageAlertLevel.CRITICAL, StorageMonitor.classifyStorageLevel(100L * mb))
        assertEquals(StorageAlertLevel.BLOCKED, StorageMonitor.classifyStorageLevel(20L * mb))
    }
}

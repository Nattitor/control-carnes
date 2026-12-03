package com.nattitor.controlcarnes.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.nattitor.controlcarnes.domain.PhotoKind
import com.nattitor.controlcarnes.domain.PhotoStage
import com.nattitor.controlcarnes.domain.ProcessType
import com.nattitor.controlcarnes.domain.RecordStatus

@Entity(tableName = "butchers")
data class ButcherEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "basket_types")
data class BasketTypeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val weightKg: Double,
    val isActive: Boolean = true,
    val sortOrder: Int = 0
)

@Entity(tableName = "meat_records")
data class MeatRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val recordCode: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val status: RecordStatus = RecordStatus.EN_PROCESO,
    val initialProductName: String = "",
    val butcherId: Long? = null,
    val butcherName: String = "",
    val processType: ProcessType = ProcessType.PRODUCCION,
    val initialGrossWeightInput: String = "",
    val initialBasketName: String = "Sin cesta",
    val initialBasketWeightKg: Double = 0.0,
    val initialBasketCount: Int = 0,
    val mermaGrossWeightInput: String = "",
    val mermaBasketName: String = "Sin cesta",
    val mermaBasketWeightKg: Double = 0.0,
    val mermaBasketCount: Int = 0,
    val publicFolderRelativePath: String = "",
    val summaryImageMediaUri: String? = null,
    val summaryCsvMediaUri: String? = null,
    val summaryTxtMediaUri: String? = null,
    val notes: String = ""
)

@Entity(
    tableName = "final_cuts",
    foreignKeys = [
        ForeignKey(
            entity = MeatRecordEntity::class,
            parentColumns = ["id"],
            childColumns = ["recordId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("recordId")]
)
data class FinalCutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val recordId: Long,
    val sortOrder: Int = 0,
    val cutName: String = "",
    val grossWeightInput: String = "",
    val basketName: String = "Sin cesta",
    val basketWeightKg: Double = 0.0,
    val basketCount: Int = 0
)

@Entity(
    tableName = "photos",
    foreignKeys = [
        ForeignKey(
            entity = MeatRecordEntity::class,
            parentColumns = ["id"],
            childColumns = ["recordId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("recordId"), Index("finalCutId")]
)
data class PhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val recordId: Long,
    val finalCutId: Long? = null,
    val stage: PhotoStage,
    val kind: PhotoKind,
    val vaultFilePath: String,
    val mediaStoreUri: String? = null,
    val publicRelativePath: String? = null,
    val displayFileName: String,
    val fileSizeBytes: Long,
    val createdAt: Long = System.currentTimeMillis()
)

data class MeatRecordWithDetails(
    @Embedded val record: MeatRecordEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "recordId"
    )
    val finalCuts: List<FinalCutEntity> = emptyList(),
    @Relation(
        parentColumn = "id",
        entityColumn = "recordId"
    )
    val photos: List<PhotoEntity> = emptyList()
)

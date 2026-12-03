package com.nattitor.controlcarnes.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ConfigDao {
    @Query("SELECT * FROM butchers ORDER BY isActive DESC, name COLLATE NOCASE ASC")
    fun observeAllButchers(): Flow<List<ButcherEntity>>

    @Query("SELECT * FROM butchers WHERE isActive = 1 ORDER BY name COLLATE NOCASE ASC")
    fun observeActiveButchers(): Flow<List<ButcherEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertButcher(butcher: ButcherEntity): Long

    @Update
    suspend fun updateButcher(butcher: ButcherEntity)

    @Query("SELECT * FROM butchers WHERE id = :id")
    suspend fun getButcherById(id: Long): ButcherEntity?

    @Query("SELECT COUNT(*) FROM butchers")
    suspend fun getButcherCount(): Int

    @Query("SELECT * FROM basket_types ORDER BY isActive DESC, sortOrder ASC, weightKg ASC")
    fun observeAllBasketTypes(): Flow<List<BasketTypeEntity>>

    @Query("SELECT * FROM basket_types WHERE isActive = 1 ORDER BY sortOrder ASC, weightKg ASC")
    fun observeActiveBasketTypes(): Flow<List<BasketTypeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBasketType(basketType: BasketTypeEntity): Long

    @Update
    suspend fun updateBasketType(basketType: BasketTypeEntity)

    @Query("SELECT COUNT(*) FROM basket_types")
    suspend fun getBasketTypeCount(): Int
}

@Dao
interface MeatRecordDao {
    @Transaction
    @Query("SELECT * FROM meat_records ORDER BY updatedAt DESC")
    fun observeAllRecordsWithDetails(): Flow<List<MeatRecordWithDetails>>

    @Transaction
    @Query("SELECT * FROM meat_records WHERE id = :recordId")
    fun observeRecordWithDetails(recordId: Long): Flow<MeatRecordWithDetails?>

    @Transaction
    @Query("SELECT * FROM meat_records WHERE id = :recordId")
    suspend fun getRecordWithDetails(recordId: Long): MeatRecordWithDetails?

    @Transaction
    @Query("SELECT * FROM meat_records ORDER BY updatedAt DESC")
    suspend fun getAllRecordsWithDetails(): List<MeatRecordWithDetails>

    @Query(
        "SELECT DISTINCT initialProductName FROM meat_records " +
            "WHERE TRIM(initialProductName) != '' " +
            "ORDER BY updatedAt DESC LIMIT 12"
    )
    fun observeRecentProductNames(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: MeatRecordEntity): Long

    @Update
    suspend fun updateRecord(record: MeatRecordEntity)

    @Query(
        "UPDATE meat_records SET publicFolderRelativePath = :publicPath, " +
            "summaryImageMediaUri = :imageUri, summaryCsvMediaUri = :csvUri, " +
            "summaryTxtMediaUri = :txtUri WHERE id = :recordId"
    )
    suspend fun updateRecordPublicArtifacts(
        recordId: Long,
        publicPath: String,
        imageUri: String?,
        csvUri: String?,
        txtUri: String?
    )

    @Query("DELETE FROM meat_records WHERE id = :recordId")
    suspend fun deleteRecordById(recordId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFinalCut(cut: FinalCutEntity): Long

    @Update
    suspend fun updateFinalCut(cut: FinalCutEntity)

    @Query("DELETE FROM final_cuts WHERE id = :cutId")
    suspend fun deleteFinalCutById(cutId: Long)

    @Query("SELECT * FROM final_cuts WHERE recordId = :recordId ORDER BY sortOrder ASC, id ASC")
    suspend fun getFinalCutsForRecord(recordId: Long): List<FinalCutEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhoto(photo: PhotoEntity): Long

    @Update
    suspend fun updatePhoto(photo: PhotoEntity)

    @Query("DELETE FROM photos WHERE id = :photoId")
    suspend fun deletePhotoById(photoId: Long)

    @Query("SELECT * FROM photos WHERE id = :photoId")
    suspend fun getPhotoById(photoId: Long): PhotoEntity?

    @Query("SELECT * FROM photos WHERE recordId = :recordId ORDER BY createdAt ASC, id ASC")
    suspend fun getPhotosForRecord(recordId: Long): List<PhotoEntity>

    @Query("SELECT COUNT(*) FROM photos")
    fun observePhotoCount(): Flow<Int>
}

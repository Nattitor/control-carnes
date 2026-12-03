package com.nattitor.controlcarnes.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.nattitor.controlcarnes.domain.PhotoKind
import com.nattitor.controlcarnes.domain.PhotoStage
import com.nattitor.controlcarnes.domain.ProcessType
import com.nattitor.controlcarnes.domain.RecordStatus

class AppTypeConverters {
    @TypeConverter
    fun fromProcessType(value: ProcessType): String = value.name

    @TypeConverter
    fun toProcessType(value: String): ProcessType = ProcessType.valueOf(value)

    @TypeConverter
    fun fromRecordStatus(value: RecordStatus): String = value.name

    @TypeConverter
    fun toRecordStatus(value: String): RecordStatus = RecordStatus.valueOf(value)

    @TypeConverter
    fun fromPhotoStage(value: PhotoStage): String = value.name

    @TypeConverter
    fun toPhotoStage(value: String): PhotoStage = PhotoStage.valueOf(value)

    @TypeConverter
    fun fromPhotoKind(value: PhotoKind): String = value.name

    @TypeConverter
    fun toPhotoKind(value: String): PhotoKind = PhotoKind.valueOf(value)
}

@Database(
    entities = [
        ButcherEntity::class,
        BasketTypeEntity::class,
        MeatRecordEntity::class,
        FinalCutEntity::class,
        PhotoEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(AppTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun configDao(): ConfigDao
    abstract fun meatRecordDao(): MeatRecordDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "control_carnes.db"
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

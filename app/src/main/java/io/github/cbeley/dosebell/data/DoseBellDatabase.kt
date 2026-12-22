package io.github.cbeley.dosebell.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [Prescription::class],
    version = 1,
    exportSchema = false
)
abstract class DoseBellDatabase : RoomDatabase() {
    abstract fun prescriptionDao(): PrescriptionDao

    companion object {
        @Volatile
        private var INSTANCE: DoseBellDatabase? = null

        fun getInstance(context: Context): DoseBellDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DoseBellDatabase::class.java,
                    "dosebell.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

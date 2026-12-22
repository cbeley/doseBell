package io.github.cbeley.dosebell.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PrescriptionDao {
    @Query("SELECT * FROM prescriptions ORDER BY enabled DESC, id DESC")
    fun observeAll(): Flow<List<Prescription>>

    @Query("SELECT * FROM prescriptions")
    suspend fun getAll(): List<Prescription>

    @Query("SELECT * FROM prescriptions WHERE id = :id")
    suspend fun getById(id: Long): Prescription?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(prescription: Prescription): Long

    @Update
    suspend fun update(prescription: Prescription)

    @Delete
    suspend fun delete(prescription: Prescription)

    @Query("DELETE FROM prescriptions WHERE id = :id")
    suspend fun deleteById(id: Long)
}

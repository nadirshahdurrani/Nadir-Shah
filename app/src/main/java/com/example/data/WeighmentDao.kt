package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface WeighmentDao {
    @Query("SELECT * FROM weighments ORDER BY firstWeightTime DESC")
    fun getAllWeighments(): Flow<List<WeighmentEntity>>

    @Query("SELECT * FROM weighments WHERE isCompleted = 0 ORDER BY firstWeightTime DESC")
    fun getPendingWeighments(): Flow<List<WeighmentEntity>>

    @Query("SELECT * FROM weighments WHERE isCompleted = 1 ORDER BY secondWeightTime DESC")
    fun getCompletedWeighments(): Flow<List<WeighmentEntity>>

    @Query("SELECT * FROM weighments WHERE id = :id")
    suspend fun getWeighmentById(id: Int): WeighmentEntity?

    @Query("SELECT * FROM weighments WHERE truckNumber = :truckNumber AND isCompleted = 0 LIMIT 1")
    suspend fun getPendingWeighmentByTruck(truckNumber: String): WeighmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWeighment(weighment: WeighmentEntity): Long

    @Update
    suspend fun updateWeighment(weighment: WeighmentEntity)

    @Delete
    suspend fun deleteWeighment(weighment: WeighmentEntity)

    @Query("DELETE FROM weighments WHERE id = :id")
    suspend fun deleteWeighmentById(id: Int)

    @Query("DELETE FROM weighments")
    suspend fun clearAllWeighments()
}

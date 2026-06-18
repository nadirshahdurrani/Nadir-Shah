package com.example.data

import kotlinx.coroutines.flow.Flow

class WeighmentRepository(private val weighmentDao: WeighmentDao) {
    val allWeighments: Flow<List<WeighmentEntity>> = weighmentDao.getAllWeighments()
    val pendingWeighments: Flow<List<WeighmentEntity>> = weighmentDao.getPendingWeighments()
    val completedWeighments: Flow<List<WeighmentEntity>> = weighmentDao.getCompletedWeighments()

    suspend fun getWeighmentById(id: Int): WeighmentEntity? {
        return weighmentDao.getWeighmentById(id)
    }

    suspend fun getPendingWeighmentByTruck(truckNumber: String): WeighmentEntity? {
        return weighmentDao.getPendingWeighmentByTruck(truckNumber)
    }

    suspend fun insert(weighment: WeighmentEntity): Long {
        return weighmentDao.insertWeighment(weighment)
    }

    suspend fun update(weighment: WeighmentEntity) {
        weighmentDao.updateWeighment(weighment)
    }

    suspend fun delete(weighment: WeighmentEntity) {
        weighmentDao.deleteWeighment(weighment)
    }

    suspend fun deleteById(id: Int) {
        weighmentDao.deleteWeighmentById(id)
    }

    suspend fun clearAll() {
        weighmentDao.clearAllWeighments()
    }
}

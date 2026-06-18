package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "weighments")
data class WeighmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val truckNumber: String,
    val driverName: String,
    val material: String,
    val firstWeight: Int,
    val secondWeight: Int? = null,
    val netWeight: Int = 0,
    val weighingType: String = "GROSS_FIRST", // GROSS_FIRST or TARE_FIRST or SINGLE
    val isCompleted: Boolean = false,
    val firstWeightTime: Long = System.currentTimeMillis(),
    val secondWeightTime: Long? = null,
    val remarks: String = ""
)

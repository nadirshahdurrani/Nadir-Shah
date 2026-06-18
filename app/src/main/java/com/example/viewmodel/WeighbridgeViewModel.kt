package com.example.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.WeighmentEntity
import com.example.data.WeighmentRepository
import com.example.network.ConnectionMode
import com.example.network.ConnectionState
import com.example.network.ScaleManager
import com.example.network.ScaleStatus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WeighbridgeViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getDatabase(application)
    private val repository = WeighmentRepository(database.weighmentDao())
    val scaleManager = ScaleManager()

    // Database Flows
    val pendingWeighments: StateFlow<List<WeighmentEntity>> = repository.pendingWeighments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val completedWeighments: StateFlow<List<WeighmentEntity>> = repository.completedWeighments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allWeighments: StateFlow<List<WeighmentEntity>> = repository.allWeighments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Live networking flows from ScaleManager
    val scaleStatus: StateFlow<ScaleStatus> = scaleManager.scaleStatus
    val connectionState: StateFlow<ConnectionState> = scaleManager.connectionState
    val consoleLogs: StateFlow<List<String>> = scaleManager.consoleLogs

    // Configuration Settings Page State
    var configMode by mutableStateOf(ConnectionMode.SIMULATOR)
    var configIp by mutableStateOf("192.168.1.180")
    var configPort by mutableStateOf(8000)
    var configWsUrl by mutableStateOf("ws://192.168.1.100:9000")

    // Navigation and UX Tab State
    var selectedTab by mutableStateOf(0) // 0 = Dashboard/Form, 1 = Pending Queue, 2 = Completed Tickets, 3 = Hardware Sync Settings

    // Active Weighment Transaction Form State
    var formTruckNumber by mutableStateOf("")
    var formDriverName by mutableStateOf("")
    var formMaterial by mutableStateOf("")
    var formWeighingType by mutableStateOf("GROSS_FIRST") // GROSS_FIRST (Dump), TARE_FIRST (Load), SINGLE (Quick)
    var formRemarks by mutableStateOf("")

    // Recall details for second pass
    var recalledWeighmentId by mutableStateOf<Int?>(null)
    var firstPassWeightRecalled by mutableStateOf(0)

    // Manual custom weight entries (overwrites for SINGLE pass)
    var manualTareWeightStr by mutableStateOf("0")
    var manualGrossWeightStr by mutableStateOf("0")

    // Slip Receipt Printing Modal State
    var activePrintReceipt by mutableStateOf<WeighmentEntity?>(null)

    // Active Scale Configuration Saved Flag
    var isConfigSaved by mutableStateOf(false)

    // Log Query Filtering
    var searchQuery by mutableStateOf("")

    init {
        // Sync configuration fields to scale manager defaults
        configMode = scaleManager.connectionMode
        configIp = scaleManager.tcpIp
        configPort = scaleManager.tcpPort
        configWsUrl = scaleManager.websocketUrl
    }

    fun saveHardwareSettings() {
        scaleManager.updateConfig(
            mode = configMode,
            ip = configIp,
            port = configPort,
            url = configWsUrl
        )
        isConfigSaved = true
        viewModelScope.launch {
            kotlinx.coroutines.delay(2000)
            isConfigSaved = false
        }
    }

    // Capture dynamic weights for testing in SIMULATOR
    fun setSimulatedWeight(weight: Int) {
        scaleManager.simulateTruckArrival(weight)
    }

    fun triggerZeroCalibrate() {
        scaleManager.triggerZero()
    }

    // Process first pass entry or quick entry
    fun submitTransaction() {
        val currentWeight = scaleStatus.value.weight

        if (formTruckNumber.isBlank()) {
            scaleManager.addLog("VALIDATION ERROR: Truck Plate number is mandatory!")
            return
        }

        viewModelScope.launch {
            if (recalledWeighmentId != null) {
                // Secondary Pass: Finalizing a weighing process
                val existing = repository.getWeighmentById(recalledWeighmentId!!)
                if (existing != null) {
                    val firstW = existing.firstWeight
                    val secondW = currentWeight
                    val calculatedNet = Math.abs(firstW - secondW)

                    val updated = existing.copy(
                        secondWeight = secondW,
                        netWeight = calculatedNet,
                        isCompleted = true,
                        secondWeightTime = System.currentTimeMillis(),
                        remarks = formRemarks.ifBlank { existing.remarks }
                    )

                    repository.update(updated)
                    scaleManager.addLog("SUCCESS: Outbound transaction finalized for Truck ${existing.truckNumber}. Net Weight: $calculatedNet kg.")

                    // Set up printable slip
                    activePrintReceipt = updated
                    resetForm()
                }
            } else {
                // Primary Pass (New Entry)
                if (formWeighingType == "SINGLE") {
                    // Quick one-pass weighing
                    val manualTare = manualTareWeightStr.toIntOrNull() ?: 0
                    val manualGross = manualGrossWeightStr.toIntOrNull() ?: currentWeight
                    val calcNet = Math.abs(manualGross - manualTare)

                    val record = WeighmentEntity(
                        truckNumber = formTruckNumber.uppercase().trim(),
                        driverName = formDriverName.trim(),
                        material = formMaterial.trim(),
                        firstWeight = manualGross,
                        secondWeight = manualTare,
                        netWeight = calcNet,
                        weighingType = "SINGLE",
                        isCompleted = true,
                        firstWeightTime = System.currentTimeMillis(),
                        secondWeightTime = System.currentTimeMillis(),
                        remarks = formRemarks.trim()
                    )
                    val id = repository.insert(record)
                    val fullRecord = record.copy(id = id.toInt())
                    scaleManager.addLog("SUCCESS: Saved single pass ticket #$id for Truck ${record.truckNumber}.")
                    activePrintReceipt = fullRecord
                    resetForm()
                } else {
                    // First weight recorded, left in queue
                    val record = WeighmentEntity(
                        truckNumber = formTruckNumber.uppercase().trim(),
                        driverName = formDriverName.trim(),
                        material = formMaterial.trim(),
                        firstWeight = currentWeight,
                        weighingType = formWeighingType,
                        isCompleted = false,
                        firstWeightTime = System.currentTimeMillis(),
                        remarks = formRemarks.trim()
                    )
                    val id = repository.insert(record)
                    scaleManager.addLog("QUEUE: Registered Truck ${record.truckNumber} in yard. PASS-1 Weight: $currentWeight kg.")
                    resetForm()
                    selectedTab = 1 // Navigate to pending screen to inspect queue!
                }
            }
        }
    }

    // Triggered when clicking a truck in pending queue for secondary checkout
    fun recallPendingWeighment(weighment: WeighmentEntity) {
        recalledWeighmentId = weighment.id
        firstPassWeightRecalled = weighment.firstWeight
        formTruckNumber = weighment.truckNumber
        formDriverName = weighment.driverName
        formMaterial = weighment.material
        formWeighingType = weighment.weighingType
        formRemarks = weighment.remarks

        // Preload scale simulated weight to match typical outbound checkouts (e.g. empty or full truck weights)
        if (scaleManager.connectionMode == ConnectionMode.SIMULATOR) {
            val offsetTarget = if (weighment.weighingType == "GROSS_FIRST") {
                // Entered full, exits empty -> let's simulate smaller empty weight (e.g. 12000kg to 16000kg)
                RandomItemValue(12500, 16000)
            } else {
                // Entered empty, exits full -> let's simulate larger full weight (e.g. 38000kg to 48000kg)
                RandomItemValue(38000, 48000)
            }
            scaleManager.simulateTruckArrival(offsetTarget)
        }

        selectedTab = 0 // Return to dashboard screen
        scaleManager.addLog("LOG: Recalled Ticket #${weighment.id} for continuous second pass (Truck ${weighment.truckNumber}).")
    }

    fun deleteWeighment(weighment: WeighmentEntity) {
        viewModelScope.launch {
            repository.delete(weighment)
            scaleManager.addLog("DELETE: Removed ticket #${weighment.id} (Truck: ${weighment.truckNumber}) from system.")
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearAll()
            scaleManager.addLog("SYS: Truncated all local databases storage history.")
        }
    }

    fun resetForm() {
        recalledWeighmentId = null
        firstPassWeightRecalled = 0
        formTruckNumber = ""
        formDriverName = ""
        formMaterial = ""
        formWeighingType = "GROSS_FIRST"
        formRemarks = ""
        manualTareWeightStr = "0"
        manualGrossWeightStr = "0"
        // Return simulator back to zero
        if (scaleManager.connectionMode == ConnectionMode.SIMULATOR) {
            scaleManager.simulateTruckArrival(0)
        }
    }

    private fun RandomItemValue(min: Int, max: Int): Int {
        return kotlin.random.Random.nextInt(min, max + 1)
    }

    override fun onCleared() {
        super.onCleared()
        scaleManager.disconnect()
    }
}

class WeighbridgeViewModelFactory(private val application: Application) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(WeighbridgeViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return WeighbridgeViewModel(application) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}

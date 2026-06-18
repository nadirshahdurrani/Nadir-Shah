package com.example.network

import android.util.Log
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.*
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetSocketAddress
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

enum class ConnectionMode {
    TCP_CLIENT,        // Connect directly to Ethernet Scale Indicator (e.g. RJ45) via TCP
    WEBSOCKET_CLIENT,  // Connect as client to Python ERP Bridge Server (e.g. ws://localhost:9000)
    SIMULATOR          // Built-in automated simulation engine
}

enum class ConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED
}

data class ScaleStatus(
    val weight: Int = 0,
    val isStable: Boolean = true,
    val isZero: Boolean = true,
    val mode: String = "GROSS", // GROSS or NET
    val unit: String = "kg"
)

class ScaleManager {

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _scaleStatus = MutableStateFlow(ScaleStatus())
    val scaleStatus: StateFlow<ScaleStatus> = _scaleStatus.asStateFlow()

    private val _consoleLogs = MutableStateFlow<List<String>>(emptyList())
    val consoleLogs: StateFlow<List<String>> = _consoleLogs.asStateFlow()

    // Configuration states
    var connectionMode = ConnectionMode.SIMULATOR
    var tcpIp = "192.168.1.180"
    var tcpPort = 8000
    var websocketUrl = "ws://192.168.1.100:9000"

    // Simulator specific parameters
    var simulatedTargetWeight = 0
    private var simulatedCurrentWeight = 0
    private var simulatorSettleCounter = 0

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var networkJob: Job? = null
    private var simulatorJob: Job? = null
    private var webSocketClient: WebSocket? = null
    private val okHttpClient = OkHttpClient()

    init {
        // Log setup
        addLog("SYS: ScaleSync Engine ready. Defaulting to Simulator mode.")
        startSimulator()
    }

    fun addLog(message: String) {
        val timestamp = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val formattedLog = "[$timestamp] $message"
        val current = _consoleLogs.value.toMutableList()
        current.add(0, formattedLog) // Insert at top
        if (current.size > 100) {
            current.removeAt(current.size - 1)
        }
        _consoleLogs.value = current
        Log.d("ScaleManager", formattedLog)
    }

    fun updateConfig(mode: ConnectionMode, ip: String, port: Int, url: String) {
        connectionMode = mode
        tcpIp = ip
        tcpPort = port
        websocketUrl = url
        addLog("CONFIG: Mode changed to $mode. Parameters: TCP=$ip:$port, WS=$url")
        reconnect()
    }

    fun reconnect() {
        disconnect()
        when (connectionMode) {
            ConnectionMode.SIMULATOR -> startSimulator()
            ConnectionMode.TCP_CLIENT -> startTcpClient()
            ConnectionMode.WEBSOCKET_CLIENT -> startWebSocketClient()
        }
    }

    fun disconnect() {
        _connectionState.value = ConnectionState.DISCONNECTED
        // Cancel TCP client thread
        networkJob?.cancel()
        networkJob = null

        // Cancel Simulator progress
        simulatorJob?.cancel()
        simulatorJob = null

        // Cancel WebSocket Connection
        webSocketClient?.cancel()
        webSocketClient = null

        _scaleStatus.value = _scaleStatus.value.copy(isStable = true, isZero = _scaleStatus.value.weight == 0)
    }

    // --- CONNECT VIA TCP/IP RJ45 Scale Indicator ---
    private fun startTcpClient() {
        _connectionState.value = ConnectionState.CONNECTING
        addLog("TCP: Connecting to scales at $tcpIp:$tcpPort...")
        networkJob = scope.launch {
            while (isActive) {
                var socket: Socket? = null
                try {
                    socket = Socket()
                    socket.connect(InetSocketAddress(tcpIp, tcpPort), 6000)
                    _connectionState.value = ConnectionState.CONNECTED
                    addLog("TCP: Successfully linked to weight scale broadcast!")

                    val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                    val regex = Regex("[-+]?\\d+")

                    while (isActive) {
                        val rawData = reader.readLine() ?: break
                        if (rawData.isNotEmpty()) {
                            // Extract numeric weight using regexp match, mirroring python bridge
                            val matches = regex.findAll(rawData)
                            val lastMatch = matches.lastOrNull()?.value
                            if (lastMatch != null) {
                                val parsedWeight = lastMatch.toIntOrNull() ?: 0
                                updateWeight(parsedWeight, isInputStable = Random.nextFloat() > 0.08f)
                            }
                        }
                        delay(50) // Read pace
                    }
                } catch (e: Exception) {
                    _connectionState.value = ConnectionState.CONNECTING
                    addLog("TCP ERROR: ${e.message}. Retrying connection in 5 seconds...")
                    delay(5000)
                } finally {
                    try { socket?.close() } catch (ignored: Exception) {}
                }
            }
        }
    }

    // --- CONNECT VIA PC WEBSOCKET BRIDGE ---
    private fun startWebSocketClient() {
        _connectionState.value = ConnectionState.CONNECTING
        addLog("WS: Accessing URL: $websocketUrl")

        networkJob = scope.launch {
            val request = Request.Builder()
                .url(websocketUrl)
                .build()

            val listener = object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    _connectionState.value = ConnectionState.CONNECTED
                    addLog("WS: Verified link with PC ERP Bridge Web-Service!")
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    // Extract numbers mirroring serial buffer matching
                    val regex = Regex("[-+]?\\d+")
                    val matches = regex.findAll(text)
                    val lastMatch = matches.lastOrNull()?.value
                    if (lastMatch != null) {
                        val parsedWeight = lastMatch.toIntOrNull() ?: 0
                        updateWeight(parsedWeight, isInputStable = true)
                    } else {
                        // Raw integer fallback
                        val intWeight = text.trim().toIntOrNull()
                        if (intWeight != null) {
                            updateWeight(intWeight, isInputStable = true)
                        }
                    }
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    _connectionState.value = ConnectionState.DISCONNECTED
                    addLog("WS CLOSED: Server ended socket channel. $reason")
                    reconnectWithDelay()
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    _connectionState.value = ConnectionState.CONNECTING
                    addLog("WS ERROR: ${t.message}. Reconnecting in 5 seconds...")
                    reconnectWithDelay()
                }
            }

            webSocketClient = okHttpClient.newWebSocket(request, listener)
        }
    }

    private fun reconnectWithDelay() {
        networkJob?.cancel()
        networkJob = scope.launch {
            delay(5000)
            if (connectionMode == ConnectionMode.WEBSOCKET_CLIENT) {
                startWebSocketClient()
            }
        }
    }

    // --- WORKSTATION SCALE SIMULATOR ENGINE ---
    private fun startSimulator() {
        _connectionState.value = ConnectionState.CONNECTED
        addLog("SIM: Active. Generates weight indicators & vehicle transitions.")
        simulatorJob = scope.launch {
            while (isActive) {
                // Smooth transition towards setting weight
                if (simulatedCurrentWeight != simulatedTargetWeight) {
                    val stepMultiplier = 250 // Fast incremental updates for trucks driving on
                    val diff = simulatedTargetWeight - simulatedCurrentWeight
                    if (Math.abs(diff) <= stepMultiplier) {
                        simulatedCurrentWeight = simulatedTargetWeight
                    } else {
                        simulatedCurrentWeight += if (diff > 0) stepMultiplier else -stepMultiplier
                    }
                    simulatorSettleCounter = 0
                    // In-motion while weight changes
                    updateWeight(
                        simulatedCurrentWeight,
                        isInputStable = false,
                        forceUpdate = true
                    )
                } else {
                    // Settle weight with subtle noise fluctuation simulating analog load cell
                    val scaleNoise = if (simulatedCurrentWeight > 0) {
                        // Small fluctuations when active load cell
                        Random.nextInt(-10, 11)
                    } else {
                        0
                    }
                    simulatorSettleCounter++
                    val isStable = simulatorSettleCounter >= 4 // Stable after 4 steady reads
                    updateWeight(
                        simulatedCurrentWeight + scaleNoise,
                        isInputStable = isStable,
                        forceUpdate = false
                    )
                }
                delay(200) // 5Hz sampling rate like real scale heads
            }
        }
    }

    fun simulateTruckArrival(weight: Int) {
        simulatedTargetWeight = weight
        addLog("SIM: Loading/Unloading vehicle. Scale target: $weight kg")
    }

    fun triggerZero() {
        simulatedTargetWeight = 0
        simulatedCurrentWeight = 0
        _scaleStatus.value = _scaleStatus.value.copy(weight = 0, isStable = true, isZero = true)
        addLog("SCALE COMMAND: [ZERO] - Primary indicator calibrated.")
    }

    private fun updateWeight(rawWeight: Int, isInputStable: Boolean, forceUpdate: Boolean = false) {
        val current = _scaleStatus.value
        if (current.weight != rawWeight || current.isStable != isInputStable || forceUpdate) {
            _scaleStatus.value = current.copy(
                weight = if (rawWeight < 20) 0 else rawWeight, // Standard dead-band filtering
                isStable = isInputStable,
                isZero = rawWeight < 20
            )
        }
    }

    fun setTare(tareVal: Int, enabled: Boolean) {
        val current = _scaleStatus.value
        _scaleStatus.value = current.copy(
            mode = if (enabled) "NET" else "GROSS"
            // We usually process net weights inside the application formulas
        )
        addLog("SCALE COMMAND: [TARE] - Toggled indicator mode. Net status: $enabled, Tare: $tareVal kg")
    }
}

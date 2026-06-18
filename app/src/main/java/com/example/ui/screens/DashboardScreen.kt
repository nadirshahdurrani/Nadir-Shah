package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.WeighmentEntity
import com.example.network.ConnectionMode
import com.example.network.ConnectionState
import com.example.viewmodel.WeighbridgeViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Custom high-contrast theme specific colors to bypass default slop colors
object IndustrialTheme {
    val Background = Color(0xFF101317)
    val SteelCard = Color(0xFF181C24)
    val SteelBorder = Color(0xFF2C3241)
    val CarbonText = Color(0xFFE2E8F0)
    val CarbonSubtext = Color(0xFF94A3B8)
    
    val LedGreen = Color(0xFF00FF66)
    val LedAmber = Color(0xFFFF9900)
    val LedRed = Color(0xFFE11D48)
    val LedBlue = Color(0xFF38BDF8)
    
    val TerminalBg = Color(0xFF0C0E12)
    val TerminalText = Color(0xFFFFB300) // Classic yellow terminal phosphorous look
}

@Composable
fun DashboardScreen(viewModel: WeighbridgeViewModel) {
    val context = LocalContext.current
    val scaleStatus by viewModel.scaleStatus.collectAsStateWithLifecycle()
    val connState by viewModel.connectionState.collectAsStateWithLifecycle()
    val consoleLogs by viewModel.consoleLogs.collectAsStateWithLifecycle()
    
    val pendingList by viewModel.pendingWeighments.collectAsStateWithLifecycle()
    val completedList by viewModel.completedWeighments.collectAsStateWithLifecycle()

    // Screen Layout Width Tracker to trigger Landscape Dual-Pane
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(IndustrialTheme.Background)
    ) {
        val isWide = maxWidth >= 640.dp
        
        Scaffold(
            containerColor = IndustrialTheme.Background,
            bottomBar = {
                if (!isWide) {
                    BottomNavigationBar(
                        selectedTab = viewModel.selectedTab,
                        onTabSelect = { viewModel.selectedTab = it }
                    )
                }
            }
        ) { paddingValues ->
            val contentModifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()

            if (isWide) {
                // Dual Column layout for Tablet Landscape Checkouts
                Row(modifier = contentModifier) {
                    // Navigation Sidebar Pane for tablets
                    NavigationSidebar(
                        selectedTab = viewModel.selectedTab,
                        onTabSelect = { viewModel.selectedTab = it },
                        modifier = Modifier.width(180.dp)
                    )
                    
                    Box(modifier = Modifier.weight(1f)) {
                        when (viewModel.selectedTab) {
                            0 -> WideDashboardPane(viewModel)
                            1 -> PendingQueueView(viewModel, pendingList)
                            2 -> CompletedLogsView(viewModel, completedList)
                            3 -> HardwareSettingsView(viewModel, connState, consoleLogs)
                        }
                    }
                }
            } else {
                // Regular Tabbed view on smaller screen heights
                Box(modifier = contentModifier) {
                    when (viewModel.selectedTab) {
                        0 -> StandardDashboardPane(viewModel)
                        1 -> PendingQueueView(viewModel, pendingList)
                        2 -> CompletedLogsView(viewModel, completedList)
                        3 -> HardwareSettingsView(viewModel, connState, consoleLogs)
                    }
                }
            }
        }
    }

    // Receipt Overlay Dialog Popup
    viewModel.activePrintReceipt?.let { weighment ->
        ReceiptDetailsDialog(
            weighment = weighment,
            onDismiss = { viewModel.activePrintReceipt = null },
            onPrint = {
                Toast.makeText(context, "Slip #${weighment.id} successfully shared/recorded!", Toast.LENGTH_LONG).show()
                viewModel.activePrintReceipt = null
            }
        )
    }
}

// Side pane for tablet screens
@Composable
fun NavigationSidebar(
    selectedTab: Int,
    onTabSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(IndustrialTheme.SteelCard)
            .border(width = 0.5.dp, color = IndustrialTheme.SteelBorder, shape = RoundedCornerShape(0.dp))
            .padding(vertical = 24.dp, horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "WEIGHBRIDGE",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = IndustrialTheme.LedAmber,
            modifier = Modifier.padding(bottom = 16.dp, start = 8.dp),
            letterSpacing = 2.sp
        )
        
        val items = listOf(
            Triple(0, "Dashboard", Icons.Default.Home),
            Triple(1, "Yard Queue", Icons.Default.Info),
            Triple(2, "Ticket Logs", Icons.Default.List),
            Triple(3, "Hardware Sync", Icons.Default.Settings)
        )
        
        items.forEach { (index, title, icon) ->
            val isActive = selectedTab == index
            Button(
                onClick = { onTabSelect(index) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isActive) MaterialTheme.colorScheme.primary else Color.Transparent,
                    contentColor = if (isActive) Color.White else IndustrialTheme.CarbonSubtext
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

// Mobile Bottom Navigation Bar
@Composable
fun BottomNavigationBar(selectedTab: Int, onTabSelect: (Int) -> Unit) {
    NavigationBar(
        containerColor = IndustrialTheme.SteelCard,
        tonalElevation = 8.dp,
        modifier = Modifier.border(0.5.dp, IndustrialTheme.SteelBorder, RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
    ) {
        NavigationBarItem(
            selected = selectedTab == 0,
            onClick = { onTabSelect(0) },
            icon = { Icon(Icons.Default.Home, contentDescription = "Dashboard") },
            label = { Text("Monitor") }
        )
        NavigationBarItem(
            selected = selectedTab == 1,
            onClick = { onTabSelect(1) },
            icon = { Icon(Icons.Default.Info, contentDescription = "Queue") },
            label = { Text("Yard Queue") }
        )
        NavigationBarItem(
            selected = selectedTab == 2,
            onClick = { onTabSelect(2) },
            icon = { Icon(Icons.Default.List, contentDescription = "Logs") },
            label = { Text("Tickets") }
        )
        NavigationBarItem(
            selected = selectedTab == 3,
            onClick = { onTabSelect(3) },
            icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
            label = { Text("Hardware") }
        )
    }
}

// Wide Layout containing live panel on left, control form on right
@Composable
fun WideDashboardPane(viewModel: WeighbridgeViewModel) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1.2f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            LiveIndicatorCard(viewModel)
            DeviceControllerPanel(viewModel)
        }
        
        Column(
            modifier = Modifier
                .weight(0.8f)
                .fillMaxHeight()
                .background(IndustrialTheme.SteelCard, RoundedCornerShape(12.dp))
                .border(1.dp, IndustrialTheme.SteelBorder, RoundedCornerShape(12.dp))
                .padding(16.dp)
        ) {
            TransactionFormPanel(viewModel)
        }
    }
}

// Standard vertical layout for normal screen dimensions
@Composable
fun StandardDashboardPane(viewModel: WeighbridgeViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        LiveIndicatorCard(viewModel)
        DeviceControllerPanel(viewModel)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(IndustrialTheme.SteelCard, RoundedCornerShape(12.dp))
                .border(1.dp, IndustrialTheme.SteelBorder, RoundedCornerShape(12.dp))
                .padding(16.dp)
        ) {
            TransactionFormPanel(viewModel)
        }
    }
}

// CORE COMPONENT 1: INDUSTRIAL WEIGHT SCALE indicator HEADER
@Composable
fun LiveIndicatorCard(viewModel: WeighbridgeViewModel) {
    val scaleStatus by viewModel.scaleStatus.collectAsStateWithLifecycle()
    val connState by viewModel.connectionState.collectAsStateWithLifecycle()
    
    // Weight animation for nice dial fluctuations
    val currentWeight = scaleStatus.weight
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scale_indicator_card"),
        colors = CardDefaults.cardColors(containerColor = IndustrialTheme.SteelCard),
        border = BorderStroke(1.dp, IndustrialTheme.SteelBorder)
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
        ) {
            // Header: Scale ID and Online Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Settings, 
                        contentDescription = null, 
                        tint = IndustrialTheme.CarbonSubtext,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "SYNC INDICATOR #01",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = IndustrialTheme.CarbonSubtext
                    )
                }

                // Connection state LED glowing dot
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val (color, name) = when(connState) {
                        ConnectionState.CONNECTED -> Pair(IndustrialTheme.LedGreen, "ONLINE")
                        ConnectionState.CONNECTING -> Pair(IndustrialTheme.LedAmber, "CONNECTING")
                        ConnectionState.DISCONNECTED -> Pair(IndustrialTheme.LedRed, "OFFLINE")
                    }
                    
                    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
                    val alpha by infiniteTransition.animateFloat(
                        initialValue = 0.4f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(800, easing = LinearEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "pulses_alpha"
                    )

                    Canvas(modifier = Modifier.size(8.dp)) {
                        drawCircle(
                            color = color,
                            radius = size.width / 2,
                            alpha = if (connState == ConnectionState.CONNECTING) alpha else 1f
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = name,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = color
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(14.dp))
            
            // LED Segment display box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .background(Color.Black, RoundedCornerShape(8.dp))
                    .border(1.5.dp, Color(0xFF334155), RoundedCornerShape(8.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                // Background simulated segment marks for absolute realism!
                Text(
                    text = "888,888",
                    color = Color(0xFF161B22),
                    fontSize = 52.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.align(Alignment.CenterEnd),
                    textAlign = TextAlign.End
                )

                // Actual glowing Weight Numbers
                Text(
                    text = formatWeightString(currentWeight),
                    color = when {
                        !scaleStatus.isStable -> IndustrialTheme.LedAmber
                        scaleStatus.isZero -> IndustrialTheme.LedRed
                        else -> IndustrialTheme.LedGreen
                    },
                    fontSize = 52.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .testTag("scale_weight_text"),
                    textAlign = TextAlign.End
                )

                // Scale status indicators rows
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    IndicatorLamp(label = "STB", active = scaleStatus.isStable, color = IndustrialTheme.LedGreen)
                    IndicatorLamp(label = "ZRO", active = scaleStatus.isZero, color = IndustrialTheme.LedAmber)
                    IndicatorLamp(label = "NET", active = scaleStatus.mode == "NET", color = IndustrialTheme.LedBlue)
                }

                // Scale weight unit
                Text(
                    text = scaleStatus.unit.uppercase(),
                    color = if (scaleStatus.isStable) IndustrialTheme.LedGreen else IndustrialTheme.LedAmber,
                    fontSize = 14.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.BottomStart)
                )
            }
        }
    }
}

// Glowing industrial display lamp
@Composable
fun IndicatorLamp(label: String, active: Boolean, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Canvas(modifier = Modifier.size(6.dp)) {
            drawCircle(
                color = if (active) color else Color(0xFF334155)
            )
        }
        Text(
            text = label,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = if (active) Color.White else Color(0xFF64748B)
        )
    }
}

// Format scale weights to match segmented spacing
private fun formatWeightString(weight: Int): String {
    val formatted = String.format(Locale.getDefault(), "%,d", weight)
    return formatted
}

// CORE COMPONENT 2: CALIBRATE & MOCK TRUCK LOADS FOR USER TESTING
@Composable
fun DeviceControllerPanel(viewModel: WeighbridgeViewModel) {
    val currentMode = viewModel.scaleManager.connectionMode
    val currentWeightFlow by viewModel.scaleStatus.collectAsStateWithLifecycle()
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = IndustrialTheme.SteelCard),
        border = BorderStroke(1.dp, IndustrialTheme.SteelBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "OPERATOR CALIBRATION DESK",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = IndustrialTheme.CarbonSubtext,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Calibration Zeroing Button
                Button(
                    onClick = { viewModel.triggerZeroCalibrate() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334155)),
                    modifier = Modifier.weight(1f).testTag("zero_calibration_button"),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Zero Scale", fontSize = 13.sp)
                }

                // Live Tare trigger
                val hasTare = currentWeightFlow.mode == "NET"
                Button(
                    onClick = { viewModel.scaleManager.setTare(2420, !hasTare) },
                    colors = ButtonDefaults.buttonColors(containerColor = if (hasTare) IndustrialTheme.LedBlue else Color(0xFF334155)),
                    modifier = Modifier.weight(1f).testTag("tare_btn"),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.Done, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (hasTare) "Clear Tare" else "Tare-Lock", fontSize = 13.sp)
                }
            }

            // Interactive Simulator Controls ONLY visible while in Simulator Mode to prevent user confusion
            if (currentMode == ConnectionMode.SIMULATOR) {
                Spacer(modifier = Modifier.height(16.dp))
                Divider(color = IndustrialTheme.SteelBorder)
                Spacer(modifier = Modifier.height(12.dp))
                
                Text(
                    text = "HARDWARE SIMULATOR CONTROLS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = IndustrialTheme.LedAmber
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Simulation quick presets
                    PresetWeightButton(
                        label = "Empty Truck",
                        weight = 14500,
                        onClick = { viewModel.setSimulatedWeight(14500) },
                        modifier = Modifier.weight(1f)
                    )
                    PresetWeightButton(
                        label = "Coal Load",
                        weight = 42800,
                        onClick = { viewModel.setSimulatedWeight(42800) },
                        modifier = Modifier.weight(1f)
                    )
                    PresetWeightButton(
                        label = "Heavy Steel",
                        weight = 58200,
                        onClick = { viewModel.setSimulatedWeight(58200) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun PresetWeightButton(
    label: String,
    weight: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        border = BorderStroke(1.dp, Color(0xFF475569)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
        shape = RoundedCornerShape(6.dp),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Text("${weight / 1000} Tons", fontSize = 9.sp, color = IndustrialTheme.CarbonSubtext)
        }
    }
}

// CORE COMPONENT 3: PRIMARY TRANSACTION FORM
@Composable
fun TransactionFormPanel(viewModel: WeighbridgeViewModel) {
    val scaleStatus by viewModel.scaleStatus.collectAsStateWithLifecycle()
    
    val isRecalledMode = viewModel.recalledWeighmentId != null
    
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isRecalledMode) "OUTBOUND SLIP - PASS 2" else "INBOUND TICKET ENTRY",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (isRecalledMode) IndustrialTheme.LedAmber else MaterialTheme.colorScheme.primary,
                letterSpacing = 1.sp
            )
            
            if (isRecalledMode) {
                IconButton(
                    onClick = { viewModel.resetForm() },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, tint = IndustrialTheme.LedRed, modifier = Modifier.size(16.dp))
                }
            }
        }
        
        // Secondary pass highlight ribbon
        if (isRecalledMode) {
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF2C1C0D), RoundedCornerShape(6.dp))
                    .border(1.dp, IndustrialTheme.LedAmber, RoundedCornerShape(6.dp))
                    .padding(8.dp)
            ) {
                Column {
                    Text(
                        text = "RECALLED TICKET ID #${viewModel.recalledWeighmentId}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = IndustrialTheme.LedAmber
                    )
                    Text(
                        text = "Recalled Inbound Weight: ${viewModel.firstPassWeightRecalled} kg. Current outbound checkout weight will determine net weight.",
                        fontSize = 10.sp,
                        color = Color(0xFFFFD0A0)
                    )
                }
            }
        }
        
        Spacer(modifier = Modifier.height(14.dp))
        
        // Input fields: Truck Plate
        OutlinedTextField(
            value = viewModel.formTruckNumber,
            onValueChange = { viewModel.formTruckNumber = it },
            label = { Text("Truck License Plate") },
            placeholder = { Text("MH-12-PQ-9876") },
            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 16.sp, color = Color.White),
            modifier = Modifier.fillMaxWidth().testTag("form_truck_input"),
            shape = RoundedCornerShape(8.dp),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = IndustrialTheme.SteelBorder,
                focusedLabelColor = MaterialTheme.colorScheme.primary,
                unfocusedLabelColor = IndustrialTheme.CarbonSubtext
            ),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters)
        )
        
        Spacer(modifier = Modifier.height(10.dp))

        // Input field: Driver Name
        OutlinedTextField(
            value = viewModel.formDriverName,
            onValueChange = { viewModel.formDriverName = it },
            label = { Text("Driver Full Name") },
            placeholder = { Text("Frank Reynolds") },
            modifier = Modifier.fillMaxWidth().testTag("form_driver_input"),
            shape = RoundedCornerShape(8.dp),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = IndustrialTheme.SteelBorder,
                focusedLabelColor = MaterialTheme.colorScheme.primary,
                unfocusedLabelColor = IndustrialTheme.CarbonSubtext
            )
        )
        
        Spacer(modifier = Modifier.height(10.dp))

        // Input field: Material
        OutlinedTextField(
            value = viewModel.formMaterial,
            onValueChange = { viewModel.formMaterial = it },
            label = { Text("Material Cargo") },
            placeholder = { Text("Anthracite Coal") },
            modifier = Modifier.fillMaxWidth().testTag("form_material_input"),
            shape = RoundedCornerShape(8.dp),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = IndustrialTheme.SteelBorder,
                focusedLabelColor = MaterialTheme.colorScheme.primary,
                unfocusedLabelColor = IndustrialTheme.CarbonSubtext
            )
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Segmented Type Selector (Gross first vs Tare first vs Single pass)
        if (!isRecalledMode) {
            Text("Weighment Scheme:", fontSize = 11.sp, color = IndustrialTheme.CarbonSubtext)
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0F172A), RoundedCornerShape(6.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val schemes = listOf("GROSS_FIRST", "TARE_FIRST", "SINGLE")
                schemes.forEach { scheme ->
                    val displayName = when(scheme) {
                        "GROSS_FIRST" -> "Inbound Gross"
                        "TARE_FIRST" -> "Inbound Tare"
                        "SINGLE" -> "Single Pass"
                        else -> scheme
                    }
                    val isSelected = viewModel.formWeighingType == scheme
                    
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { viewModel.formWeighingType = scheme }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = displayName,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color.White else IndustrialTheme.CarbonSubtext
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Single Pass manual override entries
        if (viewModel.formWeighingType == "SINGLE" && !isRecalledMode) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = viewModel.manualGrossWeightStr,
                    onValueChange = { viewModel.manualGrossWeightStr = it },
                    label = { Text("Gross Weight (kg)") },
                    placeholder = { Text("0") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = IndustrialTheme.SteelBorder)
                )

                OutlinedTextField(
                    value = viewModel.manualTareWeightStr,
                    onValueChange = { viewModel.manualTareWeightStr = it },
                    label = { Text("Tare Weight (kg)") },
                    placeholder = { Text("0") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = IndustrialTheme.SteelBorder)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Input field: Remarks
        OutlinedTextField(
            value = viewModel.formRemarks,
            onValueChange = { viewModel.formRemarks = it },
            label = { Text("Remarks (Optional)") },
            placeholder = { Text("Seals intact. Yard 04 depot.") },
            modifier = Modifier.fillMaxWidth().testTag("form_remarks_input"),
            shape = RoundedCornerShape(8.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = IndustrialTheme.SteelBorder,
                focusedLabelColor = MaterialTheme.colorScheme.primary,
                unfocusedLabelColor = IndustrialTheme.CarbonSubtext
            )
        )

        Spacer(modifier = Modifier.height(18.dp))

        // Transaction dispatch action button
        val canSubmit = scaleStatus.isStable || viewModel.formWeighingType == "SINGLE"
        Button(
            onClick = { viewModel.submitTransaction() },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("form_action_button"),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isRecalledMode) IndustrialTheme.LedAmber else MaterialTheme.colorScheme.primary
            )
        ) {
            Icon(Icons.Default.Check, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isRecalledMode) "Capture & Complete Checkout" else "Register & Log Weighment",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

// CORE COMPONENT 4: ACTIVE YARD QUEUE (Trucks awaiting 2nd pass)
@Composable
fun PendingQueueView(
    viewModel: WeighbridgeViewModel,
    pendingList: List<WeighmentEntity>
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "ACTIVE INBOUND QUEUE",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "Vehicles currently inside yard undergoing loading/unloading.",
                    fontSize = 12.sp,
                    color = IndustrialTheme.CarbonSubtext
                )
            }
            
            Badge(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier.shadow(4.dp)
            ) {
                Text("${pendingList.size} Trucks", modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))

        if (pendingList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .border(BorderStroke(1.dp, IndustrialTheme.SteelBorder), RoundedCornerShape(12.dp))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Info, 
                        contentDescription = null, 
                        tint = IndustrialTheme.SteelBorder,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Yard Queue is Empty",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Register inbound trucks in Dashboard view to start.",
                        color = IndustrialTheme.CarbonSubtext,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(pendingList, key = { it.id }) { item ->
                    PendingTruckCard(
                        item = item,
                        onCheckout = { viewModel.recallPendingWeighment(item) },
                        onDelete = { viewModel.deleteWeighment(item) }
                    )
                }
            }
        }
    }
}

@Composable
fun PendingTruckCard(
    item: WeighmentEntity,
    onCheckout: () -> Unit,
    onDelete: () -> Unit
) {
    val df = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
    val formattedTime = df.format(Date(item.firstWeightTime))
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(BorderStroke(1.dp, IndustrialTheme.SteelBorder), RoundedCornerShape(10.dp)),
        colors = CardDefaults.cardColors(containerColor = IndustrialTheme.SteelCard)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    // License Plate representation
                    Box(
                        modifier = Modifier
                            .background(Color(0xFFFEF08A), RoundedCornerShape(4.dp))
                            .border(BorderStroke(1.dp, Color(0xFFEAB308)), RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = item.truckNumber.uppercase(),
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(6.dp))
                    
                    Text(
                        text = "Driver: ${item.driverName.ifBlank { "N/A" }}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "TICKET #${item.id}",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = IndustrialTheme.LedAmber,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = formattedTime,
                        fontSize = 11.sp,
                        color = IndustrialTheme.CarbonSubtext
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(10.dp))
            Divider(color = Color(0xFF334155))
            Spacer(modifier = Modifier.height(10.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column {
                        Text("Cargo Material", fontSize = 10.sp, color = IndustrialTheme.CarbonSubtext)
                        Text(item.material.ifBlank { "Unspecified" }, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }

                    Column {
                        val lbl = if (item.weighingType == "GROSS_FIRST") "Inbound Gross" else "Inbound Tare"
                        Text(lbl, fontSize = 10.sp, color = IndustrialTheme.CarbonSubtext)
                        Text("${item.firstWeight} kg", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = IndustrialTheme.LedAmber)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = onDelete,
                        colors = IconButtonDefaults.iconButtonColors(containerColor = Color(0x33EF4444))
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = IndustrialTheme.LedRed, modifier = Modifier.size(16.dp))
                    }

                    Button(
                        onClick = onCheckout,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
                    ) {
                        Text("Pass-2 Checkout", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// CORE COMPONENT 5: COMPLETED RECORDS HISTORIC BACKLOGS
@Composable
fun CompletedLogsView(
    viewModel: WeighbridgeViewModel,
    completedList: List<WeighmentEntity>
) {
    val filteredList = remember(viewModel.searchQuery, completedList) {
        if (viewModel.searchQuery.isBlank()) {
            completedList
        } else {
            val q = viewModel.searchQuery.lowercase().trim()
            completedList.filter {
                it.truckNumber.lowercase().contains(q) ||
                it.driverName.lowercase().contains(q) ||
                it.material.lowercase().contains(q)
            }
        }
    }

    val totalTonsHandled = remember(filteredList) {
        val totalKg = filteredList.sumOf { it.netWeight }
        totalKg / 1000.0
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "COMPLETED WEIGHBRIDGE LOGS",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = "Audit ledger of compiled vehicle payloads.",
            fontSize = 12.sp,
            color = IndustrialTheme.CarbonSubtext
        )
        
        Spacer(modifier = Modifier.height(12.dp))

        // Search log entry fields
        OutlinedTextField(
            value = viewModel.searchQuery,
            onValueChange = { viewModel.searchQuery = it },
            placeholder = { Text("Filter by Plate Number, Driver, or Cargo...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = IndustrialTheme.CarbonSubtext) },
            trailingIcon = {
                if(viewModel.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.searchQuery = "" }) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = Color.White)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("logs_search_bar"),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = IndustrialTheme.SteelBorder,
                focusedContainerColor = IndustrialTheme.SteelCard,
                unfocusedContainerColor = IndustrialTheme.SteelCard
            )
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Metrics Banner: Displays volume stats
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF1E293B), RoundedCornerShape(8.dp))
                .border(BorderStroke(1.dp, IndustrialTheme.SteelBorder), RoundedCornerShape(8.dp))
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("TOTAL CARGO MOVED", fontSize = 10.sp, color = IndustrialTheme.CarbonSubtext, fontWeight = FontWeight.Bold)
                Text(String.format(Locale.getDefault(), "%.2f TONS", totalTonsHandled), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = IndustrialTheme.LedGreen)
            }

            Column(horizontalAlignment = Alignment.End) {
                Text("TICKET SUMMARY COUNT", fontSize = 10.sp, color = IndustrialTheme.CarbonSubtext, fontWeight = FontWeight.Bold)
                Text("${filteredList.size} Tickets", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (filteredList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .border(BorderStroke(1.dp, IndustrialTheme.SteelBorder), RoundedCornerShape(12.dp))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Info, 
                        contentDescription = null, 
                        tint = IndustrialTheme.SteelBorder,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No Tickets Found",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredList, key = { it.id }) { item ->
                    CompletedTicketCard(
                        item = item,
                        onReprint = { viewModel.activePrintReceipt = item },
                        onDelete = { viewModel.deleteWeighment(item) }
                    )
                }
            }
        }
    }
}

@Composable
fun CompletedTicketCard(
    item: WeighmentEntity,
    onReprint: () -> Unit,
    onDelete: () -> Unit
) {
    val df = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
    val completedTime = df.format(Date(item.secondWeightTime ?: item.firstWeightTime))
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(BorderStroke(1.dp, IndustrialTheme.SteelBorder), RoundedCornerShape(10.dp)),
        colors = CardDefaults.cardColors(containerColor = IndustrialTheme.SteelCard)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .background(Color(0xFFFEF08A), RoundedCornerShape(4.dp))
                                .border(BorderStroke(1.dp, Color(0xFFEAB308)), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = item.truckNumber,
                                color = Color.Black,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            Icons.Default.CheckCircle, 
                            contentDescription = "COMPLETED", 
                            tint = IndustrialTheme.LedGreen,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Driver: ${item.driverName}", fontSize = 12.sp, color = Color.White)
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "SLIP #${item.id}",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = IndustrialTheme.CarbonSubtext,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = completedTime,
                        fontSize = 11.sp,
                        color = IndustrialTheme.CarbonSubtext
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Divider(color = Color(0xFF1E293B))
            Spacer(modifier = Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Cargo Type", fontSize = 9.sp, color = IndustrialTheme.CarbonSubtext)
                    Text(item.material, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }

                Column(modifier = Modifier.weight(0.8f)) {
                    val label1 = if (item.weighingType == "TARE_FIRST") "Tare Wt" else "Gross Wt"
                    Text(label1, fontSize = 9.sp, color = IndustrialTheme.CarbonSubtext)
                    Text("${item.firstWeight} kg", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }

                Column(modifier = Modifier.weight(0.8f)) {
                    val label2 = if (item.weighingType == "TARE_FIRST") "Gross Wt" else "Tare Wt"
                    Text(label2, fontSize = 9.sp, color = IndustrialTheme.CarbonSubtext)
                    Text("${item.secondWeight ?: 0} kg", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }

                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text("Net Weight", fontSize = 9.sp, color = IndustrialTheme.CarbonSubtext)
                    Text("${item.netWeight} kg", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = IndustrialTheme.LedGreen)
                }
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item.remarks.isNotEmpty()) {
                    Text(
                        text = "Remarks: ${item.remarks}",
                        fontSize = 11.sp,
                        color = IndustrialTheme.CarbonSubtext,
                        modifier = Modifier.weight(1f),
                        maxLines = 1
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(32.dp),
                        colors = IconButtonDefaults.iconButtonColors(containerColor = Color(0x22EF4444))
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = IndustrialTheme.LedRed, modifier = Modifier.size(14.dp))
                    }
                    
                    Button(
                        onClick = onReprint,
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334155)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share Slip", fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

// CORE COMPONENT 6: HARDWARE PORT CONTROLLER SYNC SETTINGS
@Composable
fun HardwareSettingsView(
    viewModel: WeighbridgeViewModel,
    connState: ConnectionState,
    consoleLogs: List<String>
) {
    var confirmClearDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "HARDWARE SYNC CONTROLLER GATEWAY",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = "Configure LAN scale parameters or link with the Python ERP Web Bridge Server.",
            fontSize = 12.sp,
            color = IndustrialTheme.CarbonSubtext
        )
        
        Spacer(modifier = Modifier.height(16.dp))

        // Device Connection Mode panel
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = IndustrialTheme.SteelCard),
            border = BorderStroke(1.dp, IndustrialTheme.SteelBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("BRIDGE SOURCE CHANNEL", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = IndustrialTheme.LedAmber)
                Spacer(modifier = Modifier.height(10.dp))

                val modesList = listOf(
                    Triple(ConnectionMode.SIMULATOR, "Scale Simulator", "Tests the pipeline without target hardware"),
                    Triple(ConnectionMode.TCP_CLIENT, "TCP/IP RJ45 Link", "Connects directly to an Ethernet Scale IP"),
                    Triple(ConnectionMode.WEBSOCKET_CLIENT, "Python WS Bridge", "Streams scaled weights from the Python terminal script on port 9000")
                )

                modesList.forEach { (mode, name, desc) ->
                    val isChecked = viewModel.configMode == mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { viewModel.configMode = mode }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isChecked,
                            onClick = { viewModel.configMode = mode }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(desc, fontSize = 11.sp, color = IndustrialTheme.CarbonSubtext)
                        }
                    }
                    Divider(color = Color(0xFF1E293B))
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Conditionally show configuration entry boxes based on selector
                if (viewModel.configMode == ConnectionMode.TCP_CLIENT) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = viewModel.configIp,
                            onValueChange = { viewModel.configIp = it },
                            label = { Text("Scale Static IP Address") },
                            placeholder = { Text("192.168.1.180") },
                            modifier = Modifier.weight(1.5f).testTag("tcp_ip_input"),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MaterialTheme.colorScheme.primary, unfocusedBorderColor = IndustrialTheme.SteelBorder)
                        )

                        OutlinedTextField(
                            value = viewModel.configPort.toString(),
                            onValueChange = { viewModel.configPort = it.toIntOrNull() ?: 8000 },
                            label = { Text("Port") },
                            placeholder = { Text("8000") },
                            modifier = Modifier.weight(0.7f).testTag("tcp_port_input"),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MaterialTheme.colorScheme.primary, unfocusedBorderColor = IndustrialTheme.SteelBorder)
                        )
                    }
                }

                if (viewModel.configMode == ConnectionMode.WEBSOCKET_CLIENT) {
                    OutlinedTextField(
                        value = viewModel.configWsUrl,
                        onValueChange = { viewModel.configWsUrl = it },
                        label = { Text("Python WebSocket Bridge URL") },
                        placeholder = { Text("ws://192.168.1.100:9000") },
                        modifier = Modifier.fillMaxWidth().testTag("ws_url_input"),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MaterialTheme.colorScheme.primary, unfocusedBorderColor = IndustrialTheme.SteelBorder)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = { viewModel.saveHardwareSettings() },
                    modifier = Modifier.fillMaxWidth().testTag("save_hw_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Apply & Establish Link Connection")
                }
                
                if (viewModel.isConfigSaved) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Settings updated. Dispatched sync signal to connection thread!",
                        fontSize = 12.sp,
                        color = IndustrialTheme.LedGreen,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // CONSOLE TERMINAL: Output debug logs to screen
        Text(
            text = "HARDWARE EVENT LOGS & TERMINAL STATUS",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .background(IndustrialTheme.TerminalBg, RoundedCornerShape(8.dp))
                .border(BorderStroke(1.dp, IndustrialTheme.SteelBorder), RoundedCornerShape(8.dp))
                .padding(10.dp)
        ) {
            if (consoleLogs.isEmpty()) {
                Text(
                    text = "Terminal silent. Waiting for hardware triggers...",
                    color = Color.DarkGray,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    reverseLayout = false
                ) {
                    items(consoleLogs) { log ->
                        Text(
                            text = log,
                            color = if (log.contains("ERROR")) IndustrialTheme.LedRed else if (log.contains("SUCCESS")) IndustrialTheme.LedGreen else IndustrialTheme.TerminalText,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // System factory reset triggers
        OutlinedButton(
            onClick = { confirmClearDialog = true },
            border = BorderStroke(1.dp, IndustrialTheme.LedRed),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = IndustrialTheme.LedRed),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp)
        ) {
            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Erase Local Weighment History")
        }
    }

    if (confirmClearDialog) {
        AlertDialog(
            onDismissRequest = { confirmClearDialog = false },
            title = { Text("Erase Database History?") },
            text = { Text("Are you absolutely sure you want to permanently delete all completed and pending weighbridge records? This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearHistory()
                        confirmClearDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IndustrialTheme.LedRed)
                ) {
                    Text("Confirm Clear All")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// CORE COMPONENT 7: PRINTABLE METRO SLIP MODAL
@Composable
fun ReceiptDetailsDialog(
    weighment: WeighmentEntity,
    onDismiss: () -> Unit,
    onPrint: () -> Unit
) {
    val dateFmt = SimpleDateFormat("dd-MM-yyyy HH:mm:ss", Locale.getDefault())
    
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .shadow(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White), // Pure high-contrast paper receipt style!
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Thermal receipt decorative dotted line decoration
                Text(
                    text = "METRO WEIGHBRIDGE SYSTEMS LTD",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.Black,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "Port Dockyard, Terminal Branch GATE 07",
                    fontSize = 11.sp,
                    color = Color.DarkGray,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    fontFamily = FontFamily.Monospace
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                DottedDivider()
                Spacer(modifier = Modifier.height(8.dp))

                ReceiptItemRow(label = "TICKET SLIP ID:", value = String.format("#%06d", weighment.id))
                ReceiptItemRow(label = "VEHICLE NUMBER:", value = weighment.truckNumber.uppercase())
                ReceiptItemRow(label = "DRIVER NAME:", value = weighment.driverName.ifBlank { "WALK-IN" })
                ReceiptItemRow(label = "CARGO TYPE:", value = weighment.material.ifBlank { "NONE / EMPTY" })
                ReceiptItemRow(label = "SCHEME TYPE:", value = weighment.weighingType)
                
                Spacer(modifier = Modifier.height(8.dp))
                DottedDivider()
                Spacer(modifier = Modifier.height(8.dp))

                // Dates of arrivals
                val firstTime = dateFmt.format(Date(weighment.firstWeightTime))
                ReceiptItemRow(label = "PASS-1 TIMESTAMP:", value = firstTime)
                
                weighment.secondWeightTime?.let {
                    val secTime = dateFmt.format(Date(it))
                    ReceiptItemRow(label = "PASS-2 TIMESTAMP:", value = secTime)
                }

                Spacer(modifier = Modifier.height(10.dp))
                DottedDivider()
                Spacer(modifier = Modifier.height(10.dp))

                // Weights summary block
                val pass1Label = if (weighment.weighingType == "TARE_FIRST") "UNLOADED TARE:" else "INBOUND GROSS:"
                ReceiptItemRow(label = pass1Label, value = "${weighment.firstWeight} kg")
                
                if (weighment.secondWeight != null) {
                    val pass2Label = if (weighment.weighingType == "TARE_FIRST") "OUTBOUND GROSS:" else "OUTBOUND TARE:"
                    ReceiptItemRow(label = pass2Label, value = "${weighment.secondWeight} kg")
                }

                Spacer(modifier = Modifier.height(6.dp))
                
                // Highlight final net weight payload
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CARGO NET LOAD:",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "${weighment.netWeight} kg",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.Black,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                DottedDivider()
                Spacer(modifier = Modifier.height(14.dp))

                // Simulated Signatures area
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(modifier = Modifier.height(30.dp))
                        Text("-------------------", fontSize = 10.sp, color = Color.Gray, fontFamily = FontFamily.Monospace)
                        Text("OPERATOR SIGN", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.Black, fontFamily = FontFamily.Monospace)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(modifier = Modifier.height(30.dp))
                        Text("-------------------", fontSize = 10.sp, color = Color.Gray, fontFamily = FontFamily.Monospace)
                        Text("DRIVER SIGN", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.Black, fontFamily = FontFamily.Monospace)
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Action controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Close", color = Color.Gray)
                    }

                    Button(
                        onClick = onPrint,
                        modifier = Modifier.weight(1.5f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Black, contentColor = Color.White),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share Receipt")
                    }
                }
            }
        }
    }
}

@Composable
fun ReceiptItemRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 10.sp, color = Color.DarkGray, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        Text(text = value, fontSize = 11.sp, color = Color.Black, fontWeight = FontWeight.Medium, fontFamily = FontFamily.Monospace)
    }
}

@Composable
fun DottedDivider() {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
    ) {
        val pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
        drawLine(
            color = Color.LightGray,
            start = Offset(0f, 0f),
            end = Offset(size.width, 0f),
            strokeWidth = 2f,
            pathEffect = pathEffect
        )
    }
}

package et.ekashir.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import et.ekashir.app.domain.matching.ReconciliationEngine
import et.ekashir.app.domain.matching.ScoreBand
import et.ekashir.app.domain.parser.TelebirrSmsParser
import et.ekashir.app.ui.theme.*
import java.util.Date

// --- HOME SCREEN ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNavigateNewTrip: () -> Unit,
    onNavigateReconcile: () -> Unit,
    onNavigateReports: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("RideLedger", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Color.White)
                        Text("Bole City Taxi • 03-A44556", fontSize = 12.sp, color = BrandTeal)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BrandNavy)
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNavigateNewTrip,
                containerColor = BrandTeal,
                contentColor = Color.White
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("New Trip", fontWeight = FontWeight.Bold)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(BrandSurface)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = BrandNavy)
                ) {
                    Column(Modifier.padding(20.dp)) {
                        Text("TODAY'S ESTIMATED REVENUE", fontSize = 11.sp, color = Color.LightGray, fontWeight = FontWeight.SemiBold)
                        Text("ETB 1,000.00", fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = BrandEmerald, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("3 Trips Completed • 100% Reconciled", fontSize = 12.sp, color = BrandEmerald)
                        }
                    }
                }
            }

            // Financial Split Matrix
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Telebirr Digital Card
                    Card(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text("Telebirr / Digital", fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
                            Text("ETB 650.00", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = BrandTeal)
                            Text("Verified by SMS", fontSize = 10.sp, color = BrandEmerald)
                        }
                    }

                    // Cash in Hand Card
                    Card(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text("Cash in Hand", fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
                            Text("ETB 200.00", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = BrandEmerald)
                            Text("Physical collection", fontSize = 10.sp, color = Color.Gray)
                        }
                    }
                }
            }

            // Outstanding Balance Alert Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
                    border = CardDefaults.outlinedCardBorder()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Outstanding Balance", fontSize = 11.sp, color = Color(0xFF92400E), fontWeight = FontWeight.Bold)
                            Text("ETB 150.00", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFB45309))
                            Text("Passenger pending payment", fontSize = 11.sp, color = Color(0xFF78350F))
                        }
                        Button(
                            onClick = onNavigateReconcile,
                            colors = ButtonDefaults.buttonColors(containerColor = BrandAmber)
                        ) {
                            Text("Match", fontSize = 12.sp, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

// --- NEW TRIP SCREEN ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewTripScreen(
    onTripCreated: () -> Unit,
    onBack: () -> Unit
) {
    var pickup by remember { mutableStateOf("Bole Medhanealem") }
    var destination by remember { mutableStateOf("Piazza") }
    var fareCents by remember { mutableStateOf(40000L) }
    var paymentMethod by remember { mutableStateOf("SPLIT") }
    var cashCollectedCents by remember { mutableStateOf(10000L) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Record New Trip", fontWeight = FontWeight.Bold, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = null, tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BrandNavy)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = pickup,
                onValueChange = { pickup = it },
                label = { Text("Pickup Location") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = destination,
                onValueChange = { destination = it },
                label = { Text("Destination") },
                modifier = Modifier.fillMaxWidth()
            )

            Text("Agreed Fare (ETB): ${(fareCents / 100)}", fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(100L, 200L, 300L, 400L, 500L).forEach { amount ->
                    FilterChip(
                        selected = fareCents == amount * 100,
                        onClick = { fareCents = amount * 100 },
                        label = { Text("$amount") }
                    )
                }
            }

            Text("Payment Method", fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("CASH", "TELEBIRR", "SPLIT").forEach { method ->
                    FilterChip(
                        selected = paymentMethod == method,
                        onClick = { paymentMethod = method },
                        label = { Text(method) }
                    )
                }
            }

            Button(
                onClick = onTripCreated,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandTeal)
            ) {
                Text("Confirm Trip Entry", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}

// --- RECONCILIATION SCREEN ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReconciliationScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Smart Reconciliation", fontWeight = FontWeight.Bold, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = null, tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BrandNavy)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = CardDefaults.outlinedCardBorder()
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Telebirr Ref: 5A9B8C7D", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        AssistChip(
                            onClick = {},
                            label = { Text("Score: 98 (Strong)", fontSize = 11.sp, color = BrandEmerald, fontWeight = FontWeight.Bold) }
                        )
                    }
                    Text("Received ETB 300.00 from KIDUS TILAHUN (0911556677)", fontSize = 12.sp, color = Color.DarkGray)
                    Spacer(Modifier.height(8.dp))
                    Text("Candidate: TR-202611-0001 (Bole → Piazza)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text("Outstanding Balance: ETB 300.00 • Timestamp within 5 min", fontSize = 11.sp, color = Color.Gray)
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {},
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandEmerald)
                    ) {
                        Text("Confirm Match Allocation")
                    }
                }
            }
        }
    }
}

package et.ekashir.app

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import et.ekashir.app.domain.parser.TelebirrSmsParser
import et.ekashir.app.ui.screens.*
import et.ekashir.app.ui.theme.RideLedgerTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Handle incoming SMS Shared Intent
        handleIncomingSharedSms(intent)

        setContent {
            RideLedgerTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val navController = rememberNavController()

                    NavHost(navController = navController, startDestination = "home") {
                        composable("home") {
                            HomeScreen(
                                onNavigateNewTrip = { navController.navigate("new_trip") },
                                onNavigateReconcile = { navController.navigate("reconcile") },
                                onNavigateReports = { navController.navigate("reports") }
                            )
                        }
                        composable("new_trip") {
                            NewTripScreen(
                                onTripCreated = {
                                    Toast.makeText(this@MainActivity, "Trip recorded to local ledger", Toast.LENGTH_SHORT).show()
                                    navController.popBackStack()
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable("reconcile") {
                            ReconciliationScreen(
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingSharedSms(intent)
    }

    private fun handleIncomingSharedSms(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!sharedText.isNullOrBlank()) {
                val parsed = TelebirrSmsParser.parse(sharedText)
                val msg = if (parsed.transactionRef != null) {
                    "Parsed ${parsed.provider} Ref: ${parsed.transactionRef} (ETB ${parsed.amountCents / 100.0})"
                } else {
                    "Financial SMS received for reconciliation"
                }
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
            }
        }
    }
}

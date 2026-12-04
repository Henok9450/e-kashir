package et.ekashir.app.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "trips")
data class TripEntity(
    @PrimaryKey val id: String, // TR-...
    val pickupLocation: String,
    val destinationLocation: String,
    val agreedFareCents: Long,
    val cashCollectedCents: Long = 0L,
    val digitalAllocatedCents: Long = 0L,
    val paymentStatus: String, // PAID, PARTIALLY_PAID, UNPAID, OVERPAID
    val expectedMethod: String, // CASH, TELEBIRR, SPLIT
    val tripSource: String, // INDEPENDENT, RIDE, ET_RIDE
    val passengerName: String? = null,
    val passengerPhone: String? = null,
    val notes: String? = null,
    val startTime: Long = System.currentTimeMillis(),
    val completionTime: Long = System.currentTimeMillis(),
    val syncStatus: String = "SYNCED" // SYNCED, PENDING
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val id: String, // TX-...
    val providerRef: String?,
    val providerName: String,
    val amountCents: Long,
    val currency: String = "ETB",
    val transactionTimestamp: Long,
    val rawText: String,
    val senderName: String?,
    val senderPhone: String?,
    val verificationStatus: String, // PARSED, USER_CONFIRMED, UNVERIFIED
    val syncStatus: String = "SYNCED"
)

@Entity(tableName = "payment_allocations")
data class AllocationEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val transactionId: String,
    val allocatedCents: Long,
    val status: String = "CONFIRMED",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val category: String, // FUEL, PARKING, MAINTENANCE, CAR_WASH, etc.
    val amountCents: Long,
    val paymentMethod: String = "CASH",
    val notes: String? = null,
    val expenseDate: Long = System.currentTimeMillis()
)
